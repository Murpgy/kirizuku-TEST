package moe.shizuku.manager.settings

import android.app.Dialog
import android.os.Bundle
import androidx.activity.ComponentActivity

class BugReportDialogActivity : ComponentActivity() {

    private var dialog: Dialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dialog = showBugReportDialog(this) { finish() }
    }

    override fun onDestroy() {
        dialog?.dismiss()
        dialog = null
        super.onDestroy()
    }
}
