package com.example.simplelauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class AppInfo(val label: String, val packageName: String, val icon: ImageBitmap)

private suspend fun loadApps(context: Context): List<AppInfo> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    pm.queryIntentActivities(intent, 0)
        .map {
            AppInfo(
                it.loadLabel(pm).toString(),
                it.activityInfo.packageName,
                it.loadIcon(pm).toBitmap(144, 144).asImageBitmap()
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}

/** 黒猫が乗れる「足場」として、この要素の位置を報告する */
fun Modifier.reportSurface(key: String, surfaces: MutableMap<String, Rect>): Modifier = composed {
    DisposableEffect(key) { onDispose { surfaces.remove(key) } }
    onGloballyPositioned { surfaces[key] = it.boundsInRoot() }
}

@Composable
fun LauncherRoot(settings: LauncherSettings, homeSignal: Int, onBlur: (Int) -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    val surfaces = remember { HashMap<String, Rect>() }
    val style = settings.style

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) { refreshKey++ }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        context.registerReceiver(receiver, filter)
        onDispose { context.unregisterReceiver(receiver) }
    }

    LaunchedEffect(refreshKey) { apps = loadApps(context) }
    LaunchedEffect(homeSignal) { query = ""; showSettings = false }
    LaunchedEffect(settings.style, settings.blur) {
        val r = (settings.blur * 160f).toInt()
        onBlur(if (settings.style == GlassStyle.FROSTED) r else (r * 0.25f).toInt())
    }
    BackHandler { if (showSettings) showSettings = false else query = "" }

    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter { it.label.contains(query, ignoreCase = true) }
    }
    val navBottom = WindowInsets.navigationBars.getBottom(density).toFloat()

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (style == GlassStyle.FROSTED) 0.12f else 0.2f))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = 52.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ClockWidget(style, Modifier.weight(1f).height(120.dp).reportSurface("clock", surfaces))
                Column(
                    Modifier.width(120.dp).height(120.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    BatteryWidget(
                        style,
                        Modifier.fillMaxWidth().weight(1f).reportSurface("battery", surfaces)
                    )
                    GlassPanel(
                        style,
                        Modifier.fillMaxWidth().weight(1f).reportSurface("gear", surfaces),
                        RoundedCornerShape(24.dp),
                        onClick = { showSettings = true }
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("⚙  設定", color = Color.White, fontSize = 15.sp)
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 20.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                items(filtered, key = { it.packageName }) { app -> AppItem(app, surfaces) }
            }

            GlassPanel(
                style,
                Modifier.fillMaxWidth().height(56.dp).reportSurface("search", surfaces),
                RoundedCornerShape(28.dp)
            ) {
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔍", fontSize = 16.sp)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (query.isEmpty()) {
                                    Text("アプリを検索", color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp)
                                }
                                inner()
                            }
                        }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (settings.catEnabled) {
            PixelCatLayer(surfaces, navBottom)
        }

        if (showSettings) {
            SettingsSheet(settings) { showSettings = false }
        }
    }
}

@Composable
fun ClockWidget(style: GlassStyle, modifier: Modifier) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) { now = LocalDateTime.now(); delay(1000) }
    }
    GlassPanel(style, modifier, RoundedCornerShape(30.dp)) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 22.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                now.format(DateTimeFormatter.ofPattern("HH:mm")),
                color = Color.White, fontSize = 52.sp, fontWeight = FontWeight.Light
            )
            Text(
                now.format(DateTimeFormatter.ofPattern("M月d日 (E)")),
                color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp
            )
        }
    }
}

@Composable
fun BatteryWidget(style: GlassStyle, modifier: Modifier) {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(-1) }
    LaunchedEffect(Unit) {
        while (true) {
            val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val s = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            level = if (l >= 0) l * 100 / s else -1
            delay(30_000)
        }
    }
    GlassPanel(style, modifier, RoundedCornerShape(24.dp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "🔋 " + if (level >= 0) "$level%" else "--",
                color = Color.White, fontSize = 16.sp
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppItem(app: AppInfo, surfaces: MutableMap<String, Rect>) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(
                    onClick = {
                        context.packageManager.getLaunchIntentForPackage(app.packageName)
                            ?.let { context.startActivity(it) }
                    },
                    onLongClick = { menuOpen = true }
                )
                .padding(4.dp)
        ) {
            Image(
                bitmap = app.icon,
                contentDescription = app.label,
                modifier = Modifier
                    .size(52.dp)
                    .reportSurface("app:${app.packageName}", surfaces)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                app.label, color = Color.White, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("アプリ情報") },
                onClick = {
                    menuOpen = false
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.parse("package:${app.packageName}"))
                    )
                }
            )
            DropdownMenuItem(
                text = { Text("アンインストール") },
                onClick = {
                    menuOpen = false
                    context.startActivity(
                        Intent(Intent.ACTION_DELETE).setData(Uri.parse("package:${app.packageName}"))
                    )
                }
            )
        }
    }
}

@Composable
fun SettingsSheet(settings: LauncherSettings, onClose: () -> Unit) {
    val style = settings.style
    val noRipple = remember { MutableInteractionSource() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(interactionSource = noRipple, indication = null, onClick = onClose)
    ) {
        GlassPanel(
            style,
            Modifier.align(Alignment.Center).padding(24.dp).fillMaxWidth(),
            RoundedCornerShape(32.dp),
            onClick = {}
        ) {
            Column(Modifier.padding(22.dp)) {
                Text("設定", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(18.dp))

                Text("ガラスの質感", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StyleChip("リキッドガラス", settings.style == GlassStyle.LIQUID, Modifier.weight(1f)) {
                        settings.style = GlassStyle.LIQUID; settings.save()
                    }
                    StyleChip("すりガラス", settings.style == GlassStyle.FROSTED, Modifier.weight(1f)) {
                        settings.style = GlassStyle.FROSTED; settings.save()
                    }
                }

                Spacer(Modifier.height(18.dp))
                Text("ぼかしの強さ", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                Slider(
                    value = settings.blur,
                    onValueChange = { settings.blur = it },
                    onValueChangeFinished = { settings.save() },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                    )
                )

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("🐈‍⬛ 黒猫を表示", color = Color.White, fontSize = 16.sp)
                    Switch(
                        checked = settings.catEnabled,
                        onCheckedChange = { settings.catEnabled = it; settings.save() }
                    )
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    "背景のぼかしはAndroid 12以降の対応端末で有効です。",
                    color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun StyleChip(text: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = if (selected) 0.38f else 0.08f))
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text, color = Color.White, fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
