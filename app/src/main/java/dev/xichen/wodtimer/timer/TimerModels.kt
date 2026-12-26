package dev.xichen.wodtimer.timer

sealed interface TimerMode {
    data class ForTime(val capMillis: Long? = null) : TimerMode
    data class Amrap(val durationMillis: Long) : TimerMode
    data class EveryXMinutes(val intervalMillis: Long, val rounds: Int) : TimerMode
    data class Intervals(val workMillis: Long, val restMillis: Long, val rounds: Int) : TimerMode
    /** Each set takes as long as it needs; the athlete ends it, which starts the rest. Only used within a [Mix]. */
    data class Sets(val restMillis: Long, val sets: Int) : TimerMode
    /** Recovery between the other blocks of a [Mix]. */
    data class Rest(val durationMillis: Long) : TimerMode
    data class Mix(val blocks: List<TimerMode>) : TimerMode
}

/** What to do in a block: one text, or several that take turns round by round. */
typealias BlockNote = List<String>

data class TimerConfig(
    val mode: TimerMode,
    val workoutName: String? = null,
    val preStartSeconds: Int = 3,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val warningEnabled: Boolean = true,
    /** One entry per block of [mode]; missing entries mean there is no note. */
    val notes: List<BlockNote> = emptyList(),
)

enum class TimerStatus { IDLE, PREPARING, RUNNING, PAUSED, FINISHED }
enum class TimerPhase { PREPARING, RUNNING, WORK, REST, FINISHED }
enum class FinishReason { COMPLETED, TIME_CAP, DURATION_COMPLETE }

data class TimerSnapshot(
    val config: TimerConfig,
    val status: TimerStatus,
    val phase: TimerPhase,
    val elapsedMillis: Long,
    val remainingMillis: Long?,
    val currentRound: Int?,
    val totalRounds: Int?,
    val preStartRemainingSeconds: Int? = null,
    val intervalRemainingMillis: Long? = null,
    val finishReason: FinishReason? = null,
    /** Time within the active block at which each manually counted round was completed. */
    val roundSplitsMillis: List<Long> = emptyList(),
    /** The running block of a [TimerMode.Mix], or the workout's only mode. */
    val activeMode: TimerMode = config.mode,
    val activeElapsedMillis: Long = elapsedMillis,
    val blockIndex: Int = 0,
    /** Time since the current set of [TimerMode.Sets] began; null while resting and in other modes. */
    val setElapsedMillis: Long? = null,
    val canUndoNextBlock: Boolean = false,
    /** What was done in each block of a finished [TimerMode.Mix]. */
    val blockResults: List<BlockResult> = emptyList(),
)

data class BlockResult(val mode: TimerMode, val elapsedMillis: Long, val countedRounds: Int)

/** The parts that run one after another; every mode except [TimerMode.Mix] is a single block. */
fun TimerMode.blocks(): List<TimerMode> = (this as? TimerMode.Mix)?.blocks ?: listOf(this)

fun TimerSnapshot.isLastBlock(): Boolean = blockIndex == config.mode.blocks().lastIndex
fun TimerSnapshot.nextBlock(): TimerMode? = config.mode.blocks().getOrNull(blockIndex + 1)

/** Exercises are separated by line breaks or by a plus between spaces, but not by the one in "5+5". */
fun noteLines(note: String): List<String> =
    note.split(Regex("\\s+\\+\\s+|\\n")).map(String::trim).filter(String::isNotEmpty)

/** The whole note in one line, for lists. */
fun BlockNote.summary(): String = filter(String::isNotBlank).joinToString(" / ") { noteLines(it).joinToString(" + ") }

fun TimerMode.hasRoundSchedule(): Boolean = 
    this is TimerMode.EveryXMinutes || this is TimerMode.Intervals || this is TimerMode.Sets

private fun TimerConfig.noteFor(blockIndex: Int, round: Int): String? {
    val note = notes.getOrNull(blockIndex)?.takeIf { it.isNotEmpty() } ?: return null
    val scheduled = mode.blocks().getOrNull(blockIndex)?.hasRoundSchedule() ?: return null
    return (if (scheduled) note[(round - 1) % note.size] else note.joinToString("\n")).ifBlank { null }
}

fun TimerSnapshot.restsBetweenRounds(): Boolean =
    (activeMode is TimerMode.Intervals || activeMode is TimerMode.Sets) && phase == TimerPhase.REST

/** The first set is never overdue, because it includes waiting for the equipment. */
fun TimerSnapshot.isSetOverdue(): Boolean = (currentRound ?: 1) > 1 && (setElapsedMillis ?: 0L) >= SET_REMINDER_MILLIS

private const val SET_REMINDER_MILLIS = 2 * 60_000L

/** What to do right now; there is nothing to do while resting between two rounds. */
fun TimerSnapshot.currentNote(): String? =
    if (status == TimerStatus.FINISHED || restsBetweenRounds()) null else config.noteFor(blockIndex, currentRound ?: 1)

/** What to get ready for during a rest. */
fun TimerSnapshot.upcomingNote(): String? = when {
    status == TimerStatus.FINISHED -> null
    restsBetweenRounds() -> config.noteFor(blockIndex, (currentRound ?: 1) + 1)
    activeMode is TimerMode.Rest -> config.noteFor(blockIndex + 1, 1)
    else -> null
}

/** The next block by what to do in it, or by its settings without a note. */
fun TimerSnapshot.nextBlockSummary(): String? =
    nextBlock()?.let { block -> config.noteFor(blockIndex + 1, 1)?.let { listOf(it).summary() } ?: block.summary() }

fun TimerMode.title(): String = when (this) {
    is TimerMode.ForTime -> "For Time"
    is TimerMode.Amrap -> "AMRAP"
    is TimerMode.EveryXMinutes -> "Every X Minutes"
    is TimerMode.Intervals -> "Intervals"
    is TimerMode.Sets -> "Sets"
    is TimerMode.Rest -> "Rest"
    is TimerMode.Mix -> "Mix"
}

fun TimerMode.summary(): String = when (this) {
    is TimerMode.ForTime -> capMillis?.let { "For Time · ${formatClock(it)} cap" } ?: "For Time"
    is TimerMode.Amrap -> "AMRAP ${formatClock(durationMillis)}"
    is TimerMode.EveryXMinutes ->
        if (intervalMillis == 60_000L) "EMOM × $rounds" else "Every ${formatClock(intervalMillis)} × $rounds"
    is TimerMode.Intervals -> "Intervals ${formatClock(workMillis)} / ${formatClock(restMillis)} × $rounds"
    is TimerMode.Sets -> "${setCount(sets)} · Rest ${formatClock(restMillis)}"
    is TimerMode.Rest -> "Rest ${formatClock(durationMillis)}"
    is TimerMode.Mix -> "Mix · ${blocks.size} blocks"
}

fun roundCount(rounds: Int): String = if (rounds == 1) "1 round" else "$rounds rounds"

fun setCount(sets: Int): String = if (sets == 1) "1 set" else "$sets sets"

/** The breakdown of a finished workout: its blocks, or its counted rounds plus the time after the last one. */
fun TimerSnapshot.resultRows(): List<Pair<String, String>> {
    if (config.mode is TimerMode.Mix) {
        return blockResults.withIndex().filter { it.value.mode !is TimerMode.Rest }.map { (index, block) ->
            // The time of a set includes waiting for the equipment, so only the number of sets says something.
            if (block.mode is TimerMode.Sets) {
                val exercise = config.notes.getOrNull(index)?.firstNotNullOfOrNull { noteLines(it).firstOrNull() }
                return@map (exercise ?: block.mode.title()) to "${block.countedRounds} of ${setCount(block.mode.sets)}"
            }
            val time = formatElapsed(block.elapsedMillis)
            block.mode.summary() to if (block.countedRounds > 0) "${roundCount(block.countedRounds)} · $time" else time
        }
    }
    if (roundSplitsMillis.isEmpty()) return emptyList()
    val rounds = roundDurationsMillis().mapIndexed { index, millis -> "Round ${index + 1}" to formatElapsed(millis) }
    val rest = elapsedMillis - roundSplitsMillis.last()
    return if (rest >= 1_000L) rounds + ("After last round" to formatElapsed(rest)) else rounds
}

/** Modes without a fixed round schedule, where the athlete counts completed rounds by hand. */
fun TimerMode.countsRoundsManually(): Boolean = this is TimerMode.ForTime || this is TimerMode.Amrap

/** How long each manually counted round took. */
fun TimerSnapshot.roundDurationsMillis(): List<Long> =
    roundSplitsMillis.mapIndexed { index, split -> split - (roundSplitsMillis.getOrNull(index - 1) ?: 0L) }

fun TimerMode.totalDurationMillis(): Long? = when (this) {
    is TimerMode.ForTime -> capMillis
    is TimerMode.Amrap -> durationMillis
    is TimerMode.EveryXMinutes -> intervalMillis * rounds
    is TimerMode.Intervals -> (workMillis + restMillis) * rounds - restMillis
    is TimerMode.Sets -> null
    is TimerMode.Rest -> durationMillis
    is TimerMode.Mix -> blocks.map { it.totalDurationMillis() ?: return null }.sum()
}

private fun formatHms(totalSeconds: Long): String {
    val hours = totalSeconds / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}

/** Remaining time, rounded up so a countdown never shows 0:00 before it actually elapses. */
fun formatClock(millis: Long): String = formatHms(if (millis <= 0) 0 else (millis + 999L) / 1_000L)

/** Elapsed time, truncated to whole seconds. */
fun formatElapsed(millis: Long): String = formatHms(millis.coerceAtLeast(0L) / 1_000L)
