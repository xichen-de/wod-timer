package dev.xichen.wodtimer.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.xichen.wodtimer.timer.FinishReason
import dev.xichen.wodtimer.timer.TimerMode
import dev.xichen.wodtimer.timer.TimerPhase
import dev.xichen.wodtimer.timer.TimerSnapshot
import dev.xichen.wodtimer.timer.TimerStatus
import dev.xichen.wodtimer.timer.blocks
import dev.xichen.wodtimer.timer.countsRoundsManually
import dev.xichen.wodtimer.timer.formatClock
import dev.xichen.wodtimer.timer.formatElapsed
import dev.xichen.wodtimer.timer.isLastBlock
import dev.xichen.wodtimer.timer.nextBlock
import dev.xichen.wodtimer.timer.resultRows
import dev.xichen.wodtimer.timer.roundDurationsMillis
import dev.xichen.wodtimer.timer.summary
import dev.xichen.wodtimer.timer.title
import kotlinx.coroutines.delay

@Composable
fun ActiveTimerScreen(viewModel: AppViewModel, onStart: () -> Unit) {
    val state by viewModel.timer.collectAsStateWithLifecycle()
    val timer = state ?: return
    var confirmReset by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val canLeave = timer.status == TimerStatus.IDLE || timer.status == TimerStatus.FINISHED
    val forTime = timer.activeMode is TimerMode.ForTime
    val mix = timer.config.mode is TimerMode.Mix

    // The whole screen carries the phase color, so the phase is readable from across the gym.
    val background by animateColorAsState(timer.phaseBackground(), tween(250), label = "phase background")
    val onColor = timer.status != TimerStatus.IDLE
    val content = if (onColor) Color.White else MaterialTheme.colorScheme.onBackground
    SystemBarIcons(light = onColor || isSystemInDarkTheme())

    val finishesOnTap = forTime && timer.isLastBlock()
    val pause = TimerAction("Pause", Icons.Default.Pause, onClick = viewModel::pauseTimer)
    val next = TimerAction("Next block", Icons.Default.SkipNext, onClick = viewModel::nextBlock)
    val endEarly = TimerAction("End early") { confirmStop = true }
    val finish = TimerAction("Finish", Icons.Default.Check, onClick = viewModel::stopTimer)
    val reset = TimerAction("Reset", outlined = false) {
        if (timer.status == TimerStatus.PREPARING) viewModel.resetTimer() else confirmReset = true
    }
    val primary = when (timer.status) {
        TimerStatus.IDLE -> TimerAction("Start", Icons.Default.PlayArrow, onClick = onStart)
        TimerStatus.PREPARING -> pause
        TimerStatus.RUNNING -> if (finishesOnTap) finish else if (forTime) next else pause
        TimerStatus.PAUSED -> TimerAction("Resume", Icons.Default.PlayArrow, onClick = viewModel::resumeTimer)
        TimerStatus.FINISHED -> TimerAction("Done", Icons.Default.Check, onClick = viewModel::back)
    }
    val secondary = when (timer.status) {
        TimerStatus.IDLE -> emptyList()
        TimerStatus.PREPARING -> if (forTime) listOf(reset) else listOf(endEarly, reset)
        TimerStatus.RUNNING -> listOf(
            if (forTime) pause else if (mix && !timer.isLastBlock()) next else endEarly,
            when {
                timer.canUndoNextBlock -> TimerAction("Undo next", onClick = viewModel::undoNextBlock)
                mix && !timer.isLastBlock() -> endEarly
                else -> reset
            },
        )
        TimerStatus.PAUSED -> listOf(if (finishesOnTap) finish else endEarly, reset)
        // For Time finishes on a single tap to capture the exact time, so an accidental tap must be reversible.
        TimerStatus.FINISHED ->
            if (forTime && timer.finishReason == FinishReason.COMPLETED) {
                listOf(TimerAction("Keep going", onClick = viewModel::undoStopTimer))
            } else emptyList()
    }
    val controls: @Composable (Boolean) -> Unit = { compact ->
        TimerControls(
            primary = primary,
            secondary = secondary,
            compact = compact,
            content = content,
            buttonColors = if (onColor) ButtonDefaults.buttonColors(Color.White, timer.phaseBackground())
            else ButtonDefaults.buttonColors(),
        )
    }
    val onCountRound: (() -> Unit)? = {
        if (timer.config.vibrationEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.addRound()
    }.takeIf { timer.status == TimerStatus.RUNNING && timer.activeMode.countsRoundsManually() }

    Surface(Modifier.fillMaxSize(), color = background, contentColor = content) {
        if (landscape) {
            LandscapeTimer(timer, canLeave, viewModel::back, onCountRound, viewModel::removeLastRound) { controls(true) }
        } else {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                TimerHeader(timer = timer, canLeave = canLeave, onBack = viewModel::back)
                ClockArea(timer, onCountRound, Modifier.weight(1f).fillMaxWidth())
                timer.progress()?.let { progress ->
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(10.dp),
                        color = content,
                        trackColor = content.copy(alpha = .25f),
                        drawStopIndicator = {},
                    )
                    Spacer(Modifier.height(16.dp))
                }
                TimerStats(timer, viewModel::removeLastRound)
                Spacer(Modifier.height(16.dp))
                controls(false)
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            icon = { Icon(Icons.Default.Close, null) },
            title = { Text("Reset this workout?") },
            text = { Text("The current timer progress will be cleared.") },
            confirmButton = {
                Button(onClick = { confirmReset = false; viewModel.resetTimer() }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Keep going") } },
        )
    }
    if (confirmStop) {
        AlertDialog(
            onDismissRequest = { confirmStop = false },
            icon = { Icon(Icons.Default.Close, null) },
            title = { Text("End this workout early?") },
            text = { Text("The timer will stop and the workout will be marked finished.") },
            confirmButton = {
                Button(onClick = { confirmStop = false; viewModel.stopTimer() }) { Text("End workout") }
            },
            dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep going") } },
        )
    }
}

@Composable
private fun SystemBarIcons(light: Boolean) {
    val window = LocalActivity.current?.window ?: return
    val lightAfterwards = isSystemInDarkTheme()
    DisposableEffect(window, light, lightAfterwards) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        fun apply(lightIcons: Boolean) {
            controller.isAppearanceLightStatusBars = !lightIcons
            controller.isAppearanceLightNavigationBars = !lightIcons
        }
        apply(light)
        onDispose { apply(lightAfterwards) }
    }
}

@Composable
private fun LandscapeTimer(
    timer: TimerSnapshot,
    canLeave: Boolean,
    onBack: () -> Unit,
    onCountRound: (() -> Unit)?,
    onRemoveRound: () -> Unit,
    controls: @Composable () -> Unit,
) {
    var controlsVisible by remember { mutableStateOf(true) }
    // Where a tap counts a round it cannot also reveal hidden controls, so those modes keep them visible.
    val controlsAlwaysVisible = timer.activeMode.countsRoundsManually() ||
        timer.status == TimerStatus.IDLE ||
        timer.status == TimerStatus.PAUSED ||
        timer.status == TimerStatus.FINISHED
    LaunchedEffect(controlsAlwaysVisible, timer.status, controlsVisible) {
        if (!controlsAlwaysVisible && controlsVisible) {
            delay(3_000)
            controlsVisible = false
        }
    }
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxSize()
            .clickable(interactionSource = interactionSource, indication = null) { controlsVisible = true }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).fillMaxSize()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                ClockArea(timer, onCountRound, Modifier.weight(1f).fillMaxWidth(), compact = true)
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (timer.currentRound != null && !timer.isFinishedMix()) {
                        CompactStat("ROUND", "${timer.currentRound} / ${timer.totalRounds}")
                    }
                    if (timer.showsCountedRounds()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CompactStat("ROUNDS", timer.roundSplitsMillis.size.toString())
                            RemoveRoundButton(timer, onRemoveRound)
                        }
                        timer.roundDurationsMillis().lastOrNull()?.let { CompactStat("LAST", formatElapsed(it)) }
                    }
                    if (timer.showsTotal()) CompactStat("TOTAL", formatElapsed(timer.elapsedMillis))
                }
            }
            if (canLeave) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                }
            }
        }
        if (controlsAlwaysVisible || controlsVisible) {
            Column(Modifier.weight(.28f)) { controls() }
        }
    }
}

@Composable
private fun CompactStat(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = mutedContentColor())
        Text(value, Modifier.padding(start = 8.dp), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun TimerHeader(timer: TimerSnapshot, canLeave: Boolean, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
        if (canLeave) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                (timer.config.workoutName ?: timer.config.mode.title()).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                if (timer.config.mode is TimerMode.Mix) {
                    "BLOCK ${timer.blockIndex + 1} / ${timer.config.mode.blocks().size} · ${timer.activeMode.summary()}"
                } else timer.config.mode.detail(),
                style = MaterialTheme.typography.labelMedium,
                color = mutedContentColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The clock at the largest size that fits. While rounds can be counted, the whole area is the button. */
@Composable
private fun ClockArea(timer: TimerSnapshot, onCountRound: (() -> Unit)?, modifier: Modifier, compact: Boolean = false) {
    val rows = if (timer.status == TimerStatus.FINISHED) timer.resultRows() else emptyList()
    val showSplits = rows.isNotEmpty()
    val tapModifier = if (onCountRound == null) Modifier else {
        Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(onClickLabel = "Count a round", onClick = onCountRound)
    }
    Column(
        modifier.then(tapModifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            timer.phaseLabel(),
            fontSize = if (compact) 24.sp else 36.sp,
            lineHeight = if (compact) 28.sp else 42.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.4.sp,
            textAlign = TextAlign.Center,
        )
        BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth(), contentAlignment = Alignment.Center) {
            FittedClock(timer.displayTime(), maxWidth, if (showSplits) minOf(maxHeight, 170.dp) else maxHeight)
        }
        TimerSecondaryTime(timer)
        if (!compact) {
            Text(
                timer.timeCaption(),
                color = mutedContentColor(),
                style = MaterialTheme.typography.labelLarge,
                letterSpacing = 1.1.sp,
            )
        }
        val nextBlock = timer.nextBlock()
        if (nextBlock != null && timer.status != TimerStatus.FINISHED) {
            Text(
                "NEXT  ${nextBlock.summary()}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = if (compact) 0.dp else 12.dp),
            )
        }
        if (onCountRound != null) {
            Text(
                "TAP TO COUNT A ROUND",
                color = mutedContentColor(),
                style = MaterialTheme.typography.labelLarge,
                letterSpacing = 1.1.sp,
                modifier = Modifier.padding(top = if (compact) 0.dp else 20.dp),
            )
        }
        if (showSplits) {
            if (compact) {
                LazyRow(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(rows) { (label, time) -> CompactStat(label, time) }
                }
            } else {
                LazyColumn(Modifier.weight(1f).padding(top = 16.dp)) {
                    items(rows) { (label, time) ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp)) {
                            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text(time, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FittedClock(text: String, maxWidth: Dp, maxHeight: Dp) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val style = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        letterSpacing = (-.03).em,
        fontFeatureSettings = "tnum",
    )
    // Measure with a fixed digit, so the size depends only on the number of digits and never jumps.
    val template = text.map { if (it.isDigit()) '0' else it }.joinToString("")
    val reference = 100.dp
    val (widthRatio, heightRatio) = remember(template, density) {
        val size = measurer.measure(template, style.copy(fontSize = with(density) { reference.toSp() })).size
        with(density) { size.width / reference.toPx() to size.height / reference.toPx() }
    }
    val size = minOf(maxWidth / widthRatio, maxHeight / heightRatio, 300.dp)
    Text(text, style = style.copy(fontSize = with(density) { size.toSp() }), maxLines = 1, softWrap = false)
}

@Composable
private fun TimerSecondaryTime(timer: TimerSnapshot) {
    val mode = timer.activeMode as? TimerMode.ForTime ?: return
    if (mode.capMillis == null || timer.isFinishedMix() || timer.phase == TimerPhase.PREPARING) return
    val label = if (timer.finishReason == FinishReason.TIME_CAP) "TIME CAP REACHED"
    else "CAP REMAINING  ${formatClock(timer.remainingMillis ?: 0L)}"
    Text(
        label,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        letterSpacing = .8.sp,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}

@Composable
private fun TimerStats(timer: TimerSnapshot, onRemoveRound: () -> Unit) {
    if (timer.isFinishedMix()) return
    val countsRounds = timer.showsCountedRounds()
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (timer.currentRound != null) StatTile("ROUND", "${timer.currentRound} / ${timer.totalRounds}", Modifier.weight(1f))
        if (countsRounds) {
            StatTile("ROUNDS", timer.roundSplitsMillis.size.toString(), Modifier.weight(1.3f)) { RemoveRoundButton(timer, onRemoveRound) }
            StatTile("LAST", timer.roundDurationsMillis().lastOrNull()?.let(::formatElapsed) ?: "–", Modifier.weight(1f))
        }
        if (timer.showsTotal()) StatTile("TOTAL", formatElapsed(timer.elapsedMillis), Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier, action: @Composable () -> Unit = {}) {
    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(18.dp),
        color = LocalContentColor.current.copy(alpha = .12f),
        contentColor = LocalContentColor.current,
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = mutedContentColor(), maxLines = 1)
                Text(value, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
            action()
        }
    }
}

@Composable
private fun RemoveRoundButton(timer: TimerSnapshot, onRemoveRound: () -> Unit) {
    if (timer.roundSplitsMillis.isEmpty() || timer.status == TimerStatus.FINISHED) return
    IconButton(onClick = onRemoveRound) { Icon(Icons.Default.RemoveCircleOutline, "Remove last round") }
}

@Composable
private fun mutedContentColor(): Color = LocalContentColor.current.copy(alpha = .85f)

private data class TimerAction(
    val label: String,
    val icon: ImageVector? = null,
    val outlined: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
private fun TimerControls(
    primary: TimerAction,
    secondary: List<TimerAction>,
    compact: Boolean,
    content: Color,
    buttonColors: ButtonColors,
) {
    Button(
        onClick = primary.onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        colors = buttonColors,
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        primary.icon?.let { Icon(it, null, Modifier.size(23.dp)) }
        Text(primary.label, Modifier.padding(start = 9.dp), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
    if (secondary.isEmpty()) return
    val button: @Composable (TimerAction, Modifier) -> Unit = { action, modifier ->
        OutlinedButton(
            onClick = action.onClick,
            modifier = modifier.heightIn(min = 50.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = content),
            border = if (action.outlined) BorderStroke(1.dp, content.copy(alpha = .6f)) else null,
        ) {
            Text(action.label, fontWeight = FontWeight.Bold)
        }
    }
    if (compact) {
        // The landscape side panel is too narrow for two labels next to each other.
        Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            secondary.forEach { button(it, Modifier.fillMaxWidth()) }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            secondary.forEach { button(it, Modifier.weight(1f)) }
        }
    }
}

/** Saturated enough to recognize at a distance, dark enough for white text in both themes. */
@Composable
private fun TimerSnapshot.phaseBackground(): Color = when (status) {
    TimerStatus.IDLE -> MaterialTheme.colorScheme.background
    TimerStatus.PAUSED -> Color(0xFF3F4552)
    TimerStatus.PREPARING -> Color(0xFF945000)
    TimerStatus.FINISHED -> Color(0xFF5B3E99)
    TimerStatus.RUNNING -> if (phase == TimerPhase.REST) Color(0xFF12668B) else Color(0xFF147748)
}

private fun TimerSnapshot.showsCountedRounds(): Boolean =
    activeMode.countsRoundsManually() && status != TimerStatus.IDLE && phase != TimerPhase.PREPARING && !isFinishedMix()

private fun TimerSnapshot.isFinishedMix(): Boolean = blockResults.isNotEmpty()

/** For Time and a finished MIX already show the total as their main clock. */
private fun TimerSnapshot.showsTotal(): Boolean = config.mode !is TimerMode.ForTime && !isFinishedMix()

private fun TimerSnapshot.displayTime(): String = when {
    phase == TimerPhase.PREPARING -> preStartRemainingSeconds?.toString() ?: "3"
    isFinishedMix() -> formatElapsed(elapsedMillis)
    activeMode is TimerMode.ForTime -> formatElapsed(activeElapsedMillis)
    intervalRemainingMillis != null -> formatClock(intervalRemainingMillis)
    else -> formatClock(remainingMillis ?: 0L)
}

private fun TimerSnapshot.phaseLabel(): String {
    if (status == TimerStatus.IDLE) return "READY"
    if (status == TimerStatus.PAUSED) return "PAUSED"
    return when (phase) {
        TimerPhase.PREPARING -> "GET READY"
        TimerPhase.WORK -> "WORK"
        TimerPhase.REST -> "REST"
        TimerPhase.FINISHED -> if (finishReason == FinishReason.TIME_CAP) "TIME CAP" else "COMPLETE"
        TimerPhase.RUNNING -> when (activeMode) {
            is TimerMode.ForTime -> "FOR TIME"
            is TimerMode.Amrap -> "AMRAP"
            else -> "WORK"
        }
    }
}

private fun TimerSnapshot.timeCaption(): String = when {
    status == TimerStatus.IDLE -> when (activeMode) {
        is TimerMode.ForTime -> "ELAPSED"
        is TimerMode.Amrap -> "WORKOUT DURATION"
        is TimerMode.EveryXMinutes -> "FIRST INTERVAL"
        is TimerMode.Intervals -> "FIRST WORK PERIOD"
        is TimerMode.Rest, is TimerMode.Mix -> "REST"
    }
    phase == TimerPhase.PREPARING -> "STARTING IN"
    isFinishedMix() -> "TOTAL TIME"
    activeMode is TimerMode.ForTime -> "ELAPSED"
    activeMode is TimerMode.EveryXMinutes -> "UNTIL NEXT ROUND"
    phase == TimerPhase.WORK -> "WORK REMAINING"
    phase == TimerPhase.REST -> "REST REMAINING"
    else -> "REMAINING"
}

private fun TimerSnapshot.progress(): Float? {
    if (status == TimerStatus.IDLE || isFinishedMix()) return null
    if (phase == TimerPhase.PREPARING) {
        val total = config.preStartSeconds.coerceAtLeast(1).toFloat()
        return (1f - (preStartRemainingSeconds ?: 0) / total).coerceIn(0f, 1f)
    }
    val remaining: Long
    val duration: Long
    when (val mode = activeMode) {
        is TimerMode.ForTime -> {
            if (mode.capMillis == null) return null
            remaining = remainingMillis ?: 0L
            duration = mode.capMillis
        }
        is TimerMode.Amrap -> { remaining = remainingMillis ?: 0L; duration = mode.durationMillis }
        is TimerMode.EveryXMinutes -> { remaining = intervalRemainingMillis ?: 0L; duration = mode.intervalMillis }
        is TimerMode.Intervals -> {
            remaining = intervalRemainingMillis ?: 0L
            duration = if (phase == TimerPhase.REST) mode.restMillis else mode.workMillis
        }
        is TimerMode.Rest -> { remaining = remainingMillis ?: 0L; duration = mode.durationMillis }
        is TimerMode.Mix -> return null
    }
    if (duration <= 0) return null
    return (1f - remaining.toFloat() / duration).coerceIn(0f, 1f)
}

private fun TimerMode.detail(): String = when (this) {
    is TimerMode.ForTime -> capMillis?.let { "FOR TIME · ${formatClock(it)} CAP" } ?: "FOR TIME"
    is TimerMode.Amrap -> "${formatClock(durationMillis)} AMRAP"
    is TimerMode.EveryXMinutes -> "EVERY ${formatClock(intervalMillis)} · $rounds ROUNDS"
    is TimerMode.Rest, is TimerMode.Mix -> summary()
    is TimerMode.Intervals -> "${workMillis / 1_000}s WORK · ${restMillis / 1_000}s REST · $rounds ROUNDS"
}
