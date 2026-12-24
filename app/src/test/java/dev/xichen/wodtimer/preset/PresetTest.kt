package dev.xichen.wodtimer.preset

import org.junit.Assert.assertEquals
import org.junit.Test

class PresetTest {
    @Test fun `suggested names match the defaults and follow the settings`() {
        PresetMode.entries.forEach { mode -> assertEquals(defaultPreset(mode).name, defaultPreset(mode).suggestedName()) }
        assertEquals("12 min AMRAP", defaultPreset(PresetMode.AMRAP).copy(durationMillis = 12 * 60_000L).suggestedName())
        assertEquals("00:40 / 00:20 × 8", defaultPreset(PresetMode.INTERVALS).copy(workMillis = 40_000, restMillis = 20_000).suggestedName())
    }

    @Test fun `saved and duplicated names respect the backup reader limit`() {
        val preset = defaultPreset(PresetMode.AMRAP).copy(name = "a".repeat(201)).normalized()
        assertEquals(200, preset.name.length)
        assertEquals(200, preset.copy(name = "${preset.name} copy").normalized().name.length)
    }
}
