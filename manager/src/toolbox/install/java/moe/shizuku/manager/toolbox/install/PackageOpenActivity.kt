package moe.shizuku.manager.toolbox.install

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.shizuku.manager.ui.theme.ShizukuTheme

/** Opens the installer on packages handed over by a file manager or the share sheet. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class PackageOpenActivity : FragmentActivity() {

    private var incoming by mutableStateOf<IncomingPackages?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (!intentAccepted(this, intent)) {
            finish()
            return
        }
        take(intent)
        setContent {
            ShizukuTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val ready = incoming
                    if (ready == null) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            LoadingIndicator()
                        }
                    } else {
                        InstallerScreen(
                            paths = ready.paths,
                            unread = ready.unread,
                            bottomPadding = 0.dp,
                            onBack = { finish() },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!intentAccepted(this, intent)) {
            finish()
            return
        }
        take(intent)
    }

    private fun take(intent: Intent) {
        incoming = null
        lifecycleScope.launch {
            incoming = withContext(Dispatchers.IO) { receivePackages(this@PackageOpenActivity, intent) }
        }
    }
}
