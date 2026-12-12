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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.timegrain.ui.theme.Ink
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * 启动动画：水波一圈圈扩散、表盘从 12 点扫过、指针转到位。
 * 冷启动播一次，约 1 秒，结束再进主界面。
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val accent = Ink.Cyan

    LaunchedEffect(Unit) {
        progress.animateTo(
            1f,
            tween(durationMillis = 1000, easing = CubicBezierEasing(0.22f, 0.9f, 0.24f, 1f))
        )
        delay(90)
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(190.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f - 10.dp.toPx()
            val p = progress.value

            // 水波：三层圆环错峰往外扩，越外层越淡
            repeat(3) { i ->
                val t = (p * 1.5f - i * 0.22f).coerceIn(0f, 1f)
                if (t > 0f && t < 1f) {
                    drawCircle(
                        color = accent.copy(alpha = 0.20f * (1f - t)),
                        radius = maxR * (0.62f + 0.80f * t),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            // 表盘：从 12 点顺时针扫过一圈
            drawArc(
                color = accent,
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
                color = accent,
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
                color = accent,
                start = center,
                end = center + Offset(
                    cos(hourAngle).toFloat(),
                    sin(hourAngle).toFloat()
                ) * (maxR * 0.40f),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )

            // 中心点随进度亮起
            val dot = ((p - 0.3f) / 0.7f).coerceIn(0f, 1f)
            if (dot > 0f) {
                drawCircle(accent, radius = 4.dp.toPx() * dot, center = center)
            }
        }
    }
}
