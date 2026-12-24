package dev.xichen.wodtimer.preset

import dev.xichen.wodtimer.timer.TimerConfig
import dev.xichen.wodtimer.timer.TimerMode
import dev.xichen.wodtimer.timer.formatClock
import dev.xichen.wodtimer.timer.title

enum class PresetMode { FOR_TIME, AMRAP, EVERY_X_MINUTES, INTERVALS, MIX }

data class Preset(
    val id: Long = 0,
    val name: String,
    val mode: PresetMode,
    val durationMillis: Long = 10 * 60_000L,
    val intervalMillis: Long = 60_000L,
    val workMillis: Long = 20_000L,
    val restMillis: Long = 10_000L,
    val rounds: Int = 8,
    val preStartSeconds: Int = 3,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val warningEnabled: Boolean = true,
    val forTimeCapEnabled: Boolean = false,
    val position: Int = 0,
    /** The sequence of a [PresetMode.MIX], which is repeated [rounds] times. */
    val mixBlocks: List<TimerMode> = emptyList(),
) {
    fun normalized() = copy(
        name = name.trim().ifBlank { mode.name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercase) }.take(200),
        durationMillis = durationMillis.coerceIn(1_000L, 24 * 60 * 60_000L),
        intervalMillis = intervalMillis.coerceIn(1_000L, 60 * 60_000L),
        workMillis = workMillis.coerceIn(1_000L, 60 * 60_000L),
        restMillis = restMillis.coerceIn(0L, 60 * 60_000L),
        rounds = rounds.coerceIn(1, if (mode == PresetMode.MIX) MAX_MIX_REPEATS else 999),
        preStartSeconds = preStartSeconds.coerceIn(0, 60),
    )

    fun toTimerConfig(): TimerConfig {
        val preset = normalized()
        return TimerConfig(
            mode = when (preset.mode) {
                PresetMode.FOR_TIME -> TimerMode.ForTime(preset.durationMillis.takeIf { preset.forTimeCapEnabled })
                PresetMode.AMRAP -> TimerMode.Amrap(preset.durationMillis)
                PresetMode.EVERY_X_MINUTES -> TimerMode.EveryXMinutes(preset.intervalMillis, preset.rounds)
                PresetMode.INTERVALS -> TimerMode.Intervals(preset.workMillis, preset.restMillis, preset.rounds)
                PresetMode.MIX -> preset.mixMode()
            },
            workoutName = preset.name,
            preStartSeconds = preset.preStartSeconds,
            soundEnabled = preset.soundEnabled,
            vibrationEnabled = preset.vibrationEnabled,
            warningEnabled = preset.warningEnabled,
        )
    }
}

const val MAX_MIX_REPEATS = 20

fun Preset.mixMode(): TimerMode.Mix {
    val blocks = List(rounds) { mixBlocks }.flatten()
    // Like the last rest of Intervals, a rest that only separates repeats is not needed at the very end.
    return TimerMode.Mix(if (rounds > 1 && blocks.last() is TimerMode.Rest) blocks.dropLast(1) else blocks)
}

/** Describes the current settings, so an untouched name never contradicts them. */
fun Preset.suggestedName(): String = when (mode) {
    PresetMode.FOR_TIME -> "For Time"
    PresetMode.AMRAP ->
        if (durationMillis % 60_000L == 0L) "${durationMillis / 60_000L} min AMRAP" else "${formatClock(durationMillis)} AMRAP"
    PresetMode.EVERY_X_MINUTES ->
        if (intervalMillis == 60_000L) "EMOM × $rounds" else "Every ${formatClock(intervalMillis)} × $rounds"
    PresetMode.INTERVALS ->
        if (workMillis == 20_000L && restMillis == 10_000L && rounds == 8) "Tabata Classic"
        else "${formatClock(workMillis)} / ${formatClock(restMillis)} × $rounds"
    PresetMode.MIX -> {
        val names = mixBlocks.filter { it !is TimerMode.Rest }.map { block ->
            if (block is TimerMode.EveryXMinutes) "EMOM" else block.title()
        }
        val name = if (names.size in 1..3) names.joinToString(" + ") else "Mix of ${mixBlocks.size} blocks"
        if (rounds > 1) "$name × $rounds" else name
    }
}

fun defaultPreset(mode: PresetMode) = when (mode) {
    PresetMode.FOR_TIME -> Preset(name = "For Time", mode = mode)
    PresetMode.AMRAP -> Preset(name = "10 min AMRAP", mode = mode)
    PresetMode.EVERY_X_MINUTES -> Preset(name = "EMOM × 10", mode = mode, rounds = 10)
    PresetMode.INTERVALS -> Preset(name = "Tabata Classic", mode = mode)
    PresetMode.MIX -> Preset(
        name = "AMRAP + EMOM",
        mode = mode,
        rounds = 1,
        mixBlocks = listOf(TimerMode.Amrap(5 * 60_000L), TimerMode.Rest(60_000L), TimerMode.EveryXMinutes(60_000L, 5)),
    )
}
