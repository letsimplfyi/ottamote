package dev.ottamote.protocol

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.Closeable
import java.net.InetAddress

internal data class DiscoveredTv(
    val host: String,
    val name: String,
    val serviceName: String = "",
    val port: Int = AndroidTvProtocol.PAIRING_PORT,
) {
    val label: String get() = name.ifBlank { "Android TV" }
}

/** Listens for Android TV Remote v2 services advertised on the local network via DNS-SD / mDNS. */
internal class TvDiscovery(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val nsd = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifi = appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val multicastLock: WifiManager.MulticastLock? = runCatching {
        wifi?.createMulticastLock("ottamote-mdns")?.apply { setReferenceCounted(true) }
    }.getOrNull()
    private val _devices = MutableStateFlow<Map<String, DiscoveredTv>>(emptyMap())
    val devices = _devices.asStateFlow()

    @Volatile private var discovering = false
    @Volatile private var closed = false
    @Volatile private var restartPending = false

    private val discoveryListener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(serviceType: String) = Unit

        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            discovering = false
            releaseLock()
        }

        override fun onDiscoveryStopped(serviceType: String) {
            discovering = false
            releaseLock()
            if (restartPending && !closed) {
                restartPending = false
                start()
            }
        }

        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            if (!serviceInfo.serviceType.equals(SERVICE_TYPE, ignoreCase = true)) return
            nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit

                override fun onServiceResolved(info: NsdServiceInfo) {
                    val address: InetAddress = runCatching { info.host }.getOrNull() ?: return
                    val host = address.hostAddress?.substringBefore('%') ?: return
                    if (host.isBlank()) return
                    val tv = DiscoveredTv(
                        host = host,
                        name = friendlyName(info),
                        serviceName = info.serviceName,
                        port = info.port.takeIf { it > 0 } ?: AndroidTvProtocol.PAIRING_PORT,
                    )
                    _devices.value = _devices.value + (host to tv)
                }
            })
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
            _devices.value = _devices.value.filterValues { it.serviceName != serviceInfo.serviceName }
        }
    }

    @Synchronized
    fun start() {
        if (closed || discovering) return
        runCatching { multicastLock?.acquire() }
        discovering = true
        runCatching {
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
        }.onFailure {
            discovering = false
            releaseLock()
        }
    }

    @Synchronized
    fun restart() {
        if (!discovering) {
            start()
            return
        }
        restartPending = true
        stop()
    }

    @Synchronized
    fun stop() {
        restartPending = false
        if (!discovering) return
        discovering = false
        runCatching { nsd.stopServiceDiscovery(discoveryListener) }
        releaseLock()
    }

    fun prune(activeHosts: Set<String>) {
        val current = _devices.value
        val filtered = current.filterKeys { it in activeHosts }
        if (filtered.size != current.size) _devices.value = filtered
    }

    override fun close() {
        closed = true
        stop()
    }

    private fun releaseLock() {
        runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
    }

    private fun friendlyName(info: NsdServiceInfo): String {
        val attrs = runCatching { info.attributes }.getOrNull().orEmpty()
        for (key in listOf("name", "fn", "friendly_name", "model", "manufacturer")) {
            val raw = attrs[key] ?: continue
            val value = String(raw, Charsets.UTF_8).trim().trim('"')
            if (value.isNotBlank()) return value
        }
        return info.serviceName
            .replace("_$SERVICE_TYPE", "", ignoreCase = true)
            .replace("_$SERVICE_TYPE.local.", "", ignoreCase = true)
            .trim('-', '_')
            .ifBlank { "Android TV" }
    }

    companion object {
        const val SERVICE_TYPE = "_androidtvremote2._tcp."
    }
}
