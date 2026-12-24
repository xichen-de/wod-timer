package dev.xichen.wodtimer.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.xichen.wodtimer.preset.Preset
import dev.xichen.wodtimer.preset.PresetMode
import dev.xichen.wodtimer.timer.formatClock
import dev.xichen.wodtimer.timer.roundCount
import dev.xichen.wodtimer.timer.summary
import java.time.LocalDate

@Composable
fun HomeScreen(viewModel: AppViewModel, onStart: () -> Unit) {
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    // Read once per visit: these only change while another screen is open.
    val lastUsed = remember { PresetMode.entries.associateWith(viewModel::lastUsed) }
    val lastStarted = remember { viewModel.lastStarted() }
    var presetMenuOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Preset?>(null) }
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.backupPresets(uri) }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.restorePresets(uri) }

    LaunchedEffect(message) {
        message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.messageShown()
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Workout", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { presetMenuOpen = true }) {
                        Icon(Icons.Default.MoreHoriz, "Manage presets")
                    }
                    DropdownMenu(
                        expanded = presetMenuOpen,
                        onDismissRequest = { presetMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Back up presets") },
                            leadingIcon = { Icon(Icons.Default.FileUpload, null) },
                            enabled = presets.isNotEmpty(),
                            onClick = {
                                presetMenuOpen = false
                                backupLauncher.launch("wod-timer-presets-${LocalDate.now()}.json")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Restore presets") },
                            leadingIcon = { Icon(Icons.Default.FileDownload, null) },
                            onClick = {
                                presetMenuOpen = false
                                restoreLauncher.launch(arrayOf("application/json", "text/json", "text/plain"))
                            },
                        )
                    }
                }
            }
        }
        if (lastStarted != null) {
            item {
                AgainCard(lastStarted) {
                    viewModel.launch(lastStarted)
                    onStart()
                }
            }
        }
        item {
            val card: @Composable (PresetMode, Modifier) -> Unit = { mode, modifier ->
                ModeCard(mode, lastUsed.getValue(mode).shortSummary(), modifier) { viewModel.configure(mode) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    card(PresetMode.FOR_TIME, Modifier.weight(1f))
                    card(PresetMode.AMRAP, Modifier.weight(1f))
                }
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    card(PresetMode.EVERY_X_MINUTES, Modifier.weight(1f))
                    card(PresetMode.INTERVALS, Modifier.weight(1f))
                }
                MixCard(lastUsed.getValue(PresetMode.MIX).shortSummary()) { viewModel.configure(PresetMode.MIX) }
            }
        }
        if (presets.isNotEmpty()) {
            item {
                Text("Saved", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
            }
        }
        itemsIndexed(presets, key = { _, preset -> preset.id }) { index, preset ->
            PresetCard(
                preset = preset,
                canMoveUp = index > 0,
                canMoveDown = index < presets.lastIndex,
                onLaunch = { viewModel.launch(preset) },
                onEdit = { viewModel.edit(preset) },
                onDuplicate = { viewModel.duplicate(preset) },
                onDelete = { pendingDelete = preset },
                onMove = { viewModel.move(preset, it) },
            )
        }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
    }

    pendingDelete?.let { preset ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete ${preset.name}?") },
            text = { Text("This preset will be permanently removed.") },
            confirmButton = {
                Button(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDelete = null; viewModel.delete(preset) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
            },
        )
    }
}

/** Repeats the last workout without a detour through its settings. */
@Composable
private fun AgainCard(preset: Preset, onStart: () -> Unit) {
    Tile(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = "Start again", onClick = onStart)
                .padding(start = 22.dp, top = 18.dp, end = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Again: ${preset.mode.label()}", style = MaterialTheme.typography.labelLarge)
                Text(
                    preset.shortSummary(),
                    style = MaterialTheme.typography.headlineLarge,
                    maxLines = 1,
                    autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = 46.sp),
                )
            }
            Surface(
                Modifier.size(64.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                contentColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayArrow, null, Modifier.size(34.dp)) }
            }
        }
    }
}

@Composable
private fun ModeCard(mode: PresetMode, summary: String, modifier: Modifier, onClick: () -> Unit) {
    Tile(modifier.fillMaxHeight().heightIn(min = 116.dp)) {
        Column(Modifier.clickable(onClick = onClick).padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(mode.icon(), null, Modifier.size(28.dp))
            Column(Modifier.padding(top = 12.dp)) {
                Text(mode.label(), style = MaterialTheme.typography.titleMedium)
                Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun MixCard(summary: String, onClick: () -> Unit) {
    Tile(Modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(PresetMode.MIX.icon(), null, Modifier.size(28.dp))
            Text(PresetMode.MIX.label(), Modifier.weight(1f).padding(horizontal = 14.dp), style = MaterialTheme.typography.titleMedium)
            Text(summary, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun PresetCard(
    preset: Preset,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onLaunch: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Tile(Modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable(onClickLabel = "Open", onClick = onLaunch)
                .heightIn(min = 68.dp).padding(start = 16.dp, top = 12.dp, end = 6.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(preset.mode.icon(), null, Modifier.size(28.dp))
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(preset.name, style = MaterialTheme.typography.titleMedium)
                Text(preset.summary(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreHoriz, "More actions for ${preset.name}")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Edit") },
                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                        onClick = { menuOpen = false; onEdit() },
                    )
                    DropdownMenuItem(
                        text = { Text("Move up") },
                        leadingIcon = { Icon(Icons.Default.KeyboardArrowUp, null) },
                        enabled = canMoveUp,
                        onClick = { menuOpen = false; onMove(-1) },
                    )
                    DropdownMenuItem(
                        text = { Text("Move down") },
                        leadingIcon = { Icon(Icons.Default.KeyboardArrowDown, null) },
                        enabled = canMoveDown,
                        onClick = { menuOpen = false; onMove(1) },
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                        onClick = { menuOpen = false; onDuplicate() },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Default.Delete, null) },
                        onClick = { menuOpen = false; onDelete() },
                    )
                }
            }
        }
    }
}

/** Only the numbers, for places that already name the mode. */
private fun Preset.shortSummary(): String = when (mode) {
    PresetMode.FOR_TIME -> if (forTimeCapEnabled) "${formatClock(durationMillis)} cap" else "No cap"
    PresetMode.AMRAP -> formatClock(durationMillis)
    PresetMode.EVERY_X_MINUTES -> if (intervalMillis == 60_000L) roundCount(rounds) else "${formatClock(intervalMillis)} × $rounds"
    PresetMode.INTERVALS -> "${formatClock(workMillis)} / ${formatClock(restMillis)} × $rounds"
    PresetMode.MIX -> (if (mixBlocks.size == 1) "1 block" else "${mixBlocks.size} blocks") + if (rounds > 1) " × $rounds" else ""
}

private fun Preset.summary(): String = when (mode) {
    PresetMode.FOR_TIME -> if (forTimeCapEnabled) "For Time · ${formatClock(durationMillis)} cap" else "For Time · count up"
    PresetMode.AMRAP -> "AMRAP · ${formatClock(durationMillis)}"
    PresetMode.EVERY_X_MINUTES -> "Every ${formatClock(intervalMillis)} · $rounds rounds"
    PresetMode.INTERVALS -> "${workMillis / 1_000}s work · ${restMillis / 1_000}s rest · $rounds rounds"
    // Non-breaking spaces keep each block in one piece when the line wraps.
    PresetMode.MIX -> mixBlocks.joinToString(" → ") { it.summary().replace(' ', '\u00A0') } + if (rounds > 1) " · $rounds times" else ""
}
