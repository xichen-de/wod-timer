package dev.xichen.wodtimer.preset

import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import dev.xichen.wodtimer.timer.BlockNote
import dev.xichen.wodtimer.timer.TimerMode
import java.io.Reader
import java.io.Writer

object PresetBackup {
    private const val FORMAT = "wod-timer-presets"
    private const val VERSION = 1
    private const val MAX_PRESETS = 10_000

    fun write(presets: List<Preset>, destination: Writer) {
        JsonWriter(destination).use { json ->
            json.setIndent("  ")
            json.beginObject()
            json.name("format").value(FORMAT)
            json.name("version").value(VERSION.toLong())
            json.name("presets").beginArray()
            presets.forEach { preset ->
                val clean = preset.normalized()
                json.beginObject()
                json.name("name").value(clean.name)
                json.name("mode").value(clean.mode.name)
                json.name("durationMillis").value(clean.durationMillis)
                json.name("intervalMillis").value(clean.intervalMillis)
                json.name("workMillis").value(clean.workMillis)
                json.name("restMillis").value(clean.restMillis)
                json.name("rounds").value(clean.rounds.toLong())
                json.name("preStartSeconds").value(clean.preStartSeconds.toLong())
                json.name("soundEnabled").value(clean.soundEnabled)
                json.name("vibrationEnabled").value(clean.vibrationEnabled)
                json.name("warningEnabled").value(clean.warningEnabled)
                json.name("forTimeCapEnabled").value(clean.forTimeCapEnabled)
                if (clean.mode == PresetMode.MIX) json.name("mixBlocks").value(MixCodec.encode(clean.mixBlocks))
                if (clean.notes.isNotEmpty()) writeNotes(clean.notes, json)
                json.endObject()
            }
            json.endArray()
            json.endObject()
        }
    }

    private fun writeNotes(notes: List<BlockNote>, json: JsonWriter) {
        json.name("notes").beginArray()
        notes.forEach { note ->
            if (note.size <= 1) json.value(note.firstOrNull().orEmpty())
            else {
                json.beginArray()
                note.forEach(json::value)
                json.endArray()
            }
        }
        json.endArray()
    }

    /** One entry per block: a text, a list of texts that alternate by round, or null. */
    private fun readNotes(json: JsonReader): List<BlockNote> = buildList {
        json.beginArray()
        while (json.hasNext()) {
            require(size < MixCodec.MAX_BLOCKS) { "A preset has too many notes." }
            when (json.peek()) {
                JsonToken.NULL -> { json.nextNull(); add(emptyList()) }
                JsonToken.BEGIN_ARRAY -> {
                    json.beginArray()
                    add(buildList { while (json.hasNext()) add(json.nextString()) })
                    json.endArray()
                }
                else -> add(listOf(json.nextString()))
            }
        }
        json.endArray()
    }

    fun read(source: Reader): List<Preset> {
        var format: String? = null
        var version: Int? = null
        var presets: List<Preset>? = null
        JsonReader(source).use { json ->
            json.beginObject()
            while (json.hasNext()) {
                when (json.nextName()) {
                    "format" -> format = json.nextString()
                    "version" -> version = json.nextInt()
                    "presets" -> presets = readPresets(json)
                    else -> json.skipValue()
                }
            }
            json.endObject()
        }
        require(format == FORMAT) { "This is not a WOD Timer preset backup." }
        require(version == VERSION) { "Unsupported backup version: ${version ?: "missing"}." }
        return requireNotNull(presets) { "The backup does not contain presets." }
    }

    private fun readPresets(json: JsonReader): List<Preset> = buildList {
        json.beginArray()
        while (json.hasNext()) {
            require(size < MAX_PRESETS) { "The backup contains too many presets." }
            add(readPreset(json))
        }
        json.endArray()
    }

    private fun readPreset(json: JsonReader): Preset {
        var name: String? = null
        var mode: PresetMode? = null
        var durationMillis = 10 * 60_000L
        var intervalMillis = 60_000L
        var workMillis = 20_000L
        var restMillis = 10_000L
        var rounds = 8
        var preStartSeconds = 3
        var soundEnabled = true
        var vibrationEnabled = true
        var warningEnabled = true
        var forTimeCapEnabled = false
        var mixBlocks = emptyList<TimerMode>()
        var notes = emptyList<BlockNote>()

        json.beginObject()
        while (json.hasNext()) {
            when (json.nextName()) {
                "name" -> name = json.nextString()
                "mode" -> mode = runCatching { PresetMode.valueOf(json.nextString()) }
                    .getOrElse { throw IllegalArgumentException("The backup contains an unknown timer mode.") }
                "durationMillis" -> durationMillis = json.nextLong()
                "intervalMillis" -> intervalMillis = json.nextLong()
                "workMillis" -> workMillis = json.nextLong()
                "restMillis" -> restMillis = json.nextLong()
                "rounds" -> rounds = json.nextInt()
                "preStartSeconds" -> preStartSeconds = json.nextInt()
                "soundEnabled" -> soundEnabled = json.nextBoolean()
                "vibrationEnabled" -> vibrationEnabled = json.nextBoolean()
                "warningEnabled" -> warningEnabled = json.nextBoolean()
                "forTimeCapEnabled" -> forTimeCapEnabled = json.nextBoolean()
                "mixBlocks" -> mixBlocks = MixCodec.decode(json.nextString())
                "notes" -> notes = readNotes(json)
                else -> json.skipValue()
            }
        }
        json.endObject()

        require(name != null && name.length <= 200) { "A preset has an invalid name." }
        require(mode != PresetMode.MIX || mixBlocks.isNotEmpty()) { "A MIX preset has no blocks." }
        // A missing entry would silently put every later note on the wrong block.
        val blockCount = if (mode == PresetMode.MIX) mixBlocks.size else 1
        require(notes.isEmpty() || notes.size == blockCount) {
            "\"$name\" has ${notes.size} notes for $blockCount block${if (blockCount == 1) "" else "s"}."
        }
        return Preset(
            name = name,
            mode = requireNotNull(mode) { "A preset is missing its timer mode." },
            durationMillis = durationMillis,
            intervalMillis = intervalMillis,
            workMillis = workMillis,
            restMillis = restMillis,
            rounds = rounds,
            preStartSeconds = preStartSeconds,
            soundEnabled = soundEnabled,
            vibrationEnabled = vibrationEnabled,
            warningEnabled = warningEnabled,
            forTimeCapEnabled = forTimeCapEnabled,
            mixBlocks = mixBlocks,
            notes = notes,
        ).normalized()
    }
}
