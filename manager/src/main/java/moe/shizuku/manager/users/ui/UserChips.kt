package moe.shizuku.manager.users.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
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
import moe.shizuku.manager.users.UserState
import moe.shizuku.manager.users.Users
import moe.shizuku.manager.users.unreadUser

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
fun UserChips(choice: UserChoice, modifier: Modifier = Modifier, enabled: Boolean = true) =
    UserChips(choice.users, choice.counts, choice.filter, choice.choose, modifier, enabled)

@Composable
private fun chipLabel(user: AppUser): String {
    val name = userName(user.id, user.name)
    return notRunningText(user.state, name, R.string.user_chip_paused, R.string.user_chip_stopped) ?: name
}

/** What a list says of a user that is not running, given the user's [name]; null for a running one. */
@Composable
fun notRunningText(state: UserState, name: String, @StringRes paused: Int, @StringRes stopped: Int): String? =
    when (state) {
        RUNNING -> null
        PAUSED -> stringResource(paused, name)
        STOPPED -> stringResource(stopped, name)
    }

/** The chips a list shows, from the users of [counts], and the filter they leave the list with. */
class UserChoice(
    val users: List<AppUser>,
    val counts: Map<UserId, Int>,
    val filter: UserFilter,
    val choose: (UserFilter) -> Unit,
)

/** [counts] are the list's rows per user; the choice is remembered under [listKey]. */
@Composable
fun rememberUserChoice(listKey: String, counts: Map<UserId, Int>): UserChoice {
    val known by Users.known.collectAsState()
    val users = remember(counts, known) { counts.keys.sortedBy { it.value }.map { known[it] ?: unreadUser(it) } }
    val state = rememberUserFilter(listKey)
    return UserChoice(users, counts, state.within(counts.keys), state::choose)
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
