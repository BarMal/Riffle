package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity
import java.text.Normalizer

/** An installed app as the All apps tree sees it. */
data class SummonAppEntry(
    val identity: AppIdentity,
    val label: String,
)

/** How All apps is laid out: by the alphabet, or by the user's categories. */
enum class SummonAllAppsLayout { ALPHABET, CATEGORIES }

/** What decides the order inside each category. */
enum class SummonCategoryOrder { TITLE, MOST_USED }

/**
 * One position on the All apps ring: an app, or a group that opens another level. Groups are the "ordered levels"; a
 * level never shows more than [MAX_LEVEL_SIZE] children.
 */
sealed interface SummonAppNode {
    val label: String

    data class App(
        val identity: AppIdentity,
        override val label: String,
    ) : SummonAppNode

    data class Group(
        override val label: String,
        val children: List<SummonAppNode>,
        /** The category this group came from, when it came from one. */
        val collection: SummonCollectionId? = null,
    ) : SummonAppNode
}

const val MAX_LEVEL_SIZE = 7
const val MORE_LABEL = "More"

/** Every app below this node, in ring order. */
fun SummonAppNode.leaves(): List<SummonAppNode.App> =
    when (this) {
        is SummonAppNode.App -> listOf(this)
        is SummonAppNode.Group -> children.flatMap { it.leaves() }
    }

/** How many apps sit below this node. */
val SummonAppNode.appCount: Int get() = leaves().size

/** The same group with its children (and theirs) paged so no level has more than [MAX_LEVEL_SIZE]. */
fun SummonAppNode.Group.paged(): SummonAppNode.Group =
    copy(children = pagedLevel(children.map { if (it is SummonAppNode.Group) it.paged() else it }))

/** [nodes] as one level: up to seven as they are, otherwise the first six and a More holding the rest. */
fun pagedLevel(nodes: List<SummonAppNode>): List<SummonAppNode> =
    if (nodes.size <= MAX_LEVEL_SIZE) {
        nodes
    } else {
        nodes.take(MAX_LEVEL_SIZE - 1) + SummonAppNode.Group(MORE_LABEL, pagedLevel(nodes.drop(MAX_LEVEL_SIZE - 1)))
    }

/**
 * How many moves it takes to reach [identity] from a ring showing this tree: the All apps position itself is move 1,
 * each level after it one more. Null when the app is not in the tree.
 */
fun List<SummonAppNode>.movesTo(identity: AppIdentity): Int? = depthOf(identity, 2)

private fun List<SummonAppNode>.depthOf(
    identity: AppIdentity,
    move: Int,
): Int? =
    firstNotNullOfOrNull { node ->
        when (node) {
            is SummonAppNode.App -> move.takeIf { node.identity == identity }
            is SummonAppNode.Group -> node.children.depthOf(identity, move + 1)
        }
    }

/** A label lower-cased with accents folded to their base letters, for comparing and sorting. */
fun foldedLabel(label: String): String =
    Normalizer.normalize(label.trim(), Normalizer.Form.NFD)
        .filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
        .lowercase()

/** The tree for [layout]; categories with no roots fall back to the alphabet. */
fun allAppsTree(
    layout: SummonAllAppsLayout,
    apps: List<SummonAppEntry>,
    collections: List<SummonCollection>,
    roots: List<SummonCollectionId>,
    order: SummonCategoryOrder,
    rank: (AppIdentity) -> Int,
): List<SummonAppNode> =
    if (layout == SummonAllAppsLayout.CATEGORIES && roots.isNotEmpty()) {
        categoryTree(apps, collections, roots, order, rank)
    } else {
        alphabetTree(apps)
    }
