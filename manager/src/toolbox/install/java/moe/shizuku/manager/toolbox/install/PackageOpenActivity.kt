package moe.shizuku.manager.toolbox.install

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.ui.theme.ShizukuTheme

internal sealed interface PackageOpenState {
    data object Loading : PackageOpenState

    data class Rejected(val name: String) : PackageOpenState

    data class Ready(val packages: IncomingPackages) : PackageOpenState
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class PackageOpenActivity : FragmentActivity() {

    private var open by mutableStateOf<PackageOpenState>(PackageOpenState.Loading)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        take(intent)
        setContent {
            ShizukuTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val page =
                        Modifier.fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    when (val state = open) {
                        PackageOpenState.Loading ->
                            Box(modifier = page, contentAlignment = Alignment.Center) {
                                LoadingIndicator()
                            }
                        is PackageOpenState.Rejected ->
                            Box(modifier = page) {
                                InstallerScreen(
                                    paths = emptyList(),
                                    unread = listOf(state.name),
                                    bottomPadding = 0.dp,
                                    onBack = { finish() },
                                )
                            }
                        is PackageOpenState.Ready ->
                            Box(modifier = page) {
                                InstallerScreen(
                                    paths = state.packages.paths,
                                    unread = state.packages.unread,
                                    bottomPadding = 0.dp,
                                    onBack = { finish() },
                                )
                            }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        take(intent)
    }

    private fun take(intent: Intent) {
        if (!intentAccepted(this, intent)) {
            open = PackageOpenState.Rejected(rejectedOpenName(this, intent))
            return
        }
        open = PackageOpenState.Loading
        lifecycleScope.launch {
            open =
                PackageOpenState.Ready(
                    withContext(Dispatchers.IO) { receivePackages(this@PackageOpenActivity, intent) }
                )
        }
    }
}
