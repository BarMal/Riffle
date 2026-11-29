package com.riffle.app.launcher.summon

import android.content.Context
import android.location.Geocoder
import com.riffle.core.domain.launcher.summon.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where an address is; null when it cannot be found or the phone has no geocoder. */
internal fun interface SummonGeocoder {
    suspend fun locate(address: String): GeoPoint?
}

internal class AndroidSummonGeocoder(
    private val context: Context,
) : SummonGeocoder {
    // The blocking lookup is the one available on every supported API level; it runs off the main thread.
    @Suppress("DEPRECATION")
    override suspend fun locate(address: String): GeoPoint? =
        if (!Geocoder.isPresent()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { Geocoder(context).getFromLocationName(address, 1) }
                    .getOrNull()
                    ?.firstOrNull()
                    ?.let { GeoPoint(it.latitude, it.longitude) }
            }
        }
}
