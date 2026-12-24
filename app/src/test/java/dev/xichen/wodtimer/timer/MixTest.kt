package dev.xichen.wodtimer.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MixTest {
    private fun engine(vararg blocks: TimerMode) =
        TimerEngine(TimerConfig(TimerMode.Mix(blocks.toList()), preStartSeconds = 0)).apply { start(0) }

    @Test fun `blocks follow each other with their own clocks`() {
        val engine = engine(TimerMode.Amrap(60_000), TimerMode.Rest(30_000), TimerMode.EveryXMinutes(60_000, 2))

        assertEquals(1_000L, engine.snapshot(59_000).remainingMillis)
        val rest = engine.snapshot(60_000)
        assertEquals(1, rest.blockIndex)
        assertEquals(TimerPhase.REST, rest.phase)
        assertEquals(30_000L, rest.remainingMillis)
        val emom = engine.snapshot(155_000)
        assertEquals(2, emom.currentRound)
        assertEquals(55_000L, emom.intervalRemainingMillis)
        assertEquals(155_000L, emom.elapsedMillis)

        val done = engine.snapshot(210_000)
        assertEquals(TimerStatus.FINISHED, done.status)
        assertEquals(FinishReason.DURATION_COMPLETE, done.finishReason)
        assertEquals(listOf(60_000L, 30_000L, 120_000L), done.blockResults.map { it.elapsedMillis })
    }

    @Test fun `every block start has a cue even when the phase stays the same`() {
        val engine = engine(TimerMode.Amrap(60_000), TimerMode.Amrap(60_000), TimerMode.Rest(30_000), TimerMode.Amrap(60_000))
        assertEquals(Cue.WORK, transitionCue(engine.snapshot(59_999), engine.snapshot(60_000)))
        assertEquals(Cue.REST, transitionCue(engine.snapshot(119_999), engine.snapshot(120_000)))
        assertEquals(Cue.WORK, transitionCue(engine.snapshot(149_999), engine.snapshot(150_000)))
    }

    @Test fun `open for time block waits for the athlete`() {
        val engine = engine(TimerMode.ForTime(), TimerMode.Rest(30_000), TimerMode.ForTime())
        assertEquals(0, engine.snapshot(3_600_000).blockIndex)
        engine.nextBlock(3_700_000)
        assertEquals(30_000L, engine.snapshot(3_700_000).remainingMillis)
        assertEquals(5_000L, engine.snapshot(3_735_000).activeElapsedMillis)

        engine.nextBlock(3_740_000)
        val done = engine.snapshot(3_800_000)
        assertEquals(TimerStatus.FINISHED, done.status)
        assertEquals(listOf(3_700_000L, 30_000L, 10_000L), done.blockResults.map { it.elapsedMillis })
    }

    @Test fun `undoing next continues the block without losing time`() {
        val engine = engine(TimerMode.ForTime(), TimerMode.Amrap(60_000))
        engine.nextBlock(20_000)
        assertTrue(engine.snapshot(25_000).canUndoNextBlock)
        engine.undoNextBlock(25_000)
        val undone = engine.snapshot(26_000)
        assertEquals(0, undone.blockIndex)
        assertEquals(26_000L, undone.activeElapsedMillis)

        engine.nextBlock(30_000)
        assertFalse(engine.snapshot(41_000).canUndoNextBlock)
        engine.undoNextBlock(41_000)
        assertEquals(1, engine.snapshot(41_000).blockIndex)
    }

    @Test fun `rounds are counted per block`() {
        val engine = engine(TimerMode.Amrap(60_000), TimerMode.Rest(10_000), TimerMode.Amrap(60_000))
        engine.addRound(20_000)
        engine.addRound(45_000)
        engine.addRound(65_000) // Resting.
        engine.addRound(85_000)

        assertEquals(listOf(15_000L), engine.snapshot(90_000).roundSplitsMillis)
        engine.removeLastRound(90_000)
        engine.removeLastRound(90_000) // Must not reach into the first block.
        engine.addRound(100_000)
        val done = engine.snapshot(130_000)
        assertEquals(listOf(2, 0, 1), done.blockResults.map { it.countedRounds })
        assertEquals(listOf("AMRAP 01:00" to "2 rounds · 01:00", "AMRAP 01:00" to "1 round · 01:00"), done.resultRows())
    }

    @Test fun `pausing holds the current block and ending early omits later blocks`() {
        val engine = engine(TimerMode.Amrap(60_000), TimerMode.Rest(30_000), TimerMode.Amrap(60_000))
        engine.pause(70_000)
        engine.resume(100_000)
        assertEquals(15_000L, engine.snapshot(105_000).remainingMillis)
        engine.stop(105_000)
        assertEquals(listOf(60_000L, 15_000L), engine.snapshot(110_000).blockResults.map { it.elapsedMillis })
    }
}
