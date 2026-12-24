package moe.shizuku.manager.ui.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import moe.shizuku.manager.R

/** Pin/unpin toggle placed to the left of an app icon. */
@Composable
fun PinAppButton(pinned: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(if (pinned) R.string.unpin_app else R.string.pin_app)
    WithTooltip(label = label, modifier = modifier) {
        IconButton(onClick = onClick) {
            Icon(
                Icons.Outlined.PushPin,
                contentDescription = label,
                tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
