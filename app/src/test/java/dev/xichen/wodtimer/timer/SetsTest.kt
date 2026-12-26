package dev.xichen.wodtimer.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetsTest {
    private fun engine(vararg blocks: TimerMode, notes: List<BlockNote> = emptyList()) =
        TimerEngine(TimerConfig(TimerMode.Mix(blocks.toList()), preStartSeconds = 0, notes = notes)).apply { start(0) }

    private fun TimerEngine.completeSets(vararg times: Long) = times.forEach(::completeSet)

    @Test fun `a set waits for the athlete and every rest has the full length`() {
        val engine = engine(TimerMode.Sets(90_000, 3))
        val waiting = engine.snapshot(3_600_000)
        assertEquals(TimerPhase.WORK, waiting.phase)
        assertEquals(1, waiting.currentRound)
        assertEquals(3, waiting.totalRounds)
        assertEquals(3_600_000L, waiting.setElapsedMillis)
        assertNull(waiting.remainingMillis)

        engine.completeSet(3_600_000)
        val rest = engine.snapshot(3_600_000)
        assertEquals(TimerPhase.REST, rest.phase)
        assertEquals(1, rest.currentRound)
        assertEquals(90_000L, rest.intervalRemainingMillis)
        assertNull(rest.setElapsedMillis)

        val second = engine.snapshot(3_700_000)
        assertEquals(TimerPhase.WORK, second.phase)
        assertEquals(2, second.currentRound)
        assertEquals(10_000L, second.setElapsedMillis)
        assertNull(second.intervalRemainingMillis)

        engine.completeSet(3_745_000)
        assertEquals(90_000L, engine.snapshot(3_745_000).intervalRemainingMillis)
    }

    @Test fun `the last set leads to the next block without a rest`() {
        val engine = engine(TimerMode.Sets(10_000, 2), TimerMode.Sets(10_000, 1))
        engine.completeSets(20_000, 50_000)
        val next = engine.snapshot(50_000)
        assertEquals(1, next.blockIndex)
        assertEquals(1, next.currentRound)
        assertEquals(0L, next.setElapsedMillis)
        assertEquals(TimerPhase.WORK, next.phase)

        val before = engine.snapshot(80_000)
        engine.completeSet(80_000)
        val done = engine.snapshot(80_000)
        assertEquals(TimerStatus.FINISHED, done.status)
        assertEquals(FinishReason.COMPLETED, done.finishReason)
        assertEquals(Cue.FINISH, transitionCue(before, done))
        assertEquals(listOf(2, 1), done.blockResults.map { it.countedRounds })
    }

    @Test fun `taps during the rest and double taps change nothing`() {
        val engine = engine(TimerMode.Sets(10_000, 2), TimerMode.Sets(10_000, 2))
        engine.completeSet(2_999)
        assertEquals(TimerPhase.WORK, engine.snapshot(2_999).phase)
        engine.completeSets(20_000, 20_200, 25_000, 29_999)
        assertEquals(1L, engine.snapshot(29_999).intervalRemainingMillis)
        // A tap meant for the rest may arrive just after it.
        engine.completeSet(30_100)
        assertEquals(2, engine.snapshot(30_100).currentRound)
        assertEquals(TimerPhase.WORK, engine.snapshot(30_100).phase)

        engine.completeSets(50_000, 50_300)
        val next = engine.snapshot(50_300)
        assertEquals(1, next.blockIndex)
        assertEquals(TimerPhase.WORK, next.phase)
        assertEquals(1, next.currentRound)
    }

    @Test fun `only skipping ends the rest early`() {
        val engine = engine(TimerMode.Sets(90_000, 3))
        engine.skipRest(5_000) // Not resting.
        engine.completeSet(20_000)
        engine.skipRest(40_000)
        val second = engine.snapshot(45_000)
        assertEquals(TimerPhase.WORK, second.phase)
        assertEquals(2, second.currentRound)
        assertEquals(5_000L, second.setElapsedMillis)
        engine.completeSet(60_000)
        assertEquals(90_000L, engine.snapshot(60_000).intervalRemainingMillis)
        // Back in the second set, which still began with the skip.
        engine.removeLastRound(61_000)
        assertEquals(21_000L, engine.snapshot(61_000).setElapsedMillis)
        // Back in the first set, whose rest is not skipped any more.
        engine.removeLastRound(62_000)
        engine.completeSet(70_000)
        assertEquals(90_000L, engine.snapshot(70_000).intervalRemainingMillis)
    }

    @Test fun `an accidental tap can be undone`() {
        val engine = engine(TimerMode.Sets(90_000, 2), TimerMode.Sets(90_000, 1))
        engine.completeSet(20_000)
        engine.removeLastRound(25_000)
        val first = engine.snapshot(25_000)
        assertEquals(1, first.currentRound)
        assertEquals(25_000L, first.setElapsedMillis)

        engine.completeSets(30_000, 150_000)
        assertTrue(engine.snapshot(155_000).canUndoNextBlock)
        engine.undoNextBlock(155_000)
        val last = engine.snapshot(155_000)
        assertEquals(0, last.blockIndex)
        assertEquals(2, last.currentRound)
        assertEquals(35_000L, last.setElapsedMillis)

        engine.completeSets(160_000, 200_000)
        assertEquals(TimerStatus.FINISHED, engine.snapshot(200_000).status)
        engine.undoStop(210_000)
        val continued = engine.snapshot(210_000)
        assertEquals(TimerStatus.RUNNING, continued.status)
        assertEquals(50_000L, continued.setElapsedMillis)
        engine.completeSet(220_000)
        assertEquals(listOf(2, 1), engine.snapshot(220_000).blockResults.map { it.countedRounds })
    }

    @Test fun `pausing holds the rest and the set`() {
        val engine = engine(TimerMode.Sets(90_000, 2))
        engine.completeSet(20_000)
        engine.pause(30_000)
        engine.completeSet(50_000)
        engine.skipRest(50_000)
        engine.resume(60_000)
        assertEquals(80_000L, engine.snapshot(60_000).intervalRemainingMillis)
        engine.pause(150_000)
        engine.resume(400_000)
        val second = engine.snapshot(400_000)
        assertEquals(10_000L, second.setElapsedMillis)
        assertFalse(second.isSetOverdue())
    }

    @Test fun `every change has its cue`() {
        val engine = engine(TimerMode.Sets(90_000, 2))
        val working = engine.snapshot(20_000)
        engine.completeSet(20_000)
        assertEquals(Cue.REST, transitionCue(working, engine.snapshot(20_000)))
        assertEquals(Cue.WORK, transitionCue(engine.snapshot(109_999), engine.snapshot(110_000)))
    }

    @Test fun `a forgotten set is announced once but never the first one`() {
        val engine = engine(TimerMode.Sets(10_000, 2), TimerMode.Sets(10_000, 2))
        fun cues(from: Long, to: Long) = (from until to step 200).mapNotNull {
            transitionCue(engine.snapshot(it), engine.snapshot(it + 200))
        }
        assertEquals(emptyList<Cue>(), cues(0, 600_000))
        engine.completeSet(600_000)
        assertNull(transitionCue(engine.snapshot(729_800), engine.snapshot(729_999)))
        assertEquals(listOf(Cue.WORK, Cue.REMINDER), cues(600_000, 1_200_000))
        engine.completeSet(1_200_000)
        assertEquals(emptyList<Cue>(), cues(1_200_000, 1_800_000))
    }

    @Test fun `notes take turns set by set and the next block is announced`() {
        val engine = engine(
            TimerMode.Sets(10_000, 3), TimerMode.Sets(10_000, 2), TimerMode.Amrap(60_000),
            notes = listOf(listOf("Squat 10", "Squat 8"), listOf("Press 8\nRow 8")),
        )
        assertEquals("Squat 10", engine.snapshot(5_000).currentNote())
        assertEquals("Press 8 + Row 8", engine.snapshot(5_000).nextBlockSummary())
        engine.completeSet(20_000)
        assertNull(engine.snapshot(25_000).currentNote())
        assertEquals("Squat 8", engine.snapshot(25_000).upcomingNote())
        assertEquals("Squat 8", engine.snapshot(35_000).currentNote())
        engine.completeSet(40_000)
        assertEquals("Squat 10", engine.snapshot(55_000).currentNote())
        engine.completeSets(60_000, 70_000)
        assertEquals("Press 8\nRow 8", engine.snapshot(75_000).upcomingNote())
        assertEquals("Press 8\nRow 8", engine.snapshot(85_000).currentNote())
        assertEquals("AMRAP 01:00", engine.snapshot(85_000).nextBlockSummary())
    }

    @Test fun `the result counts sets without their time`() {
        val engine = engine(
            TimerMode.Sets(10_000, 2), TimerMode.Rest(10_000), TimerMode.Sets(10_000, 4), TimerMode.Sets(10_000, 1),
            notes = listOf(listOf("Squat 10\nSlow", "Squat 8"), emptyList(), emptyList(), listOf("Row")),
        )
        engine.completeSets(20_000, 40_000, 60_000)
        engine.nextBlock(65_000)
        engine.stop(70_000)
        assertEquals(
            listOf("Squat 10" to "2 of 2 sets", "Sets" to "1 of 4 sets", "Row" to "0 of 1 set"),
            engine.snapshot(70_000).resultRows(),
        )
    }

    /** Every new text renews the wake lock, which would otherwise run out during a long set. */
    @Test fun `the notification changes every second`() {
        val engine = engine(TimerMode.Sets(90_000, 2))
        assertEquals("WORK · 01:05", notificationText(engine.snapshot(65_000)))
        assertEquals(180, (0L until 180_000L step 1_000).map { notificationText(engine.snapshot(it)) }.distinct().size)
        engine.completeSet(180_000)
        assertEquals("REST · 01:30", notificationText(engine.snapshot(180_000)))
        assertEquals("REST · 01:29", notificationText(engine.snapshot(181_000)))
    }
}
