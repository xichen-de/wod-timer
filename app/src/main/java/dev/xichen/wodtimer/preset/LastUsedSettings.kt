package dev.xichen.wodtimer.preset

import android.content.Context
import androidx.core.content.edit
import java.io.StringWriter

/** Remembers the last quick-start setup of each mode, so repeating a workout needs no re-entry. */
class LastUsedSettings(context: Context) {
    private val preferences by lazy {
        context.applicationContext.getSharedPreferences("last_used_settings", Context.MODE_PRIVATE)
    }

    fun load(mode: PresetMode): Preset = read(mode.name)?.takeIf { it.mode == mode } ?: defaultPreset(mode)

    fun save(preset: Preset) = write(preset.mode.name, preset)

    /** The workout that was started last, no matter whether it came from a preset. */
    fun loadLastStarted(): Preset? = read(LAST_STARTED)

    fun saveLastStarted(preset: Preset) = write(LAST_STARTED, preset)

    private fun read(key: String): Preset? {
        val stored = preferences.getString(key, null) ?: return null
        return runCatching { PresetBackup.read(stored.reader()).single() }.getOrNull()
    }

    private fun write(key: String, preset: Preset) {
        val json = StringWriter().also { PresetBackup.write(listOf(preset), it) }.toString()
        preferences.edit { putString(key, json) }
    }

    private companion object {
        const val LAST_STARTED = "LAST_STARTED"
    }
}
