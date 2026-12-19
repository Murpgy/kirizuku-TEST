package moe.shizuku.manager.toolbox.ringerlock

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.log.WatchCause
import moe.shizuku.manager.manage.RingerLock
import moe.shizuku.manager.service.RingerLockService
import moe.shizuku.manager.toolbox.SliceBackup
import moe.shizuku.manager.toolbox.ToolboxSlice
import moe.shizuku.manager.ui.screen.RingerLockScreen

object RingerLockSlice : ToolboxSlice {
    override val route = "ringerlock"
    override val title = R.string.sound_lock
    override val icon = Icons.Outlined.Lock

    // `cmd audio set-ringer-mode` arrived with Android 15.
    override fun isSupported() = RingerLock.isSupported()

    override fun isActive(context: Context) = RingerLock.hasWorkToDo()

    // The mode held while locked is a fact about this install.
    override val backup =
        SliceBackup(excludedKeys = setOf("ringer_lock_mode"), afterRestore = RingerLockService::refresh)

    // It has to be running before the first lock to know the mode that lock should keep.
    override fun wantsTheUnlock() = RingerLock.hasWorkToDo()

    // It has no keyguard change to listen to while it is not running, so it is brought back like the hiding watch.
    override fun start(context: Context, cause: WatchCause) = RingerLockService.startIfEnabled(context, cause)

    @Composable
    override fun Screen(onBack: () -> Unit) {
        RingerLockScreen(bottomPadding = 0.dp, onBack = onBack)
    }
}
