package moe.shizuku.manager.manage

import androidx.core.content.edit
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import moe.shizuku.manager.users.getUserPackages
import moe.shizuku.manager.users.putUserPackages
import moe.shizuku.manager.users.withoutUsers

/**
 * Apps that bulk changes in the Toolbox leave alone.
 *
 * A pin is a property of the app rather than of one list: somebody who pins an app does not want it silently changed by
 * an "all" action, whichever list they are looking at. The set is stored beside the other settings, so a backup carries
 * it and a restore brings it back.
 */
object PinnedApps {

    private const val KEY = "labs_pinned_apps"

    fun all(): Set<UserPackage> = ShizukuSettings.getPreferences().getUserPackages(KEY)

    /** Pins or unpins [app], returning whether it is pinned afterwards; each user's copy is pinned on its own. */
    fun toggle(app: UserPackage): Boolean {
        val pinned = all()
        val shouldPin = app !in pinned
        write(if (shouldPin) pinned + app else pinned - app)
        return shouldPin
    }

    /** Unpins the copies of [gone] users; [UserRecords] decides who is gone. */
    fun forgetUsers(gone: Set<UserId>) {
        val pinned = all()
        val kept = pinned.withoutUsers(gone)
        if (kept != pinned) write(kept)
    }

    fun clear() {
        ShizukuSettings.getPreferences().edit { remove(KEY) }
    }

    private fun write(apps: Set<UserPackage>) {
        ShizukuSettings.getPreferences().edit { putUserPackages(KEY, apps) }
    }
}
