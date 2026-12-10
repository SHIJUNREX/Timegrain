package com.timegrain.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timegrain.ui.theme.Ink
import com.timegrain.ui.theme.LocalPalette
import kotlin.math.max
import kotlin.random.Random

/** 把毫秒转成 "4:12" 这种时钟样式 */
fun clockText(millis: Long): String {
    val totalMin = (millis / 60_000L).coerceAtLeast(0)
    val h = totalMin / 60
    val m = totalMin % 60
    return "$h:${m.toString().padStart(2, '0')}"
}

/** 紧凑分钟文本："47 分" / "1 小时 47 分" */
fun minutesCompact(millis: Long): String {
    val m = (millis / 60_000L).toInt().coerceAtLeast(0)
    return if (m >= 60) "${m / 60} 小时 ${m % 60} 分" else "$m 分"
}

fun minutesText(millis: Long): String {
    val m = (millis / 60_000L).toInt().coerceAtLeast(0)
    return if (m >= 60) "${m / 60} 小时 ${m % 60} 分" else "$m 分钟"
}

/** 按数据生成一句扎心文案 */
fun roast(entMinutes: Int, limitMinutes: Int, totalMinutes: Int): String {
    return when {
        entMinutes <= 0 && totalMinutes <= 0 -> "今天还很干净，看守还没出手。"
        entMinutes <= 0 -> "今天还没刷短视频，保持住。"
        entMinutes < limitMinutes / 2 -> "刷了 $entMinutes 分钟，控制得不错。"
        entMinutes < limitMinutes -> "已经 $entMinutes 分钟，额度只剩 ${limitMinutes - entMinutes} 分钟了。"
        entMinutes < limitMinutes + 30 ->
            "超出额度 ${entMinutes - limitMinutes} 分钟。这点时间够认真听半节课。"
        entMinutes < 180 -> {
            val lessons = (entMinutes + 44) / 45
            "今天在短视频里花了 $entMinutes 分钟，约等于 $lessons 节课。"
        }
        else -> "今天 $entMinutes 分钟，${entMinutes / 60} 小时 ${entMinutes % 60} 分。再这样下去，今天就被吃掉了。"
    }
}

/** 噪点纹理，用于磨砂效果 */
private fun createNoiseBitmap(size: Int = 256): ImageBitmap {
    val rnd = Random(20241207)
    val pixels = IntArray(size * size)
    for (i in pixels.indices) {
        val v = rnd.nextInt(256)
        pixels[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp.asImageBitmap()
}

/** 磨砂颗粒叠加层 */
@Composable
fun NoiseOverlay(alpha: Float, modifier: Modifier = Modifier) {
    val noise = remember { createNoiseBitmap() }
    val brush = remember(noise) {
        ShaderBrush(ImageShader(noise, TileMode.Repeated, TileMode.Repeated))
    }
    androidx.compose.foundation.Canvas(modifier) {
        drawRect(brush = brush, alpha = alpha, blendMode = BlendMode.Overlay)
    }
}

/** 磨砂玻璃卡片 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 32.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner)
    val palette = LocalPalette.current
    val isDark = palette.isDark
    val cardColor = palette.card.copy(alpha = if (isDark) 0.88f else 0.94f)
    val edgeLight = palette.text.copy(alpha = if (isDark) 0.16f else 0.30f)
    // 浅色的边框用淡蓝灰，深色描边会显脏
    val borderBase = if (isDark) edgeLight else Color(0xFFDCE1EC)
    val noiseAlpha = if (isDark) 0.024f else 0.003f
    val elevation = if (isDark) 22.dp else 8.dp

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.10f)
            )
            .clip(shape)
            .background(cardColor)
    ) {
        // 磨砂颗粒
        NoiseOverlay(alpha = noiseAlpha, modifier = Modifier.matchParentSize())
        // 冰块左上角反光（只在深色生效，浅色保持干净透明）
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            edgeLight.copy(alpha = if (isDark) 0.09f else 0f),
                            Color.Transparent
                        ),
                        center = Offset(0f, 0f),
                        radius = 360f
                    )
                )
        )
        // 冰面顶光带
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.45f)
                .background(
                    Brush.verticalGradient(
                        listOf(edgeLight.copy(alpha = if (isDark) 0.08f else 0.05f), Color.Transparent)
                    )
                )
        )
        // 内容
        Column(Modifier.padding(16.dp), content = content)
        // 冰块棱边：深色上亮下暗，浅色用极淡冷灰
        Box(
            Modifier
                .matchParentSize()
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            borderBase.copy(alpha = if (isDark) 0.85f else 0.45f),
                            borderBase.copy(alpha = if (isDark) 0.22f else 0.28f)
                        )
                    ),
                    shape = shape
                )
        )
    }
}

/**
 * 背景光斑，静态绘制一次，不参与每帧计算。
 */
@Composable
fun AmbientGlow(modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val sapphire = palette.cyan
    val mauve = palette.purple
    val lavender = palette.indigo
    val bg = palette.bg
    // 背景压暗，让卡片浮起来（浅色只需极弱的层次）
    val base = if (palette.isDark) 0.13f else 0.05f
    androidx.compose.foundation.Canvas(modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // 光斑做得很大、很散，看不出圆形边界
        listOf(
            Triple(Offset(w * 0.05f, h * 0.0f), w * 1.25f, sapphire),
            Triple(Offset(w * 1.0f, h * 0.36f), w * 1.3f, mauve),
            Triple(Offset(w * 0.35f, h * 1.0f), w * 1.35f, lavender)
        ).forEach { (center, radius, color) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = base), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        // 暗角：深色需要压边，浅色几乎不要，否则发灰
        val vignette = if (palette.isDark) 0.62f else 0.14f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, bg.copy(alpha = vignette)),
                center = Offset(w * 0.5f, h * 0.42f),
                radius = max(w, h) * 0.85f
            )
        )
    }
}

/** 按下回弹的点击容器 */
@Composable
fun BouncyClickable(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    scaleDown: Float = 0.93f,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) scaleDown else 1f,
        // 按下快速收缩，松开用低刚度弹簧回弹，带一点过冲才有 Q 感
        animationSpec = if (pressed) {
            tween(durationMillis = 90, easing = FastOutLinearInEasing)
        } else {
            spring(dampingRatio = 0.30f, stiffness = Spring.StiffnessMediumLow)
        },
        label = "bounce"
    )
    // 统一节流 280ms，防止手抖连点造成重复操作
    var lastClickAt by remember { mutableStateOf(0L) }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastClickAt >= 280L) {
                    lastClickAt = now
                    onClick()
                }
            }
    ) {
        content()
    }
}

/** 渐变圆环，带弹性动画 */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 12.dp,
    track: Color = Ink.CardHi,
    startColor: Color = Ink.Cyan,
    endColor: Color = Ink.Purple
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "ring"
    )
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = track,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        if (animated > 0.002f) {
            drawArc(
                brush = Brush.sweepGradient(listOf(startColor, endColor, startColor)),
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

/** 24 小时使用分布 */
@Composable
fun HourBars(minutes: IntArray, modifier: Modifier = Modifier, height: Dp = 46.dp) {
    val trackColor = Ink.CardHi
    val nightColor = Ink.Purple
    val dayColor = Ink.Cyan
    androidx.compose.foundation.Canvas(modifier = modifier.fillMaxWidth().height(height)) {
        val gap = 3.dp.toPx()
        val barW = max(1f, (size.width - gap * 23f) / 24f)
        val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        for (i in 0 until 24) {
            val v = minutes.getOrElse(i) { 0 }
            val ratio = (v / 60f).coerceIn(0f, 1f)
            val x = i * (barW + gap)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(x, 0f),
                size = Size(barW, size.height),
                cornerRadius = radius
            )
            // 没有使用的小时保持空柱，不画彩色条（不然看着像全时段都在用）
            if (v > 0) {
                val h = (size.height * ratio).coerceAtLeast(size.height * 0.07f)
                drawRoundRect(
                    color = if (i in 0..5 || i == 23) nightColor else dayColor,
                    topLeft = Offset(x, size.height - h),
                    size = Size(barW, h),
                    cornerRadius = radius
                )
            }
        }
    }
}

/** 近 7 天柱状图 */
@Composable
fun WeekBars(
    values: List<Pair<String, Long>>,
    modifier: Modifier = Modifier,
    height: Dp = 90.dp,
    highlightLast: Boolean = true
) {
    // 基准至少 30 分钟，不然几十秒会被放大成满格
    val maxV = max(30 * 60_000L, values.maxOfOrNull { it.second } ?: 0L)
    val trackColor = Ink.CardHi
    val lastGradient = Brush.verticalGradient(listOf(Ink.Purple, Ink.Indigo))
    val normalGradient = Brush.verticalGradient(listOf(Ink.Cyan, Ink.Blue))
    Column(modifier = modifier.fillMaxWidth()) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().height(height)) {
            if (values.isEmpty()) return@Canvas
            val gap = 8.dp.toPx()
            val barW = max(1f, (size.width - gap * (values.size - 1)) / values.size)
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            values.forEachIndexed { index, pair ->
                val ratio = (pair.second.toFloat() / maxV.toFloat()).coerceIn(0f, 1f)
                val x = index * (barW + gap)
                val isLast = highlightLast && index == values.lastIndex
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = radius
                )
                if (ratio > 0.002f) {
                    val h = (size.height * ratio).coerceAtLeast(size.height * 0.05f)
                    drawRoundRect(
                        brush = if (isLast) lastGradient else normalGradient,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = radius
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            values.forEach { pair ->
                Text(
                    text = pair.first,
                    color = Ink.TextDim,
                    fontSize = 10.sp
                )
            }
        }
    }
}

/** 应用图标 */
@Composable
fun AppIcon(pkg: String, size: Dp = 40.dp, corner: Dp = 11.dp) {
    val context = LocalContext.current
    val bitmap: ImageBitmap? = remember(pkg) {
        runCatching {
            val d = context.packageManager.getApplicationIcon(pkg)
            val w = d.intrinsicWidth.coerceAtLeast(1)
            val h = d.intrinsicHeight.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            d.setBounds(0, 0, canvas.width, canvas.height)
            d.draw(canvas)
            bmp.asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.size(size).clip(RoundedCornerShape(corner))
        )
    } else {
        Box(Modifier.size(size).clip(RoundedCornerShape(corner)).background(Ink.CardHi))
    }
}

/** 细进度条 */
@Composable
fun ThinBar(progress: Float, modifier: Modifier = Modifier, color: Color = Ink.Cyan) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "bar"
    )
    Box(
        modifier = modifier
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Ink.CardHi)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
    }
}

/** 小标题 */
@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            color = Ink.Text,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Text(text = trailing, color = Ink.TextSub, fontSize = 13.sp)
        }
    }
}

/** 单行应用条目 */
@Composable
fun AppRow(label: String, pkg: String, millis: Long, maxMillis: Long, tone: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(pkg, 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = label,
                color = Ink.Text,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            ThinBar(
                progress = if (maxMillis <= 0L) 0f else millis.toFloat() / maxMillis.toFloat(),
                modifier = Modifier.fillMaxWidth(),
                color = tone
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = minutesCompact(millis),
            color = if (tone == Ink.Cyan) Ink.Text else tone,
            fontSize = 13.sp
        )
    }
}
