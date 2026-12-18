package moe.shizuku.manager.users

import android.content.pm.PackageInfo
import android.os.UserHandle
import moe.shizuku.manager.utils.UserHandleCompat

/** An Android user's id: 0 for the phone's own user, another for a work profile, a clone or a second person. */
@JvmInline
value class UserId(val value: Int) {

    /** For every command that targets an app: without it each `am`/`pm` verb picks its own default, some every user. */
    fun shellArg(): String = "--user $value"

    /** `UserHandle.of` is hidden; any uid of the user names it. */
    fun handle(): UserHandle = UserHandle.getUserHandleForUid(value * UserHandleCompat.PER_USER_RANGE)

    /** Whether this is the user running kirizuku, whose apps its own package manager and launches reach. */
    fun isSelf(): Boolean = this == self()

    companion object {
        fun ofUid(uid: Int): UserId = UserId(UserHandleCompat.getUserId(uid))

        /** The user running kirizuku. */
        fun self(): UserId = UserId(UserHandleCompat.myUserId())
    }
}

/**
 * One app in one user: a work profile or a clone has the same package name as the main copy, so every list that spans
 * users keys its rows and records by this.
 */
data class UserPackage(val user: UserId, val packageName: String) {

    /** A bare package for [self]'s copy, `<user>:<package>` for any other: [parse] reads a bare one as [self]'s. */
    fun stored(self: UserId): String = if (user == self) packageName else "${user.value}:$packageName"

    /** The copy of kirizuku's own user. */
    fun isOwn(): Boolean = user.isSelf()

    /** `--user <N> <package>`, the target of every `am`, `pm` and `cmd appops` verb that acts on one copy. */
    fun shellArgs(): String = "${user.shellArg()} $packageName"

    companion object {
        /** The copy in the user running kirizuku. */
        fun own(packageName: String): UserPackage = UserPackage(UserId.self(), packageName)

        /** Null for a record that names no package; a package name holds no ':', so the prefix is always a user. */
        fun parse(stored: String, self: UserId): UserPackage? {
            val user = stored.substringBefore(':', missingDelimiterValue = "")
            val packageName = stored.substringAfter(':')
            return when {
                packageName.isEmpty() -> null
                user.isEmpty() -> UserPackage(self, packageName)
                else -> user.toIntOrNull()?.let { UserPackage(UserId(it), packageName) }
            }
        }

        fun ofUid(uid: Int, packageName: String): UserPackage = UserPackage(UserId.ofUid(uid), packageName)
    }
}

/** Null without application info, which a package read for a user always carries. */
fun PackageInfo.userPackage(): UserPackage? = applicationInfo?.uid?.let { UserPackage.ofUid(it, packageName) }

/** For lists read from this user alone, where a package without application info can only be this user's. */
fun PackageInfo.userPackageOrOwn(): UserPackage = userPackage() ?: UserPackage.own(packageName)
