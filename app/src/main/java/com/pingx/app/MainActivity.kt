package com.pingx.app

import android.app.Activity
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import kotlin.math.abs

private val Navy = Color(0xFF090E1B)
private val Panel = Color(0xFF141D30)
private val Blue = Color(0xFF3987FF)
private val Muted = Color(0xFF9AAAC4)
private val Green = Color(0xFF31D69A)
private val Red = Color(0xFFFF7777)

private data class Target(val name: String, val host: String)
private data class ResultRow(
    val network: String, val name: String, val host: String,
    val median: Long?, val jitter: Long?, val failed: Int, val successful: Int
)
private data class NetChoice(val network: Network, val label: String)

private class PingXTunnel : Tunnel {
    override fun getName(): String = "PingX"
    override fun onStateChange(newState: Tunnel.State) { }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PingXScreen(this) }
    }
}

@Composable
private fun PingXScreen(context: ComponentActivity) {
    val scope = rememberCoroutineScope()
    val backend = remember { GoBackend(context.applicationContext) }
    val tunnel = remember { PingXTunnel() }
    var game by remember { mutableStateOf("All games") }
    var mode by remember { mutableStateOf("Both available") }
    var gameMenuOpen by remember { mutableStateOf(false) }
    var runningTests by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf("Ready to test your connection") }
    var results by remember { mutableStateOf<List<ResultRow>>(emptyList()) }
    var wgConfig by remember { mutableStateOf<Config?>(null) }
    var vpnState by remember { mutableStateOf("No tunnel connected") }
    var vpnBusy by remember { mutableStateOf(false) }
    val targets = remember {
        listOf(Target("Cloudflare", "1.1.1.1"), Target("Google", "8.8.8.8"), Target("Quad9", "9.9.9.9"))
    }

    fun connectTunnel() {
        val cfg = wgConfig
        if (cfg == null) {
            vpnState = "Import a valid WireGuard .conf file first."
            return
        }
        scope.launch {
            vpnBusy = true
            vpnState = "Starting secure WireGuard tunnel…"
            try {
                val state = withContext(Dispatchers.IO) {
                    backend.setState(tunnel, Tunnel.State.UP, cfg)
                }
                vpnState = if (state == Tunnel.State.UP) "Connected • WireGuard active" else "Tunnel did not reach UP state."
            } catch (e: Exception) {
                vpnState = "Connection failed: ${e.message ?: "check the configuration and relay"}"
            } finally {
                vpnBusy = false
            }
        }
    }

    fun disconnectTunnel() {
        scope.launch {
            vpnBusy = true
            try {
                withContext(Dispatchers.IO) {
                    backend.setState(tunnel, Tunnel.State.DOWN, null)
                }
                vpnState = "Disconnected"
            } catch (e: Exception) {
                vpnState = "Disconnect error: ${e.message ?: "unknown error"}"
            } finally {
                vpnBusy = false
            }
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) connectTunnel()
        else vpnState = "VPN permission was not granted."
    }

    val configPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val parsed = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { Config.parse(it) }
                            ?: throw IllegalArgumentException("Cannot open selected file")
                    }
                    require(parsed.getPeers().isNotEmpty()) { "Configuration has no [Peer] section." }
                    wgConfig = parsed
                    vpnState = "Configuration imported • ${parsed.getPeers().size} peer(s). Ready to connect."
                } catch (e: Exception) {
                    wgConfig = null
                    vpnState = "Invalid WireGuard configuration: ${e.message ?: "could not parse file"}"
                }
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Navy, surface = Panel, primary = Blue,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Column(
            Modifier.fillMaxSize().background(Navy).statusBarsPadding()
                .navigationBarsPadding().padding(horizontal = 18.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = Blue, shape = RoundedCornerShape(13.dp), modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Bolt, null, tint = Color.White) }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("PINGX", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("GAMING NETWORK OPTIMIZER", fontSize = 9.sp, color = Muted, letterSpacing = 1.2.sp)
                }
                Text("v0.3 BETA", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                item {
                    Text("VPN ENGINE • WIREGUARD", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Surface(color = Panel, shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Shield, null, tint = Blue, modifier = Modifier.size(28.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Secure tunnel", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                    Text(if (wgConfig == null) "No relay profile imported" else "WireGuard profile ready",
                                        color = Muted, fontSize = 11.sp)
                                }
                                Surface(color = if (vpnState.startsWith("Connected")) Color(0xFF163B35) else Color(0xFF26324A),
                                    shape = RoundedCornerShape(18.dp)) {
                                    Text(if (vpnState.startsWith("Connected")) "ACTIVE" else "STANDBY",
                                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        color = if (vpnState.startsWith("Connected")) Green else Muted,
                                        fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(vpnState, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = { configPicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !vpnBusy
                            ) {
                                Icon(Icons.Default.FileOpen, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (wgConfig == null) "IMPORT WIREGUARD CONFIG (.CONF)" else "REPLACE CONFIGURATION")
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        if (wgConfig == null) {
                                            vpnState = "Import a valid .conf profile from your VPN relay provider first."
                                        } else {
                                            val permissionIntent = VpnService.prepare(context)
                                            if (permissionIntent != null) vpnPermissionLauncher.launch(permissionIntent)
                                            else connectTunnel()
                                        }
                                    },
                                    enabled = !vpnBusy && wgConfig != null,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (vpnBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    else Icon(Icons.Default.PlayArrow, null)
                                    Spacer(Modifier.width(5.dp))
                                    Text("CONNECT")
                                }
                                OutlinedButton(
                                    onClick = { disconnectTunnel() },
                                    enabled = !vpnBusy,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Stop, null)
                                    Spacer(Modifier.width(5.dp))
                                    Text("DISCONNECT")
                                }
                            }
                            Text("PingX uses the official WireGuard tunnel library. A valid server profile is required; no public relay is bundled.",
                                color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                        }
                    }
                }
                item {
                    Text("GAME PROFILE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Box {
                        OutlinedButton(onClick = { gameMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.SportsEsports, null, tint = Blue)
                            Spacer(Modifier.width(8.dp))
                            Text(game, Modifier.weight(1f), color = Color.White)
                            Icon(Icons.Default.ExpandMore, null)
                        }
                        DropdownMenu(expanded = gameMenuOpen, onDismissRequest = { gameMenuOpen = false }) {
                            listOf("All games", "Mobile Legends", "PUBG Mobile", "Free Fire", "Call of Duty Mobile", "Other game")
                                .forEach { option ->
                                    DropdownMenuItem(text = { Text(option) }, onClick = {
                                        game = option
                                        gameMenuOpen = false
                                    })
                                }
                        }
                    }
                    Text("Game selection is currently a profile label; per-game split routing is a later milestone.",
                        color = Muted, fontSize = 10.sp)
                }
                item {
                    Text("CONNECTION TYPE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Both available", "Wi-Fi", "Mobile data").forEach { option ->
                            FilterChip(selected = mode == option, onClick = { mode = option },
                                label = { Text(option, fontSize = 10.sp) })
                        }
                    }
                }
                item {
                    Surface(color = Panel, shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("NETWORK DIAGNOSTICS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Compare available connections", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    if (!runningTests) {
                                        runningTests = true
                                        results = emptyList()
                                        testMessage = "Checking available networks…"
                                        scope.launch {
                                            val networks = withContext(Dispatchers.IO) { findNetworks(context, mode) }
                                            results = withContext(Dispatchers.IO) {
                                                networks.flatMap { net -> targets.map { target -> testEndpoint(net, target) } }
                                            }
                                            runningTests = false
                                            testMessage = if (networks.isEmpty()) "No matching validated network found."
                                                else "Finished testing ${networks.size} connection(s)."
                                        }
                                    }
                                },
                                enabled = !runningTests,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (runningTests) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Default.NetworkCheck, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (runningTests) "TESTING…" else "TEST CONNECTIONS")
                            }
                            Text(testMessage, color = Muted, fontSize = 10.sp)
                        }
                    }
                }
                item { Text("ENDPOINT RESULTS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                if (results.isEmpty()) {
                    item { Text("No results yet. Run a connection test.", color = Muted, fontSize = 11.sp) }
                } else {
                    items(results) { row ->
                        Surface(color = Panel, shape = RoundedCornerShape(15.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (row.network == "Wi-Fi") Icons.Default.Wifi else Icons.Default.SignalCellularAlt,
                                        null, tint = Blue)
                                    Spacer(Modifier.width(9.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(row.name, fontWeight = FontWeight.SemiBold)
                                        Text("${row.network} • ${row.host}", color = Muted, fontSize = 10.sp)
                                    }
                                    Text(row.median?.let { "${it} ms" } ?: "Failed",
                                        color = if (row.median == null) Red else Green, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(7.dp))
                                Text("Jitter estimate: ${row.jitter?.let { "${it} ms" } ?: "--"}   Failed: ${row.failed}%   Success: ${row.successful}/5",
                                    color = Muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
                item {
                    Surface(color = Color(0xFF29243A), shape = RoundedCornerShape(14.dp)) {
                        Text("TCP connection times are not actual game ping. VPN routing requires a reachable relay and valid keys. Never import a configuration from an untrusted provider.",
                            Modifier.padding(14.dp), color = Color(0xFFD5C9F4), fontSize = 11.sp)
                    }
                }
                item {
                    Text("PINGX • VERSION 0.3.0 BETA", color = Color(0xFF61708A), fontSize = 9.sp,
                        modifier = Modifier.padding(vertical = 12.dp))
                }
            }
        }
    }
}

private fun findNetworks(context: Context, mode: String): List<NetChoice> {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    return manager.allNetworks.mapNotNull { network ->
        val caps = manager.getNetworkCapabilities(network) ?: return@mapNotNull null
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ||
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) return@mapNotNull null
        val wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val cellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val label = when { wifi -> "Wi-Fi"; cellular -> "Mobile data"; else -> "Other" }
        val wanted = when (mode) { "Wi-Fi" -> wifi; "Mobile data" -> cellular; else -> wifi || cellular }
        if (wanted) NetChoice(network, label) else null
    }.distinctBy { it.label }
}

private fun testEndpoint(net: NetChoice, target: Target): ResultRow {
    val times = mutableListOf<Long>()
    repeat(5) {
        try {
            net.network.socketFactory.createSocket().use { socket ->
                val start = System.nanoTime()
                socket.connect(InetSocketAddress(target.host, 443), 2200)
                times += (System.nanoTime() - start) / 1_000_000
            }
        } catch (_: Exception) { }
    }
    val sorted = times.sorted()
    val median = if (sorted.isEmpty()) null else sorted[sorted.size / 2]
    val jitter = if (times.size < 2) null else times.zipWithNext()
        .map { abs(it.second - it.first) }.average().toLong()
    return ResultRow(net.label, target.name, target.host, median, jitter,
        ((5 - times.size) * 100) / 5, times.size)
}
