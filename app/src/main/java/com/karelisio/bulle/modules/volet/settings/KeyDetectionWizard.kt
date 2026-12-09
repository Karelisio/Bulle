package com.karelisio.bulle.modules.volet.settings

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.karelisio.bulle.R
import com.karelisio.bulle.modules.volet.qs.DetectableTile
import com.karelisio.bulle.modules.volet.qs.QsTileRegistry
import com.karelisio.bulle.modules.volet.qs.SettingChange
import com.karelisio.bulle.modules.volet.qs.SettingKey
import com.karelisio.bulle.modules.volet.qs.SettingsTable
import com.karelisio.bulle.modules.volet.qs.ShizukuShell
import com.karelisio.bulle.modules.volet.qs.ShizukuStatus
import com.karelisio.bulle.modules.volet.qs.TileKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Rangée des réglages du Volet qui ouvre l'assistant ; désactivée sans Shizuku. */
@Composable
internal fun KeyDetectionEntry() {
    var shizuku by remember { mutableStateOf(ShizukuShell.status()) }
    // Shizuku peut être démarré pendant que l'écran est en arrière-plan.
    LifecycleResumeEffect(Unit) {
        shizuku = ShizukuShell.status()
        onPauseOrDispose {}
    }
    var open by remember { mutableStateOf(false) }
    val enabled = shizuku != ShizukuStatus.UNAVAILABLE
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(enabled = enabled) { open = true }
            .alpha(if (enabled) 1f else 0.5f)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.vset_keys_open), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(if (enabled) R.string.vset_keys_open_desc else R.string.vset_keys_no_shizuku),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (enabled) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
    }
    if (open) KeyDetectionWizard(onDismiss = { open = false })
}

/** Relevé brut des trois tables via Shizuku (null par table en cas d'échec). */
private suspend fun snapshot(context: Context): Map<SettingsTable, String?> {
    if (!ShizukuShell.ensurePermission()) return SettingsTable.entries.associateWith { null }
    return SettingsTable.entries.associateWith { ShizukuShell.run(context, KeyDetection.listCommand(it)) }
}

private fun SettingKey.label() = "${table.shell}/$key"

private fun SettingChange.label() = "${table.shell}/$key"

/** Assistant de détection : feuille modale pilotée par la machine à états [KeyDetection]. */
@Composable
internal fun KeyDetectionWizard(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val tiles = remember { QsTileRegistry.all.filterIsInstance<DetectableTile>() }
    var step by remember { mutableStateOf<KeyDetection>(KeyDetection.ChooseTile) }

    // Relevés : lancés à l'entrée dans l'étape, annulés si la feuille se ferme ; analyse hors du fil principal.
    LaunchedEffect(step) {
        when (val s = step) {
            is KeyDetection.FirstSnapshot -> {
                val outputs = snapshot(context)
                step = withContext(Dispatchers.Default) { s.done(outputs) }
            }
            is KeyDetection.SecondSnapshot -> {
                val outputs = snapshot(context)
                step = withContext(Dispatchers.Default) { s.done(outputs) }
            }
            else -> Unit
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.vset_keys_open), style = MaterialTheme.typography.titleLarge)
            step.tileId?.let { id -> tiles.firstOrNull { it.id == id } }?.let {
                Text(stringResource(it.label), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            }
            AnimatedContent(
                targetState = step,
                contentKey = { it::class },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "keyDetection",
            ) { s ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (s) {
                        KeyDetection.ChooseTile -> ChooseTileStep(tiles) { step = KeyDetection.ChooseTile.pick(it.id) }
                        is KeyDetection.FirstSnapshot, is KeyDetection.SecondSnapshot -> Progress()
                        is KeyDetection.WaitToggle -> WaitToggleStep(
                            onOpen = { tiles.firstOrNull { it.id == s.tileId }?.let { openSettings(context, it) } },
                            onToggled = { step = s.toggled() },
                        )
                        is KeyDetection.Results -> ResultsStep(s, onChoose = { step = s.choose(it) }, onRetry = { step = KeyDetection.FirstSnapshot(s.tileId) })
                        is KeyDetection.ChooseOnValue -> ChooseOnValueStep(s) { activated ->
                            val saved = s.answer(activated)
                            TileKeys.save(context, saved.tileId, saved.key)
                            step = saved
                        }
                        is KeyDetection.Saved -> {
                            Text(stringResource(R.string.vset_keys_saved, s.key.label()), style = MaterialTheme.typography.bodyLarge)
                            Button(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.vset_keys_done)) }
                        }
                        is KeyDetection.Error -> {
                            Text(
                                stringResource(problemText(s.problem)),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Button(onClick = { step = s.retry() }, modifier = Modifier.align(Alignment.End)) {
                                Text(stringResource(R.string.vset_keys_retry))
                            }
                        }
                    }
                    if (s !is KeyDetection.ChooseTile && s !is KeyDetection.Saved) {
                        TextButton(onClick = { step = KeyDetection.ChooseTile }) { Text(stringResource(R.string.vset_keys_other_tile)) }
                    }
                }
            }
        }
    }
}

private fun problemText(problem: KeyDetection.Problem) = when (problem) {
    KeyDetection.Problem.SHIZUKU -> R.string.vset_keys_err_shizuku
    KeyDetection.Problem.NO_CHANGE -> R.string.vset_keys_err_no_change
    KeyDetection.Problem.MISSING_VALUE -> R.string.vset_keys_err_missing
    KeyDetection.Problem.UNSAFE_VALUE -> R.string.vset_keys_err_unsafe
}

/** Page système de la tuile, dans une tâche à part (retour à Bulle par « Récents » ou retour). */
private fun openSettings(context: Context, tile: DetectableTile) {
    val intent = tile.settingsIntent(context) ?: return
    runCatching { context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun ChooseTileStep(tiles: List<DetectableTile>, onPick: (DetectableTile) -> Unit) {
    val context = LocalContext.current
    Text(stringResource(R.string.vset_keys_choose), style = MaterialTheme.typography.bodyMedium)
    tiles.forEach { tile ->
        val detected by remember(tile.id) { TileKeys.flow(context, tile.id) }.collectAsState(TileKeys.get(context, tile.id))
        val keyText = when {
            detected != null -> stringResource(R.string.vset_keys_current, detected!!.label())
            tile.defaultKey != null -> stringResource(R.string.vset_keys_default, tile.defaultKey!!.label())
            else -> stringResource(R.string.vset_keys_none)
        }
        Surface(
            onClick = { onPick(tile) },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(tile.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(tile.label), style = MaterialTheme.typography.bodyLarge)
                    Text(keyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (detected != null) {
                    TextButton(onClick = { TileKeys.clear(context, tile.id) }) { Text(stringResource(R.string.vset_keys_forget)) }
                }
            }
        }
    }
}

@Composable
private fun Progress() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 16.dp)) {
        CircularProgressIndicator(Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Text(stringResource(R.string.vset_keys_snapshot), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun WaitToggleStep(onOpen: () -> Unit, onToggled: () -> Unit) {
    Text(stringResource(R.string.vset_keys_instruction), style = MaterialTheme.typography.bodyLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onOpen) { Text(stringResource(R.string.vset_keys_open_setting)) }
        Button(onClick = onToggled) { Text(stringResource(R.string.vset_keys_toggled)) }
    }
}

@Composable
private fun ChangeCard(change: SettingChange, onClick: (() -> Unit)?) {
    val absent = stringResource(R.string.vset_keys_absent)
    val content: @Composable () -> Unit = {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(change.label(), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.vset_keys_change, change.before ?: absent, change.after ?: absent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    if (onClick != null) {
        Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = color, modifier = Modifier.fillMaxWidth(), content = content)
    } else {
        Surface(shape = MaterialTheme.shapes.large, color = color, modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun ResultsStep(step: KeyDetection.Results, onChoose: (SettingChange) -> Unit, onRetry: () -> Unit) {
    val single = step.candidates.singleOrNull()
    Text(
        stringResource(if (single != null) R.string.vset_keys_one else R.string.vset_keys_many),
        style = MaterialTheme.typography.bodyLarge,
    )
    if (single != null) {
        ChangeCard(single, onClick = null)
    } else {
        step.candidates.forEach { change -> ChangeCard(change) { onChoose(change) } }
    }
    step.rejected?.let {
        Text(stringResource(problemText(it)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.vset_keys_retry)) }
        if (single != null && step.rejected == null) {
            Button(onClick = { onChoose(single) }) { Text(stringResource(R.string.vset_keys_use)) }
        }
    }
}

@Composable
private fun ChooseOnValueStep(step: KeyDetection.ChooseOnValue, onAnswer: (Boolean) -> Unit) {
    ChangeCard(step.change, onClick = null)
    Text(stringResource(R.string.vset_keys_question), style = MaterialTheme.typography.bodyLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), modifier = Modifier.fillMaxWidth()) {
        FilledTonalButton(onClick = { onAnswer(false) }) { Text(stringResource(R.string.vset_keys_no)) }
        Button(onClick = { onAnswer(true) }) { Text(stringResource(R.string.vset_keys_yes)) }
    }
}
