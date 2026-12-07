package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.location.Location
import com.example.domain.model.GeoRegion
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class GeoDetectionResult(
    val region: GeoRegion,
    val latitude: Double?,
    val longitude: Double?,
    val fromLocationSensor: Boolean
)

class GeoWallpaperManager(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    /**
     * Performs a single battery-safe balanced-power location check when permission is granted.
     * Never runs continuous GPS polling.
     */
    @SuppressLint("MissingPermission")
    suspend fun detectCurrentRegionOnce(): GeoDetectionResult? {
        if (!hasLocationPermission()) return null
        val client = LocationServices.getFusedLocationProviderClient(context)

        // Try cached lastLocation first to avoid waking radio unnecessarily
        val cachedLocation = suspendCancellableCoroutine<Location?> { cont ->
            client.lastLocation
                .addOnSuccessListener { loc -> cont.resume(loc) }
                .addOnFailureListener { cont.resume(null) }
        }
        if (cachedLocation != null) {
            return GeoDetectionResult(
                region = GeoRegion.resolveFromCoordinates(cachedLocation.latitude, cachedLocation.longitude),
                latitude = cachedLocation.latitude,
                longitude = cachedLocation.longitude,
                fromLocationSensor = true
            )
        }

        // Single one-shot balanced accuracy request
        val tokenSource = CancellationTokenSource()
        val freshLocation = suspendCancellableCoroutine<Location?> { cont ->
            cont.invokeOnCancellation { tokenSource.cancel() }
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, tokenSource.token)
                .addOnSuccessListener { loc -> cont.resume(loc) }
                .addOnFailureListener { cont.resume(null) }
        } ?: return null

        return GeoDetectionResult(
            region = GeoRegion.resolveFromCoordinates(freshLocation.latitude, freshLocation.longitude),
            latitude = freshLocation.latitude,
            longitude = freshLocation.longitude,
            fromLocationSensor = true
        )
    }
}
