package com.saathi.app.sos

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import com.saathi.app.model.SosLocationState
import com.saathi.app.model.SosLocationStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

class SosLocationProvider(private val context: Context) {

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun isLocationEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocation(): SosLocationState {
        if (!hasLocationPermission()) {
            return SosLocationState(
                status = SosLocationStatus.PERMISSION_DENIED,
                statusMessage = "Location permission was denied. SOS sent without GPS link."
            )
        }

        if (!isLocationEnabled()) {
            return SosLocationState(
                status = SosLocationStatus.GPS_DISABLED,
                statusMessage = "GPS / Location is turned off. SOS sent without GPS link."
            )
        }

        val client = LocationServices.getFusedLocationProviderClient(context)
        val tokenSource = CancellationTokenSource()

        val currentLocation: Location? = withTimeoutOrNull(7_000L) {
            runCatching {
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
                    .awaitLocation(tokenSource)
            }.getOrNull()
        }

        val resolvedLocation = currentLocation ?: withTimeoutOrNull(2_000L) {
            runCatching {
                client.lastLocation.awaitLocation(null)
            }.getOrNull()
        }

        return if (resolvedLocation != null) {
            val lat = resolvedLocation.latitude
            val lng = resolvedLocation.longitude
            val mapsUrl = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lng)
            val placeLabel = withTimeoutOrNull(2_500L) {
                resolvePlaceLabel(lat, lng)
            }
            val formattedCoords = String.format(Locale.US, "%.5f, %.5f", lat, lng)
            val statusMessage = if (!placeLabel.isNullOrBlank()) {
                "$placeLabel ($formattedCoords)"
            } else {
                "GPS fixed ($formattedCoords)"
            }
            SosLocationState(
                status = SosLocationStatus.ATTACHED,
                latitude = lat,
                longitude = lng,
                mapsUrl = mapsUrl,
                statusMessage = statusMessage
            )
        } else {
            SosLocationState(
                status = SosLocationStatus.UNAVAILABLE,
                statusMessage = "Unable to lock GPS signal right now. SOS sent without location."
            )
        }
    }

    suspend fun resolvePlaceLabel(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        return runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses: List<Address> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(latitude, longitude, 1) { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1).orEmpty()
                }
            }
            val addr = addresses.firstOrNull() ?: return@runCatching null
            listOfNotNull(
                addr.subLocality?.takeIf { it.isNotBlank() },
                addr.locality?.takeIf { it.isNotBlank() },
                addr.adminArea?.takeIf { it.isNotBlank() }
            ).distinct().take(2).joinToString(", ").ifBlank {
                addr.getAddressLine(0)
            }
        }.getOrNull()
    }

    private suspend fun Task<Location>.awaitLocation(
        cancellationTokenSource: CancellationTokenSource?
    ): Location? = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { location ->
            if (continuation.isActive) continuation.resume(location)
        }
        addOnFailureListener {
            if (continuation.isActive) continuation.resume(null)
        }
        addOnCanceledListener {
            if (continuation.isActive) continuation.resume(null)
        }
        continuation.invokeOnCancellation {
            cancellationTokenSource?.cancel()
        }
    }
}
