package com.example.simplelauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * LIQUID  : 透明感 + 鏡面ハイライト + 光る縁 (iOSのLiquid Glass風)
 * FROSTED : 乳白色の半透明 (背景のぼかしはウィンドウ側で適用)
 */
@Composable
fun GlassPanel(
    style: GlassStyle,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val liquid = style == GlassStyle.LIQUID
    val white = Color.White

    val fill = if (liquid) {
        Brush.verticalGradient(listOf(white.copy(0.30f), white.copy(0.07f), white.copy(0.15f)))
    } else {
        Brush.verticalGradient(listOf(white.copy(0.24f), white.copy(0.14f)))
    }
    val rim = if (liquid) {
        Brush.linearGradient(listOf(white.copy(0.95f), white.copy(0.05f), white.copy(0.30f), white.copy(0.85f)))
    } else {
        Brush.linearGradient(listOf(white.copy(0.38f), white.copy(0.18f)))
    }

    Box(
        modifier = modifier
            .then(
                if (liquid) Modifier.shadow(
                    16.dp, shape, false,
                    Color.Black.copy(0.25f), Color.Black.copy(0.30f)
                ) else Modifier
            )
            .clip(shape)
            .background(fill)
            .then(
                if (liquid) Modifier.drawBehind {
                    // 左上の鏡面ハイライト
                    drawRect(
                        Brush.radialGradient(
                            listOf(white.copy(0.34f), Color.Transparent),
                            center = Offset(size.width * 0.15f, 0f),
                            radius = size.minDimension * 1.2f
                        )
                    )
                    // 右下の反射光
                    drawRect(
                        Brush.radialGradient(
                            listOf(white.copy(0.16f), Color.Transparent),
                            center = Offset(size.width * 0.9f, size.height),
                            radius = size.minDimension * 1.0f
                        )
                    )
                } else Modifier
            )
            .border(if (liquid) 1.5.dp else 1.dp, rim, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content
    )
}
