package moe.shizuku.manager.ui.screen

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.ui.graphics.vector.ImageVector
import moe.shizuku.manager.R
import moe.shizuku.manager.manage.Signal
import moe.shizuku.manager.users.UserPackage

/** One switch per app over one state: a hiding list, or a list of apps the platform blocks. */
sealed interface AppToggleFeature {
    /** Keys the list's sort, filter, gate and log records, so it does not change. */
    val name: String

    @get:StringRes val titleRes: Int

    val icon: ImageVector

    /** The hiding lists count apps, not blocked ones. */
    @get:StringRes
    val countRes: Int
        get() =
            when (this) {
                is HidingList -> R.string.hiding_hidden_count
                is BlockList -> R.string.labs_blocked_count
            }

    @get:StringRes
    val emptyRes: Int
        get() =
            when (this) {
                is HidingList -> R.string.hiding_filter_empty
                is BlockList -> R.string.labs_blocked_empty
            }

    @get:StringRes
    val onLabelRes: Int
        get() =
            when (this) {
                is HidingList -> R.string.hidden
                is BlockList -> R.string.labs_filter_blocked
            }

    @get:StringRes
    val offLabelRes: Int
        get() =
            when (this) {
                is HidingList -> R.string.hiding_filter_shown
                is BlockList -> R.string.allowed
            }

    val needsShell: Boolean
        get() =
            when (this) {
                is HidingList -> true
                is BlockList -> needsShellToBlock
            }
}

/** The six hiding lists, each reached from the Hiding page in Settings. */
enum class HidingList(
    @param:StringRes override val titleRes: Int,
    override val icon: ImageVector,
    val signal: Signal,
) : AppToggleFeature {
    HIDE_DEVELOPER_OPTIONS(
        R.string.hide_developer_options,
        Icons.Outlined.DeveloperMode,
        DEVELOPER_OPTIONS,
    ),
    HIDE_USB_DEBUGGING(
        R.string.hide_usb_debugging,
        Icons.Outlined.Usb,
        USB_DEBUGGING,
    ),
    HIDE_WIRELESS_DEBUGGING(
        R.string.hide_wireless_debugging,
        Icons.Outlined.WifiOff,
        WIRELESS_DEBUGGING,
    ),
    HIDE_ACCESSIBILITY(
        R.string.tab_hide_accessibility,
        Icons.Outlined.AccessibilityNew,
        ACCESSIBILITY,
    ),
    HIDE_PRIVATE_DNS(
        R.string.tab_hide_private_dns,
        Icons.Outlined.Dns,
        PRIVATE_DNS,
    ),
    HIDE_VPN(
        R.string.tab_hide_vpn,
        Icons.Outlined.VpnKey,
        VPN,
    ),
}

/**
 * Apps the platform blocks, behind a gate (BlockedGates, under [name]) that keeps the list while it is off. A Toolbox
 * slice brings each one. Every call is off the main thread.
 */
interface BlockList : AppToggleFeature {
    val needsShellToBlock: Boolean

    /** What the platform blocks now. */
    fun readBlocked(): Set<UserPackage>

    fun setBlocked(context: Context, app: UserPackage, block: Boolean): Boolean

    /** Arms or disarms the gate, answering whether it ended up as asked. */
    fun setGate(context: Context, on: Boolean): Boolean

    /** Blocks that can be narrowed to mobile data, for a list that has them. */
    val mobileOnly: MobileOnly?
        get() = null
}

interface MobileOnly {
    fun isSupported(): Boolean

    fun read(): Set<UserPackage>

    /** Whether it changed. */
    fun set(context: Context, app: UserPackage, on: Boolean): Boolean
}
