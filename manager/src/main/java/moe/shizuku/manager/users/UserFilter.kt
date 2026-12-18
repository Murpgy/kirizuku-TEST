package moe.shizuku.manager.users

/**
 * The users a list can be filtered to: every user on the device, rows or not, so one whose listing failed is still
 * offered, and any user a row names that the device list lacks; in id order.
 */
fun filterableUsers(known: Map<UserId, AppUser>, rowUsers: Set<UserId>): List<AppUser> =
    (known.keys + rowUsers).sortedBy { it.value }.map { known[it] ?: unreadUser(it) }

/** Which user's copies a list shows. */
sealed interface UserFilter {
    data object All : UserFilter

    data class Only(val user: UserId) : UserFilter

    fun stored(): String =
        when (this) {
            All -> STORED_ALL
            is Only -> user.value.toString()
        }

    fun admits(user: UserId): Boolean =
        when (this) {
            All -> true
            is Only -> this.user == user
        }

    /** A user who is gone shows every user instead: a filter left on nobody would read as missing apps. */
    fun within(users: Set<UserId>): UserFilter =
        when (this) {
            All -> All
            is Only -> if (user in users) this else All
        }

    companion object {
        private const val STORED_ALL = "all"

        fun parse(stored: String?): UserFilter = stored?.toIntOrNull()?.let { Only(UserId(it)) } ?: All
    }
}
