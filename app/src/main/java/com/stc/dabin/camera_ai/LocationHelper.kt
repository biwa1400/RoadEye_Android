package com.yourpackage.location

import android.Manifest
import android.content.Context
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.PermissionChecker.PERMISSION_GRANTED
import com.google.android.gms.location.*

class ContinuousLocationHelper(
    private val context: Context,
    private val callback: (latitude: Double, longitude: Double) -> Unit
) {

    private var fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    private lateinit var locationCallback: LocationCallback

    private var isUpdating = false

    private val locationRequest = LocationRequest.create().apply {
        interval = 6_000 // 10秒更新一次
        fastestInterval = 5_000
        priority = Priority.PRIORITY_HIGH_ACCURACY
    }

    fun startLocationUpdates() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PERMISSION_GRANTED) {
            Log.e("ContinuousLocationHelper", "Location permission not granted")
            return
        }

        if (isUpdating) return // 避免重复启动

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                for (location in result.locations) {
                    callback(location.latitude, location.longitude)
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )
        isUpdating = true
    }

    fun stopLocationUpdates() {
        if (isUpdating) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
            isUpdating = false
        }
    }
}
