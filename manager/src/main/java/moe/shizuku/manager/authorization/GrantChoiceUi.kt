package moe.shizuku.manager.authorization

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import android.view.ContextThemeWrapper
import android.widget.Toast
import androidx.annotation.StringRes
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.milliseconds
import moe.shizuku.manager.R

private const val DEFAULT_UNTIL_OFFSET_MINUTES = 30L

@StringRes
fun TemporaryGrantPreset.labelRes(): Int =
    when (this) {
        TemporaryGrantPreset.FIVE_MINUTES -> R.string.grant_duration_5_minutes
    }

/** Picks a day, then a time on it; a day is the shortest span, and a lease's maximum the longest. */
fun showGrantUntilPicker(context: Context, onPicked: (GrantLifetime.Timed) -> Unit) {
    val initial = ZonedDateTime.now().plusMinutes(DEFAULT_UNTIL_OFFSET_MINUTES)
    // The framework pickers inflate platform dialog layouts whose button bar needs attributes the app's theme lacks.
    val themed = ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
    DatePickerDialog(
            themed,
            { _, year, month, dayOfMonth ->
                showTimePicker(themed, LocalDate.of(year, month + 1, dayOfMonth), initial, onPicked)
            },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth,
        )
        .apply {
            val nowMs = System.currentTimeMillis()
            datePicker.minDate = nowMs
            datePicker.maxDate = nowMs + MAX_TEMPORARY_GRANT_DURATION.inWholeMilliseconds
            window?.enableOverlayProtection()
        }
        .show()
}

private fun showTimePicker(
    context: Context,
    date: LocalDate,
    initial: ZonedDateTime,
    onPicked: (GrantLifetime.Timed) -> Unit,
) {
    TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                val nowMs = System.currentTimeMillis()
                val expiryMs = expiryAt(nowMs, date, hourOfDay, minute)
                if (expiryMs == null) {
                    Toast.makeText(context, R.string.grant_until_passed, Toast.LENGTH_LONG).show()
                } else {
                    val left = (expiryMs - nowMs).milliseconds
                    onPicked(GrantLifetime.Timed(minOf(left, MAX_TEMPORARY_GRANT_DURATION)))
                }
            },
            initial.hour,
            initial.minute,
            DateFormat.is24HourFormat(context),
        )
        .apply { window?.enableOverlayProtection() }
        .show()
}
