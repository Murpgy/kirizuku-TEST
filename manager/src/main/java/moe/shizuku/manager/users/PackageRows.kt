package moe.shizuku.manager.users

import android.content.pm.PackageInfo

/**
 * One row of a list whose setting is kept per package and applies to every user's copy alike (force dark, rotation):
 * the copy the row shows, and the users other than this one that have the package.
 */
data class PackageRow(val shown: UserPackage, val alsoIn: List<UserId>)

/** This user's copy is shown where there is one, else the lowest user's; rows keep the order packages first appear. */
fun packageRows(copies: Collection<UserPackage>, self: UserId): List<PackageRow> =
    copies
        .groupBy { it.packageName }
        .values
        .map { group ->
            val users = group.map { it.user }.distinct().sortedBy { it.value }
            val shown = group.firstOrNull { it.user == self } ?: group.minBy { it.user.value }
            PackageRow(shown, users - self)
        }

/** A package's row as a list draws it: the copy's info for its label and icon, and the other users that have it. */
data class SharedApp(val info: PackageInfo, val alsoIn: List<UserId>)

fun sharedApps(apps: List<PackageInfo>, self: UserId): List<SharedApp> {
    val byCopy = apps.mapNotNull { pi -> pi.userPackage()?.let { it to pi } }.toMap()
    return packageRows(byCopy.keys, self).mapNotNull { row -> byCopy[row.shown]?.let { SharedApp(it, row.alsoIn) } }
}
