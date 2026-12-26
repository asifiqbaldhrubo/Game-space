package com.dhrubo.gameengine.monitoring

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

data class PingResult(val average: Int, val min: Int, val max: Int, val jitter: Int, val failed: Int)

object NetworkTester {
    const val ATTEMPTS = 10

    /** Times TCP connections to port 443. Blocking. */
    fun test(host: String): PingResult? {
        val address = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return null
        val times = (1..ATTEMPTS).mapNotNull {
            val start = System.nanoTime()
            runCatching {
                Socket().use { s -> s.connect(InetSocketAddress(address, 443), 2000) }
                ((System.nanoTime() - start) / 1_000_000).toInt()
            }.getOrNull().also { Thread.sleep(150) }
        }
        if (times.isEmpty()) return null
        val jitter = times.zipWithNext { a, b -> abs(a - b) }.ifEmpty { listOf(0) }.average().toInt()
        return PingResult(times.average().toInt(), times.min(), times.max(), jitter, ATTEMPTS - times.size)
    }

    fun connection(context: Context): String {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "Offline"
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            else -> "Other"
        }
        val online = if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) "online" else "no internet"
        return "$type, $online, about ${caps.linkDownstreamBandwidthKbps / 1000} Mbps down (estimate)"
    }
}
