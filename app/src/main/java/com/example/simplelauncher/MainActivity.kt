package com.example.simplelauncher

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    private var homeSignal by mutableIntStateOf(0)
    private lateinit var settings: LauncherSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = LauncherSettings(this)
        window.setBackgroundDrawable(ColorDrawable(0))
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                LauncherRoot(settings, homeSignal) { applyBlur(it) }
            }
        }
    }

    /** 背景(壁紙)のぼかし。Android 12以降 + 対応端末のみ */
    private fun applyBlur(radiusPx: Int) {
        if (Build.VERSION.SDK_INT >= 31) {
            window.setBackgroundBlurRadius(radiusPx)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN) homeSignal++
    }
}
