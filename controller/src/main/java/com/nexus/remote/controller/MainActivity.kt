\
package com.nexus.remote.controller

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NexusControllerScreen() }
    }
}

@Composable
private fun NexusControllerScreen() {
    var pairingAddress by remember { mutableStateOf("") }
    var deviceStatus by remember { mutableStateOf<JSONObject?>(null) }
    var connectionMessage by remember { mutableStateOf("Belum terhubung") }
    var isConnecting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    MaterialTheme {
        Scaffold { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text("NEXUS Remote", style = MaterialTheme.typography.headlineMedium)
                    Text("Controller • Android ${android.os.Build.VERSION.RELEASE}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    ElevatedCard {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Hubungkan Client", style = MaterialTheme.typography.titleLarge)
                            Text("Tempel alamat pairing dari HP Client. Untuk tahap ini, kedua HP harus berada di Wi-Fi yang sama.")
                            OutlinedTextField(
                                value = pairingAddress,
                                onValueChange = { pairingAddress = it.trim() },
                                label = { Text("Alamat pairing") },
                                placeholder = { Text("http://192.168.x.x:8765/pair?token=...") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )
                            Button(
                                enabled = pairingAddress.startsWith("http://") && !isConnecting,
                                onClick = {
                                    isConnecting = true
                                    connectionMessage = "Menghubungkan…"
                                    scope.launch {
                                        val result = kotlinx.coroutines.withContext(Dispatchers.IO) {
                                            fetchDeviceStatus(pairingAddress)
                                        }
                                        deviceStatus = result
                                        connectionMessage = if (result != null) "Terhubung • jaringan lokal" else "Gagal terhubung. Periksa Wi-Fi, alamat, dan token."
                                        isConnecting = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (isConnecting) "Menghubungkan…" else "Hubungkan perangkat") }
                            Text(connectionMessage, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                item {
                    ElevatedCard {
                        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Informasi Client", style = MaterialTheme.typography.titleLarge)
                            val status = deviceStatus
                            if (status == null) {
                                Text("Belum ada data perangkat.")
                            } else {
                                StatusLine("Perangkat", status.optString("device", "—"))
                                StatusLine("Android", status.optString("android", "—") + " (API ${status.optInt("api")})")
                                StatusLine("Baterai", "${status.optInt("batteryPercent")}%")
                                StatusLine("Pengisian daya", if (status.optBoolean("charging")) "Mengisi" else "Tidak mengisi")
                                StatusLine("Koneksi", if (status.optBoolean("online")) "Online" else "Offline")
                            }
                        }
                    }
                }
                item {
                    Text(
                        "Pairing QR saat ini ditampilkan di Client; masukkan URL pairing secara manual di Controller. Polling status berjalan saat tombol Hubungkan ditekan. Remote screen dan kontrol belum tersedia.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value)
    }
}

private fun fetchDeviceStatus(pairingAddress: String): JSONObject? {
    return try {
        val uri = pairingAddress.trim()
        val base = uri.substringBefore("/pair")
        val token = uri.substringAfter("token=", "")
        if (base.isBlank() || token.isBlank()) return null
        val connection = (URL("$base/status?token=$token").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
        }
        try {
            if (connection.responseCode != 200) return null
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    } catch (_: Exception) { null }
}
