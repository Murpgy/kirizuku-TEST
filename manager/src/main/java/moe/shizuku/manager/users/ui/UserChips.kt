package moe.shizuku.manager.users.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import moe.shizuku.manager.R
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.ui.component.AppFilterChip
import moe.shizuku.manager.ui.component.FilterRow
import moe.shizuku.manager.users.AppUser
import moe.shizuku.manager.users.UserFilter
import moe.shizuku.manager.users.UserId

/** All, then one chip per user; nothing on a device with one user, so its lists look as they always did. */
@Composable
fun UserChips(
    users: List<AppUser>,
    counts: Map<UserId, Int>,
    filter: UserFilter,
    onFilterChange: (UserFilter) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (users.size < 2) return
    FilterRow(modifier.horizontalScroll(rememberScrollState())) {
        AppFilterChip(
            label = stringResource(R.string.all),
            count = counts.values.sum(),
            selected = filter == UserFilter.All,
            fill = false,
            enabled = enabled,
            onClick = { onFilterChange(UserFilter.All) },
        )
        users.forEach { user ->
            AppFilterChip(
                label = chipLabel(user),
                count = counts[user.id] ?: 0,
                selected = filter == UserFilter.Only(user.id),
                fill = false,
                enabled = enabled,
                onClick = { onFilterChange(UserFilter.Only(user.id)) },
            )
        }
    }
}

@Composable
private fun chipLabel(user: AppUser): String {
    val name = userName(user.id, user.name)
    return when (user.state) {
        RUNNING -> name
        PAUSED -> stringResource(R.string.user_chip_paused, name)
        STOPPED -> stringResource(R.string.user_chip_stopped, name)
    }
}

/** Per list, prefixed so the keys cannot collide with another setting. */
object UserFilterPreferences {

    private const val PREFIX = "labs_user_filter_"

    fun filter(key: String): UserFilter =
        UserFilter.parse(ShizukuSettings.getPreferences().getString(PREFIX + key, null))

    fun setFilter(key: String, filter: UserFilter) {
        ShizukuSettings.getPreferences().edit { putString(PREFIX + key, filter.stored()) }
    }
}

/** The choice is kept as made: a user missing today shows every user, and the choice holds if they come back. */
@Stable
class UserFilterState internal constructor(private val key: String, initial: UserFilter) {
    private var chosen by mutableStateOf(initial)

    fun within(present: Set<UserId>): UserFilter = chosen.within(present)

    fun choose(filter: UserFilter) {
        chosen = filter
        UserFilterPreferences.setFilter(key, filter)
    }
}

@Composable
fun rememberUserFilter(listKey: String): UserFilterState =
    remember(listKey) { UserFilterState(listKey, UserFilterPreferences.filter(listKey)) }
