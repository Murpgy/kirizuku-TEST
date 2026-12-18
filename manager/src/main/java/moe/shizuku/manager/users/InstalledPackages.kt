package moe.shizuku.manager.users

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import moe.shizuku.manager.log.ErrorClass
import moe.shizuku.manager.log.Log
import moe.shizuku.manager.log.ShellEvent
import moe.shizuku.manager.utils.ShizukuStateMachine
import moe.shizuku.manager.utils.ShizukuSystemApis
import moe.shizuku.manager.utils.UserHandleCompat
import moe.shizuku.manager.utils.runShellCommand

/** From the shell first: since Android 11 package visibility silently drops apps from the local list. */
object InstalledPackages {

    /** An empty shell answer is a failed one. */
    // The local list is the fallback, and its blind spots are the reason the shell is asked first.
    @SuppressLint("QueryPermissionsNeeded")
    fun all(context: Context, flags: Int): List<PackageInfo> {
        val fromShell =
            ShizukuSystemApis.getInstalledPackagesAsShell(
                flags.toLong(),
                UserHandleCompat.myUserId(),
            )
        if (fromShell.isNotEmpty()) return fromShell

        Log.event(ShellEvent(PACKAGES_FROM_APP))

        return runCatching { context.packageManager.getInstalledPackages(flags) }
            .onFailure { Log.event(ShellEvent(PACKAGES_FAILED, error = ErrorClass.of(it))) }
            .getOrDefault(emptyList())
    }

    /** This app's own package manager stands in only for this user's copy: it cannot see another user's. */
    fun one(context: Context, app: UserPackage, flags: Int): PackageInfo? {
        val fromShell = ShizukuSystemApis.getPackageInfoAsShell(app.packageName, flags.toLong(), app.user.value)
        if (fromShell != null || app.user != UserId.self()) return fromShell

        return runCatching { context.packageManager.getPackageInfo(app.packageName, flags) }.getOrNull()
    }

    private val LauncherCategories =
        listOf(
            "android.intent.category.LAUNCHER",
            "android.intent.category.LEANBACK_LAUNCHER",
        )

    /**
     * Launchable in any of [users]; null only when no user's query answered, which is always without a shell.
     * `getLaunchIntentForPackage` is blind to invisible packages, which would read as hidden.
     */
    fun launchableIn(users: Collection<UserId>): Set<String>? =
        users.mapNotNull(::launchableFor).takeIf { it.isNotEmpty() }?.flatten()?.toSet()

    /** Always with `--user`: without it the query answers for the foreground user, not this app's when in a profile. */
    private fun launchableFor(user: UserId): Set<String>? {
        if (!ShizukuStateMachine.isRunning()) return null

        val found = mutableSetOf<String>()
        LauncherCategories.forEach { category ->
            val command =
                "cmd package query-activities --brief ${user.shellArg()} -a android.intent.action.MAIN -c $category"
            val output = runShellCommand(command) ?: return null

            output
                .lineSequence()
                .map { it.trim() }
                .filter { it.contains('/') }
                .map { it.substringBefore('/') }
                .filter { it.isNotEmpty() }
                .forEach { found += it }
        }

        return found
    }

    /** By package: a list spanning users asks each user's launcher, so a work-only app is not read as hidden. */
    fun launcherless(context: Context, apps: List<PackageInfo>): Set<String> {
        val users = apps.mapNotNullTo(mutableSetOf()) { it.userPackage()?.user }.ifEmpty { setOf(UserId.self()) }
        val launchable = launchableIn(users)
        if (launchable != null) {
            return apps.filterNot { it.packageName in launchable }.map { it.packageName }.toSet()
        }

        val pm = context.packageManager
        return apps
            .filterNot { pi ->
                runCatching {
                        pm.getLaunchIntentForPackage(pi.packageName) != null ||
                            pm.queryIntentActivities(
                                    Intent(Intent.ACTION_MAIN)
                                        .addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                                        .setPackage(pi.packageName),
                                    0,
                                )
                                .isNotEmpty()
                    }
                    .getOrDefault(true)
            }
            .map { it.packageName }
            .toSet()
    }
}
