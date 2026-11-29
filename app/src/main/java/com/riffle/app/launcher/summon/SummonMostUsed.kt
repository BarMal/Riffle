package com.riffle.app.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName
import com.riffle.core.domain.launcher.apps.InstalledApp
import com.riffle.core.domain.launcher.apps.RecentAppUsage

internal const val SUMMON_MOST_USED_COUNT = 7

/** Most used as the ring shows it: its apps, or (without usage access) a request for it. */
internal data class SummonMostUsed(
    val label: String,
    val hasAccess: Boolean,
    val apps: List<AppIdentity> = emptyList(),
)

/**
 * The apps used most: the [count] with the most time in the foreground, among installed, enabled apps. Riffle itself
 * ([ownPackage]) is left out, as is anything never actually in the foreground.
 */
internal fun summonMostUsedApps(
    usages: List<RecentAppUsage>,
    installed: List<InstalledApp>,
    ownPackage: AppPackageName,
    count: Int = SUMMON_MOST_USED_COUNT,
): List<AppIdentity> {
    val launchable = installed.filter { it.enabled }.groupBy { it.identity.packageName }
    return usages
        .asSequence()
        .filter { it.packageName != ownPackage && it.foregroundMillis > 0 }
        .sortedByDescending(RecentAppUsage::foregroundMillis)
        .mapNotNull { usage -> launchable[usage.packageName]?.first()?.identity }
        .distinct()
        .take(count)
        .toList()
}
