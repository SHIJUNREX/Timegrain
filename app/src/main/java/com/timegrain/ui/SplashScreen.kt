package com.timegrain.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** 图标同款紫色，启动图到闪屏不变色 */
private val SplashPurple = Color(0xFF9B8AF0)

/**
 * 启动动画：水波一圈圈扩散、表盘从 12 点扫过、指针转到位。
 * 冷启动播一次，约 1.1 秒，结束再进主界面。
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            1f,
            tween(durationMillis = 1100, easing = CubicBezierEasing(0.22f, 0.9f, 0.24f, 1f))
        )
        delay(80)
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(200.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f - 8.dp.toPx()
            val p = progress.value
            // 一上来就有 55% 不透明度的完整表盘，接住系统启动图的紫时钟，别硬切
            val fade = 0.55f + 0.45f * (p / 0.15f).coerceIn(0f, 1f)
            val purple = SplashPurple.copy(alpha = fade)

            // 底圈：一开始就在，和启动图的时钟保持同一个形状
            drawArc(
                color = SplashPurple.copy(alpha = 0.35f * fade),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(center.x - maxR, center.y - maxR),
                size = Size(maxR * 2f, maxR * 2f),
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )

            // 水波：三层圆环错峰往外扩，全程留在画布内
            repeat(3) { i ->
                val t = (p * 1.15f - i * 0.12f).coerceIn(0f, 1f)
                if (t > 0f && t < 1f) {
                    drawCircle(
                        color = SplashPurple.copy(alpha = 0.38f * (1f - t) * fade),
                        radius = maxR * (0.55f + 0.45f * t),
                        center = center,
                        style = Stroke(width = 3.5.dp.toPx())
                    )
                }
            }

            // 高亮：从 12 点顺时针扫过一圈
            drawArc(
                color = purple,
                startAngle = -90f,
                sweepAngle = 360f * p,
                useCenter = false,
                topLeft = Offset(center.x - maxR, center.y - maxR),
                size = Size(maxR * 2f, maxR * 2f),
                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            )

            // 分针：转两圈，最后停在 12 点
            val minuteAngle = Math.toRadians((-90f + 720f * p).toDouble())
            drawLine(
                color = purple,
                start = center,
                end = center + Offset(
                    cos(minuteAngle).toFloat(),
                    sin(minuteAngle).toFloat()
                ) * (maxR * 0.60f),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 时针：转到 4 点方向
            val hourAngle = Math.toRadians((-90f + 120f * p).toDouble())
            drawLine(
                color = purple,
                start = center,
                end = center + Offset(
                    cos(hourAngle).toFloat(),
                    sin(hourAngle).toFloat()
                ) * (maxR * 0.40f),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 中心点随进度亮起
            val dot = ((p - 0.25f) / 0.5f).coerceIn(0f, 1f)
            if (dot > 0f) {
                drawCircle(SplashPurple.copy(alpha = fade), radius = 4.dp.toPx() * dot, center = center)
            }
        }
    }
}
