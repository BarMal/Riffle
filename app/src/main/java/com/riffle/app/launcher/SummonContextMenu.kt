package com.riffle.app.launcher

import androidx.compose.runtime.staticCompositionLocalOf
import com.riffle.app.R
import com.riffle.app.launcher.summon.SummonAddStatus
import com.riffle.app.launcher.summon.summonAddTargets
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.summon.SummonSettings

/** "Add to the ring ›": the ring and each collection, as the Library's menu offers them; null with nowhere to add. */
internal fun summonMenuItem(
    summon: SummonSettings,
    app: AppIdentity,
    text: SettingsText,
): ShortcutContextMenuItem? {
    val ring = text.text(R.string.menu_summon_ring)
    val places =
        summonAddTargets(summon, app).map { target ->
            val place = if (target.path.isEmpty()) ring else target.path.joinToString(" › ")
            val label =
                when (target.status) {
                    SummonAddStatus.AVAILABLE -> place
                    SummonAddStatus.ADDED -> text.text(R.string.menu_summon_added, place)
                    SummonAddStatus.FULL -> text.text(R.string.menu_summon_full, place)
                }
            ShortcutContextMenuItem(label, target.action, enabled = target.action != null)
        }
    return places
        .takeIf(List<ShortcutContextMenuItem>::isNotEmpty)
        ?.let { ShortcutContextMenuItem(text.text(R.string.menu_add_to_summon), submenuItems = it) }
}

/** Summon's ring for the Home and Dock menus: set only once the ring has been set up, so a Home that never used Summon
 * does not offer it. */
internal val LocalSummonRing = staticCompositionLocalOf<SummonSettings?> { null }

/** The ring as the Home and Dock menus offer it: once it holds something, whether or not Summon is on now. */
internal fun SummonSettings.forMenus(): SummonSettings? = takeIf { slots.isNotEmpty() || collections.isNotEmpty() }
