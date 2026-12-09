\
package com.nexus.remote.client

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import fi.iki.elonen.NanoHTTPD
import org.json.JSONObject
import java.net.NetworkInterface
import java.security.SecureRandom
import java.util.Base64

class MainActivity : ComponentActivity() {
    private var localServer: DeviceHttpServer? = null
    private var pairingUrl by mutableStateOf("Mencari alamat jaringan...")
    private var serverState by mutableStateOf("Menyiapkan layanan lokal…")
    private var pairingToken: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pairingToken = newToken()
        startLocalServer()
        setContent {
            NexusClientScreen(
                pairingUrl = pairingUrl,
                serverState = serverState,
                deviceName = "${Build.MANUFACTURER} ${Build.MODEL}",
                onRotateToken = {
                    pairingToken = newToken()
                    updatePairingUrl()
                }
            )
        }
    }

    private fun startLocalServer() {
        try {
            localServer = DeviceHttpServer(this, 8765, { pairingToken })
            localServer?.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
            updatePairingUrl()
            serverState = "Layanan lokal aktif • port 8765"
        } catch (e: Exception) {
            serverState = "Gagal memulai layanan: ${e.message ?: "unknown error"}"
        }
    }

    private fun updatePairingUrl() {
        val ip = findLocalIpv4()
        pairingUrl = if (ip == null) {
            "Hubungkan HP ini ke Wi-Fi terlebih dahulu"
        } else {
            "http://$ip:8765/pair?token=$pairingToken"
        }
    }

    private fun findLocalIpv4(): String? {
        return try {
            NetworkInterface.getNetworkInterfaces().toList()
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { !it.isLoopbackAddress && it.hostAddress?.contains(':') == false }
                ?.hostAddress
        } catch (_: Exception) { null }
    }

    private fun newToken(): String {
        val bytes = ByteArray(18)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    override fun onDestroy() {
        localServer?.stop()
        super.onDestroy()
    }
}

private class DeviceHttpServer(
    private val context: Context,
    port: Int,
    private val tokenProvider: () -> String
) : NanoHTTPD(port) {
    override fun serve(session: IHTTPSession): Response {
        val supplied = session.parameters["token"]?.firstOrNull()
        if (supplied == null || supplied != tokenProvider()) {
            return newFixedLengthResponse(Response.Status.FORBIDDEN, "text/plain", "Pairing token invalid")
        }
        return when (session.uri) {
            "/pair" -> newFixedLengthResponse(
                Response.Status.OK, "application/json",
                JSONObject().put("paired", true).put("device", Build.MODEL).toString()
            )
            "/status" -> {
                val battery = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                val charging = battery.isChargingCompat()
                val body = JSONObject()
                    .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
                    .put("android", Build.VERSION.RELEASE)
                    .put("api", Build.VERSION.SDK_INT)
                    .put("batteryPercent", level)
                    .put("charging", charging)
                    .put("online", true)
                newFixedLengthResponse(Response.Status.OK, "application/json", body.toString())
            }
            else -> newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "Not found")
        }
    }
}

private fun BatteryManager.isChargingCompat(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        isCharging
    } else false
}

@Composable
private fun NexusClientScreen(
    pairingUrl: String,
    serverState: String,
    deviceName: String,
    onRotateToken: () -> Unit
) {
    val qr = remember(pairingUrl) { createQr(pairingUrl) }
    MaterialTheme {
        Scaffold { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("NEXUS Client", style = MaterialTheme.typography.headlineMedium)
                Text(deviceName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ElevatedCard {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Pairing lokal", style = MaterialTheme.typography.titleLarge)
                        Text(serverState, color = MaterialTheme.colorScheme.primary)
                        if (qr != null) {
                            Image(
                                bitmap = qr.asImageBitmap(),
                                contentDescription = "QR pairing lokal",
                                modifier = Modifier.fillMaxWidth().height(220.dp)
                            )
                        }
                        Text("Alamat pairing", style = MaterialTheme.typography.labelLarge)
                        SelectionContainerCompat(pairingUrl)
                        Text(
                            "Sambungkan kedua HP ke Wi-Fi yang sama. Masukkan alamat ini pada Controller. Jangan bagikan alamat/token ke orang lain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onRotateToken) { Text("Buat token baru") }
                    }
                }
                Text(
                    "Mode ini hanya menyediakan status perangkat melalui jaringan lokal. Screen sharing dan remote interaction belum diaktifkan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SelectionContainerCompat(value: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium) {
        Text(value, Modifier.fillMaxWidth().padding(10.dp), style = MaterialTheme.typography.bodySmall)
    }
}

private fun createQr(value: String): Bitmap? {
    if (!value.startsWith("http://")) return null
    return try {
        val matrix = MultiFormatWriter().encode(value, BarcodeFormat.QR_CODE, 600, 600)
        Bitmap.createBitmap(600, 600, Bitmap.Config.RGB_565).also { bitmap ->
            for (x in 0 until 600) for (y in 0 until 600) {
                bitmap.setPixel(x, y, if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            }
        }
    } catch (_: Exception) { null }
}
