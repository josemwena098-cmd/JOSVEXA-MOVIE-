package com.josvexa.josvexamovies

import android.net.*
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OnlineOnly(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(ConnectivityManager::class.java) }
    var online by remember {
        mutableStateOf(manager.getNetworkCapabilities(manager.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
    }
    DisposableEffect(Unit) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
            override fun onLost(network: Network) { online = false }
        }
        manager.registerDefaultNetworkCallback(callback)
        onDispose { manager.unregisterNetworkCallback(callback) }
    }
    if (online) content() else NoInternet()
}

@Composable
fun NoInternet() {
    val context = LocalContext.current
    var downloads by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<String?>(null) }
    playing?.let { id ->
        BackHandler { playing = null }
        VideoScreen(id, Uri.fromFile(Downloads.file(context, id)))
        return
    }
    if (downloads) {
        BackHandler { downloads = false }
        Box(Modifier.fillMaxSize().background(Color(0xFF080808)).systemBarsPadding()) {
            DownloadsScreen { playing = it.id }
        }
        return
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF080808)).padding(24.dp),
        Arrangement.Center, Alignment.CenterHorizontally) {
        CryingDoll()
        Text("NO INTERNET", Modifier.padding(top = 24.dp), color = Color(0xFFE50914), fontSize = 30.sp, fontWeight = FontWeight.Black)
        Text("Washa data au Wi-Fi ili uendelee.", Modifier.padding(12.dp), color = Color.LightGray)
        OutlinedButton({ downloads = true }) { Text("Tazama downloads") }
    }
}

@Composable
fun CryingDoll() {
    val tear by rememberInfiniteTransition(label = "cry").animateFloat(0f, 1f,
        infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "tear")
    Canvas(Modifier.size(220.dp)) {
        val u = size.width / 100f
        fun at(x: Int, y: Int) = Offset(x * u, y * u)
        val dark = Color(0xFF3A1F14)
        drawCircle(dark, 12 * u, at(20, 24))
        drawCircle(dark, 12 * u, at(80, 24))
        drawCircle(Color(0xFFFFCCAA), 38 * u, at(50, 50))
        drawArc(dark, 180f, 180f, true, at(14, 12), Size(72 * u, 44 * u))
        // macho yaliyofumbwa na mdomo wa huzuni
        drawArc(dark, 0f, 180f, false, at(28, 44), Size(14 * u, 8 * u), style = Stroke(2 * u))
        drawArc(dark, 0f, 180f, false, at(58, 44), Size(14 * u, 8 * u), style = Stroke(2 * u))
        drawArc(dark, 180f, 180f, false, at(39, 68), Size(22 * u, 14 * u), style = Stroke(2.5f * u))
        drawCircle(Color(0x66E50914), 6 * u, at(24, 64))
        drawCircle(Color(0x66E50914), 6 * u, at(76, 64))
        for (x in listOf(35, 65)) for (step in listOf(0f, 0.5f)) {
            val p = (tear + step) % 1f
            drawCircle(Color(0xFF4FC3F7).copy(alpha = 1f - p), 3.5f * u, Offset(x * u, (53 + 38 * p) * u))
        }
    }
}
