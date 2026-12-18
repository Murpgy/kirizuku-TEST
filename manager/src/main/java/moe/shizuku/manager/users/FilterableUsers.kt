package moe.shizuku.manager.users

/**
 * The users a list can be filtered to: every user on the device, rows or not, so one whose listing failed is still
 * offered, and any user a row names that the device list lacks; in id order.
 */
fun filterableUsers(known: Map<UserId, AppUser>, rowUsers: Set<UserId>): List<AppUser> =
    (known.keys + rowUsers).sortedBy { it.value }.map { known[it] ?: unreadUser(it) }
