package dev.xichen.wodtimer.preset

import android.content.Context
import androidx.core.content.edit
import java.io.StringWriter

/** Remembers the last quick-start setup of each mode, so repeating a workout needs no re-entry. */
class LastUsedSettings(context: Context) {
    private val preferences by lazy {
        context.applicationContext.getSharedPreferences("last_used_settings", Context.MODE_PRIVATE)
    }

    fun load(mode: PresetMode): Preset {
        val stored = preferences.getString(mode.name, null) ?: return defaultPreset(mode)
        return runCatching { PresetBackup.read(stored.reader()).single { it.mode == mode } }
            .getOrElse { defaultPreset(mode) }
    }

    fun save(preset: Preset) {
        val json = StringWriter().also { PresetBackup.write(listOf(preset), it) }.toString()
        preferences.edit { putString(preset.mode.name, json) }
    }
}
