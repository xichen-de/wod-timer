package dev.xichen.wodtimer.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BlockNoteTest {
    private fun engine(mode: TimerMode, vararg notes: BlockNote, preStartSeconds: Int = 0) =
        TimerEngine(TimerConfig(mode, preStartSeconds = preStartSeconds, notes = notes.toList())).apply { start(0) }

    @Test fun `alternating notes follow the rounds and a rest announces the next block`() {
        val engine = engine(
            TimerMode.Mix(listOf(TimerMode.Rest(30_000), TimerMode.EveryXMinutes(60_000, 3))),
            listOf("Water"), listOf("Swing 12", "March"),
        )
        val rest = engine.snapshot(10_000)
        assertEquals("Water", rest.currentNote())
        assertEquals("Swing 12", rest.upcomingNote())
        assertEquals(
            listOf("Swing 12", "March", "Swing 12"),
            listOf(30_000L, 90_000L, 150_000L).map { engine.snapshot(it).currentNote() },
        )
        assertNull(engine.snapshot(30_000).upcomingNote())
        assertNull(engine.snapshot(210_000).currentNote())
    }

    @Test fun `the rest between two intervals announces the next round`() {
        val engine = engine(TimerMode.Intervals(20_000, 10_000, 2), listOf("Squat", "Push-up"))
        assertEquals("Squat", engine.snapshot(5_000).currentNote())
        assertNull(engine.snapshot(25_000).currentNote())
        assertEquals("Push-up", engine.snapshot(25_000).upcomingNote())
        assertEquals("Push-up", engine.snapshot(35_000).currentNote())
    }

    @Test fun `the first note shows during the countdown and missing notes stay empty`() {
        val engine = engine(TimerMode.EveryXMinutes(60_000, 2), listOf("Odd", "Even"), preStartSeconds = 3)
        assertEquals("Odd", engine.snapshot(1_000).currentNote())
        assertNull(engine(TimerMode.Amrap(60_000)).snapshot(1_000).currentNote())
        // Without a round schedule nothing would ever switch to the second text.
        assertEquals("Run\nRow", engine(TimerMode.Amrap(60_000), listOf("Run", "Row")).snapshot(1_000).currentNote())
    }

    @Test fun `exercises are split without breaking up numbers`() {
        assertEquals(listOf("Deadlift 10", "Press 5+5", "Row"), noteLines("Deadlift 10 + Press 5+5\nRow"))
        assertEquals("Deadlift + Press / Row", listOf("Deadlift\nPress", "Row").summary())
    }
}
