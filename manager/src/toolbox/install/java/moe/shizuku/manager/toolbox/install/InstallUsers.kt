package moe.shizuku.manager.toolbox.install

import moe.shizuku.manager.users.AppUser
import moe.shizuku.manager.users.UserId

/** One `pm install --user` target: `current`, a user id, or `all`. */
data class InstallUserChoice(val value: String, val user: AppUser?)

/** This user, then every other user and profile on the device, then all users. */
fun installUserChoices(users: List<AppUser>, self: UserId): List<InstallUserChoice> =
    listOf(InstallUserChoice("current", null)) +
        users.filter { it.id != self }.sortedBy { it.id.value }.map { InstallUserChoice(it.id.value.toString(), it) } +
        InstallUserChoice("all", null)
