package moe.shizuku.manager.users

import android.content.Context
import android.content.pm.PackageInfo
import moe.shizuku.manager.utils.ShizukuStateMachine
import moe.shizuku.manager.utils.ShizukuSystemApis

/** Every user's installed apps, one entry per copy. */
object UserApps {

    /** Every copy that carries application info: [installedCopies] minus copies uninstalled with their data kept. */
    fun installed(context: Context, flags: Int): List<PackageInfo> =
        installedCopies(context, flags).values.filter { it.applicationInfo != null }

    /**
     * Every user's copies by the user each was listed for, so a copy uninstalled with its data kept, which carries no
     * application info and so no uid, still has its key. The running user's list alone without a shell, or when no
     * user's listing came back.
     */
    fun installedCopies(context: Context, flags: Int): Map<UserPackage, PackageInfo> {
        val own = { InstalledPackages.all(context, flags).associateBy { UserPackage.own(it.packageName) } }
        if (!ShizukuStateMachine.isRunning()) return own()

        val copies =
            Users.all()
                .flatMap { user ->
                    ShizukuSystemApis.getInstalledPackagesAsShell(flags.toLong(), user.id.value).map {
                        UserPackage(user.id, it.packageName) to it
                    }
                }
                .toMap()
        return copies.ifEmpty { own() }
    }

    /**
     * Launchable apps of every user, one per package, for settings that apply to every user's copy alike. Without a
     * shell only this user's apps are listed, and checked with its own package manager.
     */
    fun launchablePerPackage(context: Context): List<SharedApp> {
        val all = installed(context, 0)
        val users = all.mapNotNullTo(mutableSetOf()) { it.userPackage()?.user }
        val launchable = InstalledPackages.launchableIn(users)
        val pm = context.packageManager
        val kept =
            if (launchable != null) {
                all.filter { it.packageName in launchable }
            } else {
                all.filter { InstalledPackages.launchableLocally(pm, it.packageName) == true }
            }
        return sharedApps(kept, UserId.self())
    }
}
