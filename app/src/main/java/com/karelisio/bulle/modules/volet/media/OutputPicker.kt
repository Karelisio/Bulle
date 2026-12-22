package com.karelisio.bulle.modules.volet.media

import androidx.compose.ui.graphics.Color
import com.karelisio.bulle.ui.glass.LocalGlass
import com.karelisio.bulle.ui.glass.glassBackground
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.karelisio.bulle.R
import kotlinx.coroutines.launch

/**
 * Sélecteur de sortie intégré au Volet (Material You) : appareils connectés, l'actuel coché ;
 * « Autres appareils… » ouvre le sélecteur du système (Cast, appairage).
 */
@Composable
fun OutputPicker(
    current: AudioOutput,
    cornerRadius: Dp,
    onOther: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val devices = remember(current) { AudioRoutes.devices(context) }
    var busy by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(shape)
            .glassBackground(scheme.surfaceContainerHigh, shape)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        devices.forEach { device ->
            val selected = AudioRoutes.matches(device, current)
            val label = device.name ?: outputLabel(AudioOutput(device.kind, null))
            PickerRow(
                icon = kindIcon(device.kind),
                label = label,
                selected = selected,
                enabled = !busy,
            ) {
                if (selected) {
                    onDone()
                    return@PickerRow
                }
                view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                busy = true
                scope.launch {
                    val ok = AudioRoutes.select(context, device)
                    busy = false
                    if (ok) onDone() else onOther()
                }
            }
        }
        PickerRow(icon = Icons.Rounded.Cast, label = stringResource(R.string.volet_media_output_other), selected = null, enabled = true, onClick = onOther)
    }
}

@Composable
private fun PickerRow(icon: ImageVector, label: String, selected: Boolean?, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val on = selected == true
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (on) scheme.primaryContainer else if (LocalGlass.current != null) Color.Transparent else scheme.surfaceContainerHigh)
            .clickable(enabled = enabled, role = if (selected != null) Role.RadioButton else Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tint = if (on) scheme.onPrimaryContainer else scheme.onSurfaceVariant
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (on) scheme.onPrimaryContainer else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected != null) {
            RadioButton(
                selected = on,
                onClick = null,
                colors = RadioButtonDefaults.colors(selectedColor = scheme.primary, unselectedColor = scheme.outline),
            )
        }
    }
}

private fun kindIcon(kind: OutputKind): ImageVector = when (kind) {
    OutputKind.PHONE -> Icons.Rounded.PhoneAndroid
    OutputKind.HEADPHONES -> Icons.Rounded.Headphones
    OutputKind.BLUETOOTH -> Icons.Rounded.Bluetooth
    OutputKind.USB -> Icons.Rounded.Usb
    OutputKind.TV -> Icons.Rounded.Tv
    OutputKind.CAST -> Icons.Rounded.Cast
}
