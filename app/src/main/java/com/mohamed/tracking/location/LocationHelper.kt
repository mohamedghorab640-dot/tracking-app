package com.mohamed.tracking.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.core.content.ContextCompat
import java.util.Locale

/** Location helpers using only the Android system LocationManager — no Play Services, no API key. */
object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    fun locationManager(context: Context): LocationManager {
        return context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }

    /** Last known position (GPS first, then network), or null if the phone has none yet. */
    @SuppressLint("MissingPermission")
    fun lastKnownLocation(context: Context): LatLng? {
        if (!hasLocationPermission(context)) return null
        val manager = locationManager(context)
        val gps = runCatching { manager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
        val network = runCatching { manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
        val best = when {
            gps != null && network != null -> if (gps.time >= network.time) gps else network
            gps != null -> gps
            else -> network
        }
        return best?.let { LatLng(it.latitude, it.longitude) }
    }

    /** Request regular updates. Caller must remove the listener when done. */
    @SuppressLint("MissingPermission")
    fun requestUpdates(
        context: Context,
        minTimeMs: Long = 10_000L,
        minDistanceM: Float = 10f,
        onLocation: (LatLng) -> Unit
    ): LocationListener? {
        if (!hasLocationPermission(context)) return null
        val manager = locationManager(context)
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                onLocation(LatLng(location.latitude, location.longitude))
            }
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        // GPS first; network as a fallback so the map works indoors too.
        runCatching {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, minTimeMs, minDistanceM, listener)
        }
        runCatching {
            manager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, minTimeMs, minDistanceM, listener)
        }
        return listener
    }

    fun removeUpdates(context: Context, listener: LocationListener?) {
        if (listener == null) return
        runCatching { locationManager(context).removeUpdates(listener) }
    }

    /** Approximate address in Arabic, or null when offline / unavailable. Never crashes. */
    @Suppress("DEPRECATION")
    fun reverseGeocode(context: Context, latLng: LatLng): String? {
        return try {
            val geocoder = Geocoder(context, Locale("ar"))
            val list = geocoder.getFromLocation(latLng.latitude, latLng.longitude, 1)
            val address = list?.firstOrNull() ?: return null
            // Prefer locality + street, fall back to the first address line.
            val parts = listOfNotNull(
                address.thoroughfare,
                address.subLocality,
                address.locality,
                address.adminArea,
                address.countryName
            ).filter { it.isNotBlank() }.distinct()
            when {
                parts.isNotEmpty() -> parts.joinToString("، ")
                !address.getAddressLine(0).isNullOrBlank() -> address.getAddressLine(0)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Distance in metres between two points. */
    fun distanceInMetres(a: LatLng, b: LatLng): Float {
        val results = FloatArray(1)
        Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, results)
        return results[0]
    }
}
