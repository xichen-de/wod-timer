package dev.xichen.wodtimer.ui

import android.os.SystemClock
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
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
import dev.xichen.wodtimer.timer.currentNote
import dev.xichen.wodtimer.timer.formatClock
import dev.xichen.wodtimer.timer.formatElapsed
import dev.xichen.wodtimer.timer.isLastBlock
import dev.xichen.wodtimer.timer.nextBlock
import dev.xichen.wodtimer.timer.nextBlockSummary
import dev.xichen.wodtimer.timer.noteLines
import dev.xichen.wodtimer.timer.restsBetweenRounds
import dev.xichen.wodtimer.timer.resultRows
import dev.xichen.wodtimer.timer.roundCount
import dev.xichen.wodtimer.timer.roundDurationsMillis
import dev.xichen.wodtimer.timer.summary
import dev.xichen.wodtimer.timer.title
import dev.xichen.wodtimer.timer.upcomingNote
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
    val sets = timer.activeMode is TimerMode.Sets
    val restsBetweenSets = sets && timer.restsBetweenRounds()

    // These taps put other buttons under the finger, which the second half of a double tap must not press.
    var lastSetTap by remember { mutableLongStateOf(0L) }
    fun settingTap(onClick: () -> Unit) = { lastSetTap = SystemClock.elapsedRealtime(); onClick() }
    fun TimerAction.guarded() = copy(onClick = {
        if (SystemClock.elapsedRealtime() - lastSetTap >= SET_TAP_GUARD_MILLIS) onClick()
    })

    // The whole screen carries the phase color, so the phase is readable from across the gym.
    val background by animateColorAsState(timer.phaseBackground(), tween(250), label = "phase background")
    val level by animateColorAsState(timer.levelColor(), tween(250), label = "level color")
    val onColor = timer.status != TimerStatus.IDLE
    val content = if (onColor) Color.White else MaterialTheme.colorScheme.onBackground
    SystemBarIcons(light = onColor || isSystemInDarkTheme())

    val finishesOnTap = forTime && timer.isLastBlock()
    val pause = TimerAction("Pause", Icons.Default.Pause, onClick = viewModel::pauseTimer)
    val next = TimerAction("Next block", Icons.Default.SkipNext, onClick = viewModel::nextBlock)
    val completeSet = settingTap(viewModel::completeSet)
    val setDone = TimerAction("Set done", Icons.Default.Check, onClick = completeSet)
    val skipRest = TimerAction("Skip rest", onClick = settingTap(viewModel::skipRest))
    val endEarly = TimerAction("End early") { confirmStop = true }
    val finish = TimerAction("Finish", Icons.Default.Check, onClick = viewModel::stopTimer)
    val reset = TimerAction("Reset") {
        if (timer.status == TimerStatus.PREPARING) viewModel.resetTimer() else confirmReset = true
    }
    val primary = when (timer.status) {
        TimerStatus.IDLE -> TimerAction("Start", Icons.Default.PlayArrow, onClick = onStart)
        TimerStatus.PREPARING -> pause
        TimerStatus.RUNNING -> if (sets) { if (restsBetweenSets) pause else setDone } else if (finishesOnTap) finish else if (forTime) next else pause
        TimerStatus.PAUSED -> TimerAction("Resume", Icons.Default.PlayArrow, onClick = viewModel::resumeTimer)
        TimerStatus.FINISHED -> TimerAction("Done", Icons.Default.Check, onClick = viewModel::back)
    }
    val secondary = when (timer.status) {
        TimerStatus.IDLE -> emptyList()
        TimerStatus.PREPARING -> if (forTime) listOf(reset) else listOf(endEarly, reset)
        TimerStatus.RUNNING -> listOf(
            if (restsBetweenSets) skipRest else if (forTime || sets) pause else if (mix && !timer.isLastBlock()) next else endEarly,
            when {
                timer.canUndoNextBlock -> TimerAction("Undo next", onClick = viewModel::undoNextBlock)
                sets && !timer.isLastBlock() -> next.copy(onClick = settingTap(viewModel::nextBlock))
                mix && !timer.isLastBlock() -> endEarly
                sets -> endEarly
                else -> reset
            },
        )
        TimerStatus.PAUSED -> listOf(if (finishesOnTap) finish else endEarly, reset)
        // For Time finishes on a single tap to capture the exact time, so an accidental tap must be reversible.
        TimerStatus.FINISHED ->
            if ((forTime || sets) && timer.finishReason == FinishReason.COMPLETED) {
                listOf(TimerAction("Keep going", onClick = viewModel::undoStopTimer))
            } else emptyList()
    }
    val controls: @Composable (Boolean) -> Unit = { compact ->
        TimerControls(
            primary = if (primary.onClick === completeSet) primary else primary.guarded(),
            secondary = secondary.map { it.guarded() },
            compact = compact,
            content = content,
            buttonColors = if (onColor) ButtonDefaults.buttonColors(Color.White, background)
            else ButtonDefaults.buttonColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer),
        )
    }
    val onCountRound: (() -> Unit)? = {
        if (timer.config.vibrationEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        viewModel.addRound()
    }.takeIf { timer.status == TimerStatus.RUNNING && timer.activeMode.countsRoundsManually() }

    // A set ends with a tap anywhere, but a rest only with its button.
    val onSetDone = completeSet.takeIf { sets && timer.status == TimerStatus.RUNNING && !restsBetweenSets }

    Surface(Modifier.fillMaxSize(), color = background, contentColor = content) {
        if (timer.status != TimerStatus.IDLE) TimeLevel(timer.remainingFraction(), level)
        if (landscape) {
            LandscapeTimer(timer, canLeave, viewModel::back, onCountRound, onSetDone, viewModel::removeLastRound) { controls(true) }
        } else {
            val tapModifier = if (onSetDone == null) Modifier else {
                Modifier.clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Set done", onClick = onSetDone)
            }
            Column(
                Modifier.fillMaxSize().then(tapModifier).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 14.dp),
            ) {
                TimerHeader(timer, canLeave, viewModel::back, viewModel::removeLastRound)
                ClockArea(timer, onCountRound, Modifier.weight(1f).fillMaxWidth())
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

/** The brighter part of the screen sinks as time runs out, so the rest is visible without reading the clock. */
@Composable
private fun TimeLevel(remaining: Float, color: Color) {
    val height by animateFloatAsState(remaining, tween(250, easing = LinearEasing), label = "time level")
    Canvas(Modifier.fillMaxSize()) {
        if (height <= 0f) return@Canvas
        // The rounded bottom corners stay below the screen, and a full level hides the top ones as well.
        val radius = 36.dp.toPx()
        val top = size.height * (1 - height) - radius * ((height - .9f) / .1f).coerceIn(0f, 1f)
        drawRoundRect(color, Offset(0f, top), Size(size.width, size.height - top + radius), CornerRadius(radius))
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
    onSetDone: (() -> Unit)?,
    onRemoveRound: () -> Unit,
    controls: @Composable () -> Unit,
) {
    var controlsVisible by remember { mutableStateOf(true) }
    // Where a tap counts a round or ends a set it cannot also reveal hidden controls, so those modes keep them visible.
    val controlsAlwaysVisible = timer.activeMode.countsRoundsManually() ||
        timer.activeMode is TimerMode.Sets ||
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
            .clickable(interactionSource = interactionSource, indication = null) {
                if (onSetDone != null) onSetDone() else controlsVisible = true
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).fillMaxSize()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                ClockArea(timer, onCountRound, Modifier.weight(1f).fillMaxWidth(), compact = true)
                RoundInfo(timer, compact = true)
            }
            if (timer.canRemoveRound()) RemoveRoundButton(onRemoveRound, Modifier.align(Alignment.TopEnd))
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
private fun TimerHeader(timer: TimerSnapshot, canLeave: Boolean, onBack: () -> Unit, onRemoveRound: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
        if (canLeave) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
        }
        if (timer.canRemoveRound()) RemoveRoundButton(onRemoveRound, Modifier.align(Alignment.CenterEnd))
        val mode = timer.config.mode
        val detail = when {
            mode is TimerMode.Mix -> "Block ${timer.blockIndex + 1} of ${mode.blocks().size}: ${timer.activeMode.summary()}"
            timer.status == TimerStatus.IDLE -> mode.summary()
            else -> null
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                timer.config.workoutName ?: mode.title(),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (detail != null) {
                Text(
                    detail,
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedContentColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The clock at the largest size that fits. While rounds can be counted, the whole area is the button. */
@Composable
private fun ClockArea(timer: TimerSnapshot, onCountRound: (() -> Unit)?, modifier: Modifier, compact: Boolean = false) {
    val rows = if (timer.status == TimerStatus.FINISHED) timer.resultRows() else emptyList()
    val showSplits = rows.isNotEmpty()
    // Before the start there is time to read the whole plan; afterwards only the current block matters.
    val showPlan = !compact && timer.status == TimerStatus.IDLE &&
        timer.config.mode is TimerMode.Mix && timer.config.notes.isNotEmpty()
    val note = timer.currentNote().takeUnless { showPlan }
    val upcoming = timer.upcomingNote().takeUnless { showPlan }
    val nextBlock = timer.nextBlock().takeUnless { showPlan || timer.status == TimerStatus.FINISHED }
    val restsBetweenRounds = upcoming != null && timer.restsBetweenRounds()
    val sets = timer.activeMode is TimerMode.Sets
    val tapModifier = if (onCountRound == null) Modifier else {
        Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(onClickLabel = "Count a round", onClick = onCountRound)
    }
    Column(
        modifier.then(tapModifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        when {
            // The color already tells the phase, so the note can take the place of its name.
            note != null -> NoteText(note, compact)
            // Kept in the same place as the note of the work phase, so the clock does not jump.
            restsBetweenRounds -> NoteText("Next: $upcoming", compact)
            else -> Text(
                timer.phaseLabel(),
                fontSize = if (compact) 24.sp else 34.sp,
                lineHeight = if (compact) 28.sp else 42.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
        }
        // The plan gets all the height that a fixed, smaller clock leaves.
        val clockHeight = if (showPlan) Modifier.height(130.dp) else Modifier.weight(1f, fill = false)
        BoxWithConstraints(clockHeight.fillMaxWidth(), contentAlignment = Alignment.Center) {
            FittedClock(timer.displayTime(), maxWidth, if (showSplits) minOf(maxHeight, 170.dp) else maxHeight)
        }
        TimerSecondaryTime(timer)
        if (!compact) RoundInfo(timer, Modifier.padding(top = 20.dp))
        if (nextBlock != null) {
            val blockNote = upcoming.takeUnless { restsBetweenRounds }
            // The note above already announces the next set, so this must clearly mean the block after it.
            val summary = if (sets) "Next block: ${timer.nextBlockSummary()}" else "Next: ${nextBlock.summary()}"
            Text(
                if (compact && blockNote != null) "$summary · ${noteLines(blockNote).joinToString(" + ")}" else summary,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = if (compact) 1 else if (sets) 2 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = if (compact) 0.dp else 16.dp),
            )
            if (!compact && blockNote != null) {
                Text(
                    noteLines(blockNote).joinToString("\n"),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        if (showPlan) PlanList(timer, Modifier.weight(1f).padding(top = 16.dp))
        if (showSplits) {
            if (compact) {
                LazyRow(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    items(rows) { (label, time) -> Text("$label  $time", style = MaterialTheme.typography.titleMedium) }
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

/** What to do now, as large as its length allows. */
@Composable
private fun NoteText(note: String, compact: Boolean) {
    val color = LocalContentColor.current
    BasicText(
        noteLines(note).joinToString(if (compact) " + " else "\n"),
        modifier = Modifier.fillMaxWidth().heightIn(max = if (compact) 34.dp else 168.dp),
        style = MaterialTheme.typography.headlineLarge.copy(
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            lineHeight = 1.25.em,
            // Relative, so a long note at a small size is not squeezed together.
            letterSpacing = (-.02).em,
        ),
        color = { color },
        maxLines = if (compact) 1 else 4,
        overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(
            minFontSize = if (compact) 14.sp else 18.sp,
            maxFontSize = if (compact) 24.sp else 34.sp,
            stepSize = 1.sp,
        ),
    )
}

/** Every block with its note, shown before the start. */
@Composable
private fun PlanList(timer: TimerSnapshot, modifier: Modifier) {
    LazyColumn(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(timer.config.mode.blocks()) { index, block ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Text("${index + 1}", Modifier.width(32.dp), style = MaterialTheme.typography.titleMedium, color = mutedContentColor())
                Column(Modifier.weight(1f)) {
                    Text(block.summary(), style = MaterialTheme.typography.titleMedium)
                    val note = timer.config.notes.getOrNull(index).orEmpty().summary()
                    if (note.isNotEmpty()) Text(note, style = MaterialTheme.typography.bodyLarge, color = mutedContentColor())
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
        fontFamily = Manrope,
        fontWeight = FontWeight.ExtraBold,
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
    if (mode.capMillis == null || timer.status == TimerStatus.IDLE || timer.isFinishedMix() || timer.phase == TimerPhase.PREPARING) return
    val label = if (timer.finishReason == FinishReason.TIME_CAP) "Time cap reached"
    else "${formatClock(timer.remainingMillis ?: 0L)} until the cap"
    Text(
        label,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(vertical = 2.dp),
    )
}

/** Rounds and total time below the clock. Its height stays the same during a workout, so the clock never jumps. */
@Composable
private fun RoundInfo(timer: TimerSnapshot, modifier: Modifier = Modifier, compact: Boolean = false) {
    if (timer.status == TimerStatus.IDLE || timer.phase == TimerPhase.PREPARING) return
    if (timer.isFinishedMix()) {
        Text("Total time", modifier, style = MaterialTheme.typography.titleMedium)
        return
    }
    val counted = timer.roundSplitsMillis.size
    val countsRounds = timer.activeMode.countsRoundsManually()
    val currentRound = timer.currentRound
    val headline = when {
        timer.activeMode is TimerMode.Sets ->
            if (timer.restsBetweenRounds()) "$currentRound of ${timer.totalRounds} sets done"
            else "Set $currentRound of ${timer.totalRounds}"
        currentRound != null -> "Round $currentRound of ${timer.totalRounds}"
        !countsRounds -> null
        counted == 0 && timer.status == TimerStatus.RUNNING -> "Tap to count a round"
        else -> roundCount(counted)
    }
    val lastRound = timer.roundDurationsMillis().lastOrNull()?.takeIf { countsRounds }?.let { "Last one ${formatElapsed(it)}" }
    val total = "Total ${formatElapsed(timer.elapsedMillis)}".takeIf { timer.showsTotal() }
    val details = listOfNotNull(lastRound, total).joinToString("   ")
    if (compact) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
            if (headline != null) Text(headline, style = MaterialTheme.typography.titleLarge)
            if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        // Counted rounds fill one row of ten over and over, like tally marks.
        if (countsRounds) RoundDots(filled = if (counted == 0) 0 else (counted - 1) % 10 + 1, total = 0)
        else if (currentRound != null) RoundDots(currentRound, timer.totalRounds ?: 0)
        if (headline != null) {
            Text(headline, Modifier.padding(top = 10.dp), fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(details, style = MaterialTheme.typography.titleMedium)
    }
}

/** With a known [total] the rounds to come are shown faded; more than twelve would not fit in one row. */
@Composable
private fun RoundDots(filled: Int, total: Int) {
    Row(Modifier.height(18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (total > 12) return@Row
        repeat(maxOf(filled, total)) { index ->
            Surface(
                Modifier.size(18.dp),
                shape = CircleShape,
                color = LocalContentColor.current.copy(alpha = if (index < filled) 1f else .28f),
            ) {}
        }
    }
}

@Composable
private fun RemoveRoundButton(onClick: () -> Unit, modifier: Modifier) {
    IconButton(onClick, modifier) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo last round or set") }
}

@Composable
private fun mutedContentColor(): Color = LocalContentColor.current.copy(alpha = .85f)

private const val SET_TAP_GUARD_MILLIS = 1_000L

private data class TimerAction(
    val label: String,
    val icon: ImageVector? = null,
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
        modifier = Modifier.fillMaxWidth().heightIn(min = if (compact) 64.dp else 76.dp),
        colors = buttonColors,
        shape = MaterialTheme.shapes.extraLarge,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        primary.icon?.let { Icon(it, null, Modifier.size(26.dp)) }
        Text(primary.label, Modifier.padding(start = 9.dp), style = MaterialTheme.typography.titleLarge)
    }
    if (secondary.isEmpty()) return
    val button: @Composable (TimerAction, Modifier) -> Unit = { action, modifier ->
        Button(
            onClick = action.onClick,
            modifier = modifier.heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(Color.Black.copy(alpha = .28f), content),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(action.label, style = MaterialTheme.typography.titleMedium)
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
private fun TimerSnapshot.levelColor(): Color = when (status) {
    TimerStatus.IDLE, TimerStatus.PAUSED -> Color(0xFF4A515E)
    TimerStatus.PREPARING -> Color(0xFF9A5400)
    TimerStatus.FINISHED -> Color(0xFF5B3E99)
    TimerStatus.RUNNING -> if (phase == TimerPhase.REST) Color(0xFF12668B) else Color(0xFF13704A)
}

/** The same hue in a darker shade, behind the level and as the text color of the main button. */
@Composable
private fun TimerSnapshot.phaseBackground(): Color = when (status) {
    TimerStatus.IDLE -> MaterialTheme.colorScheme.background
    TimerStatus.PAUSED -> Color(0xFF2F343D)
    TimerStatus.PREPARING -> Color(0xFF653600)
    TimerStatus.FINISHED -> Color(0xFF3F2A70)
    TimerStatus.RUNNING -> if (phase == TimerPhase.REST) Color(0xFF0A4360) else Color(0xFF0B4A32)
}

private fun TimerSnapshot.canRemoveRound(): Boolean =
    (activeMode.countsRoundsManually() || activeMode is TimerMode.Sets) && roundSplitsMillis.isNotEmpty() && status != TimerStatus.FINISHED

private fun TimerSnapshot.isFinishedMix(): Boolean = blockResults.isNotEmpty()

/** For Time and a finished MIX already show the total as their main clock. */
private fun TimerSnapshot.showsTotal(): Boolean = config.mode !is TimerMode.ForTime && !isFinishedMix()

private fun TimerSnapshot.displayTime(): String = when {
    phase == TimerPhase.PREPARING -> preStartRemainingSeconds?.toString() ?: "3"
    isFinishedMix() -> formatElapsed(elapsedMillis)
    activeMode is TimerMode.ForTime -> formatElapsed(activeElapsedMillis)
    setElapsedMillis != null -> formatElapsed(setElapsedMillis)
    intervalRemainingMillis != null -> formatClock(intervalRemainingMillis)
    else -> formatClock(remainingMillis ?: 0L)
}

private fun TimerSnapshot.phaseLabel(): String {
    if (status == TimerStatus.IDLE) return "Ready"
    if (status == TimerStatus.PAUSED) return "Paused"
    return when (phase) {
        TimerPhase.PREPARING -> "Get ready"
        TimerPhase.WORK -> "Work"
        TimerPhase.REST -> "Rest"
        TimerPhase.FINISHED -> if (finishReason == FinishReason.TIME_CAP) "Time cap" else "Complete"
        TimerPhase.RUNNING -> when (activeMode) {
            is TimerMode.ForTime -> "For Time"
            is TimerMode.Amrap -> "AMRAP"
            else -> "Work"
        }
    }
}

/** How much of the current countdown is left; a full level where there is nothing to count down. */
private fun TimerSnapshot.remainingFraction(): Float {
    if (status == TimerStatus.FINISHED) return 1f
    if (phase == TimerPhase.PREPARING) {
        return ((preStartRemainingSeconds ?: 0).toFloat() / config.preStartSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val (remaining, duration) = when (val mode = activeMode) {
        is TimerMode.ForTime -> remainingMillis to mode.capMillis
        is TimerMode.Amrap -> remainingMillis to mode.durationMillis
        is TimerMode.EveryXMinutes -> intervalRemainingMillis to mode.intervalMillis
        is TimerMode.Intervals -> intervalRemainingMillis to if (phase == TimerPhase.REST) mode.restMillis else mode.workMillis
        is TimerMode.Sets -> intervalRemainingMillis to mode.restMillis
        is TimerMode.Rest -> remainingMillis to mode.durationMillis
        is TimerMode.Mix -> null to null
    }
    if (remaining == null || duration == null || duration <= 0L) return 1f
    return (remaining.toFloat() / duration).coerceIn(0f, 1f)
}
