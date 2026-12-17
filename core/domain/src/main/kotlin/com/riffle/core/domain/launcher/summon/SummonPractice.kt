package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppActivityName
import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.apps.AppPackageName

/** What the practice ring last did, in terms Settings turns into a line of text. Nothing is ever launched. */
sealed interface SummonPracticeResult {
    /** The hold was long enough and the ring appeared. */
    data object Ready : SummonPracticeResult

    data class Opened(
        val label: String,
    ) : SummonPracticeResult

    data class WentInto(
        val label: String,
    ) : SummonPracticeResult

    data object WentBack : SummonPracticeResult

    data class Edit(
        val label: String,
    ) : SummonPracticeResult

    /** Let go in the centre, or tapped before the ring appeared: on Home this opens the menu. */
    data object Menu : SummonPracticeResult

    data object Cancelled : SummonPracticeResult
}

/**
 * The dummy ring Settings lets the user try the feel on: eight positions, two of them categories with a few children.
 * It is walked by the real [SummonReach] reducer, so the hold time and the push-through distance behave as on Home.
 */
object SummonPractice {
    private fun app(name: String): SummonRingNode.App =
        SummonRingNode.App(AppIdentity(AppPackageName("practice.$name"), AppActivityName("practice.$name.Main")), name)

    private fun category(
        name: String,
        vararg apps: String,
    ): SummonRingNode.Category = SummonRingNode.Category(name, apps.map(::app))

    val plan: SummonReachPlan =
        SummonReachPlan(
            listOf(
                app("Maps"),
                app("Camera"),
                category("Tools", "Calculator", "Clock", "Notes", "Files"),
                app("Phone"),
                category("Games", "Chess", "Puzzles", "Cards"),
                app("Music"),
                app("Mail"),
                app("Browser"),
            ),
        )

    /** What a step's [effects] mean for the practice line: the last one that says something, or null for none. */
    fun resultOf(effects: List<SummonReachEffect>): SummonPracticeResult? =
        effects.mapNotNull(::resultOfEffect).lastOrNull()

    private fun resultOfEffect(effect: SummonReachEffect): SummonPracticeResult? =
        when (effect) {
            SummonReachEffect.Armed -> SummonPracticeResult.Ready
            is SummonReachEffect.Launch -> plan.nodeAt(effect.path)?.let { SummonPracticeResult.Opened(it.label) }
            is SummonReachEffect.Entered -> plan.ownerOf(effect.path)?.let { SummonPracticeResult.WentInto(it.label) }
            is SummonReachEffect.WentBack -> SummonPracticeResult.WentBack
            is SummonReachEffect.EditRequested -> plan.nodeAt(effect.path)?.let { SummonPracticeResult.Edit(it.label) }
            SummonReachEffect.MenuRequested, is SummonReachEffect.Tapped -> SummonPracticeResult.Menu
            SummonReachEffect.Cancelled -> SummonPracticeResult.Cancelled
            is SummonReachEffect.Aimed,
            is SummonReachEffect.AimedChip,
            is SummonReachEffect.Recentred,
            is SummonReachEffect.PassedThrough,
            -> null
        }
}
