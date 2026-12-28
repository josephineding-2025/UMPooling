package com.fopgang.umpooling.coordination

import kotlinx.serialization.Serializable

/** The driver's car as a passenger with a confirmed booking may see it (ride_vehicle, migration 31). */
@Serializable
data class RideVehicle(val model: String? = null, val colour: String? = null, val type: String? = null, val plate: String? = null)

/** "Silver Perodua Myvi · VAB1234": what to look for at the pickup point. Null when nothing is known. */
internal fun RideVehicle.describe(plateOverride: String? = null): String? {
    val car = listOfNotNull(colour?.trim()?.takeIf { it.isNotEmpty() }, model?.trim()?.takeIf { it.isNotEmpty() })
        .joinToString(" ").ifEmpty { null }
    val plateText = (plateOverride ?: plate)?.trim()?.takeIf { it.isNotEmpty() }
    return listOfNotNull(car, plateText).joinToString(" · ").ifEmpty { null }
}
