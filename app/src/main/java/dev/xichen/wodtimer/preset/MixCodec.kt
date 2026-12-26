package dev.xichen.wodtimer.preset

import dev.xichen.wodtimer.timer.TimerMode

/** Compact text form of a MIX, such as `AMRAP:300000,REST:60000,EVERY:60000:5`. */
internal object MixCodec {
    const val MAX_BLOCKS = 20
    private const val HOUR = 60 * 60_000L
    private const val DAY = 24 * HOUR

    fun encode(blocks: List<TimerMode>): String = blocks.joinToString(",") { block ->
        when (block) {
            is TimerMode.ForTime -> block.capMillis?.let { "FOR_TIME:$it" } ?: "FOR_TIME"
            is TimerMode.Amrap -> "AMRAP:${block.durationMillis}"
            is TimerMode.EveryXMinutes -> "EVERY:${block.intervalMillis}:${block.rounds}"
            is TimerMode.Intervals -> "INTERVALS:${block.workMillis}:${block.restMillis}:${block.rounds}"
            is TimerMode.Sets -> "SETS:${block.restMillis}:${block.sets}"
            is TimerMode.Rest -> "REST:${block.durationMillis}"
            is TimerMode.Mix -> throw IllegalArgumentException("A MIX cannot contain another MIX.")
        }
    }

    fun decode(text: String): List<TimerMode> {
        if (text.isEmpty()) return emptyList()
        val blocks = text.split(',')
        require(blocks.size <= MAX_BLOCKS) { "A MIX contains too many blocks." }
        return blocks.map(::decodeBlock)
    }

    private fun decodeBlock(text: String): TimerMode {
        val fields = text.split(':')
        fun number(index: Int, range: LongRange): Long =
            requireNotNull(fields.getOrNull(index)?.toLongOrNull()) { "A MIX contains an invalid block." }.coerceIn(range)
        fun rounds(index: Int) = number(index, 1L..999L).toInt()
        return when (fields.first()) {
            "FOR_TIME" -> TimerMode.ForTime(if (fields.size > 1) number(1, 1_000L..DAY) else null)
            "AMRAP" -> TimerMode.Amrap(number(1, 1_000L..DAY))
            "EVERY" -> TimerMode.EveryXMinutes(number(1, 1_000L..HOUR), rounds(2))
            "INTERVALS" -> TimerMode.Intervals(number(1, 1_000L..HOUR), number(2, 0L..HOUR), rounds(3))
            "SETS" -> TimerMode.Sets(number(1, 0L..HOUR), rounds(2))
            "REST" -> TimerMode.Rest(number(1, 1_000L..HOUR))
            else -> throw IllegalArgumentException("A MIX contains an unknown block.")
        }
    }
}
