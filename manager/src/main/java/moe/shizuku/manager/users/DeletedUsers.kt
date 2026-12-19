package moe.shizuku.manager.users

/**
 * The users among [named] the device confirms gone: each one missing from [listed] is looked up, and only a lookup that
 * succeeds and finds nobody counts. A failed lookup, or a user it still finds, keeps the records: a backup from another
 * phone or an unreadable list must never drop them. [self] is never looked up.
 */
fun deletedUsers(
    named: Set<UserId>,
    listed: Set<UserId>,
    self: UserId,
    lookup: (UserId) -> Result<AppUser?>,
): Set<UserId> =
    (named - listed - self).filterTo(mutableSetOf()) { user ->
        val found = lookup(user)
        found.isSuccess && found.getOrNull() == null
    }

fun Set<UserPackage>.users(): Set<UserId> = mapTo(mutableSetOf()) { it.user }

fun Set<UserPackage>.withoutUsers(gone: Set<UserId>): Set<UserPackage> = filterTo(mutableSetOf()) { it.user !in gone }
