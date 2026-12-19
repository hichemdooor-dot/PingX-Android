package com.pingx.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PingXScreen(this) }
    }
}

@Composable
private fun PingXScreen(context: Context) {
    val scope = rememberCoroutineScope()
    var game by remember { mutableStateOf("All games") }
    var mode by remember { mutableStateOf("Both available") }
    var menuOpen by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Ready to test your connection") }
    var results by remember { mutableStateOf<List<ResultRow>>(emptyList()) }
    val targets = remember {
        listOf(Target("Cloudflare", "1.1.1.1"), Target("Google", "8.8.8.8"), Target("Quad9", "9.9.9.9"))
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
                Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = Blue, shape = RoundedCornerShape(13.dp), modifier = Modifier.size(44.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Bolt, null, tint = Color.White) }
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text("PINGX", fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("GAMING NETWORK OPTIMIZER", fontSize = 9.sp, color = Muted, letterSpacing = 1.2.sp)
                }
                Text("FREE MVP", color = Green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    Text("GAME PROFILE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Box {
                        OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.SportsEsports, null)
                            Spacer(Modifier.width(8.dp))
                            Text(game, Modifier.weight(1f), color = Color.White)
                            Icon(Icons.Default.ExpandMore, null)
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            listOf("All games", "Mobile Legends", "PUBG Mobile", "Free Fire", "Call of Duty Mobile", "Other game")
                                .forEach { option ->
                                    DropdownMenuItem(text = { Text(option) }, onClick = {
                                        game = option
                                        menuOpen = false
                                    })
                                }
                        }
                    }
                }
                item {
                    Text("CONNECTION TYPE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Both available", "Wi-Fi", "Mobile data").forEach { option ->
                            FilterChip(
                                selected = mode == option,
                                onClick = { mode = option },
                                label = { Text(option, fontSize = 10.sp) }
                            )
                        }
                    }
                }
                item {
                    Surface(color = Panel, shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text("NETWORK DIAGNOSTICS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(12.dp))
                            Text("Compare available connections", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("Tests TCP connection setup time to public endpoints.", color = Muted, fontSize = 11.sp)
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    if (!running) {
                                        running = true
                                        results = emptyList()
                                        message = "Checking networks…"
                                        scope.launch {
                                            val networks = withContext(Dispatchers.IO) { findNetworks(context, mode) }
                                            results = withContext(Dispatchers.IO) {
                                                networks.flatMap { net -> targets.map { target -> testEndpoint(net, target) } }
                                            }
                                            running = false
                                            message = if (networks.isEmpty()) "No matching validated network found."
                                                else "Finished testing ${networks.size} connection(s)."
                                        }
                                    }
                                },
                                enabled = !running,
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) {
                                if (running) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Default.NetworkCheck, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (running) "TESTING…" else "TEST CONNECTIONS")
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(message, color = Muted, fontSize = 10.sp)
                        }
                    }
                }
                item { Text("ENDPOINT RESULTS", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                if (results.isEmpty()) {
                    item {
                        Surface(color = Panel, shape = RoundedCornerShape(15.dp)) {
                            Text("No results yet. Run a connection test.", Modifier.padding(16.dp), color = Muted)
                        }
                    }
                } else {
                    items(results) { row ->
                        Surface(color = Panel, shape = RoundedCornerShape(15.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (row.network == "Wi-Fi") Icons.Default.Wifi else Icons.Default.SignalCellularAlt, null, tint = Blue)
                                    Spacer(Modifier.width(9.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(row.name, fontWeight = FontWeight.SemiBold)
                                        Text("${row.network} • ${row.host}", color = Muted, fontSize = 10.sp)
                                    }
                                    Text(row.median?.let { "${it} ms" } ?: "Failed",
                                        color = if (row.median == null) Red else Green, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Jitter estimate: ${row.jitter?.let { "${it} ms" } ?: "--"}   Failed attempts: ${row.failed}%   Success: ${row.successful}/5",
                                    color = Muted, fontSize = 10.sp)
                            }
                        }
                    }
                }
                item {
                    Surface(color = Color(0xFF29243A), shape = RoundedCornerShape(14.dp)) {
                        Text(
                            "These are TCP connection-time measurements, not ICMP ping or actual in-game latency. Failed attempts are not packet-loss measurements from a continuous stream. This version does not reroute game traffic.",
                            Modifier.padding(14.dp), color = Color(0xFFD5C9F4), fontSize = 11.sp
                        )
                    }
                }
                item {
                    Text("PINGX • VERSION 0.2.0", color = Color(0xFF61708A), fontSize = 9.sp,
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
