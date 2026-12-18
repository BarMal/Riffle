@file:Suppress("MatchingDeclarationName") // The item and the lists built from it read as one file.

package com.riffle.app.launcher.summon

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.riffle.app.R
import com.riffle.app.launcher.LauncherShellAction
import com.riffle.core.domain.launcher.summon.SUMMON_POSITION_COUNT

/**
 * One thing the reach-through ring's top level holds that can be run without the gesture: at ring [position] (the
 * direction it sits in), and [inside] the collection that holds it, when it does. [action] runs it.
 */
internal class ReachAccessItem(
    val position: Int,
    val label: String,
    val inside: String?,
    val action: LauncherShellAction,
    /** What draws it where it is listed with an icon. */
    val entry: SummonEntry,
)

/**
 * The non-gesture route to the ring: each position's item by name and direction. An app, a glance or an action runs;
 * All apps opens the Library; a collection or Favourites lists the apps inside it, since opening one is only a gesture.
 */
internal fun summonReachAccessItems(model: SummonReachModel): List<ReachAccessItem> =
    (0 until SUMMON_POSITION_COUNT).flatMap { position ->
        when (val entry = model.topAt(position)) {
            null -> emptyList()
            is SummonEntry.Folder ->
                if (entry.id == ALL_APPS_ID) {
                    listOf(ReachAccessItem(position, entry.label, null, LauncherShellAction.OpenAppDrawer, entry))
                } else {
                    appsIn(position, entry.label, entry.apps)
                }
            is SummonEntry.Favourites -> appsIn(position, entry.label, entry.apps)
            else ->
                listOfNotNull(
                    summonLaunchAction(entry)?.let { ReachAccessItem(position, entry.label, null, it, entry) },
                )
        }
    }

private fun appsIn(
    position: Int,
    inside: String,
    apps: List<SummonEntry.App>,
): List<ReachAccessItem> =
    apps.map { ReachAccessItem(position, it.label, inside, LauncherShellAction.LaunchApp(it.identity), it) }

/** TalkBack's route to everything the reach-through ring holds, plus the menu and settings (AGENTS.md). */
@Composable
internal fun rememberSummonReachAccessibilityActions(
    model: SummonReachModel,
    onAction: (LauncherShellAction) -> Unit,
    openMenu: () -> Unit,
): List<CustomAccessibilityAction> {
    val context = LocalContext.current
    val menuLabel = stringResource(R.string.summon_menu_open)
    val settingsLabel = stringResource(R.string.summon_menu_settings)
    return remember(model, menuLabel, settingsLabel) {
        summonReachAccessItems(model).map { item ->
            CustomAccessibilityAction(reachAccessLabel(context.reachStrings(), item)) {
                onAction(item.action)
                true
            }
        } +
            CustomAccessibilityAction(menuLabel) {
                openMenu()
                true
            } +
            CustomAccessibilityAction(settingsLabel) {
                onAction(LauncherShellAction.OpenSettings)
                true
            }
    }
}

/** "Open Maps, up and right", or "Open Mail in Work, right": what the item is called wherever it is listed. */
internal fun reachAccessLabel(
    string: (Int, Array<out Any>) -> String,
    item: ReachAccessItem,
): String {
    val direction = string(REACH_DIRECTION_LABELS.getValue(item.position), arrayOf<Any>())
    return if (item.inside == null) {
        string(R.string.summon_reach_access_item, arrayOf(item.label, direction))
    } else {
        string(R.string.summon_reach_access_inside, arrayOf(item.label, item.inside, direction))
    }
}

/** The string for each position's direction; [reachDirectionLabel] reads the same table. */
internal val REACH_DIRECTION_LABELS: Map<Int, Int> =
    mapOf(
        0 to R.string.summon_reach_dir_up,
        1 to R.string.summon_reach_dir_up_right,
        2 to R.string.summon_reach_dir_right,
        3 to R.string.summon_reach_dir_down_right,
        4 to R.string.summon_reach_dir_down,
        5 to R.string.summon_reach_dir_down_left,
        6 to R.string.summon_reach_dir_left,
        7 to R.string.summon_reach_dir_up_left,
    )

/** Android's formatted strings as the lookup [reachAccessLabel] takes. */
@Suppress("SpreadOperator") // getString takes its arguments as varargs; the arrays here hold at most three.
internal fun Context.reachStrings(): (Int, Array<out Any>) -> String = { id, args -> getString(id, *args) }
