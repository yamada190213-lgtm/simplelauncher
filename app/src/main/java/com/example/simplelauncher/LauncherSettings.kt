package com.example.simplelauncher

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class GlassStyle { LIQUID, FROSTED }

class LauncherSettings(context: Context) {
    private val sp = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    var style by mutableStateOf(
        runCatching { GlassStyle.valueOf(sp.getString("style", null) ?: "LIQUID") }
            .getOrDefault(GlassStyle.LIQUID)
    )
    var catEnabled by mutableStateOf(sp.getBoolean("cat", true))
    var blur by mutableFloatStateOf(sp.getFloat("blur", 0.5f))

    fun save() {
        sp.edit()
            .putString("style", style.name)
            .putBoolean("cat", catEnabled)
            .putFloat("blur", blur)
            .apply()
    }
}
