package dev.xichen.wodtimer.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.xichen.wodtimer.preset.Preset
import dev.xichen.wodtimer.preset.PresetMode
import dev.xichen.wodtimer.timer.formatClock
import dev.xichen.wodtimer.timer.summary
import java.time.LocalDate

@Composable
fun HomeScreen(viewModel: AppViewModel) {
    val presets by viewModel.presets.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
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
                .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surface)))
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, top = 26.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("WOD Timer", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { presetMenuOpen = true }) {
                        Icon(Icons.Default.MoreVert, "Manage presets")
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
        item { SectionTitle("Quick start") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickCard("For time", "Count up", Icons.Default.Timer, Modifier.weight(1f)) {
                        viewModel.configure(PresetMode.FOR_TIME)
                    }
                    QuickCard("AMRAP", "Beat the clock", Icons.Default.Bolt, Modifier.weight(1f)) {
                        viewModel.configure(PresetMode.AMRAP)
                    }
                }
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickCard("EMOM / Every X", "Repeat rounds", Icons.Default.Repeat, Modifier.weight(1f)) {
                        viewModel.configure(PresetMode.EVERY_X_MINUTES)
                    }
                    QuickCard("Intervals", "Work + rest", Icons.Default.Whatshot, Modifier.weight(1f)) {
                        viewModel.configure(PresetMode.INTERVALS)
                    }
                }
                QuickCard("Mix", "Combine blocks into one workout", Icons.Default.Layers, Modifier.fillMaxWidth()) {
                    viewModel.configure(PresetMode.MIX)
                }
            }
        }
        if (presets.isNotEmpty()) {
            item {
                // Multiple children of a lazy item overlap, so space the title with padding instead of a Spacer.
                SectionTitle("My presets", Modifier.padding(top = 12.dp), count = presets.size.toString())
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

@Composable
private fun SectionTitle(title: String, modifier: Modifier = Modifier, count: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (count != null) {
            Surface(modifier = Modifier.padding(start = 9.dp), color = MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape) {
                Text(count, Modifier.padding(horizontal = 9.dp, vertical = 3.dp), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun QuickCard(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.fillMaxHeight().heightIn(min = 132.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Surface(modifier = Modifier.size(42.dp), shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = .14f)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, null, Modifier.size(23.dp), tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.padding(top = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(modifier = Modifier.size(40.dp), shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.secondary.copy(alpha = .13f)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(preset.mode.icon(), null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.secondary)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(preset.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(preset.summary(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.MoreVert, "More preset actions")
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
            Spacer(Modifier.width(6.dp))
            Surface(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onLaunch),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Open ${preset.name}", Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

private fun PresetMode.icon(): ImageVector = when (this) {
    PresetMode.FOR_TIME -> Icons.Default.Timer
    PresetMode.AMRAP -> Icons.Default.Bolt
    PresetMode.EVERY_X_MINUTES -> Icons.Default.Repeat
    PresetMode.INTERVALS -> Icons.Default.Whatshot
    PresetMode.MIX -> Icons.Default.Layers
}

private fun Preset.summary(): String = when (mode) {
    PresetMode.FOR_TIME -> if (forTimeCapEnabled) "For Time · ${formatClock(durationMillis)} cap" else "For Time · count up"
    PresetMode.AMRAP -> "AMRAP · ${formatClock(durationMillis)}"
    PresetMode.EVERY_X_MINUTES -> "Every ${formatClock(intervalMillis)} · $rounds rounds"
    PresetMode.INTERVALS -> "${workMillis / 1_000}s work · ${restMillis / 1_000}s rest · $rounds rounds"
    PresetMode.MIX -> mixBlocks.joinToString(" → ") { it.summary() } + if (rounds > 1) " · $rounds times" else ""
}
