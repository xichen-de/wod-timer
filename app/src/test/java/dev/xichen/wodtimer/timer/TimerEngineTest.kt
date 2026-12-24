package dev.xichen.wodtimer.timer

import org.junit.Assert.assertEquals
import org.junit.Test

class TimerEngineTest {
    @Test fun `for time cap keeps elapsed primary and finishes at the cap`() {
        val engine = TimerEngine(TimerConfig(TimerMode.ForTime(capMillis = 15 * 60_000L), preStartSeconds = 0))
        engine.start(1_000)

        val running = engine.snapshot(6 * 60_000L + 1_000L)
        assertEquals(6 * 60_000L, running.elapsedMillis)
        assertEquals(9 * 60_000L, running.remainingMillis)

        val capped = engine.snapshot(15 * 60_000L + 1_001L)
        assertEquals(TimerStatus.FINISHED, capped.status)
        assertEquals(FinishReason.TIME_CAP, capped.finishReason)
        assertEquals(15 * 60_000L, capped.elapsedMillis)
        assertEquals(0L, capped.remainingMillis)
    }

    @Test fun `stopping capped for time records a completed workout`() {
        val engine = TimerEngine(TimerConfig(TimerMode.ForTime(capMillis = 10 * 60_000L), preStartSeconds = 0))
        engine.start(0)
        engine.stop(4 * 60_000L)

        val completed = engine.snapshot(9 * 60_000L)
        assertEquals(TimerStatus.FINISHED, completed.status)
        assertEquals(FinishReason.COMPLETED, completed.finishReason)
        assertEquals(4 * 60_000L, completed.elapsedMillis)
        assertEquals(6 * 60_000L, completed.remainingMillis)
    }

    @Test fun `undoing an accidental finish loses no time`() {
        val engine = TimerEngine(TimerConfig(TimerMode.ForTime(capMillis = 10 * 60_000L), preStartSeconds = 0))
        engine.start(0)
        engine.stop(60_000)
        engine.undoStop(65_000)

        val resumed = engine.snapshot(70_000)
        assertEquals(TimerStatus.RUNNING, resumed.status)
        assertEquals(null, resumed.finishReason)
        assertEquals(70_000L, resumed.elapsedMillis)
    }

    @Test fun `undoing a finish while paused returns to the pause`() {
        val engine = TimerEngine(TimerConfig(TimerMode.ForTime(), preStartSeconds = 0))
        engine.start(0)
        engine.pause(60_000)
        engine.stop(70_000)
        engine.undoStop(80_000)

        assertEquals(TimerStatus.PAUSED, engine.snapshot(90_000).status)
        assertEquals(60_000L, engine.snapshot(90_000).elapsedMillis)
        engine.resume(100_000)
        assertEquals(65_000L, engine.snapshot(105_000).elapsedMillis)
    }

    @Test fun `undo does not reopen a workout that reached its cap`() {
        val engine = TimerEngine(TimerConfig(TimerMode.ForTime(capMillis = 60_000), preStartSeconds = 0))
        engine.start(0)
        engine.snapshot(60_001)
        engine.undoStop(61_000)
        assertEquals(TimerStatus.FINISHED, engine.snapshot(62_000).status)

        // The cap can also pass between an accidental finish and the undo.
        engine.start(100_000)
        engine.stop(150_000)
        engine.undoStop(170_000)
        assertEquals(FinishReason.TIME_CAP, engine.snapshot(171_000).finishReason)
    }

    @Test fun `counted rounds keep split times through pause and undo`() {
        val engine = TimerEngine(TimerConfig(TimerMode.Amrap(10 * 60_000L), preStartSeconds = 3))
        engine.start(0)
        engine.addRound(2_000) // Still counting down.
        engine.addRound(63_000)
        engine.addRound(63_400) // Double tap.
        engine.pause(70_000)
        engine.addRound(80_000) // Paused.
        engine.resume(90_000)
        engine.addRound(143_000)

        assertEquals(listOf(60_000L, 120_000L), engine.snapshot(143_000).roundSplitsMillis)
        assertEquals(listOf(60_000L, 60_000L), engine.snapshot(143_000).roundDurationsMillis())

        engine.removeLastRound(143_500)
        assertEquals(listOf(60_000L), engine.snapshot(144_000).roundSplitsMillis)
        engine.reset()
        engine.start(200_000)
        assertEquals(emptyList<Long>(), engine.snapshot(210_000).roundSplitsMillis)
    }

    @Test fun `scheduled rounds cannot be counted by hand`() {
        val engine = TimerEngine(TimerConfig(TimerMode.EveryXMinutes(60_000, 5), preStartSeconds = 0))
        engine.start(0)
        engine.addRound(10_000)
        assertEquals(emptyList<Long>(), engine.snapshot(10_000).roundSplitsMillis)
    }

    @Test fun `amrap preparation and finish use absolute elapsed time`() {
        val engine = TimerEngine(TimerConfig(TimerMode.Amrap(60_000), preStartSeconds = 3))
        engine.start(10_000)
        assertEquals(3, engine.snapshot(10_000).preStartRemainingSeconds)
        assertEquals(TimerStatus.RUNNING, engine.snapshot(13_000).status)
        assertEquals(30_000L, engine.snapshot(43_000).remainingMillis)
        assertEquals(TimerStatus.FINISHED, engine.snapshot(73_001).status)
        assertEquals(0L, engine.snapshot(73_001).remainingMillis)
    }

    @Test fun `pause does not consume workout time`() {
        val engine = TimerEngine(TimerConfig(TimerMode.Amrap(60_000), preStartSeconds = 0))
        engine.start(1_000)
        engine.pause(11_000)
        assertEquals(10_000L, engine.snapshot(51_000).elapsedMillis)
        engine.resume(51_000)
        assertEquals(15_000L, engine.snapshot(56_000).elapsedMillis)
    }

    @Test fun `every x minutes derives interval and round`() {
        val engine = TimerEngine(TimerConfig(TimerMode.EveryXMinutes(120_000, 3), preStartSeconds = 0))
        engine.start(0)
        val state = engine.snapshot(125_000)
        assertEquals(2, state.currentRound)
        assertEquals(115_000L, state.intervalRemainingMillis)
    }

    @Test fun `intervals alternate work and rest`() {
        val engine = TimerEngine(TimerConfig(TimerMode.Intervals(20_000, 10_000, 2), preStartSeconds = 0))
        engine.start(0)
        assertEquals(TimerPhase.WORK, engine.snapshot(19_000).phase)
        assertEquals(TimerPhase.REST, engine.snapshot(20_000).phase)
        assertEquals(TimerPhase.WORK, engine.snapshot(30_000).phase)
        assertEquals(TimerStatus.FINISHED, engine.snapshot(50_000).status)
    }
    @Test fun `early stop preserves the reached round and finish reason`() {
        listOf(TimerMode.EveryXMinutes(30_000, 8), TimerMode.Intervals(20_000, 10_000, 8)).forEach { mode ->
            val engine = TimerEngine(TimerConfig(mode, preStartSeconds = 0))
            engine.start(0)
            engine.pause(35_000)
            engine.stop(90_000)
            val result = engine.snapshot(120_000)
            assertEquals(2, result.currentRound)
            assertEquals(35_000L, result.elapsedMillis)
            assertEquals(FinishReason.COMPLETED, result.finishReason)
        }
    }

    @Test fun `all countdown modes expose natural completion reason`() {
        listOf(TimerMode.Amrap(50_000), TimerMode.EveryXMinutes(25_000, 2),
            TimerMode.Intervals(20_000, 10_000, 2)).forEach { mode ->
            val engine = TimerEngine(TimerConfig(mode, preStartSeconds = 0))
            engine.start(0)
            val result = engine.snapshot(60_000)
            assertEquals(FinishReason.DURATION_COMPLETE, result.finishReason)
            assertEquals(50_000L, result.elapsedMillis)
        }
    }
}
