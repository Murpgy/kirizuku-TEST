package moe.shizuku.manager.toolbox

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import moe.shizuku.manager.log.HidingWhat
import moe.shizuku.manager.log.WatchCause
import moe.shizuku.manager.manage.LabSwitch
import moe.shizuku.manager.users.UserPackage

/**
 * One Toolbox item, built in or compiled out whole (manager/build.gradle's toolboxSlices). The host reaches a slice
 * only through [ToolboxSlices.ALL] and this contract; each hook is null or a no-op for a slice without that part.
 */
interface ToolboxSlice {
    /** Names the open page across a restart, so it does not change. */
    val route: String

    @get:StringRes val title: Int

    val icon: ImageVector

    /** On the main thread: whether the row shows before [askSupported] has answered. */
    fun isSupported(): Boolean = true

    /** Off the main thread, so it may ask the device. */
    fun askSupported(): Boolean = isSupported()

    /** Off the main thread: on, and with something to act on, which lights the row's dot. */
    fun isActive(context: Context): Boolean = false

    @Composable fun Screen(onBack: () -> Unit)

    /** The whole-feature switch its quick settings tile and home screen widget work. */
    val switch: LabSwitch?
        get() = null

    /** A rule about the app in front, held by the hiding watch. */
    val foregroundHold: ForegroundHold?
        get() = null

    /** What it adds to the settings backup. */
    val backup: SliceBackup?
        get() = null

    /** Opens a package file, for a slice that lists files. */
    val apkInstaller: ApkInstaller?
        get() = null

    /** Whether [start] has something to bring back once the user unlocks. */
    fun wantsTheUnlock(): Boolean = false

    /** At process start, at boot and at the first unlock. */
    fun start(context: Context, cause: WatchCause) = Unit
}

/** Shell commands, so every call is off the main thread. */
interface ForegroundHold {
    fun hasWork(): Boolean

    /** [foreground] is the package in front, or null when it could not be read. */
    fun applyFor(foreground: String?)

    fun restore()

    /** Logged when a pass of [applyFor] or [restore] throws. */
    val passFailed: HidingWhat

    /** The watch's notification while nothing else is being watched for. */
    fun notice(): WatchNotice
}

data class WatchNotice(@param:StringRes val title: Int, @param:StringRes val text: Int)

/** Restored with the settings, after them; [afterRestore] puts the slice's services back in step. */
class SliceBackup(
    /** Keys of the settings file that are state, not settings. */
    val excludedKeys: Set<String> = emptySet(),
    val files: List<BackupFile> = emptyList(),
    val apps: BackupApps? = null,
    val afterRestore: (Context) -> Unit = {},
)

/** A preferences file of the slice's own, kept whole under [key]. */
data class BackupFile(val key: String, val file: String, val whenAbsent: WhenAbsent)

/** What restoring a backup that lacks a [BackupFile] does to it. */
enum class WhenAbsent {
    /** Empties it, and a section that cannot be read counts as empty. */
    CLEAR,

    /** Leaves it alone, and a section that cannot be read refuses the backup. */
    KEEP,
}

/** Apps the platform keeps a state for, under [key]: read and written through the shell, so only while it runs. */
interface BackupApps {
    val key: String

    fun read(): Set<UserPackage>

    fun write(app: UserPackage, on: Boolean)
}

interface ApkInstaller {
    @Composable fun Install(path: String, onBack: () -> Unit)

    @Composable
    fun Install(paths: List<String>, onBack: () -> Unit) {
        Install(paths.single(), onBack)
    }
}
