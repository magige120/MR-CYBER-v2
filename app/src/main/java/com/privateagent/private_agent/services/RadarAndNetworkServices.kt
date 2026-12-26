package com.privateagent.private_agent.services

import android.content.Context
import android.net.wifi.WifiManager
import com.privateagent.private_agent.data.model.NetworkAuditReport
import com.privateagent.private_agent.data.model.NetworkDevice
import com.privateagent.private_agent.data.model.OverheadAircraft
import com.privateagent.private_agent.data.model.SatellitePass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class AirspaceRadarService(private val client: OkHttpClient) {

    data class AirspaceScanResult(
        val aircraft: List<OverheadAircraft>,
        val iss: SatellitePass?,
        val sourceNote: String
    )

    suspend fun scanOverhead(lat: Double, lon: Double, radiusDeg: Double = 1.5): AirspaceScanResult =
        withContext(Dispatchers.IO) {
            val aircraft = runCatching { fetchOpenSky(lat, lon, radiusDeg) }.getOrDefault(emptyList())
            val iss = runCatching { fetchIss(lat, lon) }.getOrNull()
            val note = buildString {
                append(if (aircraft.isNotEmpty()) "${aircraft.size} aircraft via OpenSky" else "No live OpenSky contacts in range")
                if (iss != null) append(" • ISS tracked")
            }
            AirspaceScanResult(aircraft = aircraft, iss = iss, sourceNote = note)
        }

    private fun fetchOpenSky(lat: Double, lon: Double, radiusDeg: Double): List<OverheadAircraft> {
        val url = "https://opensky-network.org/api/states/all" +
            "?lamin=${lat - radiusDeg}&lomin=${lon - radiusDeg}&lamax=${lat + radiusDeg}&lomax=${lon + radiusDeg}"
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val raw = resp.body?.string().orEmpty()
            val states = JSONObject(raw).optJSONArray("states") ?: return emptyList()
            val list = mutableListOf<OverheadAircraft>()
            for (i in 0 until minOf(states.length(), 15)) {
                val arr = states.optJSONArray(i) ?: continue
                val callsign = arr.optString(1).trim().ifBlank { "UNKNOWN" }
                val country = arr.optString(2).trim().ifBlank { "—" }
                val aLon = arr.optDouble(5, Double.NaN)
                val aLat = arr.optDouble(6, Double.NaN)
                val alt = arr.optDouble(7, 0.0).toInt()
                val vel = arr.optDouble(9, 0.0).toInt()
                val heading = arr.optDouble(10, 0.0).toFloat()
                if (aLat.isNaN() || aLon.isNaN()) continue
                list.add(
                    OverheadAircraft(
                        callsign = callsign,
                        country = country,
                        altitudeM = alt,
                        velocityMs = vel,
                        distanceKm = haversineKm(lat, lon, aLat, aLon),
                        headingDeg = heading
                    )
                )
            }
            return list.sortedBy { it.distanceKm }
        }
    }

    private fun fetchIss(lat: Double, lon: Double): SatellitePass? {
        val req = Request.Builder().url("http://api.open-notify.org/iss-now.json").get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val pos = JSONObject(resp.body?.string().orEmpty()).optJSONObject("iss_position") ?: return null
            val iLat = pos.optString("latitude").toDoubleOrNull() ?: return null
            val iLon = pos.optString("longitude").toDoubleOrNull() ?: return null
            return SatellitePass(
                name = "ISS (ZARYA)",
                latitude = iLat,
                longitude = iLon,
                altitudeKm = 408,
                distanceKm = haversineKm(lat, lon, iLat, iLon)
            )
        }
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }
}

class NetworkAuditService(private val context: Context) {

    suspend fun runAudit(): NetworkAuditReport = withContext(Dispatchers.IO) {
        val localIp = findLocalIpv4() ?: "127.0.0.1"
        val subnet = if (localIp != "127.0.0.1") localIp.substringBeforeLast('.') + ".0/24" else "Offline / Loopback"
        val arpDevices = readArpTable()
        val candidateIps = buildSet {
            addAll(arpDevices.map { it.first })
            if (localIp != "127.0.0.1") {
                val prefix = localIp.substringBeforeLast('.')
                add("$prefix.1")
                add(localIp)
            }
        }

        val devices = candidateIps.take(12).map { ip ->
            val mac = arpDevices.firstOrNull { it.first == ip }?.second ?: "00:00:00:00:00:00"
            val openPorts = COMMON_PORTS.filter { port -> isPortOpen(ip, port, 180) }
            val risk = when {
                23 in openPorts || 21 in openPorts -> "Elevated"
                445 in openPorts || 3389 in openPorts -> "Review"
                else -> "Nominal"
            }
            val hostname = when {
                ip == localIp -> "This Device"
                ip.endsWith(".1") -> "Gateway Router"
                else -> "LAN Host"
            }
            NetworkDevice(ip = ip, mac = mac, hostname = hostname, openPorts = openPorts, riskLevel = risk)
        }

        val summary = if (devices.isEmpty()) {
            "No active LAN peers discovered. Connect to Wi-Fi to run a full subnet sweep."
        } else {
            val flagged = devices.count { it.riskLevel != "Nominal" }
            "Scanned ${devices.size} host(s) on $subnet. $flagged require attention."
        }
        NetworkAuditReport(subnet = subnet, localIp = localIp, devices = devices, summary = summary)
    }

    private fun readArpTable(): List<Pair<String, String>> {
        return runCatching {
            val file = File("/proc/net/arp")
            if (!file.exists()) return emptyList()
            file.readLines().drop(1).mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size >= 4 && parts[3] != "00:00:00:00:00:00") {
                    parts[0] to parts[3]
                } else null
            }
        }.getOrDefault(emptyList())
    }

    private fun findLocalIpv4(): String? {
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress
                    }
                }
            }
        }
        return runCatching {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            @Suppress("DEPRECATION")
            val ipInt = wm?.connectionInfo?.ipAddress ?: 0
            if (ipInt == 0) null
            else "${ipInt and 0xff}.${ipInt shr 8 and 0xff}.${ipInt shr 16 and 0xff}.${ipInt shr 24 and 0xff}"
        }.getOrNull()
    }

    private fun isPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return runCatching {
            Socket().use { s ->
                s.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        }.getOrDefault(false)
    }

    companion object {
        private val COMMON_PORTS = listOf(21, 22, 23, 53, 80, 443, 445, 3389, 8080, 8123)
    }
}
