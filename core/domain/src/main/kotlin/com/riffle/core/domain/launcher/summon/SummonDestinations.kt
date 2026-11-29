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
