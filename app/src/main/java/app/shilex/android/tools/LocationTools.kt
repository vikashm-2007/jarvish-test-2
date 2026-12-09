package app.shilex.android.tools

import android.Manifest
import app.shilex.android.location.LocationManager
import app.shilex.android.location.LocationResult
import org.json.JSONObject

/** Voice and Gemini tools for Feature 3: GPS Location (foreground-only, user-consented). */
object LocationTools {
    fun all(): List<PhoneTool> = listOf(GetLocation, OpenMaps, ShareLocation)

    private object GetLocation : PhoneTool {
        override val name = "get_location"

        override fun declaration() = Schema.function(
            name,
            "Gets the user's current foreground GPS location (latitude, longitude, address, and accuracy). Never tracks in the background.",
            Schema.boolean("refresh", "Set true to force a fresh GPS fix instead of using a recent snapshot."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val manager = LocationManager(host.context)
            if (!manager.hasLocationPermission()) {
                host.requestPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                return Results.needsPermission("Location")
            }
            val refresh = args.optBoolean("refresh", false)
            return when (val res = manager.getCurrentLocation(forceRefresh = refresh)) {
                is LocationResult.Success -> Results.done(res.snapshot.formatSpoken())
                is LocationResult.PermissionMissing -> {
                    host.requestPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                    Results.needsPermission("Location")
                }
                is LocationResult.Unavailable -> Results.failed("location_unavailable", res.message)
            }
        }
    }

    private object OpenMaps : PhoneTool {
        override val name = "open_maps"

        override fun declaration() = Schema.function(
            name,
            "Opens Google Maps (or another installed maps app) at the user's current location or searching for a nearby place.",
            Schema.string("query", "Optional place or nearby search, e.g. 'nearest hospital' or 'petrol pump'."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val manager = LocationManager(host.context)
            val query = args.text("query").takeIf { it.isNotBlank() }
            val snapshot = if (manager.hasLocationPermission()) {
                (manager.getCurrentLocation(forceRefresh = false) as? LocationResult.Success)?.snapshot
            } else {
                null
            }
            val opened = manager.openInMaps(snapshot, query)
            return if (opened) {
                val target = query?.let { " searching for $it" } ?: " at your location"
                Results.done("Opened Maps$target.")
            } else {
                Results.failed("maps_failed", "Could not open a maps application.")
            }
        }
    }

    private object ShareLocation : PhoneTool {
        override val name = "share_location"

        override fun declaration() = Schema.function(
            name,
            "Opens Android's share sheet with the user's current GPS location ONLY after the user explicitly confirms sharing.",
            Schema.boolean("confirmed", "Must be true only after the user explicitly says yes to sharing their location."),
        )

        override suspend fun run(args: JSONObject, host: ToolHost): JSONObject {
            val confirmed = args.optBoolean("confirmed", false)
            if (!confirmed) {
                return Results.ask(
                    "Do you want to share your current GPS location?",
                    listOf("Yes, share location", "Cancel"),
                )
            }
            val manager = LocationManager(host.context)
            if (!manager.hasLocationPermission()) {
                host.requestPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                return Results.needsPermission("Location")
            }
            return when (val res = manager.getCurrentLocation(forceRefresh = false)) {
                is LocationResult.Success -> {
                    val launched = manager.shareLocation(res.snapshot, userConfirmed = true)
                    if (launched) {
                        Results.done("Opened the share sheet with your location. Choose who to send it to.")
                    } else {
                        Results.failed("share_failed", "Could not open the share sheet.")
                    }
                }
                is LocationResult.PermissionMissing -> {
                    host.requestPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                    Results.needsPermission("Location")
                }
                is LocationResult.Unavailable -> Results.failed("location_unavailable", res.message)
            }
        }
    }
}
