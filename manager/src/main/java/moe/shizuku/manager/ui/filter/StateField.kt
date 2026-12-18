package moe.shizuku.manager.ui.filter

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import moe.shizuku.manager.R

val STATE_FIELD = FieldId("state")

/** Which side of a list's one switch a row is on: blocked or allowed, granted or revoked, forced or not. */
enum class Switched {
    OFF,
    ON,
}

private val SWITCHED_FORM = StoredForm.of(Switched.entries)

/** The State field of a list with one switch per row, worded as that list words its two sides. */
fun <R> stateField(@StringRes offLabel: Int, @StringRes onLabel: Int, isOn: (R) -> Boolean): FilterField<R, Switched> =
    FilterField(
        id = STATE_FIELD,
        label = R.string.activities_detail_state,
        facet = { setOf(if (isOn(it)) Switched.ON else Switched.OFF) },
        stored = SWITCHED_FORM,
        valueLabel = {
            stringResource(
                when (it) {
                    OFF -> offLabel
                    ON -> onLabel
                }
            )
        },
        known = Switched.entries,
    )

/** Whether only the rows on one [side] are shown, so an empty list can say that none are. */
fun ListFilter.showsOnly(side: Switched): Boolean = clauses[STATE_FIELD] == Clause(IS, setOf(SWITCHED_FORM.write(side)))
