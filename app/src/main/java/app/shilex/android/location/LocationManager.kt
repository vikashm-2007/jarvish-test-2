package app.shilex.android.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import app.shilex.android.Diag
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

sealed interface LocationResult {
    data class Success(val snapshot: LocationSnapshot) : LocationResult
    data class PermissionMissing(val message: String) : LocationResult
    data class Unavailable(val message: String) : LocationResult
}

/**
 * Foreground-only GPS location manager using [LocationServices.getFusedLocationProviderClient].
 * - Never tracks the user in the background.
 * - Only queries location when explicitly requested by the user.
 * - Never shares location without explicit user confirmation.
 */
class LocationManager(private val context: Context) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasCoarsePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    fun hasLocationPermission(): Boolean = hasFinePermission() || hasCoarsePermission()

    /**
     * Fetches the current foreground GPS location and resolves a human-readable address when
     * Android's [Geocoder] is available. Set [forceRefresh] to true to request a fresh fix.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(forceRefresh: Boolean = false): LocationResult {
        if (!hasLocationPermission()) {
            return LocationResult.PermissionMissing(
                "Location permission is needed. Please allow location access for JARVIS in Settings.",
            )
        }

        if (!forceRefresh) {
            LocationRepository.current()?.takeIf { it.isFresh(System.currentTimeMillis()) }?.let {
                return LocationResult.Success(it)
            }
        }

        val location = if (!forceRefresh) {
            awaitLastLocation() ?: awaitFreshLocation()
        } else {
            awaitFreshLocation() ?: awaitLastLocation()
        } ?: return LocationResult.Unavailable(
            "Unable to get your current location right now. Make sure GPS/Location is turned on.",
        )

        val address = reverseGeocode(location.latitude, location.longitude)
        val snapshot = LocationSnapshot(
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
            address = address,
            timestampMillis = if (location.time > 0L) location.time else System.currentTimeMillis(),
            provider = location.provider ?: "fused",
        )
        LocationRepository.update(snapshot)
        return LocationResult.Success(snapshot)
    }

    /** Opens Google Maps (or another installed maps app) at [snapshot] or with an optional [query]. */
    fun openInMaps(snapshot: LocationSnapshot?, query: String? = null): Boolean {
        val uriString = when {
            snapshot != null -> snapshot.geoUri(query)
            !query.isNullOrBlank() -> "geo:0,0?q=${Uri.encode(query.trim())}"
            else -> "geo:0,0"
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        // Prefer Google Maps if installed, otherwise let any map app handle the geo: URI.
        val googleMaps = Intent(mapsIntent).setPackage(GOOGLE_MAPS_PACKAGE)
        if (googleMaps.resolveActivity(context.packageManager) != null) {
            return runCatching { context.startActivity(googleMaps) }.isSuccess
        }
        if (mapsIntent.resolveActivity(context.packageManager) != null) {
            return runCatching { context.startActivity(mapsIntent) }.isSuccess
        }
        val webUrl = snapshot?.mapsUrl(query) ?: "https://www.google.com/maps"
        val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(webIntent) }.onFailure {
            Diag.w("location: couldn't open maps (${it.javaClass.simpleName})")
        }.isSuccess
    }

    /**
     * Opens the Android system share sheet with the user's location ONLY when [userConfirmed]
     * is explicitly true. Never transmits or shares coordinates silently.
     */
    fun shareLocation(snapshot: LocationSnapshot, userConfirmed: Boolean): Boolean {
        if (!userConfirmed) return false
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "My Current Location")
            putExtra(Intent.EXTRA_TEXT, snapshot.formatShareText())
        }
        val chooser = Intent.createChooser(sendIntent, "Share location").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(chooser) }.onFailure {
            Diag.w("location: couldn't open share chooser (${it.javaClass.simpleName})")
        }.isSuccess
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitLastLocation(): Location? = suspendCancellableCoroutine { cont ->
        fusedClient.lastLocation
            .addOnSuccessListener { location ->
                if (cont.isActive) cont.resume(location)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitFreshLocation(): Location? = suspendCancellableCoroutine { cont ->
        val tokenSource = CancellationTokenSource()
        val priority = if (hasFinePermission()) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }
        cont.invokeOnCancellation { tokenSource.cancel() }
        fusedClient.getCurrentLocation(priority, tokenSource.token)
            .addOnSuccessListener { location ->
                if (cont.isActive) cont.resume(location)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
    }

    private suspend fun reverseGeocode(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    geocoder.getFromLocation(
                        latitude,
                        longitude,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (cont.isActive) cont.resume(formatAddress(addresses.firstOrNull()))
                            }

                            override fun onError(errorMessage: String?) {
                                if (cont.isActive) cont.resume(null)
                            }
                        },
                    )
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    @Suppress("DEPRECATION")
                    val list = geocoder.getFromLocation(latitude, longitude, 1)
                    formatAddress(list?.firstOrNull())
                }.getOrNull()
            }
        }
    }

    private fun formatAddress(address: Address?): String? {
        if (address == null) return null
        val line = address.getAddressLine(0)?.takeIf { it.isNotBlank() }
        if (line != null) return line
        return listOfNotNull(
            address.subLocality,
            address.locality,
            address.adminArea,
            address.countryName,
        ).distinct().joinToString(", ").takeIf { it.isNotBlank() }
    }

    companion object {
        const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    }
}
