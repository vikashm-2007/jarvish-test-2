package app.shilex.android.location

import android.net.Uri
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Snapshot of an explicit, user-requested GPS location fix.
 * Kept strictly in memory (no silent background tracking or disk history).
 */
data class LocationSnapshot(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float?,
    val address: String?,
    val timestampMillis: Long,
    val provider: String = "fused",
) {
    fun coordinatesLabel(): String =
        String.format(Locale.US, "%.5f, %.5f", latitude, longitude)

    fun mapsUrl(query: String? = null): String {
        val base = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude)
        return if (query.isNullOrBlank()) {
            base
        } else {
            "https://www.google.com/maps/search/?api=1&query=${Uri.encode(query.trim())}"
        }
    }

    fun geoUri(query: String? = null): String {
        val coords = String.format(Locale.US, "%.6f,%.6f", latitude, longitude)
        return if (query.isNullOrBlank()) {
            "geo:$coords?q=$coords"
        } else {
            "geo:$coords?q=${Uri.encode(query.trim())}"
        }
    }

    fun formatSpoken(): String {
        val place = address?.takeIf { it.isNotBlank() }
        val accuracyPart = accuracyMeters?.let { " Accuracy is about ${it.roundToInt()} meters." }.orEmpty()
        return if (place != null) {
            "You are near $place (${coordinatesLabel()}).$accuracyPart"
        } else {
            "Your coordinates are ${coordinatesLabel()}.$accuracyPart"
        }
    }

    fun formatShareText(): String {
        val placeLine = address?.takeIf { it.isNotBlank() }?.let { "$it\n" }.orEmpty()
        return "${placeLine}Location: ${coordinatesLabel()}\n${mapsUrl()}"
    }

    fun isFresh(nowMillis: Long, maxAgeMillis: Long = DEFAULT_FRESH_MS): Boolean =
        nowMillis - timestampMillis in 0..maxAgeMillis

    companion object {
        const val DEFAULT_FRESH_MS = 2 * 60_000L
    }
}

/**
 * In-memory repository for the most recent explicitly requested GPS snapshot.
 * Never persists user location to disk or tracks in the background.
 */
object LocationRepository {
    @Volatile
    private var latest: LocationSnapshot? = null

    fun current(): LocationSnapshot? = latest

    fun update(snapshot: LocationSnapshot) {
        latest = snapshot
    }

    fun clear() {
        latest = null
    }
}
