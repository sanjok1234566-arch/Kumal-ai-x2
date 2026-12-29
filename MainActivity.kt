package com.kumalai.x

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

private val Bg = Color(0xFF080D18)
private val Panel = Color(0xFF111B2B)
private val Accent = Color(0xFF57D6C2)
private val Green = Color(0xFF36D399)
private val Red = Color(0xFFFF647C)
private val Muted = Color(0xFF9AA9BD)

data class Coin(
    val id: String, val name: String, val symbol: String, val price: Double,
    val change24h: Double, val volume24h: Double, val marketCap: Double,
    val signal: String = "HOLD", val score: Int = 0, val reason: String = "Waiting for analysis",
    val eligible: Boolean = true
)

class ScannerRepository {
    private val client = okhttp3.OkHttpClient()
    private val fmt = NumberFormat.getCurrencyInstance(Locale.US)

    suspend fun load(): List<Coin> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val request = okhttp3.Request.Builder()
            .url("https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&order=market_cap_desc&per_page=40&page=1&sparkline=false")
            .header("accept", "application/json").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Market data HTTP ${response.code}")
            val arr = org.json.JSONArray(response.body?.string() ?: "[]")
            val stable = setOf("usdt","usdc","usds","dai","usde","fdusd","usdd","tusd","usdp","pyusd")
            val result = mutableListOf<Coin>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val sym = o.optString("symbol").lowercase()
                if (sym in stable) continue
                val price = o.optDouble("current_price", 0.0)
                val change = o.optDouble("price_change_percentage_24h", 0.0)
                val vol = o.optDouble("total_volume", 0.0)
                val cap = o.optDouble("market_cap", 0.0)
                if (price <= 0 || vol <= 0 || cap <= 0) continue
                // Conservative eligibility gates; market cap ranking is not an execution guarantee.
                val eligible = vol >= 10_000_000.0 && cap >= 500_000_000.0
                val score = (50 + change.coerceIn(-20.0,20.0) * 2.0 +
                    (kotlin.math.ln((vol / cap).coerceAtLeast(0.00001)) * 3.0)).toInt().coerceIn(0,100)
                val signal = when {
                    !eligible -> "FILTERED"
                    score >= 75 && change > 1.0 -> "BUY"
                    score <= 25 && change < -1.0 -> "SELL"
                    else -> "HOLD"
                }
                val reason = when {
                    !eligible -> "Liquidity / market-cap filter"
                    signal == "BUY" -> "Positive 24h momentum; requires chart and execution confirmation"
                    signal == "SELL" -> "Negative 24h momentum; paper position review"
                    else -> "No high-conviction setup from available snapshot"
                }
                if (eligible) {
                    result.add(Coin(o.optString("id"), o.optString("name"), sym.uppercase(), price,
                        change, vol, cap, signal, score, reason, true))
                }
            }
            result.take(20)
        }
    }
}

class TradingViewModel : ViewModel() {
    private val repo = ScannerRepository()
    var coins by mutableStateOf<List<Coin>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var updated by mutableStateOf("Not updated"); private set
    var paperBalance by mutableDoubleStateOf(200.0); private set
    var paperTrades by mutableIntStateOf(0); private set
    var positions by mutableIntStateOf(0); private set

    init {
        viewModelScope.launch {
            while (isActive) {
                refresh()
                delay(60_000)
            }
        }
    }
    fun refreshNow() { viewModelScope.launch { refresh() } }
    private suspend fun refresh() {
        loading = true
        try {
            coins = repo.load()
            updated = java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(java.util.Date())
            error = null
        } catch (e: Exception) {
            error = e.message ?: "Could not load market data"
        } finally { loading = false }
    }
    fun simulateTrade(coin: Coin) {
        // Demo-only placeholder: no exchange order is ever submitted.
        if (positions >= 3 || !coin.eligible || coin.signal != "BUY") return
        positions += 1
        paperTrades += 1
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme(
            primary = Accent, background = Bg, surface = Panel
        )) { Surface(color = Bg) { App() } } }
    }
}

@Composable
fun App(vm: TradingViewModel = viewModel()) {
    var tab by remember { mutableStateOf("Scanner") }
    Column(Modifier.fillMaxSize().background(Bg).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("KUMAL AI X", color = Color.White, fontWeight = FontWeight.Black,
                    style = MaterialTheme.typography.headlineSmall)
                Text("SELECTIVE CRYPTO INTELLIGENCE", color = Accent,
                    style = MaterialTheme.typography.labelSmall)
            }
            Text("PAPER MODE", color = Green, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.background(Color(0xFF12352F), RoundedCornerShape(20.dp)).padding(10.dp))
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("PAPER BALANCE", "$" + "%.2f".format(vm.paperBalance), Modifier.weight(1f))
            Metric("OPEN POSITIONS", "${vm.positions}/3", Modifier.weight(1f))
            Metric("PAPER TRADES", "${vm.paperTrades}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Scanner","Signals","Risk").forEach { label ->
                FilterChip(selected = tab == label, onClick = { tab = label }, label = { Text(label) })
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.refreshNow() }, enabled = !vm.loading) { Text(if(vm.loading) "Loading…" else "Refresh") }
        }
        when (tab) {
            "Scanner" -> {
                Text("TOP ELIGIBLE MARKETS", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Dynamic market-cap ranking • refresh every 60 seconds", color = Muted,
                    style = MaterialTheme.typography.bodySmall)
                Text("Last update: ${vm.updated}", color = Muted, style = MaterialTheme.typography.labelSmall)
                vm.error?.let { Text("DATA ERROR: $it", color = Red, style = MaterialTheme.typography.bodySmall) }
                LazyColumn(contentPadding = PaddingValues(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vm.coins) { coin -> CoinCard(coin, onPaper = { vm.simulateTrade(coin) }, positions = vm.positions) }
                }
            }
            "Signals" -> {
                Text("SIGNAL MONITOR", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Signals are preliminary momentum indicators, not predictions.", color = Muted)
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(vm.coins.filter { it.signal == "BUY" || it.signal == "SELL" }) { CoinCard(it, {}, vm.positions) }
                }
            }
            else -> {
                Text("RISK CENTER", color = Color.White, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Info("Mode", "Paper trading only")
                Info("Maximum positions", "3")
                Info("Leverage", "Disabled — spot-only design")
                Info("Live orders", "Not implemented / not possible in this build")
                Info("Daily loss limit", "Target: 1% of paper equity")
                Info("Risk per trade", "Target: 0.25% of paper equity")
                Text("This initial build does not submit exchange orders. Signal scoring uses a limited market snapshot and is not a validated trading strategy.", color = Muted)
            }
        }
    }
}

@Composable
fun Metric(label: String, value: String, modifier: Modifier) {
    Column(modifier.background(Panel, RoundedCornerShape(12.dp)).padding(10.dp)) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
@Composable
fun Info(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Muted); Text(value, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
    HorizontalDivider(color = Color(0xFF253246))
}
@Composable
fun CoinCard(coin: Coin, onPaper: () -> Unit, positions: Int) {
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${coin.symbol}  ·  ${coin.name}", color = Color.White, fontWeight = FontWeight.Bold)
                Text("$" + "%,.6f".format(coin.price), color = Color.White)
            }
            Column(horizontalAlignment = Alignment.End) {
                val color = if (coin.change24h >= 0) Green else Red
                Text("%+.2f%%".format(coin.change24h), color = color, fontWeight = FontWeight.Bold)
                Text(coin.signal, color = if(coin.signal=="BUY") Green else Muted, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("24h volume: $" + "%,.0f".format(coin.volume24h) + "  •  Score: ${coin.score}/100",
            color = Muted, style = MaterialTheme.typography.labelSmall)
        Text(coin.reason, color = Muted, style = MaterialTheme.typography.bodySmall)
        if (coin.signal == "BUY" && coin.eligible) {
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = onPaper, enabled = positions < 3, modifier = Modifier.align(Alignment.End)) {
                Text("Record paper entry")
            }
        }
    }
}
