package com.harrykeen.surf

import android.Manifest
import com.thelightphone.sdk.callRemoteServiceMethod
import com.thelightphone.sdk.shared.LightServiceMethod
import com.thelightphone.sdk.shared.getOrNull
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

/** Coarse is plenty to say which spots are near; it never leaves the phone. */
internal const val LOCATION_PERMISSION = Manifest.permission.ACCESS_COARSE_LOCATION

private const val LOCATION_WAIT_SECONDS = 10

/**
 * The phone's position from LightOS: a current fix if one arrives within a few
 * seconds, else the default location set on the Light dashboard. Holds a
 * location-updates lease only while waiting, and always gives it back.
 * (The same as the Tide tool.)
 */
internal suspend fun lightOsLocation(): Pair<Double, Double>? {
    try {
        callRemoteServiceMethod(LightServiceMethod.RequestLocationUpdates, Unit)
        repeat(LOCATION_WAIT_SECONDS) {
            val fix = callRemoteServiceMethod(LightServiceMethod.GetCurrentLocation, Unit).getOrNull()
            val lat = fix?.latitude
            val lon = fix?.longitude
            if (lat != null && lon != null) return lat to lon
            delay(1.seconds)
        }
    } finally {
        withContext(NonCancellable) {
            callRemoteServiceMethod(LightServiceMethod.ReleaseLocationUpdates, Unit)
        }
    }
    val home = callRemoteServiceMethod(LightServiceMethod.GetDefaultLocation, Unit).getOrNull()
    val lat = home?.latitude ?: return null
    val lon = home.longitude ?: return null
    return lat to lon
}

/** "3.2 km" under 10 km, whole kilometres beyond. */
internal fun formatKm(km: Double): String = if (km < 10) "%.1f km".format(km) else "${km.roundToInt()} km"
