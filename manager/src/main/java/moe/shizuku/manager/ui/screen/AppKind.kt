package moe.shizuku.manager.ui.screen

import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import moe.shizuku.manager.R
import moe.shizuku.manager.ui.filter.Clause
import moe.shizuku.manager.ui.filter.FieldId
import moe.shizuku.manager.ui.filter.FilterField
import moe.shizuku.manager.ui.filter.ListFilter
import moe.shizuku.manager.ui.filter.StoredForm

enum class AppKind(@param:StringRes val label: Int) {
    USER(R.string.user),
    SYSTEM(R.string.system),

    /** Disabled with the package manager, or suspended. */
    DISABLED(R.string.disabled),

    /** No launcher entry, as on the Apps tab. */
    HIDDEN(R.string.hidden),
}

internal val KIND_FIELD = FieldId("kind")

private val KIND_FORM = StoredForm.of(AppKind.entries)

/** An uninstalled app has no application record, so it is neither user nor system. */
internal fun PackageInfo.kinds(launcherless: Set<String>): Set<AppKind> {
    val info = applicationInfo
    val installed =
        when {
            info == null -> emptySet()
            info.flags and ApplicationInfo.FLAG_SYSTEM != 0 -> setOf(AppKind.SYSTEM)
            else -> setOf(AppKind.USER)
        }
    val disabled = info != null && (!info.enabled || info.flags and ApplicationInfo.FLAG_SUSPENDED != 0)
    return installed +
        listOfNotNull(AppKind.DISABLED.takeIf { disabled }, AppKind.HIDDEN.takeIf { packageName in launcherless })
}

/** [launcherless] are the package names with no launcher entry. */
internal fun kindField(launcherless: Set<String>): FilterField<PackageInfo, AppKind> =
    FilterField(
        id = KIND_FIELD,
        label = R.string.filter_kind,
        facet = { it.kinds(launcherless) },
        stored = KIND_FORM,
        valueLabel = { stringResource(it.label) },
        known = AppKind.entries,
    )

/** Every list with a Kind field starts with System apps out of the way. */
internal val KIND_DEFAULT = ListFilter(mapOf(KIND_FIELD to Clause(IS_NOT, setOf(KIND_FORM.write(AppKind.SYSTEM)))))
