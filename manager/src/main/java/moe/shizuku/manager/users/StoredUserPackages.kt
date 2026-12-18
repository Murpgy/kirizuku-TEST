package moe.shizuku.manager.users

import android.content.SharedPreferences

/** A record that names no app is dropped: there is nothing it could act on. */
fun SharedPreferences.getUserPackages(key: String): Set<UserPackage> {
    val self = UserId.self()
    return getStringSet(key, emptySet()).orEmpty().mapNotNullTo(mutableSetOf()) { UserPackage.parse(it, self) }
}

fun SharedPreferences.Editor.putUserPackages(key: String, apps: Set<UserPackage>): SharedPreferences.Editor {
    val self = UserId.self()
    return putStringSet(key, apps.mapTo(mutableSetOf()) { it.stored(self) })
}
