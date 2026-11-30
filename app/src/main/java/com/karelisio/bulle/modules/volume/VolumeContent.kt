package com.karelisio.bulle.modules.volume

import androidx.compose.material.icons.rounded.Tune
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RingVolume
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karelisio.bulle.R
import com.karelisio.bulle.core.a11y.IslandSpeech
import com.karelisio.bulle.core.island.IslandAccessibilityAction
import com.karelisio.bulle.core.island.IslandContent
import com.karelisio.bulle.core.island.IslandHost
import com.karelisio.bulle.core.island.Priority
import com.karelisio.bulle.modules.volet.media.MediaOutput
import com.karelisio.bulle.modules.volet.media.OutputKind
import com.karelisio.bulle.modules.volume.ui.VolumeMixerList
import com.karelisio.bulle.ui.components.rememberReduceMotion

/** Curseur de volume de l'île (alerte ponctuelle, prolongée à chaque appui). */
data class VolumeContent(
    val overlay: VolumeOverlay,
    /** Durée réglée (vue compacte) ; le délai effectif dépend du geste et de la vue étendue. */
    val baseTimeoutMs: Long,
) : IslandContent() {
    override val timeoutMs: Long? = VolumeLogic.timeoutFor(baseTimeoutMs, overlay.holding, overlay.expanded)
    override val key = KEY

    override fun describe(res: IslandSpeech.Res): String =
        IslandSpeech.volume(res, null, (overlay.fraction * 100).toInt(), overlay.muted)
    override val moduleId = VolumeModule.ID
    override val priority = Priority.ALERT
    override val postedAt: Long = overlay.shownAt
    override val canBeSecondary: Boolean = false
    override val accent: Color = Color(0xFF8AB4FF)
    override val compactSlotWidth: Dp = 72.dp
    override val landscapeLevel: Float = if (overlay.muted) 0f else overlay.fraction

    @Composable
    override fun Leading() {
        Icon(iconOf(overlay), contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
    }

    @Composable
    override fun Trailing() {
        VolumeBar(overlay.fraction, accent, Modifier.width(56.dp).height(6.dp))
    }

    @Composable
    override fun Minimal() = Leading()

    @Composable
    override fun Expanded(host: IslandHost) {
        val context = host.context
        // Vue étendue ouverte : délai plus long (compté depuis la dernière interaction).
        DisposableEffect(Unit) {
            VolumeKeys.setExpanded(true)
            onDispose { VolumeKeys.setExpanded(false) }
        }
        // Sortie courante, suivie en direct (casque branché, enceinte connectée…).
        val output by remember(context) { MediaOutput.observe(context) }.collectAsState(remember { MediaOutput.current(context) })
        // Sélecteur de sortie intégré (Shizuku) : liste dans la bulle au lieu du dialogue système.
        var picker by remember { mutableStateOf(false) }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(R.string.volume_sources_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                // Panneau de volume du système (MagicOS : volume par appli), que l'interception masque.
                FilledTonalIconButton(onClick = { VolumeKeys.showSystemPanel(context, overlay.stream, host::collapse) }) {
                    Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.volume_system_panel))
                }
                Spacer(Modifier.width(6.dp))
                com.karelisio.bulle.modules.volet.media.OutputButton(
                    icon = outputIcon(output.kind),
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = {
                        if (com.karelisio.bulle.modules.volet.media.AudioRoutes.available()) {
                            VolumeKeys.keepAlive(force = true)
                            picker = !picker
                        } else {
                            VolumeKeys.openOutputSwitcher(context, host::collapse)
                        }
                    },
                    onLongClick = { com.karelisio.bulle.modules.volet.media.openBluetoothSettings(context, host::collapse) },
                )
            }
            // Nom de la sortie audio courante (« Casque Sony… », « Téléphone »).
            Text(
                com.karelisio.bulle.modules.volet.media.outputLabel(output),
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.End),
            )
            androidx.compose.animation.AnimatedVisibility(picker) {
                com.karelisio.bulle.modules.volet.media.OutputPicker(
                    current = output,
                    cornerRadius = 24.dp,
                    onOther = { picker = false; VolumeKeys.openOutputSwitcher(context, host::collapse) },
                    onDone = { picker = false; VolumeKeys.keepAlive(force = true) },
                )
            }
            // Toutes les sources ; la ligne du flux des touches est mise en évidence.
            VolumeMixerList(
                context = context,
                keyStream = overlay.stream,
                keyTick = overlay,
                accent = accent,
                onBlockedClick = { VolumeMixer.openDndAccess(context, host::collapse) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    /** Toucher sur la vue étendue hors commandes : on garde le curseur ouvert. */
    override fun onExpandedTap(host: IslandHost): Boolean {
        VolumeKeys.keepAlive(force = true)
        return true
    }

    companion object {
        const val KEY = "volume:slider"

        fun labelOf(stream: VolumeStream): Int = when (stream) {
            VolumeStream.MEDIA -> R.string.volume_stream_media
            VolumeStream.RING -> R.string.volume_stream_ring
            VolumeStream.NOTIFICATION -> R.string.volume_stream_notification
            VolumeStream.ALARM -> R.string.volume_stream_alarm
            VolumeStream.CALL -> R.string.volume_stream_call
            VolumeStream.ACCESSIBILITY -> R.string.volume_stream_accessibility
        }

        fun streamIcon(stream: VolumeStream): ImageVector = when (stream) {
            VolumeStream.MEDIA -> Icons.Rounded.MusicNote
            VolumeStream.RING -> Icons.Rounded.RingVolume
            VolumeStream.NOTIFICATION -> Icons.Rounded.Notifications
            VolumeStream.ALARM -> Icons.Rounded.Alarm
            VolumeStream.CALL -> Icons.Rounded.Call
            VolumeStream.ACCESSIBILITY -> Icons.Rounded.AccessibilityNew
        }

        fun iconOf(o: VolumeOverlay): ImageVector =
            if (o.muted || o.level <= o.min) Icons.AutoMirrored.Rounded.VolumeOff else streamIcon(o.stream)

        fun outputIcon(kind: OutputKind): ImageVector = when (kind) {
            OutputKind.PHONE -> Icons.Rounded.PhoneAndroid
            OutputKind.HEADPHONES -> Icons.Rounded.Headphones
            OutputKind.BLUETOOTH -> Icons.Rounded.Bluetooth
            OutputKind.USB -> Icons.Rounded.Usb
            OutputKind.TV -> Icons.Rounded.Tv
            OutputKind.CAST -> Icons.Rounded.Cast
        }
    }
}

/** Jauge compacte : remplissage au ressort, valeur animée lue seulement au dessin. */
@Composable
fun VolumeBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val reduceMotion = rememberReduceMotion()
    val fill = remember { Animatable(fraction) }
    LaunchedEffect(fraction, reduceMotion) {
        fill.animateTo(fraction, if (reduceMotion) snap() else spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium))
    }
    Box(
        modifier.drawBehind {
            val r = CornerRadius(size.height / 2)
            drawRoundRect(color.copy(alpha = 0.25f), cornerRadius = r)
            val w = size.width * fill.value.coerceIn(0f, 1f)
            if (w > 0f) drawRoundRect(color, size = Size(w.coerceAtLeast(size.height), size.height), cornerRadius = r)
        },
    )
}
