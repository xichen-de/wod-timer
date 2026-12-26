package dev.xichen.wodtimer.preset

import dev.xichen.wodtimer.timer.BlockNote

/** Database form of the notes. Control characters separate them, because notes are free text. */
internal object NotesCodec {
    private const val BLOCK = '\u001E'
    private const val ROUND = '\u001F'

    fun encode(notes: List<BlockNote>): String =
        notes.joinToString(BLOCK.toString()) { it.joinToString(ROUND.toString()) }

    fun decode(text: String): List<BlockNote> =
        if (text.isEmpty()) emptyList()
        else text.split(BLOCK).map { if (it.isEmpty()) emptyList() else it.split(ROUND) }
}
