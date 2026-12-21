package moe.shizuku.manager.ui.filter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.component.TooltipPlacement
import moe.shizuku.manager.ui.component.WithTooltip
import moe.shizuku.manager.ui.theme.LocalWatch

/** The top bar's Filter: opens the sheet, and says how many clauses hold. Nothing when the list has no fields. */
@Composable
fun FilterButton(filter: ListFilterState<*>, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (filter.fields.all.isEmpty()) return
    val active = filter.value.clauses.size
    val filterLabel = stringResource(R.string.filter)
    WithTooltip(label = filterLabel, modifier = modifier, placement = TooltipPlacement.Below) {
        IconButton(onClick = filter::open, enabled = enabled) {
            BadgedBox(badge = { if (active > 0) Badge { Text(active.toString()) } }) {
                Icon(
                    Icons.Filled.FilterList,
                    contentDescription = filterLabel,
                    tint = if (active > 0) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
        }
    }
}

/**
 * One row under the top bar while anything is filtered, each clause read as a sentence: tapping one opens the sheet at
 * its field, its cross removes it. A watch has no room for the row; its Filter button carries the count.
 */
@Composable
fun FilterPills(filter: ListFilterState<*>, modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (filter.value.clauses.isEmpty() || LocalWatch.current) return
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        filter.value.clauses.forEach { (id, clause) ->
            val field = filter.fields[id] ?: return@forEach
            InputChip(
                selected = true,
                enabled = enabled,
                onClick = { filter.page = FilterPage.Values(id) },
                label = { Text(clauseSentence(field, clause), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.filter_remove),
                        modifier =
                            Modifier.size(InputChipDefaults.IconSize).clickable(enabled = enabled) {
                                filter.set(filter.value.without(id))
                            },
                    )
                },
            )
        }
    }
}
