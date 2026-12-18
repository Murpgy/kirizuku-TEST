package moe.shizuku.manager.users.ui

import android.content.pm.PackageInfo
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalResources
import moe.shizuku.manager.R
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import moe.shizuku.manager.users.Users
import moe.shizuku.manager.users.userPackage

/**
 * A key a lazy list can save, one per copy: lists span every user (work profile, Secure Folder), so the package name
 * alone repeats and LazyColumn would throw.
 */
fun UserPackage.rowKey(): String = "${user.value}:$packageName"

/** Without application info a package was listed for this user, which is what this app's own listing reads. */
fun PackageInfo.rowKey(): String = (userPackage() ?: UserPackage(UserId.self(), packageName)).rowKey()

/** [text], then the user's name when [app] is another user's copy: a list spanning users must say whose a row is. */
fun withUserOf(app: UserPackage, text: String, self: UserId, userName: (UserId) -> String): String =
    if (app.user == self) text else "$text  \u00b7  ${userName(app.user)}"

/** The system's name for the user, or its number where the name is unknown. */
fun userName(resources: Resources, id: UserId, name: String?): String =
    name ?: resources.getString(R.string.app_row_user, id.value)

@Composable fun userName(id: UserId, name: String?): String = userName(LocalResources.current, id, name)

/** The package, and the user's name when the copy is another user's. */
@Composable
fun UserPackage.line(): String {
    val known by Users.known.collectAsState()
    val resources = LocalResources.current
    return withUserOf(this, packageName, UserId.self()) { userName(resources, it, known[it]?.name) }
}

@Composable fun PackageInfo.packageLine(): String = userPackage()?.line() ?: packageName
