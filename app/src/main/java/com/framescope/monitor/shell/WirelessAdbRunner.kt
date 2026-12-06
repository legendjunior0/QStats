package com.framescope.monitor.shell

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.SystemClock
import io.github.rhythmcache.adb.AdbClient
import io.github.rhythmcache.adb.FileKeyProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class WirelessAdbStatus(
    val paired: Boolean = false,
    val connected: Boolean = false,
    val endpoint: String = "",
    val detail: String = "Pair once through Android Wireless debugging."
)

/**
 * QStats' own Android 11+ Wireless ADB host.
 *
 * The RSA identity is stored in app-private files and reused for pairing and
 * every TLS connection. Pairing is a one-time trust operation; thereafter
 * Android's mDNS connect service is discovered whenever the randomized TLS
 * port changes. No Shizuku binder or Shizuku process is used by this runner.
 */
class WirelessAdbRunner(private val context: Context) : ShellRunner {
    private val prefs = context.getSharedPreferences("qstats_wireless_adb", Context.MODE_PRIVATE)
    private val keyProvider = FileKeyProvider(
        File(context.filesDir, "wireless-adb/adbkey"),
        identityComment = "QStats"
    )
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectMutex = Mutex()

    @Volatile private var client: AdbClient? = null
    @Volatile private var lastAttemptAt = 0L
    @Volatile private var lastEndpoint = ""
    private val _status = MutableStateFlow(
        WirelessAdbStatus(
            paired = prefs.getBoolean(KEY_PAIRED, false),
            detail = if (prefs.getBoolean(KEY_PAIRED, false)) {
                "Wireless ADB is paired. Waiting for the device's TLS endpoint."
            } else {
                "Pair once through Android Wireless debugging."
            }
        )
    )
    val status: StateFlow<WirelessAdbStatus> = _status.asStateFlow()
    val isPaired: Boolean get() = prefs.getBoolean(KEY_PAIRED, false)

    /** Pair to Android's mDNS-advertised pairing endpoint using the 6-digit PIN. */
    suspend fun pair(pairingCode: String): String = withContext(Dispatchers.IO) {
        if (!pairingCode.matches(Regex("\\d{6}"))) {
            return@withContext "Enter the six-digit code shown by Wireless debugging."
        }
        val endpoint = discoverEndpoint(PAIRING_SERVICE)
            ?: return@withContext "Pairing endpoint not found. Keep Wireless debugging enabled, open " +
                "“Pair device with pairing code”, and ensure QStats is allowed on the local network."
        val result = runCatching {
            AdbClient.pairTls(endpoint.host, endpoint.port, pairingCode, keyProvider)
        }.getOrElse { return@withContext "Wireless pairing failed: ${it.message ?: it.javaClass.simpleName}" }
        result.exceptionOrNull()?.let {
            return@withContext "Wireless pairing failed: ${it.message ?: it.javaClass.simpleName}"
        }
        prefs.edit().putBoolean(KEY_PAIRED, true).apply()
        _status.value = WirelessAdbStatus(
            paired = true,
            connected = false,
            detail = "Pairing accepted. Finding the secure ADB connection…"
        )
        val connected = connect(force = true)
        if (connected) {
            "Paired successfully. QStats now has its own Wireless ADB shell and will reconnect to the advertised port automatically."
        } else {
            "Pairing succeeded and is saved. The secure ADB port is not visible yet; leave Wireless debugging enabled and tap Reconnect."
        }
    }

    suspend fun reconnect(): Boolean = connect(force = true)

    override suspend fun isAvailable(): Boolean {
        if (!isPaired) return false
        return connect(force = false)
    }

    override suspend fun unavailableReason(): String = status.value.detail

    override suspend fun exec(command: String, timeoutMs: Long): ShellResult = withContext(Dispatchers.IO) {
        if (!connect(force = false)) {
            throw ShellUnavailable(status.value.detail.ifBlank { "Wireless ADB is not connected." })
        }
        val active = client ?: throw ShellUnavailable("Wireless ADB connection was lost.")
        try {
            val result = kotlinx.coroutines.withTimeout(timeoutMs.coerceIn(1_000L, 30_000L)) {
                active.shell(command)
            }
            ShellResult(
                code = result.exitCode,
                out = result.stdoutText,
                err = result.stderrText,
                status = if (result.isSuccess) ShellExecutionStatus.SUCCESS else ShellExecutionStatus.FAILURE
            )
        } catch (error: Exception) {
            closeClient()
            _status.value = _status.value.copy(
                connected = false,
                detail = "Wireless ADB dropped; reconnecting automatically. ${error.message.orEmpty()}"
            )
            throw ShellUnavailable(error.message ?: "Wireless ADB shell failed.")
        }
    }

    private suspend fun connect(force: Boolean): Boolean = connectMutex.withLock {
        client?.let { if (!it.isClosed) return@withLock true }
        if (!isPaired) return@withLock false

        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastAttemptAt < CONNECT_RETRY_MS) return@withLock false
        lastAttemptAt = now
        closeClient()

        val endpoint = discoverEndpoint(CONNECT_SERVICE)
        if (endpoint == null) {
            _status.value = WirelessAdbStatus(
                paired = true,
                connected = false,
                detail = "Paired, but Wireless debugging is not advertising its TLS endpoint. Keep it enabled."
            )
            return@withLock false
        }

        val opened = runCatching {
            AdbClient.connectTls(endpoint.host, endpoint.port, keyProvider)
        }.getOrElse {
            _status.value = WirelessAdbStatus(
                paired = true,
                connected = false,
                endpoint = "${endpoint.host}:${endpoint.port}",
                detail = "Paired; TLS reconnect failed: ${it.message ?: it.javaClass.simpleName}"
            )
            return@withLock false
        }

        val probe = runCatching { opened.shell("echo QSTATS_WIRELESS_ADB_OK") }
            .getOrElse {
                runCatching { opened.close() }
                _status.value = WirelessAdbStatus(
                    paired = true,
                    connected = false,
                    endpoint = "${endpoint.host}:${endpoint.port}",
                    detail = "TLS connected, but the shell probe failed: ${it.message.orEmpty()}"
                )
                return@withLock false
            }
        if (!probe.stdoutText.contains("QSTATS_WIRELESS_ADB_OK")) {
            runCatching { opened.close() }
            return@withLock false
        }

        client = opened
        lastEndpoint = "${endpoint.host}:${endpoint.port}"
        _status.value = WirelessAdbStatus(
            paired = true,
            connected = true,
            endpoint = lastEndpoint,
            detail = "QStats Wireless ADB connected independently of Shizuku."
        )
        true
    }

    private data class Endpoint(val host: String, val port: Int)

    private suspend fun discoverEndpoint(serviceMarker: String): Endpoint? {
        val multicastLock = runCatching {
            wifi?.createMulticastLock("QStatsWirelessAdb").apply {
                this?.setReferenceCounted(false)
                this?.acquire()
            }
        }.getOrNull()

        return try {
            withTimeoutOrNull(DISCOVERY_TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    val claimed = AtomicBoolean(false)
                    val stopped = AtomicBoolean(false)
                    lateinit var listener: NsdManager.DiscoveryListener
                    fun stopDiscovery() {
                        if (stopped.compareAndSet(false, true)) {
                            runCatching { nsd.stopServiceDiscovery(listener) }
                        }
                    }
                    listener = object : NsdManager.DiscoveryListener {
                        override fun onDiscoveryStarted(serviceType: String) = Unit
                        override fun onDiscoveryStopped(serviceType: String) = Unit
                        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                            stopDiscovery()
                            if (continuation.isActive) continuation.resumeWithException(
                                IllegalStateException("mDNS discovery failed (code $errorCode)")
                            )
                        }
                        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
                        override fun onServiceLost(serviceInfo: NsdServiceInfo) = Unit
                        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                            if (!serviceInfo.serviceType.contains(serviceMarker, ignoreCase = true) ||
                                !claimed.compareAndSet(false, true)
                            ) return
                            // Keep discovery alive until resolveService returns the
                            // endpoint; stopping it before resolution can invalidate
                            // the result on some Android releases.
                            runCatching {
                                nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                                        stopDiscovery()
                                        if (continuation.isActive) continuation.resumeWithException(
                                            IllegalStateException("Could not resolve ADB service (code $errorCode)")
                                        )
                                    }
                                    override fun onServiceResolved(info: NsdServiceInfo) {
                                        stopDiscovery()
                                        val address: InetAddress? = info.host
                                        val host = address?.hostAddress
                                        if (host.isNullOrBlank() || info.port !in 1..65535) {
                                            if (continuation.isActive) continuation.resumeWithException(
                                                IllegalStateException("ADB service returned an invalid address")
                                            )
                                        } else if (continuation.isActive) {
                                            continuation.resume(Endpoint(host, info.port))
                                        }
                                    }
                                })
                            }.onFailure {
                                stopDiscovery()
                                if (continuation.isActive) continuation.resumeWithException(it)
                            }
                        }
                    }
                    continuation.invokeOnCancellation { stopDiscovery() }
                    runCatching {
                        nsd.discoverServices(serviceMarker, NsdManager.PROTOCOL_DNS_SD, listener)
                    }.onFailure {
                        stopDiscovery()
                        if (continuation.isActive) continuation.resumeWithException(it)
                    }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        } finally {
            runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
        }
    }

    private fun closeClient() {
        val previous = client
        client = null
        runCatching { previous?.close() }
    }

    fun cleanup() {
        closeClient()
        _status.value = _status.value.copy(connected = false)
    }

    companion object {
        private const val KEY_PAIRED = "paired_once"
        private const val PAIRING_SERVICE = "_adb-tls-pairing._tcp."
        private const val CONNECT_SERVICE = "_adb-tls-connect._tcp."
        private const val DISCOVERY_TIMEOUT_MS = 9_000L
        private const val CONNECT_RETRY_MS = 4_000L
    }
}
