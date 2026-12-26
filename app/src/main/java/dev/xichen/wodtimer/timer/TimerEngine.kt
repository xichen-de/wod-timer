package dev.xichen.wodtimer.timer

import kotlin.math.ceil

/** Mutable command state with presentation derived exclusively from a monotonic timestamp. */
class TimerEngine(
    val config: TimerConfig,
) {
    private var status = TimerStatus.IDLE
    private var startedAtMillis = 0L
    private var pausedAtMillis = 0L
    private var pausedDurationMillis = 0L
    private var statusBeforePause = TimerStatus.RUNNING
    private var statusBeforeStop: TimerStatus? = null
    private var stoppedElapsedMillis: Long? = null
    private var finishReason: FinishReason? = null

    private val blocks = config.mode.blocks()

    /** Workout time at which the athlete ended a block by hand, by block index. */
    private var manualBlockEnds = emptyMap<Int, Long>()

    /** Workout time of every counted round and completed set, across all blocks. */
    private var roundSplitsMillis = emptyList<Long>()

    /** Workout time at which the athlete cut a rest between two sets short. */
    private var skippedRestsMillis = emptyList<Long>()

    fun start(nowMillis: Long) {
        if (status != TimerStatus.IDLE && status != TimerStatus.FINISHED) return
        startedAtMillis = nowMillis
        pausedDurationMillis = 0L
        statusBeforeStop = null
        stoppedElapsedMillis = null
        finishReason = null
        roundSplitsMillis = emptyList()
        skippedRestsMillis = emptyList()
        manualBlockEnds = emptyMap()
        status = if (config.preStartSeconds > 0) TimerStatus.PREPARING else TimerStatus.RUNNING
    }

    fun pause(nowMillis: Long) {
        refreshStatus(nowMillis)
        if (status != TimerStatus.RUNNING && status != TimerStatus.PREPARING) return
        statusBeforePause = status
        pausedAtMillis = nowMillis
        status = TimerStatus.PAUSED
    }

    fun resume(nowMillis: Long) {
        if (status != TimerStatus.PAUSED) return
        pausedDurationMillis += (nowMillis - pausedAtMillis).coerceAtLeast(0L)
        status = statusBeforePause
        refreshStatus(nowMillis)
    }

    fun stop(nowMillis: Long) {
        refreshStatus(nowMillis)
        if (status == TimerStatus.RUNNING || status == TimerStatus.PREPARING || status == TimerStatus.PAUSED) {
            stoppedElapsedMillis = workoutElapsed(nowMillis)
            statusBeforeStop = status
            finishReason = FinishReason.COMPLETED
            status = TimerStatus.FINISHED
        }
    }

    /** Reverts a manual [stop] as if it never happened, so an accidental tap costs no workout time. */
    fun undoStop(nowMillis: Long) {
        if (status != TimerStatus.FINISHED) return
        status = statusBeforeStop ?: return
        statusBeforeStop = null
        // The last set ended the workout, so continuing means that this set is not done yet.
        if (blocks.last() is TimerMode.Sets) stoppedElapsedMillis?.let(::forgetSetsFrom)
        stoppedElapsedMillis = null
        finishReason = null
        refreshStatus(nowMillis)
    }

    fun reset() {
        status = TimerStatus.IDLE
        startedAtMillis = 0L
        pausedAtMillis = 0L
        pausedDurationMillis = 0L
        statusBeforeStop = null
        stoppedElapsedMillis = null
        finishReason = null
        roundSplitsMillis = emptyList()
        skippedRestsMillis = emptyList()
        manualBlockEnds = emptyMap()
    }

    fun addRound(nowMillis: Long) {
        refreshStatus(nowMillis)
        if (status != TimerStatus.RUNNING) return
        val elapsed = workoutElapsed(nowMillis)
        val block = blockAt(elapsed)
        if (!blocks[block.index].countsRoundsManually()) return
        // A bouncing or double tap is never a real round.
        if (elapsed - maxOf(block.startMillis, roundSplitsMillis.lastOrNull() ?: 0L) < MIN_ROUND_MILLIS) return
        roundSplitsMillis = roundSplitsMillis + elapsed
    }

    fun removeLastRound(nowMillis: Long) {
        if (status != TimerStatus.RUNNING && status != TimerStatus.PAUSED) return
        val block = blockAt(workoutElapsed(nowMillis))
        if ((roundSplitsMillis.lastOrNull() ?: return) > block.startMillis) forgetSetsFrom(roundSplitsMillis.last())
    }

    /** Ends the current set, which starts the rest, or the next block after the last set. */
    fun completeSet(nowMillis: Long) {
        refreshStatus(nowMillis)
        if (status != TimerStatus.RUNNING) return
        val elapsed = workoutElapsed(nowMillis)
        val block = blockAt(elapsed)
        val mode = blocks[block.index] as? TimerMode.Sets ?: return
        val set = setAt(mode, block.startMillis, elapsed)
        // A bouncing or double tap must not complete the set that has only just begun.
        if (set.resting || elapsed - set.startMillis < MIN_SET_MILLIS) return
        roundSplitsMillis = roundSplitsMillis + elapsed
        if (set.number == mode.sets) nextBlock(nowMillis)
    }

    /** Starts the next set before the rest is over. */
    fun skipRest(nowMillis: Long) {
        refreshStatus(nowMillis)
        if (status != TimerStatus.RUNNING) return
        val elapsed = workoutElapsed(nowMillis)
        val block = blockAt(elapsed)
        val mode = blocks[block.index] as? TimerMode.Sets ?: return
        if (setAt(mode, block.startMillis, elapsed).resting) skippedRestsMillis = skippedRestsMillis + elapsed
    }

    private fun forgetSetsFrom(elapsedMillis: Long) {
        roundSplitsMillis = roundSplitsMillis.filter { it < elapsedMillis }
        skippedRestsMillis = skippedRestsMillis.filter { it < elapsedMillis }
    }

    /** Ends the running block now, or the whole workout if it was the last one. */
    fun nextBlock(nowMillis: Long) {
        refreshStatus(nowMillis)
        if (status != TimerStatus.RUNNING) return
        val elapsed = workoutElapsed(nowMillis)
        val index = blockAt(elapsed).index
        if (index == blocks.lastIndex) stop(nowMillis) else manualBlockEnds = manualBlockEnds + (index to elapsed)
    }

    /** Returns to the block ended by [nextBlock] as if it had kept running. */
    fun undoNextBlock(nowMillis: Long) {
        refreshStatus(nowMillis)
        if (status != TimerStatus.RUNNING && status != TimerStatus.PAUSED) return
        val elapsed = workoutElapsed(nowMillis)
        val block = blockAt(elapsed)
        if (!canUndoNextBlock(block, elapsed)) return
        manualBlockEnds = manualBlockEnds - (block.index - 1)
        // The last set may have ended the block, and then it is not done yet.
        if (blocks[block.index - 1] is TimerMode.Sets) forgetSetsFrom(block.startMillis)
    }

    fun snapshot(nowMillis: Long): TimerSnapshot {
        refreshStatus(nowMillis)
        val effectiveNow = if (status == TimerStatus.PAUSED) pausedAtMillis else nowMillis
        val activeSinceStart = if (status == TimerStatus.IDLE) 0L else
            (effectiveNow - startedAtMillis - pausedDurationMillis).coerceAtLeast(0L)
        val prepMillis = config.preStartSeconds * 1_000L

        if (status == TimerStatus.IDLE) return idleSnapshot()
        if (status == TimerStatus.PREPARING || (status == TimerStatus.PAUSED && statusBeforePause == TimerStatus.PREPARING)) {
            val remaining = (prepMillis - activeSinceStart).coerceAtLeast(0L)
            return TimerSnapshot(
                config = config,
                status = status,
                phase = TimerPhase.PREPARING,
                elapsedMillis = 0L,
                remainingMillis = null,
                currentRound = null,
                totalRounds = blocks.first().scheduledRounds(),
                activeMode = blocks.first(),
                preStartRemainingSeconds = ceil(remaining / 1_000.0).toInt(),
            )
        }

        val elapsed = stoppedElapsedMillis ?: (activeSinceStart - prepMillis).coerceAtLeast(0L)
        return runningSnapshot(elapsed)
    }

    private fun refreshStatus(nowMillis: Long) {
        if (status == TimerStatus.IDLE || status == TimerStatus.PAUSED || status == TimerStatus.FINISHED) return
        val active = (nowMillis - startedAtMillis - pausedDurationMillis).coerceAtLeast(0L)
        val prep = config.preStartSeconds * 1_000L
        if (active >= prep && status == TimerStatus.PREPARING) status = TimerStatus.RUNNING
        val total = totalMillis()
        if (status == TimerStatus.RUNNING && total != null && active - prep >= total) {
            stoppedElapsedMillis = total
            finishReason = if (config.mode is TimerMode.ForTime) FinishReason.TIME_CAP else FinishReason.DURATION_COMPLETE
            status = TimerStatus.FINISHED
        }
    }

    private fun workoutElapsed(nowMillis: Long): Long {
        val effectiveNow = if (status == TimerStatus.PAUSED) pausedAtMillis else nowMillis
        return (effectiveNow - startedAtMillis - pausedDurationMillis - config.preStartSeconds * 1_000L)
            .coerceAtLeast(0L)
    }

    private data class BlockPosition(val index: Int, val startMillis: Long)

    /** Null while an uncapped For Time block is still open. */
    private fun blockEnd(index: Int, startMillis: Long): Long? =
        manualBlockEnds[index] ?: blocks[index].totalDurationMillis()?.let { startMillis + it }

    private fun totalMillis(): Long? =
        blocks.indices.fold(0L) { start, index -> blockEnd(index, start) ?: return null }

    private fun blockAt(elapsedMillis: Long): BlockPosition {
        var start = 0L
        for (index in 0 until blocks.lastIndex) {
            val end = blockEnd(index, start)
            if (end == null || elapsedMillis < end) return BlockPosition(index, start)
            start = end
        }
        return BlockPosition(blocks.lastIndex, start)
    }

    private fun canUndoNextBlock(block: BlockPosition, elapsedMillis: Long): Boolean =
        block.index - 1 in manualBlockEnds && elapsedMillis - block.startMillis < UNDO_BLOCK_MILLIS

    /** A set of [TimerMode.Sets], which began at [startMillis], or the rest after it, which ends at [startMillis]. */
    private data class SetPosition(val number: Int, val startMillis: Long, val resting: Boolean)

    private fun setAt(mode: TimerMode.Sets, blockStartMillis: Long, elapsedMillis: Long): SetPosition {
        val completed = roundSplitsMillis.filter { it > blockStartMillis }
        val last = completed.lastOrNull() ?: return SetPosition(1, blockStartMillis, false)
        val restEnd = skippedRestsMillis.firstOrNull { it >= last } ?: (last + mode.restMillis)
        // After the last set there is no rest.
        val resting = elapsedMillis < restEnd && completed.size < mode.sets
        return SetPosition(if (resting) completed.size else minOf(completed.size + 1, mode.sets), restEnd, resting)
    }

    private fun idleSnapshot(): TimerSnapshot {
        val mode = blocks.first()
        return TimerSnapshot(
            config = config,
            status = TimerStatus.IDLE,
            phase = when (mode) {
                is TimerMode.Intervals, is TimerMode.Sets -> TimerPhase.WORK
                is TimerMode.Rest -> TimerPhase.REST
                else -> TimerPhase.RUNNING
            },
            elapsedMillis = 0L,
            remainingMillis = mode.totalDurationMillis(),
            currentRound = mode.scheduledRounds()?.let { 1 },
            totalRounds = mode.scheduledRounds(),
            intervalRemainingMillis = when (mode) {
                is TimerMode.EveryXMinutes -> mode.intervalMillis
                is TimerMode.Intervals -> mode.workMillis
                else -> null
            },
            activeMode = mode,
            setElapsedMillis = if (mode is TimerMode.Sets) 0L else null,
        )
    }

    private fun runningSnapshot(elapsedMillis: Long): TimerSnapshot {
        val elapsed = totalMillis()?.let { elapsedMillis.coerceAtMost(it) } ?: elapsedMillis
        val finished = status == TimerStatus.FINISHED
        val block = blockAt(elapsed)
        val mode = blocks[block.index]
        return blockSnapshot(mode, block.startMillis, elapsed - block.startMillis, status, finished).copy(
            elapsedMillis = elapsed,
            activeMode = mode,
            activeElapsedMillis = elapsed - block.startMillis,
            blockIndex = block.index,
            roundSplitsMillis = roundSplitsMillis.filter { it > block.startMillis }.map { it - block.startMillis },
            canUndoNextBlock = !finished && canUndoNextBlock(block, elapsed),
            blockResults = if (finished && config.mode is TimerMode.Mix) blockResults(elapsed) else emptyList(),
        )
    }

    private fun blockResults(elapsedMillis: Long): List<BlockResult> {
        var start = 0L
        return (0..blockAt(elapsedMillis).index).map { index ->
            val end = minOf(blockEnd(index, start) ?: elapsedMillis, elapsedMillis)
            BlockResult(blocks[index], end - start, roundSplitsMillis.count { it > start && it <= end }).also { start = end }
        }
    }

    /** The view of a single block, with times relative to its start. */
    private fun blockSnapshot(
        mode: TimerMode,
        startMillis: Long,
        elapsed: Long,
        currentStatus: TimerStatus,
        finished: Boolean,
    ): TimerSnapshot = when (mode) {
        is TimerMode.ForTime -> openSnapshot(mode.capMillis, elapsed, currentStatus, finished, TimerPhase.RUNNING)
        is TimerMode.Amrap -> openSnapshot(mode.durationMillis, elapsed, currentStatus, finished, TimerPhase.RUNNING)
        is TimerMode.Rest -> openSnapshot(mode.durationMillis, elapsed, currentStatus, finished, TimerPhase.REST)
        is TimerMode.EveryXMinutes -> {
            val round = ((elapsed / mode.intervalMillis).toInt() + 1).coerceAtMost(mode.rounds)
            val within = if (finished) mode.intervalMillis else elapsed % mode.intervalMillis
            TimerSnapshot(
                config, currentStatus, if (finished) TimerPhase.FINISHED else TimerPhase.RUNNING,
                elapsed, (mode.totalDurationMillis()!! - elapsed).coerceAtLeast(0L), round, mode.rounds,
                intervalRemainingMillis = if (finished) 0L else mode.intervalMillis - within,
                finishReason = finishReason,
            )
        }
        is TimerMode.Intervals -> intervalSnapshot(mode, elapsed, currentStatus, finished)
        is TimerMode.Sets -> {
            val set = setAt(mode, startMillis, startMillis + elapsed)
            val sinceStart = startMillis + elapsed - set.startMillis
            TimerSnapshot(
                config, currentStatus,
                if (finished) TimerPhase.FINISHED else if (set.resting) TimerPhase.REST else TimerPhase.WORK,
                elapsed, null, set.number, mode.sets,
                intervalRemainingMillis = if (set.resting && !finished) -sinceStart else null,
                finishReason = finishReason,
                setElapsedMillis = if (set.resting || finished) null else sinceStart,
            )
        }
        is TimerMode.Mix -> error("A MIX cannot contain another MIX.")
    }

    private fun openSnapshot(
        durationMillis: Long?,
        elapsed: Long,
        currentStatus: TimerStatus,
        finished: Boolean,
        phase: TimerPhase,
    ) = TimerSnapshot(
        config, currentStatus, if (finished) TimerPhase.FINISHED else phase,
        elapsed, durationMillis?.let { (it - elapsed).coerceAtLeast(0L) }, null, null,
        finishReason = finishReason,
    )

    private fun intervalSnapshot(
        mode: TimerMode.Intervals,
        elapsed: Long,
        currentStatus: TimerStatus,
        finished: Boolean,
    ): TimerSnapshot {
        val cycle = mode.workMillis + mode.restMillis
        val round = ((elapsed / cycle).toInt() + 1).coerceAtMost(mode.rounds)
        val within = elapsed % cycle
        val working = within < mode.workMillis
        val phaseDuration = if (working) mode.workMillis else mode.restMillis
        val phaseElapsed = if (working) within else within - mode.workMillis
        return TimerSnapshot(
            config = config,
            status = currentStatus,
            phase = if (finished) TimerPhase.FINISHED else if (working) TimerPhase.WORK else TimerPhase.REST,
            elapsedMillis = elapsed,
            remainingMillis = (mode.totalDurationMillis()!! - elapsed).coerceAtLeast(0L),
            currentRound = round,
            totalRounds = mode.rounds,
            intervalRemainingMillis = if (finished) 0L else phaseDuration - phaseElapsed,
            finishReason = finishReason,
        )
    }

    private fun TimerMode.scheduledRounds(): Int? = when (this) {
        is TimerMode.EveryXMinutes -> rounds
        is TimerMode.Intervals -> rounds
        is TimerMode.Sets -> sets
        else -> null
    }

    private companion object {
        const val MIN_ROUND_MILLIS = 1_000L
        const val MIN_SET_MILLIS = 3_000L
        const val UNDO_BLOCK_MILLIS = 10_000L
    }
}
