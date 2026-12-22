package com.fopgang.umpooling.data

/** Builds the EWKT text PostgREST accepts for PostGIS geography columns, and reads points back. */
object GeoPoint {
    fun ewkt(lng: Double, lat: Double): String {
        require(lng in -180.0..180.0 && lat in -90.0..90.0) { "Invalid coordinates" }
        return "SRID=4326;POINT($lng $lat)"
    }

    /**
     * Reads a point as PostgREST returns a geography column: hex EWKB such as
     * "0101000020E6100000…" (little or big endian, with or without SRID), or EWKT text.
     * Returns (lng, lat), or null for anything that is not a 2D point.
     */
    fun parse(value: String?): Pair<Double, Double>? {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) return null
        Regex("""POINT\s*\(\s*(-?[\d.]+)\s+(-?[\d.]+)\s*\)""", RegexOption.IGNORE_CASE).find(text)?.let {
            return valid(it.groupValues[1].toDouble(), it.groupValues[2].toDouble())
        }
        if (text.length % 2 != 0 || !text.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        val bytes = ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
        if (bytes.size < 21) return null
        val little = bytes[0].toInt() == 1
        fun int(at: Int): Long = (0 until 4).fold(0L) { acc, i ->
            val b = bytes[at + if (little) 3 - i else i].toLong() and 0xFF
            (acc shl 8) or b
        }
        fun double(at: Int): Double = java.lang.Double.longBitsToDouble((0 until 8).fold(0L) { acc, i ->
            val b = bytes[at + if (little) 7 - i else i].toLong() and 0xFF
            (acc shl 8) or b
        })
        val type = int(1)
        if (type and 0xFF != 1L) return null // not a point
        val hasSrid = type and 0x20000000L != 0L
        val start = if (hasSrid) 9 else 5
        if (bytes.size < start + 16) return null
        return valid(double(start), double(start + 8))
    }

    private fun valid(lng: Double, lat: Double) =
        if (lng in -180.0..180.0 && lat in -90.0..90.0) lng to lat else null

    /**
     * The campus place a raw location belongs to, so it reads as a name. Bookings and requests store
     * a place's designated pickup point, which can sit nearer another place's centre, so a place's
     * own pickup point counts as well as its centre.
     */
    fun nearestPlace(point: Pair<Double, Double>?): CampusLocation? {
        val (lng, lat) = point ?: return null
        fun distance(place: CampusLocation): Double = listOfNotNull(
            place.pickupLat?.let { pLat -> place.pickupLng?.let { pLng -> Haversine.haversineKm(lat, lng, pLat, pLng) } },
            place.lat?.let { cLat -> place.lng?.let { cLng -> Haversine.haversineKm(lat, lng, cLat, cLng) } },
        ).minOrNull() ?: Double.MAX_VALUE
        return CampusLocationProvider.allLocations.minByOrNull(::distance)?.takeIf { distance(it) < Double.MAX_VALUE }
    }
}
