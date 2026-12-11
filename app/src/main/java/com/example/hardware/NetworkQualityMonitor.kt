package com.example.hardware

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class NetworkStatus(val labelKu: String) {
    FAST("خێرا (گونجاو بۆ 4K)"),
    MODERATE("مامناوەند"),
    SLOW("خەتی خاو (پێشینەی دەنگ)"),
    OFFLINE("پچڕانی ئینتەرنێت")
}

class NetworkQualityMonitor(context: Context) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _networkStatus = MutableStateFlow(NetworkStatus.FAST)
    val networkStatus: StateFlow<NetworkStatus> = _networkStatus.asStateFlow()

    private val _estimatedDownKbps = MutableStateFlow(0)
    val estimatedDownKbps: StateFlow<Int> = _estimatedDownKbps.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNow()
        }

        override fun onLost(network: Network) {
            refreshNow()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            evaluateCapabilities(networkCapabilities)
        }
    }

    init {
        refreshNow()
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
        }
    }

    fun refreshNow() {
        val activeNetwork = connectivityManager.activeNetwork
        if (activeNetwork == null) {
            _networkStatus.value = NetworkStatus.OFFLINE
            _estimatedDownKbps.value = 0
            return
        }
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
        if (caps == null) {
            _networkStatus.value = NetworkStatus.OFFLINE
            _estimatedDownKbps.value = 0
            return
        }
        evaluateCapabilities(caps)
    }

    private fun evaluateCapabilities(caps: NetworkCapabilities) {
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) {
            _networkStatus.value = NetworkStatus.OFFLINE
            _estimatedDownKbps.value = 0
            return
        }

        val downKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
        val upKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)
        _estimatedDownKbps.value = downKbps

        val notCongested = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_CONGESTED)
        } else {
            true
        }
        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val effectiveMin = minOf(
            if (downKbps > 0) downKbps else 10000,
            if (upKbps > 0) upKbps else 4000
        )

        _networkStatus.value = when {
            !notCongested || effectiveMin < 1800 -> NetworkStatus.SLOW
            isCellular && effectiveMin < 6000 -> NetworkStatus.MODERATE
            effectiveMin < 6000 -> NetworkStatus.MODERATE
            else -> NetworkStatus.FAST
        }
    }

    fun release() {
        runCatching {
            connectivityManager.unregisterNetworkCallback(callback)
        }
    }
}
