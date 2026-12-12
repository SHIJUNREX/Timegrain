package com.timegrain.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** 图标同款紫色，启动图到闪屏不变色 */
private val SplashPurple = Color(0xFF9B8AF0)

// 时间轴（毫秒）：细表盘展开 → 指针转一圈 → 整个表盘翻两圈
private const val T_TOTAL = 1050f
private const val T_FINE_END = 90f
private const val T_SPIN_END = 640f
private const val T_FLIP_END = 1050f

/**
 * 启动动画：细表盘从一坨展开，水波扩散、表盘扫过、指针转一圈，
 * 最后整个表盘翻两圈，进主界面。总时长约 1 秒。
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            1f,
            tween(durationMillis = T_TOTAL.toInt(), easing = LinearEasing)
        )
        delay(30)
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            Modifier
                .size(200.dp)
                .graphicsLayer {
                    // 转圈结束后整个表盘翻两圈，绕竖轴
                    val t = progress.value * T_TOTAL
                    rotationY = 720f * ((t - T_SPIN_END) / (T_FLIP_END - T_SPIN_END)).coerceIn(0f, 1f)
                    cameraDistance = 12f * density
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f - 8.dp.toPx()
            val t = progress.value * T_TOTAL

            // 细表盘：从一坨展开，展开完再开始转圈
            val k = (t / T_FINE_END).coerceIn(0f, 1f)
            val spin = ((t - T_FINE_END) / (T_SPIN_END - T_FINE_END)).coerceIn(0f, 1f)
            val scale = 0.30f + 0.70f * k
            val alpha = (0.55f + 0.45f * k).coerceIn(0f, 1f)
            drawFineClock(center, maxR, scale, alpha, spin)
        }
    }
}

/** 细表盘：底圈 + 水波 + 高亮扫过 + 指针 */
private fun DrawScope.drawFineClock(
    center: Offset,
    maxR: Float,
    scale: Float,
    alpha: Float,
    spin: Float
) {
    val purple = SplashPurple.copy(alpha = alpha)
    val r = maxR * scale

    // 底圈
    drawArc(
        color = SplashPurple.copy(alpha = 0.35f * alpha),
        startAngle = -90f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 7.dp.toPx() * scale, cap = StrokeCap.Round)
    )

    // 水波
    repeat(3) { i ->
        val w = (spin * 1.15f - i * 0.12f).coerceIn(0f, 1f)
        if (w > 0f && w < 1f) {
            drawCircle(
                color = SplashPurple.copy(alpha = 0.38f * (1f - w) * alpha),
                radius = r * (0.55f + 0.45f * w),
                center = center,
                style = Stroke(width = 3.5.dp.toPx() * scale)
            )
        }
    }

    // 高亮：从 12 点顺时针扫过一圈
    drawArc(
        color = purple,
        startAngle = -90f,
        sweepAngle = 360f * spin,
        useCenter = false,
        topLeft = Offset(center.x - r, center.y - r),
        size = Size(r * 2f, r * 2f),
        style = Stroke(width = 7.dp.toPx() * scale, cap = StrokeCap.Round)
    )

    // 分针：匀速顺时针转一圈，停在 12 点
    val minuteAngle = Math.toRadians((-90f + 360f * spin).toDouble())
    drawLine(
        color = purple,
        start = center,
        end = center + Offset(
            cos(minuteAngle).toFloat(),
            sin(minuteAngle).toFloat()
        ) * (r * 0.60f),
        strokeWidth = 6.dp.toPx() * scale,
        cap = StrokeCap.Round
    )

    // 时针：从 12 点转到 4 点方向
    val hourAngle = Math.toRadians((-90f + 120f * spin).toDouble())
    drawLine(
        color = purple,
        start = center,
        end = center + Offset(
            cos(hourAngle).toFloat(),
            sin(hourAngle).toFloat()
        ) * (r * 0.40f),
        strokeWidth = 6.dp.toPx() * scale,
        cap = StrokeCap.Round
    )

    // 中心点
    val dot = ((spin - 0.2f) / 0.5f).coerceIn(0f, 1f)
    if (dot > 0f) {
        drawCircle(SplashPurple.copy(alpha = alpha), radius = 4.dp.toPx() * scale * dot, center = center)
    }
}
