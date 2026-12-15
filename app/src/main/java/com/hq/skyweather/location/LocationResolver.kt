package com.hq.skyweather.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * 定位三级兜底：
 * 1. 系统最近一次定位（毫秒级返回，超过 [MAX_CACHED_AGE] 视为不可用）；
 * 2. GMS FusedLocationProvider（仅在有 Google 服务的设备上尝试）；
 * 3. 系统 LocationManager 单次定位（无 GMS 的国产 ROM 上的真正兜底）。
 *
 * 全程带超时，避免定位服务无响应时界面一直卡在「正在定位」。
 */
object LocationResolver {

    private val MAX_CACHED_AGE = 30.minutes
    private val CACHED_TIMEOUT = 1.seconds
    private val FUSED_TIMEOUT = 5.seconds
    private val PLATFORM_TIMEOUT = 6.seconds

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    suspend fun lastKnown(context: Context): Location? {
        if (!hasPermission(context)) return null

        cachedLocation(context)?.let { return it }

        if (hasPlayServices(context)) {
            withTimeoutOrNull(FUSED_TIMEOUT) { requestFused(context) }?.let { return it }
        }
        return withTimeoutOrNull(PLATFORM_TIMEOUT) { requestFromPlatform(context) }
    }

    /** 无 GMS 的设备上 FusedLocationProvider 会直接抛类缺失错误，先判断再调用。 */
    private fun hasPlayServices(context: Context): Boolean = runCatching {
        GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) ==
            ConnectionResult.SUCCESS
    }.getOrDefault(false)

    @SuppressLint("MissingPermission")
    private fun cachedLocation(context: Context): Location? = runCatching {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val now = System.currentTimeMillis()
        manager?.getProviders(true).orEmpty()
            .mapNotNull { provider -> runCatching { manager?.getLastKnownLocation(provider) }.getOrNull() }
            .filter { it.time > 0 && now - it.time <= MAX_CACHED_AGE.inWholeMilliseconds }
            .maxByOrNull { it.time }
    }.getOrNull()

    @SuppressLint("MissingPermission")
    private suspend fun requestFused(context: Context): Location? {
        val client = runCatching { LocationServices.getFusedLocationProviderClient(context) }.getOrNull()
            ?: return null
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_BALANCED_POWER_ACCURACY)
            .setMaxUpdateAgeMillis(MAX_CACHED_AGE.inWholeMilliseconds)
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

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private suspend fun requestFromPlatform(context: Context): Location? =
        suspendCancellableCoroutine { continuation ->
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (manager == null) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }
            val provider = when {
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> null
            }
            if (provider == null) {
                continuation.resume(null)
                return@suspendCancellableCoroutine
            }

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    if (continuation.isActive) continuation.resume(location)
                }

                override fun onProviderDisabled(provider: String) {
                    if (continuation.isActive) continuation.resume(null)
                }
            }

            continuation.invokeOnCancellation {
                runCatching { manager.removeUpdates(listener) }
            }

            val requested = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    manager.getCurrentLocation(
                        provider,
                        null,
                        ContextCompat.getMainExecutor(context),
                        { location -> if (continuation.isActive) continuation.resume(location) },
                    )
                } else {
                    manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                }
            }
            if (requested.isFailure && continuation.isActive) continuation.resume(null)
        }
}