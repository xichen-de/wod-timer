package dev.xichen.wodtimer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.xichen.wodtimer.preset.MAX_MIX_REPEATS
import dev.xichen.wodtimer.preset.MixCodec
import dev.xichen.wodtimer.preset.PresetMode
import dev.xichen.wodtimer.preset.mixMode
import dev.xichen.wodtimer.timer.TimerMode
import dev.xichen.wodtimer.timer.formatClock
import dev.xichen.wodtimer.timer.summary
import dev.xichen.wodtimer.timer.totalDurationMillis
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigureScreen(viewModel: AppViewModel, onStart: () -> Unit) {
    val preset by viewModel.draft.collectAsStateWithLifecycle()
    val isNew = preset.id == 0L
    var naming by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(preset.mode.label(), style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = { IconButton(viewModel::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background, scrolledContainerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Column(
                Modifier.background(MaterialTheme.colorScheme.background).navigationBarsPadding()
                    .padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Button(
                    onClick = {
                        viewModel.startDraft()
                        onStart()
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                ) {
                    Icon(Icons.Default.PlayArrow, null, Modifier.size(26.dp))
                    Text("Start", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleLarge)
                }
                TextButton(
                    onClick = { if (isNew) naming = true else viewModel.save() },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
                ) { Text(if (isNew) "Save as preset" else "Save changes") }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (preset.mode) {
                PresetMode.FOR_TIME -> {
                    Text(
                        if (preset.forTimeCapEnabled) "Counts upward and finishes when the cap is reached."
                        else "Counts upward until you stop it.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Toggle("Time cap", preset.forTimeCapEnabled) { value ->
                        viewModel.updateDraft { it.copy(forTimeCapEnabled = value) }
                    }
                    if (preset.forTimeCapEnabled) {
                        DurationStepper("Time cap", preset.durationMillis, MINUTE, SECOND, DAY) { value ->
                            viewModel.updateDraft { it.copy(durationMillis = value) }
                        }
                    }
                }
                PresetMode.AMRAP -> DurationStepper("Duration", preset.durationMillis, MINUTE, SECOND, DAY) { value ->
                    viewModel.updateDraft { it.copy(durationMillis = value) }
                }
                PresetMode.EVERY_X_MINUTES -> {
                    DurationStepper("Interval", preset.intervalMillis, 15 * SECOND, SECOND, HOUR) { value ->
                        viewModel.updateDraft { it.copy(intervalMillis = value) }
                    }
                    CountStepper("Rounds", preset.rounds, 1, 1, 999) { value -> viewModel.updateDraft { it.copy(rounds = value) } }
                }
                PresetMode.INTERVALS -> {
                    DurationStepper("Work", preset.workMillis, 5 * SECOND, SECOND, HOUR) { value ->
                        viewModel.updateDraft { it.copy(workMillis = value) }
                    }
                    DurationStepper("Rest", preset.restMillis, 5 * SECOND, 0L, HOUR) { value ->
                        viewModel.updateDraft { it.copy(restMillis = value) }
                    }
                    CountStepper("Rounds", preset.rounds, 1, 1, 999) { value -> viewModel.updateDraft { it.copy(rounds = value) } }
                }
                PresetMode.MIX -> Unit
            }
            if (preset.mode == PresetMode.MIX) {
                MixEditor(preset.mixBlocks) { blocks -> viewModel.updateDraft { it.copy(mixBlocks = blocks) } }
                CountStepper("Repeat all", preset.rounds, 1, 1, MAX_MIX_REPEATS) { value ->
                    viewModel.updateDraft { it.copy(rounds = value) }
                }
                Text(
                    preset.mixMode().totalDurationMillis()?.let { "Total time ${formatClock(it)}" }
                        ?: "Total time is open: a For Time block without a cap runs until you tap Next block.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CountStepper("Get ready, seconds", preset.preStartSeconds, 5, 0, 60) { value ->
                viewModel.updateDraft { it.copy(preStartSeconds = value) }
            }
            Toggle("Sound cues", preset.soundEnabled) { value -> viewModel.updateDraft { it.copy(soundEnabled = value) } }
            Toggle("Vibration", preset.vibrationEnabled) { value -> viewModel.updateDraft { it.copy(vibrationEnabled = value) } }
            Toggle("Final-seconds warning", preset.warningEnabled) { value -> viewModel.updateDraft { it.copy(warningEnabled = value) } }
            if (!isNew) {
                OutlinedTextField(
                    value = preset.name,
                    onValueChange = { value -> viewModel.updateDraft { it.copy(name = value) } },
                    label = { Text("Preset name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
    if (naming) {
        var name by remember { mutableStateOf(preset.name) }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text("Save as preset") },
            text = {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = { Button(onClick = { naming = false; viewModel.save(name) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { naming = false }) { Text("Cancel") } },
        )
    }
}

/** The sequence of a MIX. Only one block is open at a time, so the order stays visible. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MixEditor(blocks: List<TimerMode>, onChange: (List<TimerMode>) -> Unit) {
    var openIndex by remember { mutableStateOf<Int?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEachIndexed { index, block ->
            MixBlockCard(
                number = index + 1,
                block = block,
                open = openIndex == index,
                canMoveUp = index > 0,
                canMoveDown = index < blocks.lastIndex,
                canDuplicate = blocks.size < MixCodec.MAX_BLOCKS,
                canDelete = blocks.size > 1,
                onToggle = { openIndex = if (openIndex == index) null else index },
                onChange = { changed -> onChange(blocks.toMutableList().apply { set(index, changed) }) },
                onMove = { delta ->
                    onChange(blocks.toMutableList().apply { add(index + delta, removeAt(index)) })
                    openIndex = index + delta
                },
                onDuplicate = {
                    onChange(blocks.toMutableList().apply { add(index + 1, block) })
                    openIndex = index + 1
                },
                onDelete = {
                    onChange(blocks.toMutableList().apply { removeAt(index) })
                    openIndex = null
                },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NEW_BLOCKS.forEach { (label, block) ->
                AssistChip(
                    onClick = {
                        onChange(blocks + block)
                        openIndex = blocks.size
                    },
                    enabled = blocks.size < MixCodec.MAX_BLOCKS,
                    label = { Text(label) },
                    leadingIcon = { Icon(Icons.Default.Add, "Add", Modifier.size(18.dp)) },
                )
            }
        }
    }
}

@Composable
private fun MixBlockCard(
    number: Int,
    block: TimerMode,
    open: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canDuplicate: Boolean,
    canDelete: Boolean,
    onToggle: () -> Unit,
    onChange: (TimerMode) -> Unit,
    onMove: (Int) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Tile {
        Column {
            Row(
                Modifier.fillMaxWidth()
                    .clickable(onClickLabel = if (open) "Close block" else "Edit block", onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("$number", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(block.summary(), Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.titleMedium)
                Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
            }
            if (open) {
                Column(
                    Modifier.padding(start = 10.dp, end = 10.dp, bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BlockSettings(block, onChange)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        IconButton({ onMove(-1) }, enabled = canMoveUp) { Icon(Icons.Default.KeyboardArrowUp, "Move block up") }
                        IconButton({ onMove(1) }, enabled = canMoveDown) { Icon(Icons.Default.KeyboardArrowDown, "Move block down") }
                        IconButton(onDuplicate, enabled = canDuplicate) { Icon(Icons.Default.ContentCopy, "Duplicate block") }
                        IconButton(onDelete, enabled = canDelete) { Icon(Icons.Default.Delete, "Delete block") }
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockSettings(block: TimerMode, onChange: (TimerMode) -> Unit) {
    when (block) {
        is TimerMode.ForTime -> {
            Toggle("Time cap", block.capMillis != null) { onChange(TimerMode.ForTime(if (it) 10 * MINUTE else null)) }
            block.capMillis?.let { cap ->
                DurationStepper("Time cap", cap, MINUTE, SECOND, DAY) { onChange(TimerMode.ForTime(it)) }
            }
        }
        is TimerMode.Amrap ->
            DurationStepper("Duration", block.durationMillis, MINUTE, SECOND, DAY) { onChange(TimerMode.Amrap(it)) }
        is TimerMode.EveryXMinutes -> {
            DurationStepper("Interval", block.intervalMillis, 15 * SECOND, SECOND, HOUR) { onChange(block.copy(intervalMillis = it)) }
            CountStepper("Rounds", block.rounds, 1, 1, 999) { onChange(block.copy(rounds = it)) }
        }
        is TimerMode.Intervals -> {
            DurationStepper("Work", block.workMillis, 5 * SECOND, SECOND, HOUR) { onChange(block.copy(workMillis = it)) }
            DurationStepper("Rest", block.restMillis, 5 * SECOND, 0L, HOUR) { onChange(block.copy(restMillis = it)) }
            CountStepper("Rounds", block.rounds, 1, 1, 999) { onChange(block.copy(rounds = it)) }
        }
        is TimerMode.Rest ->
            DurationStepper("Duration", block.durationMillis, 15 * SECOND, SECOND, HOUR) { onChange(TimerMode.Rest(it)) }
        is TimerMode.Mix -> Unit
    }
}

@Composable
private fun DurationStepper(label: String, millis: Long, step: Long, min: Long, max: Long, onChange: (Long) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    Stepper(label, formatClock(millis), millis, step, min, max, onEdit = { editing = true }, onChange = onChange)
    if (editing) {
        var minutes by remember { mutableStateOf((millis / MINUTE).toString()) }
        var seconds by remember { mutableStateOf((millis / SECOND % 60).toString()) }
        val value = (minutes.toLongOrNull() ?: 0L) * MINUTE + (seconds.toLongOrNull() ?: 0L) * SECOND
        ValueDialog(label, valid = value in min..max, onDismiss = { editing = false }, onConfirm = { onChange(value) }) {
            NumericField("Minutes", minutes, Modifier.weight(1f)) { minutes = it }
            NumericField("Seconds", seconds, Modifier.weight(1f)) { seconds = it }
        }
    }
}

@Composable
private fun CountStepper(label: String, count: Int, step: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    Stepper(
        label, count.toString(), count.toLong(), step.toLong(), min.toLong(), max.toLong(),
        onEdit = { editing = true },
        onChange = { onChange(it.toInt()) },
    )
    if (editing) {
        var text by remember { mutableStateOf(count.toString()) }
        val value = text.toIntOrNull()
        ValueDialog(
            label,
            valid = value != null && value in min..max,
            onDismiss = { editing = false },
            onConfirm = { value?.let(onChange) },
        ) {
            NumericField("$min to $max", text, Modifier.weight(1f)) { text = it }
        }
    }
}

/** Large +/- buttons for quick changes; tapping the value itself allows typing an exact one. */
@Composable
private fun Stepper(
    label: String,
    text: String,
    value: Long,
    step: Long,
    min: Long,
    max: Long,
    onEdit: () -> Unit,
    onChange: (Long) -> Unit,
) {
    Tile(shape = MaterialTheme.shapes.extraLarge) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            StepButton(Icons.Default.Remove, "Decrease $label", enabled = value > min) {
                onChange(steppedValue(value, step, up = false, min, max))
            }
            Column(
                Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                    .clickable(onClickLabel = "Type $label", onClick = onEdit).padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(text, style = MaterialTheme.typography.headlineLarge)
            }
            StepButton(Icons.Default.Add, "Increase $label", enabled = value < max) {
                onChange(steppedValue(value, step, up = true, min, max))
            }
        }
    }
}

/** Steps once per tap and keeps stepping while held. */
@Composable
private fun StepButton(icon: ImageVector, description: String, enabled: Boolean, onStep: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val currentOnStep by rememberUpdatedState(onStep)
    var repeated by remember { mutableStateOf(false) }
    LaunchedEffect(pressed, enabled) {
        repeated = false
        if (!pressed || !enabled) return@LaunchedEffect
        delay(450)
        while (true) {
            repeated = true
            currentOnStep()
            delay(100)
        }
    }
    FilledTonalIconButton(
        // Releasing a held button also counts as a click, which must not add one more step.
        onClick = { if (!repeated) currentOnStep() },
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = Modifier.size(64.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        Icon(icon, description, Modifier.size(28.dp))
    }
}

/** Moves to the next multiple of [step], so an odd typed value returns to round numbers. */
internal fun steppedValue(value: Long, step: Long, up: Boolean, min: Long, max: Long): Long {
    val next = if (up) (value / step + 1) * step else (value - 1).coerceAtLeast(0L) / step * step
    return next.coerceIn(min, max)
}

@Composable
private fun ValueDialog(
    title: String,
    valid: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    fields: @Composable RowScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Row(horizontalArrangement = Arrangement.spacedBy(12.dp), content = fields) },
        confirmButton = { Button(onClick = { onConfirm(); onDismiss() }, enabled = valid) { Text("Set") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun NumericField(label: String, text: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = text,
        onValueChange = { if (it.all(Char::isDigit) && it.length <= 5) onChange(it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun Toggle(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChecked(!checked) }.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primaryContainer,
            ),
        )
    }
}

internal fun PresetMode.label() = when (this) {
    PresetMode.FOR_TIME -> "For Time"
    PresetMode.AMRAP -> "AMRAP"
    PresetMode.EVERY_X_MINUTES -> "EMOM"
    PresetMode.INTERVALS -> "Intervals"
    PresetMode.MIX -> "Mix"
}

private const val SECOND = 1_000L
private const val MINUTE = 60 * SECOND
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR

private val NEW_BLOCKS = listOf(
    "Rest" to TimerMode.Rest(MINUTE),
    "AMRAP" to TimerMode.Amrap(5 * MINUTE),
    "EMOM" to TimerMode.EveryXMinutes(MINUTE, 5),
    "Intervals" to TimerMode.Intervals(20 * SECOND, 10 * SECOND, 8),
    "For Time" to TimerMode.ForTime(),
)
