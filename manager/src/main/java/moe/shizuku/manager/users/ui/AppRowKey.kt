package moe.shizuku.manager.users.ui

import android.content.pm.PackageInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import moe.shizuku.manager.R
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import moe.shizuku.manager.users.Users
import moe.shizuku.manager.utils.UserHandleCompat

/**
 * Lists span every user (work profile, Secure Folder), so the package name alone repeats and LazyColumn would throw.
 */
fun appRowKey(packageName: String, uid: Int): String = "$packageName#$uid"

fun PackageInfo.rowKey(): String = appRowKey(packageName, applicationInfo?.uid ?: 0)

/** Null for the reader's own user; a list spanning users must say which copy a row's switch is for. */
fun otherUserId(uid: Int, myUserId: Int): Int? = UserHandleCompat.getUserId(uid).takeIf { it != myUserId }

/** The system's name for the user, or its number where the name is unknown. */
@Composable fun userName(id: UserId, name: String?): String = name ?: stringResource(R.string.app_row_user, id.value)

/** The package, and the user's name when the copy is another user's. */
@Composable
fun UserPackage.line(): String {
    val known by Users.known.collectAsState()
    return if (user == UserId.self()) packageName else "$packageName  \u00b7  " + userName(user, known[user]?.name)
}

/** A key a lazy list can save: one per copy. */
fun UserPackage.rowKey(): String = "${user.value}:$packageName"

@Composable
fun PackageInfo.packageLine(): String {
    val known by Users.known.collectAsState()
    val other = otherUserId(applicationInfo?.uid ?: 0, UserHandleCompat.myUserId())?.let(::UserId)
    return if (other == null) packageName else "$packageName  \u00b7  " + userName(other, known[other]?.name)
}
