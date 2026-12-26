package dev.xichen.wodtimer.preset

import dev.xichen.wodtimer.timer.TimerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MixCodecTest {
    private val blocks = listOf(
        TimerMode.ForTime(), TimerMode.ForTime(600_000), TimerMode.Amrap(300_000), TimerMode.Rest(60_000),
        TimerMode.EveryXMinutes(90_000, 5), TimerMode.Intervals(20_000, 0, 8), TimerMode.Sets(90_000, 4),
    )

    @Test fun `blocks survive a round trip`() {
        assertEquals(blocks, MixCodec.decode(MixCodec.encode(blocks)))
        assertEquals(emptyList<TimerMode>(), MixCodec.decode(""))
    }

    @Test fun `the written form stays readable by files and databases of earlier versions`() {
        assertEquals(blocks, MixCodec.decode("FOR_TIME,FOR_TIME:600000,AMRAP:300000,REST:60000,EVERY:90000:5,INTERVALS:20000:0:8,SETS:90000:4"))
    }

    @Test fun `invalid blocks are rejected and extreme values limited`() {
        listOf("SWIM:1", "AMRAP", "AMRAP:x", "EVERY:60000", "SETS:90000").forEach {
            assertThrows(it, IllegalArgumentException::class.java) { MixCodec.decode(it) }
        }
        assertEquals(listOf(TimerMode.EveryXMinutes(1_000, 999)), MixCodec.decode("EVERY:0:5000"))
    }

    @Test fun `repeating drops only the final separating rest`() {
        val preset = defaultPreset(PresetMode.MIX).copy(mixBlocks = listOf(TimerMode.Amrap(60_000), TimerMode.Rest(30_000)))
        assertEquals(2, preset.copy(rounds = 1).mixMode().blocks.size)
        assertEquals(5, preset.copy(rounds = 3).mixMode().blocks.size)
    }
}
