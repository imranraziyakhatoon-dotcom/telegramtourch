package com.imranalam.telegramtorch

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(applicationContext)
        Torch.init(this)
        Bus.logs.value = store.logs()
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Dark, surface = Dark)) {
                var splash by rememberSaveable { mutableStateOf(true) }
                var editing by rememberSaveable { mutableStateOf(false) }
                var configured by remember {
                    mutableStateOf(store.token.isNotEmpty() && store.chatId.isNotEmpty())
                }
                LaunchedEffect(Unit) {
                    if (splash) delay(2500)
                    splash = false
                }
                BackHandler(enabled = editing) { editing = false }
                when {
                    splash -> SplashScreen()
                    !configured || editing -> SetupScreen(store) {
                        configured = true
                        editing = false
                    }
                    else -> Dashboard(store) { editing = true }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (Store(this).enabled) TelegramService.start(this)
    }
}
