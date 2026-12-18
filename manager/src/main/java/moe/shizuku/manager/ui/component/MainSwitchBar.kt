package moe.shizuku.manager.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import moe.shizuku.manager.ui.theme.LocalWatch

/**
 * A page's master on/off, as Android's Settings draws it (SettingsLib's `MainSwitchBar`): a filled, rounded bar under
 * the top bar, tinted while on, toggled by a tap anywhere on it. The proportions are SettingsLib's: a 72dp bar with
 * 28dp corners and 20dp side padding, 16dp in from the page's sides, and a 20sp title. A watch gets a lower bar.
 */
@Composable
fun MainSwitchBar(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val watch = LocalWatch.current
    val colors = MaterialTheme.colorScheme
    val container by
        animateColorAsState(
            if (checked) colors.primaryContainer else colors.surfaceContainerHighest,
            label = "mainSwitchContainer",
        )
    val content = if (checked) colors.onPrimaryContainer else colors.onSurface
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (watch) 4.dp else 8.dp)
                .heightIn(min = if (watch) BarHeightWatch else BarHeight)
                .clip(BarShape)
                .background(container)
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(horizontal = if (watch) 16.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            modifier = Modifier.weight(1f).padding(end = 16.dp).alpha(if (enabled) 1f else DISABLED_ALPHA),
            style =
                if (watch) MaterialTheme.typography.titleSmall
                else MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // The bar is the control; the switch only shows its state.
        ExpressiveSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Android's disabledAlpha, which SettingsLib applies to the title of a disabled bar. */
private const val DISABLED_ALPHA = 0.38f
private val BarHeight = 72.dp
private val BarHeightWatch = 52.dp
private val BarShape = RoundedCornerShape(28.dp)
