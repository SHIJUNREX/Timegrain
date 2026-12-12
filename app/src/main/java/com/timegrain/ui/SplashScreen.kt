package com.timegrain.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/** 图标同款紫色，启动图到闪屏不变色 */
private val SplashPurple = Color(0xFF9B8AF0)

// 时间轴（毫秒）：粗表盘缩成一坨 → 展开成细表盘 → 细表盘转圈 → 水波轻荡淡去
private const val T_TOTAL = 1700f
private const val T_COARSE_END = 110f
private const val T_FINE_START = 100f
private const val T_FINE_END = 220f
private const val T_SPIN_END = 1250f

/**
 * 启动动画：接住系统启动图的粗紫时钟，把它缩成一坨，
 * 再展开成细表盘，然后水位扩散、表盘扫过、指针转到位。
 */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(
            1f,
            tween(durationMillis = T_TOTAL.toInt(), easing = CubicBezierEasing(0.22f, 0.9f, 0.24f, 1f))
        )
        delay(60)
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            // 闪屏期间吃掉点击，别穿透到下面已经组合好的主界面
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(200.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f - 8.dp.toPx()
            val t = progress.value * T_TOTAL

            // 1. 粗表盘：跟系统启动图那个粗时钟一个样，快速缩成一坨
            if (t < T_COARSE_END + 30f) {
                val k = (1f - t / T_COARSE_END).coerceIn(0f, 1f)
                drawCoarseClock(center, maxR, scale = 0.28f + 0.72f * k, alpha = k)
            }

            // 2. 细表盘：从一坨展开，展开完再开始转圈；收尾时跟着水波一起淡出
            if (t >= T_FINE_START) {
                val k = ((t - T_FINE_START) / (T_FINE_END - T_FINE_START)).coerceIn(0f, 1f)
                val spin = ((t - T_FINE_END) / (T_SPIN_END - T_FINE_END)).coerceIn(0f, 1f)
                val fadeOut = ((t - T_SPIN_END) / (T_TOTAL - T_SPIN_END)).coerceIn(0f, 1f)
                val scale = (0.28f + 0.72f * k) * (1f + 0.15f * fadeOut)
                val alpha = ((0.55f + 0.45f * k) * (1f - fadeOut)).coerceIn(0f, 1f)
                drawFineClock(center, maxR, scale, alpha, spin)
            }

            // 3. 收尾：指针停下后，一道淡淡的水波向外荡开、淡去
            if (t >= T_SPIN_END) {
                val r = ((t - T_SPIN_END) / (T_TOTAL - T_SPIN_END)).coerceIn(0f, 1f)
                if (r > 0f) {
                    drawCircle(
                        color = SplashPurple.copy(alpha = 0.30f * (1f - r)),
                        radius = maxR * (0.95f + 0.60f * r),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val r2 = ((r - 0.22f) / 0.78f).coerceIn(0f, 1f)
                    if (r2 > 0f) {
                        drawCircle(
                            color = SplashPurple.copy(alpha = 0.22f * (1f - r2)),
                            radius = maxR * (0.95f + 0.60f * r2),
                            center = center,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                }
            }
        }
    }
}

/** 系统启动图同款的粗表盘 */
private fun DrawScope.drawCoarseClock(center: Offset, maxR: Float, scale: Float, alpha: Float) {
    val purple = SplashPurple.copy(alpha = alpha)
    drawCircle(
        color = purple,
        radius = maxR * 0.88f * scale,
        center = center,
        style = Stroke(width = 14.dp.toPx() * scale)
    )
    // 分针指向 12 点
    drawLine(
        color = purple,
        start = center,
        end = center + Offset(0f, -maxR * 0.52f * scale),
        strokeWidth = 5.dp.toPx() * scale,
        cap = StrokeCap.Round
    )
    // 时针指向 4 点（标准角 30°）
    val hourAngle = Math.toRadians(30.0)
    drawLine(
        color = purple,
        start = center,
        end = center + Offset(
            cos(hourAngle).toFloat(),
            sin(hourAngle).toFloat()
        ) * (maxR * 0.36f * scale),
        strokeWidth = 5.dp.toPx() * scale,
        cap = StrokeCap.Round
    )
    drawCircle(purple, radius = 3.5.dp.toPx() * scale, center = center)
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

    // 分针：转两圈，最后停在 12 点
    val minuteAngle = Math.toRadians((-90f + 720f * spin).toDouble())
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
