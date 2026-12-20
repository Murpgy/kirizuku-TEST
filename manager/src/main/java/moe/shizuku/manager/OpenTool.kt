package moe.shizuku.manager

/** The toolbox route a shortcut asked to open, or null when it asked for none. */
fun openToolRoute(route: String?): String? = route?.takeIf { it.isNotBlank() }
