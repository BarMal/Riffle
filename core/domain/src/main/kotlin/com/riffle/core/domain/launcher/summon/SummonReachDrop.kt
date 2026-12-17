package com.riffle.core.domain.launcher.summon

import com.riffle.core.domain.launcher.apps.AppIdentity

/** What letting go of a dragged app on the reach-through ring does. */
sealed interface SummonDropOutcome {
    /** Nothing changes: no room, All apps (which is never displaced), or the app is already there. */
    data object Nothing : SummonDropOutcome

    /** The app takes ring position [position]; [settings] hold the result (the previous occupant on the shelf). */
    data class Place(
        val position: Int,
        val settings: SummonSettings,
    ) : SummonDropOutcome

    /** The app goes into the collection [id] the finger was on. */
    data class IntoCollection(
        val id: SummonCollectionId,
    ) : SummonDropOutcome
}

/**
 * Where an app carried from the Library lands on the top level of the reach-through ring: at the aimed position (an
 * empty one is filled; an occupied one takes the app and its occupant goes to the shelf), in the collection when the
 * aimed position holds one, and, with nothing aimed, in the first empty position. All apps is never displaced.
 */
object SummonReachDrop {
    fun decide(
        settings: SummonSettings,
        aimed: Int?,
        app: AppIdentity,
    ): SummonDropOutcome {
        val migrated = settings.migratedToPositions()
        val ring = migrated.ringPositions
        val target = aimed ?: ring.firstEmpty()
        val slot = SummonSlot.App(app)
        val occupant = ring.positions.getOrNull(target)
        return when {
            target !in ring.positions.indices -> SummonDropOutcome.Nothing
            occupant == SummonSlot.AllApps -> SummonDropOutcome.Nothing
            occupant is SummonSlot.Collection -> intoCollection(migrated, occupant, slot)
            else -> placeAt(migrated, ring, target, slot)
        }
    }

    private fun intoCollection(
        settings: SummonSettings,
        occupant: SummonSlot.Collection,
        slot: SummonSlot,
    ): SummonDropOutcome {
        val destination = SummonDestination.InCollection(occupant.id)
        return if (settings.collection(occupant.id) == null || settings.holds(destination, slot)) {
            SummonDropOutcome.Nothing
        } else {
            SummonDropOutcome.IntoCollection(occupant.id)
        }
    }

    private fun placeAt(
        settings: SummonSettings,
        ring: SummonPositions,
        target: Int,
        slot: SummonSlot,
    ): SummonDropOutcome {
        val placed = ring.placed(target, slot)
        return if (placed == ring) {
            SummonDropOutcome.Nothing
        } else {
            SummonDropOutcome.Place(target, settings.withPositions(placed))
        }
    }
}

/** The same ring with nothing below the top level: aiming works, pushing through has nowhere to go. */
fun SummonReachPlan.topOnly(): SummonReachPlan = SummonReachPlan(top.map { it?.withoutChildren() })

private fun SummonRingNode.withoutChildren(): SummonRingNode =
    when (this) {
        is SummonRingNode.App -> copy(children = emptyList())
        is SummonRingNode.Action -> copy(children = emptyList())
        is SummonRingNode.Category -> copy(children = emptyList())
    }
