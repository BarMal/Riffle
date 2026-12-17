package com.riffle.app.launcher

import com.riffle.core.domain.launcher.apps.AppIdentity
import com.riffle.core.domain.launcher.summon.SUMMON_POSITION_COUNT
import com.riffle.core.domain.launcher.summon.SummonCollectionId
import com.riffle.core.domain.launcher.summon.SummonFeel
import com.riffle.core.domain.launcher.summon.SummonPositions
import com.riffle.core.domain.launcher.summon.SummonSlot
import com.riffle.core.domain.launcher.summon.SummonTimings
import com.riffle.core.domain.launcher.summon.SummonUsageRank
import org.json.JSONArray
import org.json.JSONObject

// The ring's eight positions, Summon's feel and its usage snapshot: the parts of the stored settings added with the
// reach-through ring. Every key is optional on read.

internal fun encodePositions(positions: SummonPositions): JSONObject =
    JSONObject()
        .put(
            "positions",
            JSONArray().apply { positions.positions.forEach { put(it?.let(::encodeSummonSlot) ?: JSONObject.NULL) } },
        )
        .put("shelf", JSONArray().apply { positions.shelf.forEach { put(encodeSummonSlot(it)) } })

/** A ring of the wrong size cannot be read, so it counts as not stored (the old slots are used instead). */
internal fun JSONObject.toPositions(): SummonPositions? {
    val ring = optJSONArray("positions")?.takeIf { it.length() == SUMMON_POSITION_COUNT }
    return ring?.let {
        SummonPositions(
            positions = (0 until it.length()).map { index -> it.optJSONObject(index)?.toSummonSlot() },
            shelf = optJSONArray("shelf").slots(),
        )
    }
}

private fun JSONArray?.slots(): List<SummonSlot> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it)?.toSummonSlot() }

internal fun JSONObject.toFeel(defaults: SummonFeel): SummonFeel =
    SummonFeel(
        armMillis = optInt("armMillis", defaults.armMillis),
        pushThroughDp = optInt("pushThroughDp", defaults.pushThroughDp),
    ).clamped()

internal fun encodeUsageRank(rank: SummonUsageRank): JSONObject =
    JSONObject()
        .put("takenAtMillis", rank.takenAtMillis)
        .put(
            "launches",
            JSONArray().apply {
                rank.launches.forEach { (identity, count) ->
                    put(JSONObject().put("identity", encodeAppIdentity(identity)).put("count", count))
                }
            },
        )

internal fun JSONObject.toUsageRank(): SummonUsageRank {
    val array = optJSONArray("launches")
    val launches: Map<AppIdentity, Int> =
        (0 until (array?.length() ?: 0))
            .mapNotNull { array?.optJSONObject(it) }
            .mapNotNull { entry ->
                entry.optJSONObject("identity")?.toAppIdentityOrNull()?.let { it to entry.optInt("count") }
            }
            .toMap()
    return SummonUsageRank(optLong("takenAtMillis", SummonUsageRank.EMPTY.takenAtMillis), launches)
}

/** The enum constant named under [key]; [default] when it is missing or not a name this build knows. */
internal inline fun <reified E : Enum<E>> JSONObject.optEnum(
    key: String,
    default: E,
): E = enumValues<E>().firstOrNull { it.name == optString(key) } ?: default

/** The collection ids listed under [key]; null when the key is missing. */
internal fun JSONObject.optCollectionIds(key: String): List<SummonCollectionId>? =
    optJSONArray(key)?.let { array ->
        (0 until array.length())
            .mapNotNull { array.optString(it).takeIf(String::isNotBlank) }
            .map(::SummonCollectionId)
    }

/** The stored timings, each missing one taken from [defaults]; all of [defaults] when nothing was stored. */
internal fun JSONObject?.toTimings(defaults: SummonTimings): SummonTimings =
    if (this == null) {
        defaults.clamped()
    } else {
        SummonTimings(
            armMillis = optInt("armMillis", defaults.armMillis),
            previewMillis = optInt("previewMillis", defaults.previewMillis),
            acceptMillis = optInt("acceptMillis", defaults.acceptMillis),
            slideMillis = optInt("slideMillis", defaults.slideMillis),
        ).clamped()
    }
