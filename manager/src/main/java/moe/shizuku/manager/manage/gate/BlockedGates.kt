package moe.shizuku.manager.manage.gate

import androidx.core.content.edit
import moe.shizuku.manager.ShizukuSettings
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage
import moe.shizuku.manager.users.getUserPackages
import moe.shizuku.manager.users.putUserPackages
import moe.shizuku.manager.users.withoutUsers

/**
 * The gate on the two lists that are about an app op: firewall and autostart.
 *
 * The hiding lists have one because their rule lives in this app - a signal is hidden while the app says so, and the
 * list of apps it is hidden for is kept either way. These two have no such rule: what they act on is what the platform
 * reports, so switching them off used to be impossible without emptying the list.
 *
 * So the gate keeps the list itself. Turning it off writes down what was on the list and puts every app on it back,
 * leaving the list in place; turning it on puts the same apps back. Nothing is guessed at in between, and a round trip
 * through off and on returns exactly the apps that were there before, which is what makes it safe to offer.
 *
 * Stored beside the rest of the settings, under a key per list: these are two settings somebody changes on this screen,
 * not state the platform owns.
 */
object BlockedGates {

    private const val ENABLED_PREFIX = "labs_gate_"
    private const val KEPT_PREFIX = "labs_kept_"

    /** Whether the list is being applied. On until somebody says otherwise. */
    fun isEnabled(key: String): Boolean = ShizukuSettings.getPreferences().getBoolean(ENABLED_PREFIX + key, true)

    fun setEnabled(key: String, enabled: Boolean) {
        ShizukuSettings.getPreferences().edit { putBoolean(ENABLED_PREFIX + key, enabled) }
    }

    /** What was on the list when the gate was last turned off. */
    fun kept(key: String): Set<UserPackage> = ShizukuSettings.getPreferences().getUserPackages(KEPT_PREFIX + key)

    fun setKept(key: String, apps: Set<UserPackage>) {
        ShizukuSettings.getPreferences().edit { putUserPackages(KEPT_PREFIX + key, apps) }
    }

    private fun keptKeys(): List<String> =
        ShizukuSettings.getPreferences()
            .all
            .keys
            .filter { it.startsWith(KEPT_PREFIX) }
            .map { it.removePrefix(KEPT_PREFIX) }

    /** What every gate kept, together. */
    fun allKept(): Set<UserPackage> = keptKeys().flatMapTo(mutableSetOf()) { kept(it) }

    /** Drops the copies of [gone] users from what every gate kept. */
    fun forgetUsers(gone: Set<UserId>) {
        keptKeys().forEach { key ->
            val kept = kept(key)
            val left = kept.withoutUsers(gone)
            if (left != kept) setKept(key, left)
        }
    }

    /** On while any app of [kept] is blocked again; an empty list has nothing to fail at. */
    fun onAfterArming(kept: Set<UserPackage>, failed: List<UserPackage>): Boolean =
        kept.isEmpty() || failed.size < kept.size

    /**
     * Arms or disarms the gate under [key], answering whether it ended up as asked. [blocked] reads what the platform
     * blocks now and [write] blocks or unblocks one app. Off only reads as off once every app was actually let go
     * (issue #101): one that stays blocked leaves the gate on.
     *
     * Called off the main thread: every app is one platform call.
     */
    fun set(
        key: String,
        on: Boolean,
        blocked: () -> Set<UserPackage>,
        write: (UserPackage, Boolean) -> Boolean,
    ): Boolean {
        if (on) {
            val kept = kept(key)
            val failed = kept.filterNot { app -> write(app, true) }
            setEnabled(key, onAfterArming(kept, failed))
            return failed.isEmpty()
        }
        val current = blocked()
        val stayed = current.filterNot { app -> write(app, false) }
        if (stayed.isEmpty()) setKept(key, current)
        setEnabled(key, stayed.isNotEmpty())
        return stayed.isEmpty()
    }
}
