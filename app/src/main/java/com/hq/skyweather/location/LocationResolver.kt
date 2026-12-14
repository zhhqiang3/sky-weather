package com.hq.skyweather.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.seconds

object LocationResolver {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    /**
     * 先取系统最近一次定位（毫秒级返回），拿不到再向 FusedLocationProvider 请求一次当前位置。
     * 全程带超时，避免定位服务无响应时界面一直卡在「正在定位」。
     */
    suspend fun lastKnown(context: Context): Location? {
        if (!hasPermission(context)) return null

        cachedLocation(context)?.let { return it }

        return withTimeoutOrNull(6.seconds) { requestCurrent(context) }
    }

    @SuppressLint("MissingPermission")
    private fun cachedLocation(context: Context): Location? = runCatching {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        manager?.getProviders(true).orEmpty()
            .mapNotNull { provider -> runCatching { manager?.getLastKnownLocation(provider) }.getOrNull() }
            .filter { it.time > 0 }
            .maxByOrNull { it.time }
    }.getOrNull()

    @SuppressLint("MissingPermission")
    private suspend fun requestCurrent(context: Context): Location? {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            .setMaxUpdateAgeMillis(10.seconds.inWholeMilliseconds)
            .setDurationMillis(4.seconds.inWholeMilliseconds)
            .build()

        return suspendCancellableCoroutine { continuation ->
            val task = runCatching { client.getCurrentLocation(request, null) }.getOrNull()
            if (task == null) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            task.addOnSuccessListener { location -> if (continuation.isActive) continuation.resume(location) }
            task.addOnFailureListener { if (continuation.isActive) continuation.resume(null) }
            task.addOnCanceledListener { if (continuation.isActive) continuation.resume(null) }
        }
    }
}