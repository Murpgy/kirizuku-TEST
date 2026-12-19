package moe.shizuku.manager.users.ui

import androidx.compose.runtime.saveable.Saver
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.users.UserPackage

/** Saves a copy in the lists' storage form, a plain string saved state can hold. */
val UserPackageSaver: Saver<UserPackage?, String> =
    Saver(save = { it?.stored(UserId.self()) }, restore = { UserPackage.parse(it, UserId.self()) })
