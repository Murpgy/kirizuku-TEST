package moe.shizuku.manager.ui.filter

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.component.BackButton
import moe.shizuku.manager.ui.component.PillButtonQuiet

/** Open while [ListFilterState.page] is set: the list's fields, or one field's values with their counts over [rows]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <R> FilterSheet(filter: ListFilterState<R>, rows: List<R>) {
    val page = filter.page ?: return
    ModalBottomSheet(onDismissRequest = { filter.page = null }) {
        val field =
            when (page) {
                Fields -> null
                is Values -> filter.fields[page.field]
            }
        if (field == null) FieldsPage(filter) else ValuesPage(filter, field, rows)
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
internal fun <R> ColumnScope.FieldsPage(filter: ListFilterState<R>) {
    SheetHeader(title = stringResource(R.string.filter), onBack = null) {
        if (filter.value.clauses.isNotEmpty()) {
            PillButtonQuiet(onClick = { filter.set(ListFilter.None) }) { Text(stringResource(R.string.clear)) }
        }
    }
    filter.fields.all.forEach { field ->
        val clause = filter.value.clauses[field.id]
        ListItem(
            modifier = Modifier.clickable { filter.page = FilterPage.Values(field.id) },
            content = { Text(stringResource(field.label)) },
            supportingContent =
                clause?.let { { Text(clauseText(field, it), maxLines = 1, overflow = TextOverflow.Ellipsis) } },
            trailingContent = { Icon(Icons.Filled.ChevronRight, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <R, V : Any> ColumnScope.ValuesPage(filter: ListFilterState<R>, field: FilterField<R, V>, rows: List<R>) {
    val clause = filter.value.clauses[field.id]
    // Chosen before any value is: the clause the first tick makes takes it.
    var pending by remember(field.id) { mutableStateOf(Operator.IS) }
    val operator = clause?.operator ?: pending

    SheetHeader(
        title = stringResource(field.label),
        onBack = if (filter.fields.all.size > 1) ({ filter.page = FilterPage.Fields }) else null,
    ) {
        if (clause != null) {
            PillButtonQuiet(onClick = { filter.set(filter.value.without(field.id)) }) {
                Text(stringResource(R.string.clear))
            }
        }
    }

    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Operator.entries.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == operator,
                onClick = {
                    if (clause == null) pending = option else filter.set(filter.value.withOperator(field.id, option))
                },
                shape = SegmentedButtonDefaults.itemShape(index, Operator.entries.size),
            ) {
                Text(operatorText(option, valueCount = 1))
            }
        }
    }

    LazyColumn {
        items(filter.value.options(field, rows, filter.fields), key = { it.key }) { option ->
            val checked = clause?.values?.contains(option.key) == true
            ListItem(
                modifier =
                    Modifier.toggleable(value = checked, role = Role.Checkbox) {
                        filter.set(filter.value.toggled(field.id, option.key, operator))
                    },
                leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                content = { Text(field.valueLabel(option.value)) },
                trailingContent = {
                    Text(
                        option.count.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

/** A sheet's title row: the way back when there is one, and in [content] the sheet's own action at the end. */
@Composable
internal fun SheetHeader(title: String, onBack: (() -> Unit)?, content: @Composable RowScope.() -> Unit = {}) {
    Row(
        // ListItem's own inset, so the title lines up with the rows below it.
        modifier = Modifier.fillMaxWidth().padding(start = if (onBack == null) 16.dp else 8.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        onBack?.let { BackButton(onClick = it) }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        content()
    }
}

/** "is", "is either of" or "is not", as Linear words them. */
@Composable
internal fun operatorText(operator: Operator, valueCount: Int): String =
    stringResource(
        when (operator) {
            IS -> if (valueCount > 1) R.string.filter_is_either_of else R.string.filter_is
            IS_NOT -> R.string.filter_is_not
        }
    )

/** The clause as words after the field's name: "is not System". */
@Composable
internal fun clauseText(field: FilterField<*, *>, clause: Clause): String =
    stringResource(
        R.string.filter_phrase,
        operatorText(clause.operator, clause.values.size),
        clause.values.map { field.labelOf(it) }.joinToString(stringResource(R.string.filter_value_separator)),
    )

/** The whole clause, field first: "Kind is not System". */
@Composable
internal fun clauseSentence(field: FilterField<*, *>, clause: Clause): String =
    stringResource(R.string.filter_phrase, stringResource(field.label), clauseText(field, clause))
