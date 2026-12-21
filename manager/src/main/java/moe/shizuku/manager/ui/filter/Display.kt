package moe.shizuku.manager.ui.filter

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.component.ChoiceRow
import moe.shizuku.manager.ui.component.ExpressiveSwitch
import moe.shizuku.manager.ui.component.PillButtonQuiet
import moe.shizuku.manager.ui.component.TooltipPlacement
import moe.shizuku.manager.ui.component.WithTooltip

/** The top bar's Display: how the list is ordered, and in [content] the rest, such as keeping rows in place. */
@Composable
fun <T> DisplayButton(
    orders: List<T>,
    order: T,
    orderLabel: @Composable (T) -> String,
    onOrderChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    var open by remember { mutableStateOf(false) }
    val displayLabel = stringResource(R.string.tab_display)
    WithTooltip(label = displayLabel, modifier = modifier, placement = TooltipPlacement.Below) {
        IconButton(onClick = { open = true }, enabled = enabled) {
            Icon(Icons.Outlined.Tune, contentDescription = displayLabel)
        }
    }
    if (open) {
        DisplaySheet(orders, order, orderLabel, onOrderChange, onDismiss = { open = false }, content = content)
    }
}

/** A sheet rather than a menu, so it never opens over the controls it configures. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> DisplaySheet(
    orders: List<T>,
    order: T,
    orderLabel: @Composable (T) -> String,
    onOrderChange: (T) -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        SheetHeader(title = stringResource(R.string.tab_display), onBack = null)
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                stringResource(R.string.sort),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp),
            )
            orders.forEach { option ->
                ChoiceRow(selected = option == order, label = orderLabel(option), onClick = { onOrderChange(option) })
            }
            content()
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/** A setting of the list's display that is on or off, as a real switch. */
@Composable
fun DisplaySwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        ExpressiveSwitch(checked = checked, onCheckedChange = null)
    }
}

/** Something done to the whole list's display at once, such as clearing its pins. */
@Composable
fun DisplayAction(label: String, onClick: () -> Unit) {
    PillButtonQuiet(onClick = onClick, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(label)
    }
}
