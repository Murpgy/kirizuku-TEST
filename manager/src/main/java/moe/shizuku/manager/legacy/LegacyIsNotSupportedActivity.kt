package moe.shizuku.manager.legacy

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import moe.shizuku.manager.MainActivity
import moe.shizuku.manager.R
import moe.shizuku.manager.app.AppActivity
import moe.shizuku.manager.ktx.toHtml
import moe.shizuku.manager.utils.labelOrPackage
import moe.shizuku.manager.utils.promptLabel
import moe.shizuku.manager.utils.promptLabelHtml
import rikka.html.text.HtmlCompat

class LegacyIsNotSupportedActivity : AppActivity() {

    companion object {

        /** Activity result: error, such as manager app itself not authorized. */
        private const val RESULT_ERROR = 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val callingComponent = callingActivity
        if (callingComponent == null) {
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }

        val ai =
            try {
                packageManager.getApplicationInfo(callingComponent.packageName, PackageManager.GET_META_DATA)
            } catch (ignored: PackageManager.NameNotFoundException) {
                // The caller was uninstalled while asking; there is nobody left to answer.
                finish()
                return
            }

        val label = ai.labelOrPackage(packageManager)
        val v3Support = ai.metaData?.getBoolean("moe.shizuku.client.V3_SUPPORT") == true
        val title = if (v3Support) R.string.dialog_requesting_legacy_title else R.string.dialog_legacy_not_support_title
        val message =
            if (v3Support) R.string.dialog_requesting_legacy_message else R.string.dialog_legacy_not_support_message
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(title, promptLabel(label, ai.packageName)))
            .setMessage(
                getString(message, promptLabelHtml(label, ai.packageName).value)
                    .toHtml(HtmlCompat.FROM_HTML_OPTION_TRIM_WHITESPACE)
            )
            .setPositiveButton(android.R.string.ok, null)
            .apply {
                if (v3Support) {
                    setNeutralButton(R.string.dialog_requesting_legacy_button_open_shizuku) { _, _ ->
                        startActivity(
                            Intent(this@LegacyIsNotSupportedActivity, MainActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }
            .setOnDismissListener {
                setResult(RESULT_ERROR)
                finish()
            }
            .setCancelable(false)
            .show()
    }
}
