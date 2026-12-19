package moe.shizuku.manager.users.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import moe.shizuku.manager.ktx.registerNotExportedReceiver

/** One install or update sends several broadcasts (removed, added, replaced, changed); they settle within this. */
private const val PACKAGE_CHANGES_QUIET_MS = 750L

/**
 * Calls [onChange] once Android has reported apps installed, removed, replaced or changed while this is composed, after
 * a burst of those reports has gone quiet for [PACKAGE_CHANGES_QUIET_MS].
 *
 * Android sends these only for the user this app runs in, and only for packages this app can see (its `<queries>`):
 * another user's apps, and apps with no launcher entry or other declared intent, change without a word.
 */
@Composable
fun PackageChangesEffect(onChange: () -> Unit) {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onChange)
    // Conflated: a burst is one pending reload, however many reports it holds.
    val changes = remember { Channel<Unit>(Channel.CONFLATED) }

    LaunchedEffect(changes) {
        changes.receiveAsFlow().collectLatest {
            delay(PACKAGE_CHANGES_QUIET_MS)
            latest()
        }
    }

    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    changes.trySend(Unit)
                }
            }
        val filter =
            IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addDataScheme("package")
            }
        // Not exported: the system sends these as itself, which a not-exported receiver still hears.
        context.registerNotExportedReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }
}
