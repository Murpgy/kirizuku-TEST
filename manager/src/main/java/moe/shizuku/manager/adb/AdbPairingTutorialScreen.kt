package moe.shizuku.manager.adb

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.component.BarNavigation
import moe.shizuku.manager.ui.component.BarTitle
import moe.shizuku.manager.ui.component.ErrorCard
import moe.shizuku.manager.ui.component.PillButton
import moe.shizuku.manager.ui.component.ScreenTopBar

@Composable
internal fun AdbPairingTutorialScreen(
    page: TutorialPage,
    onBack: () -> Unit,
    onDeveloperOptions: () -> Unit,
    onNotificationSettings: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
        ) {
            ScreenTopBar(BarTitle.Text(stringResource(R.string.adb_pairing)), navigation = BarNavigation.Back(onBack))
            when (page) {
                TutorialPage.BehindDialog -> Unit
                is TutorialPage.Steps -> TutorialSteps(page, onDeveloperOptions, onNotificationSettings)
            }
        }
    }
}

/** What the tutorial shows: nothing behind the code dialog of in-app pairing, else the steps the notification needs. */
internal sealed interface TutorialPage {
    data object BehindDialog : TutorialPage

    /** [notificationEnabled]: the steps need the pairing notification; without it only the way to allow it shows. */
    data class Steps(val notificationEnabled: Boolean, val miui: Boolean) : TutorialPage
}

@Composable
private fun TutorialSteps(
    page: TutorialPage.Steps,
    onDeveloperOptions: () -> Unit,
    onNotificationSettings: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (page.notificationEnabled) {
            TutorialCard(R.drawable.ic_outline_notifications_active_24) {
                Text(stringResource(R.string.adb_pairing_tutorial_content_notification))
            }
        } else {
            ErrorCard {
                CardRow(R.drawable.ic_outline_info_24) {
                    Text(stringResource(R.string.adb_pairing_tutorial_content_notification_blocked))
                    Button(
                        onClick = onNotificationSettings,
                        modifier = Modifier.padding(top = 8.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                            ),
                    ) {
                        OpensElsewhere(R.string.notification_settings)
                    }
                }
            }
        }
        if (page.notificationEnabled) {
            TutorialCard(R.drawable.ic_help_outline_24dp) {
                Text(stringResource(R.string.adb_pairing_tutorial_content_network))
                Text(
                    stringResource(R.string.adb_pairing_tutorial_content_network_limation_not_foreground),
                    modifier = Modifier.padding(top = 8.dp),
                    fontWeight = FontWeight.Medium,
                )
            }
        }
        if (page.miui) {
            ErrorCard {
                CardRow(R.drawable.ic_warning_24) {
                    Text(stringResource(R.string.adb_pairing_tutorial_content_miui))
                    Text(
                        stringResource(R.string.adb_pairing_tutorial_content_miui_2),
                        modifier = Modifier.padding(top = 8.dp),
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
        if (page.notificationEnabled) {
            Step(R.drawable.ic_numeric_1_circle_outline_24, R.string.adb_pairing_tutorial_content_steps) {
                PillButton(onClick = onDeveloperOptions, modifier = Modifier.padding(top = 8.dp)) {
                    OpensElsewhere(R.string.developer_options)
                }
            }
            Step(R.drawable.ic_numeric_2_circle_outline_24, R.string.adb_pairing_tutorial_content_enter_pairing_code)
            Step(R.drawable.ic_numeric_3_circle_outline_24, R.string.adb_pairing_tutorial_content_finish)
        }
        Spacer(modifier = Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/** The tutorial's information card, in the secondary container as the app's notes are. */
@Composable
private fun TutorialCard(@DrawableRes icon: Int, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(modifier = Modifier.padding(16.dp)) { CardRow(icon, content) }
    }
}

@Composable
private fun CardRow(@DrawableRes icon: Int, content: @Composable ColumnScope.() -> Unit) {
    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
        Row {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.padding(top = 2.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), content = content)
        }
    }
}

/** A numbered step: its text, and under it the button that goes there when it has one. */
@Composable
private fun Step(@DrawableRes number: Int, @StringRes text: Int, content: @Composable ColumnScope.() -> Unit = {}) {
    Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
        Icon(
            painterResource(number),
            contentDescription = null,
            modifier = Modifier.padding(start = 8.dp).size(32.dp).padding(4.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f).padding(top = 6.dp)) {
            Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

/** A button's label for something that opens in Settings, with the icon that says so. */
@Composable
private fun OpensElsewhere(@StringRes label: Int) {
    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
    Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
    Text(stringResource(label))
}
