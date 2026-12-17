package moe.shizuku.manager.health

enum class HealthStatus {
    OK,
    NEEDS_ATTENTION,
    OPTIONAL,
    UNKNOWN,
}

sealed interface ExactAlarmState {
    data object NotRequired : ExactAlarmState

    data object Allowed : ExactAlarmState

    data object Missing : ExactAlarmState
}

sealed interface OptionalPermissionState {
    data object NotRequired : OptionalPermissionState

    data object Granted : OptionalPermissionState

    data object Missing : OptionalPermissionState
}

sealed interface HealthAction {
    data object OpenNotifications : HealthAction

    data object RequestLocalNetwork : HealthAction

    data object RequestHotspot : HealthAction

    data object CopyWriteSecureCommand : HealthAction

    data object FixBattery : HealthAction

    data object OpenAppInfo : HealthAction

    data object OpenExactAlarms : HealthAction

    data object GrantUsageAccess : HealthAction

    data object GrantDump : HealthAction

    data object OpenAccessibility : HealthAction
}

enum class HealthCheckId {
    NOTIFICATIONS,
    LOCAL_NETWORK,
    HOTSPOT,
    WRITE_SECURE_SETTINGS,
    BATTERY_OPTIMIZATION,
    BACKGROUND_RESTRICTION,
    EXACT_ALARMS,
    USAGE_ACCESS,
    DUMP,
    ACCESSIBILITY,
    AUTOSTART,
    MIUI_MOBILE_DATA,
}

enum class HealthDetail {
    NOTIFICATIONS_ALLOWED,
    NOTIFICATIONS_BLOCKED,
    LOCAL_NETWORK_GRANTED,
    LOCAL_NETWORK_MISSING,
    HOTSPOT_SUMMARY,
    WRITE_SECURE_GRANTED,
    WRITE_SECURE_MISSING,
    BATTERY_UNRESTRICTED,
    BATTERY_OPTIMIZED,
    BACKGROUND_UNRESTRICTED,
    BACKGROUND_RESTRICTED,
    EXACT_ALARM_ALLOWED,
    EXACT_ALARM_MISSING,
    EXACT_ALARM_NOT_REQUIRED,
    USAGE_ACCESS_SUMMARY,
    DUMP_SUMMARY,
    ACCESSIBILITY_SUMMARY,
    AUTOSTART_MANUAL,
    MIUI_MOBILE_DATA_MANUAL,
}

data class HealthSnapshot(
    val notificationsAllowed: Boolean,
    val localNetwork: OptionalPermissionState,
    val hotspot: OptionalPermissionState,
    val writeSecureSettings: Boolean,
    val batteryUnrestricted: Boolean,
    val backgroundRestricted: Boolean,
    val exactAlarms: ExactAlarmState,
    val usageAccess: Boolean,
    val dump: Boolean,
    val accessibility: Boolean,
    val miui: Boolean,
)

data class HealthEntry(
    val id: HealthCheckId,
    val status: HealthStatus,
    val detail: HealthDetail,
    val action: HealthAction? = null,
)

fun evaluateHealth(snapshot: HealthSnapshot): List<HealthEntry> = buildList {
    add(
        checkEntry(
            HealthCheckId.NOTIFICATIONS,
            passed = snapshot.notificationsAllowed,
            passedDetail = HealthDetail.NOTIFICATIONS_ALLOWED,
            failedDetail = HealthDetail.NOTIFICATIONS_BLOCKED,
            fix = HealthAction.OpenNotifications,
        )
    )
    optionalPermissionEntry(
            state = snapshot.localNetwork,
            id = HealthCheckId.LOCAL_NETWORK,
            grantedDetail = HealthDetail.LOCAL_NETWORK_GRANTED,
            missingDetail = HealthDetail.LOCAL_NETWORK_MISSING,
            action = HealthAction.RequestLocalNetwork,
        )
        ?.let(::add)
    optionalPermissionEntry(
            state = snapshot.hotspot,
            id = HealthCheckId.HOTSPOT,
            grantedDetail = HealthDetail.HOTSPOT_SUMMARY,
            missingDetail = HealthDetail.HOTSPOT_SUMMARY,
            action = HealthAction.RequestHotspot,
        )
        ?.let(::add)
    add(
        checkEntry(
            HealthCheckId.WRITE_SECURE_SETTINGS,
            passed = snapshot.writeSecureSettings,
            passedDetail = HealthDetail.WRITE_SECURE_GRANTED,
            failedDetail = HealthDetail.WRITE_SECURE_MISSING,
            fix = HealthAction.CopyWriteSecureCommand,
        )
    )
    add(
        checkEntry(
            HealthCheckId.BATTERY_OPTIMIZATION,
            passed = snapshot.batteryUnrestricted,
            passedDetail = HealthDetail.BATTERY_UNRESTRICTED,
            failedDetail = HealthDetail.BATTERY_OPTIMIZED,
            fix = HealthAction.FixBattery,
        )
    )
    add(
        checkEntry(
            HealthCheckId.BACKGROUND_RESTRICTION,
            passed = !snapshot.backgroundRestricted,
            passedDetail = HealthDetail.BACKGROUND_UNRESTRICTED,
            failedDetail = HealthDetail.BACKGROUND_RESTRICTED,
            fix = HealthAction.OpenAppInfo,
        )
    )
    add(exactAlarmsEntry(snapshot.exactAlarms))
    add(
        optionalEntry(
            id = HealthCheckId.USAGE_ACCESS,
            granted = snapshot.usageAccess,
            detail = HealthDetail.USAGE_ACCESS_SUMMARY,
            fix = HealthAction.GrantUsageAccess,
        )
    )
    add(
        optionalEntry(
            id = HealthCheckId.DUMP,
            granted = snapshot.dump,
            detail = HealthDetail.DUMP_SUMMARY,
            fix = HealthAction.GrantDump,
        )
    )
    add(
        optionalEntry(
            id = HealthCheckId.ACCESSIBILITY,
            granted = snapshot.accessibility,
            detail = HealthDetail.ACCESSIBILITY_SUMMARY,
            fix = HealthAction.OpenAccessibility,
        )
    )
    // Vendor-specific manual checks sit at the bottom.
    add(
        HealthEntry(
            id = HealthCheckId.AUTOSTART,
            status = HealthStatus.UNKNOWN,
            detail = HealthDetail.AUTOSTART_MANUAL,
            action = HealthAction.OpenAppInfo,
        )
    )
    if (snapshot.miui) {
        add(
            HealthEntry(
                id = HealthCheckId.MIUI_MOBILE_DATA,
                status = HealthStatus.UNKNOWN,
                detail = HealthDetail.MIUI_MOBILE_DATA_MANUAL,
                action = HealthAction.OpenAppInfo,
            )
        )
    }
}

/** A check that passes or needs attention: [fix] is offered only when it fails. */
private fun checkEntry(
    id: HealthCheckId,
    passed: Boolean,
    passedDetail: HealthDetail,
    failedDetail: HealthDetail,
    fix: HealthAction,
): HealthEntry =
    if (passed) HealthEntry(id, HealthStatus.OK, passedDetail)
    else HealthEntry(id, HealthStatus.NEEDS_ATTENTION, failedDetail, fix)

/** An optional extra, one [detail] either way: [fix] is offered only while it is missing. */
private fun optionalEntry(id: HealthCheckId, granted: Boolean, detail: HealthDetail, fix: HealthAction): HealthEntry =
    HealthEntry(id, if (granted) HealthStatus.OK else HealthStatus.OPTIONAL, detail, fix.takeUnless { granted })

private fun optionalPermissionEntry(
    state: OptionalPermissionState,
    id: HealthCheckId,
    grantedDetail: HealthDetail,
    missingDetail: HealthDetail,
    action: HealthAction,
): HealthEntry? =
    when (state) {
        OptionalPermissionState.NotRequired -> null
        OptionalPermissionState.Granted -> HealthEntry(id = id, status = HealthStatus.OK, detail = grantedDetail)
        OptionalPermissionState.Missing ->
            HealthEntry(
                id = id,
                status = HealthStatus.NEEDS_ATTENTION,
                detail = missingDetail,
                action = action,
            )
    }

private fun exactAlarmsEntry(state: ExactAlarmState): HealthEntry =
    when (state) {
        ExactAlarmState.Allowed ->
            HealthEntry(
                id = HealthCheckId.EXACT_ALARMS,
                status = HealthStatus.OK,
                detail = HealthDetail.EXACT_ALARM_ALLOWED,
            )
        ExactAlarmState.Missing ->
            HealthEntry(
                id = HealthCheckId.EXACT_ALARMS,
                status = HealthStatus.NEEDS_ATTENTION,
                detail = HealthDetail.EXACT_ALARM_MISSING,
                action = HealthAction.OpenExactAlarms,
            )
        ExactAlarmState.NotRequired ->
            HealthEntry(
                id = HealthCheckId.EXACT_ALARMS,
                status = HealthStatus.OK,
                detail = HealthDetail.EXACT_ALARM_NOT_REQUIRED,
            )
    }
