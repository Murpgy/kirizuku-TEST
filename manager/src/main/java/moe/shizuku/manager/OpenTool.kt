package moe.shizuku.manager

fun openToolRoute(route: String?): String? = route?.takeIf { it.isNotBlank() }
