package moe.shizuku.manager.users.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.filter.FieldId
import moe.shizuku.manager.ui.filter.FilterField
import moe.shizuku.manager.ui.filter.StoredForm
import moe.shizuku.manager.users.AppUser
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.Users
import moe.shizuku.manager.users.filterableUsers

val USER_FIELD = FieldId("user")

/**
 * The User field of a list whose rows span users, offering each of [users]; a stored user who is not among them no
 * longer parses, so their clause drops away.
 */
fun <R> userField(users: List<AppUser>, userOf: (R) -> UserId): FilterField<R, UserId> {
    val byId = users.associateBy { it.id }
    return FilterField(
        id = USER_FIELD,
        label = R.string.user,
        facet = { setOf(userOf(it)) },
        stored =
            StoredForm(
                { it.value.toString() },
                { stored -> stored.toIntOrNull()?.let(::UserId)?.takeIf { it in byId } },
            ),
        valueLabel = { id -> byId[id]?.let { userLabel(it) } ?: userName(id, null) },
        known = users.map { it.id },
    )
}

/** The device's users and any [rowUsers] names; null with one user, where there is nothing to choose between. */
@Composable
fun <R> rememberUserField(rowUsers: Set<UserId>, userOf: (R) -> UserId): FilterField<R, UserId>? {
    val known by Users.known.collectAsState()
    val users = remember(known, rowUsers) { filterableUsers(known, rowUsers) }
    return if (users.size < 2) null else userField(users, userOf)
}

@Composable
internal fun userLabel(user: AppUser): String {
    val name = userName(user.id, user.name)
    return notRunningText(user.state, name, R.string.user_chip_paused, R.string.user_chip_stopped) ?: name
}
