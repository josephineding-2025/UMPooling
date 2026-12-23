package com.fopgang.umpooling.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

/**
 * Real driving-distance routing via the free OSRM demo server, the "primary source"
 * documented in docs/co2-formula.md §1.1. The calibrated Haversine x 1.8 factor is the
 * offline fallback (docs/co2-formula.md calibration note).
 *
 * Privacy: only the two coordinates of the selected locations are sent to OSRM - no user
 * identifier, no device data. Coordinates of public campus places carry no personal
 * information; a custom pin may reflect the user's usual pickup spot, which the privacy
 * notice should mention ("route distance lookups send your selected pickup and drop-off
 * coordinates to a routing service").
 */
object OsrmRoutingClient {

    /** Verified real road distances for previously requested pairs, keyed "lat1,lng1|lat2,lng2". */
    private val cache = ConcurrentHashMap<String, Double>()

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class OsrmResponse(val code: String, val routes: List<OsrmRoute> = emptyList())

    @Serializable
    private data class OsrmRoute(val distance: Double = 0.0, val duration: Double = 0.0)

    /**
     * Real driving distance in km between two coordinates. Returns null when the service
     * is unreachable or the route is impossible; callers fall back to [Haversine.estimateRoadDistanceKm].
     */
    suspend fun roadDistanceKm(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
    ): Double? {
        val key = "$originLat,$originLng|$destLat,$destLng"
        cache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                // alternatives=3: shortest-distance routing can pick residential shortcuts
                // real drivers avoid (e.g. FSKTM to KL Sentral returned 6.9 km while the
                // route a driver actually takes is ~10 km). Among the offered routes the
                // one with the lowest duration best matches real driving behaviour
                // (device feedback 23 Dec).
                val url = "https://router.project-osrm.org/route/v1/driving/" +
                    "$originLng,$originLat;$destLng,$destLat?overview=false&alternatives=3"
                val request = url.let { java.net.URL(it) }
                    .openConnection() as java.net.HttpURLConnection
                request.connectTimeout = 5_000
                request.readTimeout = 8_000
                request.setRequestProperty("User-Agent", "UMPooling/1.0")
                val body = request.inputStream.bufferedReader().use { it.readText() }
                val response = json.decodeFromString(OsrmResponse.serializer(), body)
                if (response.code != "Ok" || response.routes.isEmpty()) return@runCatching null
                val chosen = response.routes.minByOrNull { it.duration } ?: response.routes.first()
                val km = chosen.distance / 1000.0
                if (km <= 0.0 || !km.isFinite()) return@runCatching null
                cache[key] = km
                km
            }.getOrNull()
        }
    }

    /** Cache size, for tests. */
    fun cachedRouteCount(): Int = cache.size

    /** Test hook. */
    fun clearCache() = cache.clear()
}
