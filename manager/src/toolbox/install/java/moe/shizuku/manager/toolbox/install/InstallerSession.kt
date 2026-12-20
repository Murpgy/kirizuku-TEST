package moe.shizuku.manager.toolbox.install

import android.content.SharedPreferences
import androidx.core.content.edit
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import moe.shizuku.manager.ShizukuSettings

/** Options the next visit should start from. The referrer is never stored. */
interface InstallerOptionsStore {
    fun load(): AppInstall.Options

    fun save(options: AppInstall.Options)
}

/** One package the session is holding, identified so two files with the same name stay distinct. */
data class ChosenPackage(val id: String, val path: String, val name: String)

/** What one package in a batch did. */
data class PackageResult(
    val id: String,
    val name: String,
    val path: String,
    val outcome: AppInstall.Outcome,
    val output: String,
)

/** The existing single-package shell install, faked in tests. */
fun interface PackageInstall {
    suspend fun install(
        path: String,
        options: AppInstall.Options,
        onOutput: (String) -> Unit,
    ): AppInstall.Outcome
}

val ShellPackageInstall = PackageInstall { path, options, onOutput ->
    val local = File(path)
    val target =
        if (local.isFile && local.canRead() && !path.startsWith("/data/local/tmp/")) {
            local.inputStream().use { AppInstall.stage(it, local.name) } ?: path
        } else {
            path
        }
    AppInstall.install(target, options, onOutput)
}

/**
 * One installer visit: the chosen packages, the options, a batch that continues after a failure, and a cancel that
 * waits until the install already started has finished.
 */
class InstallerSession(
    private val store: InstallerOptionsStore,
    private val installer: PackageInstall = ShellPackageInstall,
) {
    var options: AppInstall.Options = store.load().copy(referrer = null)
        private set

    var packages: List<ChosenPackage> = emptyList()
        private set

    var unread: List<String> = emptyList()
        private set

    var results: List<PackageResult> = emptyList()
        private set

    var lastOptions: AppInstall.Options? = null
        private set

    var running: Boolean = false
        private set

    private val stop = AtomicBoolean(false)

    fun changeOptions(next: AppInstall.Options) {
        options = next
        store.save(next.copy(referrer = null))
    }

    fun replace(packages: List<ChosenPackage>, unread: List<String> = emptyList()) {
        if (running) return
        this.packages = packages
        this.unread = unread
        results = emptyList()
    }

    fun append(packages: List<ChosenPackage>, unread: List<String> = emptyList()) {
        if (running) return
        this.packages = this.packages + packages
        this.unread = this.unread + unread
        results = emptyList()
    }

    fun remove(id: String) {
        if (running) return
        packages = packages.filterNot { it.id == id }
        results = emptyList()
    }

    fun cancel() {
        stop.set(true)
    }

    suspend fun install(onUpdate: () -> Unit = {}) {
        if (running || packages.isEmpty()) return
        running = true
        stop.set(false)
        val applied = options
        lastOptions = applied
        val done = ArrayList<PackageResult>()
        results = emptyList()
        onUpdate()
        try {
            for (chosen in packages) {
                if (stop.get()) break
                var collected = ""
                val outcome = installer.install(chosen.path, applied) { collected += it }
                done +=
                    PackageResult(
                        id = chosen.id,
                        name = chosen.name,
                        path = chosen.path,
                        outcome = outcome,
                        output = collected,
                    )
                results = done.toList()
                onUpdate()
            }
        } finally {
            running = false
            onUpdate()
        }
    }
}

/** The installer's options in the app's settings file. */
class PreferencesInstallerOptionsStore(
    private val preferences: SharedPreferences = ShizukuSettings.getPreferences(),
) : InstallerOptionsStore {

    override fun load(): AppInstall.Options =
        AppInstall.Options(
            replace = preferences.getBoolean(KEY_REPLACE, true),
            downgrade = preferences.getBoolean(KEY_DOWNGRADE, false),
            grantAll = preferences.getBoolean(KEY_GRANT_ALL, false),
            allowTest = preferences.getBoolean(KEY_ALLOW_TEST, false),
            keepRunning = preferences.getBoolean(KEY_KEEP_RUNNING, false),
            skipVerification = preferences.getBoolean(KEY_SKIP_VERIFICATION, false),
            bypassLowTargetSdk = preferences.getBoolean(KEY_BYPASS_SDK, false),
            user = preferences.getString(KEY_USER, "current") ?: "current",
            location = preferences.getInt(KEY_LOCATION, 0),
            installerPackage = preferences.getString(KEY_INSTALLER_PACKAGE, null)?.ifBlank { null },
            instant = preferences.getBoolean(KEY_INSTANT, false),
            rollback = preferences.getBoolean(KEY_ROLLBACK, false),
            ignoreDexoptProfile = preferences.getBoolean(KEY_IGNORE_DEXOPT, false),
            dexoptFilter = preferences.getString(KEY_DEXOPT, null)?.ifBlank { null },
            referrer = null,
        )

    override fun save(options: AppInstall.Options) {
        preferences.edit {
            putBoolean(KEY_REPLACE, options.replace)
            putBoolean(KEY_DOWNGRADE, options.downgrade)
            putBoolean(KEY_GRANT_ALL, options.grantAll)
            putBoolean(KEY_ALLOW_TEST, options.allowTest)
            putBoolean(KEY_KEEP_RUNNING, options.keepRunning)
            putBoolean(KEY_SKIP_VERIFICATION, options.skipVerification)
            putBoolean(KEY_BYPASS_SDK, options.bypassLowTargetSdk)
            putString(KEY_USER, options.user)
            putInt(KEY_LOCATION, options.location)
            putString(KEY_INSTALLER_PACKAGE, options.installerPackage)
            putBoolean(KEY_INSTANT, options.instant)
            putBoolean(KEY_ROLLBACK, options.rollback)
            putBoolean(KEY_IGNORE_DEXOPT, options.ignoreDexoptProfile)
            putString(KEY_DEXOPT, options.dexoptFilter)
        }
    }

    companion object {
        const val KEY_REPLACE = "install_replace"
        const val KEY_DOWNGRADE = "install_downgrade"
        const val KEY_GRANT_ALL = "install_grant_all"
        const val KEY_ALLOW_TEST = "install_allow_test"
        const val KEY_KEEP_RUNNING = "install_keep_running"
        const val KEY_SKIP_VERIFICATION = "install_skip_verification"
        const val KEY_BYPASS_SDK = "install_bypass_sdk"
        const val KEY_USER = "install_user"
        const val KEY_LOCATION = "install_location"
        const val KEY_INSTALLER_PACKAGE = "install_installer_package"
        const val KEY_INSTANT = "install_instant"
        const val KEY_ROLLBACK = "install_rollback"
        const val KEY_IGNORE_DEXOPT = "install_ignore_dexopt"
        const val KEY_DEXOPT = "install_dexopt_filter"
    }
}
