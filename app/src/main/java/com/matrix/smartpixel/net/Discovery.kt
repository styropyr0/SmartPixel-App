package com.matrix.smartpixel.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Discovery {
    /** Asks only these addresses whether a device answers there, with no broadcast, so it is cheap enough to repeat. */
    suspend fun probe(context: Context, hosts: Collection<String>, timeoutMs: Int = 900): List<Announcement> =
        if (hosts.isEmpty()) emptyList() else scan(context, timeoutMs, hosts, broadcast = false)

    suspend fun scan(context: Context, timeoutMs: Int = 2000, extraHosts: Collection<String> = emptyList(), broadcast: Boolean = true): List<Announcement> =
        withContext(Dispatchers.IO) {
            val found = LinkedHashMap<String, Announcement>()
            val nonce = SpxCrypto.randomBytes(8)
            val request = byteArrayOf(SpxCrypto.MAGIC, SpxCrypto.DISCOVER) + nonce
            val targets = LinkedHashSet<String>()
            if (broadcast) {
                targets += "255.255.255.255"
                targets += subnetBroadcasts(context)
                targets += "192.168.4.1"
            }
            targets += extraHosts
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = 150
                val deadline = System.currentTimeMillis() + timeoutMs
                var nextSend = 0L
                var rounds = 0
                val buffer = ByteArray(512)
                while (System.currentTimeMillis() < deadline) {
                    if (System.currentTimeMillis() >= nextSend && rounds < 3) {
                        rounds++
                        nextSend = System.currentTimeMillis() + 500
                        for (t in targets) {
                            try {
                                socket.send(DatagramPacket(request, request.size, InetAddress.getByName(t), UDP_PORT))
                            } catch (_: Exception) {
                            }
                        }
                    }
                    val dp = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(dp)
                    } catch (_: java.net.SocketTimeoutException) {
                        continue
                    }
                    val a = Parsers.announce(buffer, dp.length, dp.address.hostAddress ?: continue, nonce) ?: continue
                    found[a.id] = a
                }
            }
            found.values.toList()
        }

    private fun subnetBroadcasts(context: Context): List<String> {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return emptyList()
        val props = cm.getLinkProperties(cm.activeNetwork ?: return emptyList()) ?: return emptyList()
        return props.linkAddresses.mapNotNull { la ->
            val a = la.address as? Inet4Address ?: return@mapNotNull null
            val prefix = la.prefixLength
            if (prefix !in 8..30) return@mapNotNull null
            val ip = a.address.fold(0) { acc, b -> (acc shl 8) or (b.toInt() and 255) }
            val mask = -1 shl (32 - prefix)
            val bc = ip or mask.inv()
            "${(bc ushr 24) and 255}.${(bc ushr 16) and 255}.${(bc ushr 8) and 255}.${bc and 255}"
        }
    }

    @Suppress("DEPRECATION")
    suspend fun mdnsHosts(context: Context, timeoutMs: Long = 2000): List<String> = withContext(Dispatchers.IO) {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return@withContext emptyList()
        val hosts = java.util.Collections.synchronizedSet(LinkedHashSet<String>())
        val listener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {}
            override fun onDiscoveryStarted(serviceType: String?) {}
            override fun onDiscoveryStopped(serviceType: String?) {}
            override fun onServiceLost(serviceInfo: NsdServiceInfo?) {}
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {}
                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        serviceInfo.host?.hostAddress?.let { hosts += it }
                    }
                })
            }
        }
        try {
            nsd.discoverServices("_smartpixel._udp", NsdManager.PROTOCOL_DNS_SD, listener)
            kotlinx.coroutines.delay(timeoutMs)
        } catch (_: Exception) {
        } finally {
            try {
                nsd.stopServiceDiscovery(listener)
            } catch (_: Exception) {
            }
        }
        hosts.toList()
    }
}
