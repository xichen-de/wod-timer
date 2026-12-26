package dev.xichen.wodtimer.preset

import dev.xichen.wodtimer.timer.TimerMode
import org.junit.Assert.assertEquals
import org.junit.Test

class NotesTest {
    private val mix = defaultPreset(PresetMode.MIX).copy(
        mixBlocks = listOf(TimerMode.Amrap(60_000), TimerMode.EveryXMinutes(60_000, 4), TimerMode.Rest(30_000)),
    )

    @Test fun `notes survive a round trip through the database form`() {
        listOf(
            emptyList(),
            listOf(listOf("热身：踏步, 5:00"), emptyList(), listOf("Swing 12", "March\n20 s")),
            listOf(emptyList(), listOf("a", "")),
        ).forEach { assertEquals(it, NotesCodec.decode(NotesCodec.encode(it))) }
    }

    @Test fun `normalizing aligns notes with the blocks and drops empty ones`() {
        assertEquals(
            listOf(listOf("Warm up"), emptyList(), emptyList()),
            mix.copy(notes = listOf(listOf(" Warm\u001E up "), listOf(" ", ""))).normalized().notes,
        )
        assertEquals(emptyList<List<String>>(), mix.copy(notes = listOf(listOf(""))).normalized().notes)
        val amrap = defaultPreset(PresetMode.AMRAP).copy(notes = listOf(listOf("Row"), listOf("Extra")))
        assertEquals(listOf(listOf("Row")), amrap.normalized().notes)
    }

    @Test fun `repeating a mix repeats its notes`() {
        val config = mix.copy(rounds = 2, notes = listOf(listOf("A"), listOf("B"), listOf("C"))).toTimerConfig()
        assertEquals(listOf("A", "B", "C", "A", "B", "C"), config.notes.map { it.single() })
    }
}
