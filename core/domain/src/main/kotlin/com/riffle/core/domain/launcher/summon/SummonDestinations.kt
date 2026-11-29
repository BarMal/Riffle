package com.riffle.core.domain.launcher.summon

/** Somewhere an item can be added: the ring itself, or one collection (at whatever depth it sits). */
sealed interface SummonDestination {
    data object Ring : SummonDestination

    data class InCollection(val id: SummonCollectionId) : SummonDestination
}

/** A destination with the names that lead to it, from the ring down ("Work", "Tools"); the ring's path is empty. */
data class SummonDestinationChoice(
    val destination: SummonDestination,
    val path: List<String>,
)

/**
 * Every place an item can go, for an "Add to the ring" picker: the ring, then each collection in the order the ring
 * reaches it (depth first), then any collection not placed anywhere. A collection reached twice is listed once.
 */
fun summonDestinations(settings: SummonSettings): List<SummonDestinationChoice> {
    val listed = linkedMapOf<SummonCollectionId, List<String>>()

    fun visit(
        slots: List<SummonSlot>,
        path: List<String>,
    ) {
        slots.filterIsInstance<SummonSlot.Collection>().forEach { slot ->
            val collection = settings.collection(slot.id) ?: return@forEach
            if (collection.id in listed) return@forEach
            val here = path + collection.name
            listed[collection.id] = here
            visit(collection.items, here)
        }
    }
    visit(settings.slots, emptyList())
    settings.collections.filter { it.id !in listed }.forEach { listed[it.id] = listOf(it.name) }
    return listOf(SummonDestinationChoice(SummonDestination.Ring, emptyList())) +
        listed.map { (id, path) -> SummonDestinationChoice(SummonDestination.InCollection(id), path) }
}

fun SummonSettings.holds(
    destination: SummonDestination,
    slot: SummonSlot,
): Boolean =
    when (destination) {
        SummonDestination.Ring -> slot in slots
        is SummonDestination.InCollection -> slot in collection(destination.id)?.items.orEmpty()
    }

/** Whether the ring shows as many slots as it has room for; collections never fill. */
fun SummonSettings.isFull(destination: SummonDestination): Boolean =
    destination == SummonDestination.Ring && ringSlots.size >= slotCount

/**
 * [slot] added to [destination]: at the end of what the ring shows while it has room (unchanged when it is full), or at
 * the end of a collection.
 */
fun SummonSettings.withSlotIn(
    destination: SummonDestination,
    slot: SummonSlot,
): SummonSettings =
    when (destination) {
        SummonDestination.Ring ->
            if (isFull(destination) || slot in slots) {
                this
            } else {
                copy(slots = slots.toMutableList().apply { add(ringSlots.size, slot) })
            }
        is SummonDestination.InCollection -> withCollectionItem(destination.id, slot)
    }

/**
 * [slot] put at [index] of [destination] (clamped to its end), the items after it moving along; on a full ring the last
 * one it showed moves past the count. Unchanged when [slot] is already there or could not go in that collection.
 */
fun SummonSettings.withSlotInsertedIn(
    destination: SummonDestination,
    slot: SummonSlot,
    index: Int,
): SummonSettings {
    if (holds(destination, slot)) return this
    return when (destination) {
        SummonDestination.Ring ->
            copy(slots = slots.toMutableList().apply { add(index.coerceIn(0, size), slot) })
        is SummonDestination.InCollection -> {
            val added = withCollectionItem(destination.id, slot)
            val items = added.collection(destination.id)?.items.orEmpty()
            if (added == this) {
                this
            } else {
                added.movedCollectionItem(
                    destination.id,
                    items.lastIndex,
                    index.coerceIn(0, items.lastIndex),
                )
            }
        }
    }
}

/** What [destination] shows: the ring's slots up to its count, or a collection's items. */
fun SummonSettings.itemsIn(destination: SummonDestination): List<SummonSlot> =
    when (destination) {
        SummonDestination.Ring -> ringSlots
        is SummonDestination.InCollection -> collection(destination.id)?.items.orEmpty()
    }

/** The item at [index] of what [destination] shows, taken out (a collection stays, only its place goes). */
fun SummonSettings.withoutItemIn(
    destination: SummonDestination,
    index: Int,
): SummonSettings =
    when (destination) {
        SummonDestination.Ring -> removed(index)
        is SummonDestination.InCollection -> withoutCollectionItem(destination.id, index)
    }

/** The item at [index] of what [destination] shows, swapped for [slot] where it stands. */
fun SummonSettings.withItemReplacedIn(
    destination: SummonDestination,
    index: Int,
    slot: SummonSlot,
): SummonSettings {
    if (index !in itemsIn(destination).indices) return this
    return when (destination) {
        SummonDestination.Ring -> copy(slots = slots.toMutableList().apply { set(index, slot) })
        is SummonDestination.InCollection ->
            copy(
                collections =
                    collections.map { c ->
                        if (c.id == destination.id) {
                            c.copy(
                                items = c.items.toMutableList().apply { set(index, slot) },
                            )
                        } else {
                            c
                        }
                    },
            )
    }
}
