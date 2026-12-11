package com.example.techtech

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

class Place(val city: String, val country: String, val countryCode: String)

// coarse location is enough, we only need the city and country.
// the location is not saved anywhere
object LocationHelper {

    // permission is checked in MainActivity before this is called
    @SuppressLint("MissingPermission")
    suspend fun getPlace(context: Context): Place? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        var loc: Location? = null
        for (p in lm.getProviders(true)) {
            val l = lm.getLastKnownLocation(p)
            if (l != null && (loc == null || l.time > loc.time)) loc = l
        }
        if (loc == null) loc = waitForLocation(lm) // nothing saved yet, ask for a new one
        if (loc == null) return null

        val lat = loc.latitude
        val lon = loc.longitude
        return withContext(Dispatchers.IO) {
            try {
                val list = Geocoder(context, Locale.ENGLISH).getFromLocation(lat, lon, 1)
                if (list.isNullOrEmpty()) {
                    null
                } else {
                    val a = list[0]
                    Place(a.locality ?: a.subAdminArea ?: "", a.countryName ?: "", a.countryCode ?: "")
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun waitForLocation(lm: LocationManager): Location? {
        val provider = if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) LocationManager.NETWORK_PROVIDER
        else if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER
        else return null

        return withTimeoutOrNull(10000) {
            suspendCancellableCoroutine { cont ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(location)
                    }

                    // old android versions crash without these
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                }
                lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
                cont.invokeOnCancellation { lm.removeUpdates(listener) }
            }
        }
    }

    // topics that make sense for where the user is
    fun topicsFor(place: Place): List<String> {
        val list = mutableListOf<String>()
        when (place.countryCode) {
            "IE" -> list.add("Dublin pub slang")
            "GB" -> list.add("British slang")
            "US" -> list.add("American slang")
            "AU" -> list.add("Australian slang")
            "CA" -> list.add("Canadian slang")
        }
        list.add("Travel & airport")
        if (place.city != "" && !list.contains(place.city)) list.add(place.city)
        return list
    }
}
