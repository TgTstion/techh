package com.example.techtech

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

// used by the "Near me" chip: location -> city -> topic for the deck
object LocationHelper {

    data class Place(val city: String, val country: String, val countryCode: String)

    fun hasPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        return fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
    }

    // asks for a fresh location, if nothing comes in 5 seconds uses the last known one
    @SuppressLint("MissingPermission") // checked with hasPermission() before calling this
    suspend fun getLocation(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        // only returns the providers we have permission for
        val providers = lm.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER }

        val fresh = withTimeoutOrNull(5000) {
            suspendCancellableCoroutine<Location> { cont ->
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(location)
                    }

                    // these three have to be here for android 10 and older or it crashes
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                for (p in providers) {
                    lm.requestLocationUpdates(p, 0L, 0f, listener, Looper.getMainLooper())
                }
                cont.invokeOnCancellation { lm.removeUpdates(listener) }
            }
        }
        if (fresh != null) return fresh

        var last: Location? = null
        for (p in lm.getProviders(true)) {
            val l = lm.getLastKnownLocation(p) ?: continue
            if (last == null || l.time > last.time) last = l
        }
        return last
    }

    // needs internet, call it on Dispatchers.IO
    fun getPlace(context: Context, location: Location): Place? {
        if (!Geocoder.isPresent()) return null
        @Suppress("DEPRECATION") // the new version is only on android 13+
        val list = Geocoder(context, Locale.ENGLISH).getFromLocation(location.latitude, location.longitude, 1)
        if (list.isNullOrEmpty()) return null

        val a = list[0]
        val city = a.locality ?: a.subAdminArea ?: a.adminArea ?: a.countryName ?: return null
        return Place(city, a.countryName ?: "", a.countryCode ?: "")
    }

    // in Ireland you get the Dublin slang deck, anywhere else words about the city
    fun topicFor(place: Place): String {
        return if (place.countryCode == "IE") "Dublin pub slang" else place.city
    }
}
