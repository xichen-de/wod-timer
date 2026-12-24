package dev.xichen.wodtimer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.xichen.wodtimer.R

/** The brand gold is the same in both themes and always carries dark content. */
private val Gold = Color(0xFFF4B93A)
private val Ink = Color(0xFF1D2126)

// Gold is too light for text on a light background, so ink is the primary color there and gold marks the main action.
private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Gold,
    onPrimaryContainer = Ink,
    secondary = Ink,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E9EE),
    onSecondaryContainer = Ink,
    background = Color(0xFFE9ECF0),
    surface = Color(0xFFF9FAFC),
    surfaceContainer = Color(0xFFF9FAFC),
    surfaceContainerHigh = Color(0xFFF9FAFC),
    surfaceContainerHighest = Color(0xFFDDE1E7),
    surfaceVariant = Color(0xFFE6E9EE),
    outline = Color(0xFF747B86),
    outlineVariant = Color(0xFFCDD2DA),
    onBackground = Ink,
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF545B66),
    inverseSurface = Ink,
    inverseOnSurface = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Gold,
    onPrimary = Ink,
    primaryContainer = Gold,
    onPrimaryContainer = Ink,
    secondary = Gold,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF343A43),
    onSecondaryContainer = Color(0xFFF1F3F6),
    background = Color(0xFF14171B),
    surface = Color(0xFF22262C),
    surfaceContainer = Color(0xFF22262C),
    surfaceContainerHigh = Color(0xFF2A2F36),
    surfaceContainerHighest = Color(0xFF3A414B),
    surfaceVariant = Color(0xFF343A43),
    outline = Color(0xFF87909C),
    outlineVariant = Color(0xFF3F4650),
    onBackground = Color(0xFFF1F3F6),
    onSurface = Color(0xFFF1F3F6),
    onSurfaceVariant = Color(0xFFADB5C0),
    inverseSurface = Color(0xFFF1F3F6),
    inverseOnSurface = Ink,
)

/** One variable font file covers every weight. Characters it lacks fall back to the system font. */
@OptIn(ExperimentalTextApi::class)
val Manrope = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { weight ->
        Font(R.font.manrope, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    },
)

private val AppTypography = Typography(
    headlineLarge = appText(FontWeight.ExtraBold, 34, 40, tracking = -.03),
    headlineSmall = appText(FontWeight.ExtraBold, 26, 32, tracking = -.02),
    titleLarge = appText(FontWeight.Bold, 20, 26),
    titleMedium = appText(FontWeight.Bold, 17, 23),
    bodyLarge = appText(FontWeight.Medium, 16, 23),
    bodyMedium = appText(FontWeight.Medium, 14, 20),
    bodySmall = appText(FontWeight.Medium, 12, 16),
    labelLarge = appText(FontWeight.Bold, 15, 20),
    labelMedium = appText(FontWeight.Medium, 14, 18),
)

private fun appText(weight: FontWeight, size: Int, lineHeight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    // Text fields animate between styles, which only works when all of them use the same unit.
    letterSpacing = (size * tracking).sp,
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable fun WodTimerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

/** The raised tile that every group of content sits on. */
@Composable
fun Tile(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    Surface(modifier, shape = shape, color = color, shadowElevation = 2.dp, content = content)
}
