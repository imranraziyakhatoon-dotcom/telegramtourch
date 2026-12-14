package com.imranalam.telegramtorch

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val Dark = Color(0xFF0D1117)
val Cyan = Color(0xFF22D3EE)
val Amber = Color(0xFFFFB300)

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = Dark) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content
            )
            Text(
                "⚡ Made by Imran Alam",
                Modifier.padding(10.dp)
                    .border(1.dp, Brush.horizontalGradient(listOf(Cyan, Amber)), RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                color = Cyan, fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun Modifier.glass(accent: Color) = this
    .fillMaxWidth()
    .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(24.dp))
    .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
    .padding(18.dp)

@Composable
private fun Bulb(on: Boolean, modifier: Modifier = Modifier) {
    val color by animateColorAsState(if (on) Amber else Color(0xFF3B4252), label = "bulb")
    Canvas(modifier.size(170.dp)) {
        val r = size.minDimension / 2
        val top = Offset(center.x, size.height * 0.4f)
        if (on) drawCircle(Brush.radialGradient(listOf(Amber.copy(alpha = 0.6f), Color.Transparent), top, r), r, top)
        drawCircle(color, r * 0.48f, top)
        for (i in 0..2) {
            drawRoundRect(
                Cyan.copy(alpha = 0.8f),
                Offset(center.x - r * 0.22f, size.height * (0.66f + i * 0.07f)),
                Size(r * 0.44f, size.height * 0.045f),
                CornerRadius(10f)
            )
        }
    }
}

@Composable
fun SplashScreen() {
    val glow by rememberInfiniteTransition(label = "s").animateFloat(
        0.4f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a"
    )
    Page {
        Bulb(glow > 0.7f, Modifier.padding(top = 120.dp))
        Text("TELEGRAM TORCH", color = Cyan.copy(alpha = glow), fontSize = 28.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
fun SetupScreen(store: Store, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var token by remember { mutableStateOf(store.token) }
    var chat by remember { mutableStateOf(store.chatId) }
    var result by remember { mutableStateOf("") }
    val ready = token.isNotBlank() && chat.trim().toLongOrNull() != null

    Page {
        Text("Bot Setup", color = Cyan, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Column(Modifier.glass(Cyan), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                token, { token = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Telegram Bot Token") },
                visualTransformation = PasswordVisualTransformation()
            )
            OutlinedTextField(
                chat, { chat = it }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Telegram Chat ID") }
            )
        }
        OutlinedButton(enabled = ready, modifier = Modifier.fillMaxWidth(), onClick = {
            result = "Check ho raha hai..."
            scope.launch {
                result = withContext(Dispatchers.IO) {
                    try {
                        Telegram.send(token.trim(), chat.trim(), "✅ Test OK: Telegram Torch connected")
                        "✅ Connected! Telegram check karo"
                    } catch (e: IllegalStateException) {
                        "❌ ${e.message}"
                    } catch (e: Exception) {
                        "❌ Internet ya token check karo"
                    }
                }
            }
        }) { Text("Test Connection") }
        Button(enabled = ready, modifier = Modifier.fillMaxWidth(), onClick = {
            TelegramService.stop(context)
            if (store.token != token.trim()) store.offset = 0L
            store.token = token.trim()
            store.chatId = chat.trim()
            store.enabled = true
            TelegramService.start(context)
            onSaved()
        }) { Text("Save & Activate") }
        Text(result, color = Amber)
    }
}

@Composable
fun Dashboard(store: Store, onEdit: () -> Unit) {
    val context = LocalContext.current
    val running by Bus.running.collectAsState()
    val torch by Bus.torch.collectAsState()
    val logs by Bus.logs.collectAsState()
    val pulse by rememberInfiniteTransition(label = "p").animateFloat(
        0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a"
    )
    val status = if (running) Cyan else Color(0xFFFF5370)

    Page {
        Column(Modifier.glass(status), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                if (running) "● Service ACTIVE" else "● Service STOPPED",
                color = status.copy(alpha = if (running) pulse else 1f),
                fontSize = 22.sp, fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = {
                store.enabled = !running
                if (running) TelegramService.stop(context) else TelegramService.start(context)
            }) { Text(if (running) "Stop" else "Start") }
        }
        Column(Modifier.glass(Amber), horizontalAlignment = Alignment.CenterHorizontally) {
            Bulb(torch, Modifier.clickable { Torch.set(!torch) })
            Text(if (torch) "Torch ON" else "Torch OFF", color = Color.White)
            Button(onClick = { Torch.set(!torch) }) { Text(if (torch) "Band karo" else "Jalao") }
        }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            val power = context.getSystemService(PowerManager::class.java)
            val intent = if (power.isIgnoringBatteryOptimizations(context.packageName)) {
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            } else {
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:" + context.packageName)
                )
            }
            context.startActivity(intent)
        }) { Text("🔋 Battery Optimization band karo") }
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = onEdit) {
            Icon(Icons.Default.Edit, contentDescription = null)
            Text(" Edit Credentials")
        }
        Column(Modifier.glass(Cyan)) {
            Text("Live Logs", color = Amber, fontWeight = FontWeight.Bold)
            if (logs.isEmpty()) Text("Abhi koi command nahi", color = Color.Gray)
            logs.take(8).forEach { Text(it, color = Color.LightGray, fontSize = 12.sp) }
        }
    }
}
