package moe.shizuku.manager.users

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
