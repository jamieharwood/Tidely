package com.tidely.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

@SuppressLint("MissingPermission")
fun readBestLocation(context: Context): Location? {
    if (!hasLocationPermission(context)) return null
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    return providers.mapNotNull { provider ->
        try {
            if (manager.isProviderEnabled(provider) || provider == LocationManager.PASSIVE_PROVIDER) {
                manager.getLastKnownLocation(provider)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }.maxByOrNull { it.time }
}

@SuppressLint("MissingPermission")
fun requestCurrentLocation(
    context: Context,
    timeoutMs: Long = 8_000L,
    onResult: (Location?) -> Unit,
) {
    val last = readBestLocation(context)
    if (last != null && System.currentTimeMillis() - last.time < 5 * 60_000L) {
        onResult(last)
        return
    }
    if (!hasLocationPermission(context)) {
        onResult(last)
        return
    }
    val manager = context.getSystemService(LocationManager::class.java)
    if (manager == null) {
        onResult(last)
        return
    }
    val main = Handler(Looper.getMainLooper())
    var finished = false
    val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (finished) return
            finished = true
            try {
                manager.removeUpdates(this)
            } catch (_: Exception) {
            }
            onResult(location)
        }

        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
    }
    val timeout = Runnable {
        if (finished) return@Runnable
        finished = true
        try {
            manager.removeUpdates(listener)
        } catch (_: Exception) {
        }
        onResult(last)
    }
    val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
    var requested = false
    for (provider in providers) {
        try {
            if (manager.isProviderEnabled(provider)) {
                manager.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                requested = true
            }
        } catch (_: Exception) {
        }
    }
    if (!requested) {
        onResult(last)
        return
    }
    main.postDelayed(timeout, timeoutMs)
}
