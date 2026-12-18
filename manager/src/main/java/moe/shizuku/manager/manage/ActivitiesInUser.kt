package moe.shizuku.manager.manage

import moe.shizuku.manager.manage.Activities.Activity
import moe.shizuku.manager.manage.Activities.Outcome
import moe.shizuku.manager.module.shellQuote
import moe.shizuku.manager.users.UserId
import moe.shizuku.manager.utils.Shell
import moe.shizuku.manager.utils.ShizukuShell

/**
 * Another user's activities. The shell may start that user's exported ones; this app may not start any, and the
 * assistant swap opens unexported activities in this user only.
 */
object ActivitiesInUser {

    internal fun offered(activities: List<Activity>, ownUser: Boolean): List<Activity> =
        if (ownUser) activities else activities.filter { it.exported }

    /** Errors are read too: a refused start prints its exception on stderr. */
    fun start(activity: Activity, user: UserId, shell: Shell = ShizukuShell): Outcome {
        val answer = shell.output("am start ${user.shellArg()} -n ${shellQuote(activity.key)} 2>&1")
        return when {
            answer == null -> NO_SHELL
            "Error" in answer || "Exception" in answer -> REFUSED
            else -> STARTED
        }
    }
}
