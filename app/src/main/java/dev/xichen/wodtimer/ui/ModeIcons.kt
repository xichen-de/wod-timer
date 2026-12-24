package dev.xichen.wodtimer.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import dev.xichen.wodtimer.preset.PresetMode

/** One solid glyph per mode. The faded parts keep their transparency when the icon is tinted. */
fun PresetMode.icon(): ImageVector = when (this) {
    PresetMode.FOR_TIME -> ForTimeIcon
    PresetMode.AMRAP -> AmrapIcon
    PresetMode.EVERY_X_MINUTES -> EmomIcon
    PresetMode.INTERVALS -> IntervalsIcon
    PresetMode.MIX -> MixIcon
}

private const val FADED = .4f

/** A stopwatch whose hand is cut out of the dial. */
private val ForTimeIcon = modeIcon("ForTime") {
    shape("M12,5A8.500,8.500 0 1 1 12,22A8.500,8.500 0 1 1 12,5ZM10.800,8.500V13.500A1.200,1.200 0 0 0 13.200,13.500V8.500A1.200,1.200 0 0 0 10.800,8.500Z")
    shape(roundedRect(9.5f, 1.5f, 5f, 2.6f, 1.3f))
}

/** A loop that has almost come round again. */
private val AmrapIcon = modeIcon("Amrap") {
    addPath(
        PathParser().parsePathString("M12,3.500A8.500,8.500 0 1 1 4.300,8.400").toNodes(),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 3.4f,
        strokeLineCap = StrokeCap.Round,
    )
    shape("M12,9A3,3 0 1 1 12,15A3,3 0 1 1 12,9Z")
}

private val EmomIcon = modeIcon("Emom") {
    shape(roundedRect(3f, 3f, 8f, 8f, 2.6f))
    shape(roundedRect(13f, 3f, 8f, 8f, 2.6f))
    shape(roundedRect(3f, 13f, 8f, 8f, 2.6f))
    shape(roundedRect(13f, 13f, 8f, 8f, 2.6f), FADED)
}

private val IntervalsIcon = modeIcon("Intervals") {
    shape(roundedRect(2.5f, 4f, 5f, 16f, 2.5f))
    shape(roundedRect(9.5f, 10f, 5f, 10f, 2.5f), FADED)
    shape(roundedRect(16.5f, 4f, 5f, 16f, 2.5f))
}

private val MixIcon = modeIcon("Mix") {
    shape(roundedRect(3f, 3f, 18f, 7f, 2.8f))
    shape(roundedRect(3f, 12f, 8f, 9f, 2.8f), FADED)
    shape(roundedRect(13f, 12f, 8f, 9f, 2.8f))
}

private fun modeIcon(name: String, content: ImageVector.Builder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(content).build()

private fun ImageVector.Builder.shape(pathData: String, alpha: Float = 1f) {
    addPath(
        PathParser().parsePathString(pathData).toNodes(),
        pathFillType = PathFillType.EvenOdd,
        fill = SolidColor(Color.Black),
        fillAlpha = alpha,
    )
}

private fun roundedRect(x: Float, y: Float, width: Float, height: Float, radius: Float): String {
    val h = width - 2 * radius
    val v = height - 2 * radius
    val r = radius
    return "M${x + r},${y}h${h}a$r,$r 0 0 1 $r,${r}v${v}a$r,$r 0 0 1 ${-r},${r}h${-h}a$r,$r 0 0 1 ${-r},${-r}v${-v}a$r,$r 0 0 1 $r,${-r}z"
}
