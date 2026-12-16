package com.timegrain.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timegrain.ui.theme.Ink
import com.timegrain.ui.theme.LocalPalette
import kotlin.math.max
import kotlin.random.Random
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

// 颗粒纹理全局一份就够，每张卡片各建一份 256KB 太浪费
private val noiseBitmap: ImageBitmap by lazy { createNoiseBitmap() }
private val noiseBrush: ShaderBrush by lazy {
    ShaderBrush(ImageShader(noiseBitmap, TileMode.Repeated, TileMode.Repeated))
}

/** 磨砂颗粒叠加层 */
@Composable
fun NoiseOverlay(alpha: Float, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        drawRect(brush = noiseBrush, alpha = alpha, blendMode = BlendMode.Overlay)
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
        // 冰面顶光带：用 Canvas 画，不参与布局测量（否则会把卡片撑高）
        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
            val h = size.height * 0.45f
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(edgeLight.copy(alpha = if (isDark) 0.08f else 0.05f), Color.Transparent),
                    endY = h
                ),
                size = androidx.compose.ui.geometry.Size(size.width, h)
            )
        }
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
    val rose = palette.red
    val amber = palette.orange
    val bg = palette.bg
    val isDark = palette.isDark
    // 背景压暗，让卡片浮起来（浅色只需极弱的层次）
    val base = if (isDark) 0.13f else 0.05f
    // 浮动微尘：固定随机点，静态绘制一次，不耗电
    val dust = remember(isDark) {
        val rnd = Random(20261216)
        List(22) { Triple(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat()) }
    }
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

        // 棱镜暖光：右上玫瑰、左下琥珀，薄薄一层
        listOf(
            Triple(Offset(w * 0.92f, h * 0.04f), w * 0.85f, rose),
            Triple(Offset(w * 0.08f, h * 0.78f), w * 0.8f, amber)
        ).forEach { (center, radius, color) ->
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = base * 0.55f), Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        // 棱镜光带：一条斜向的柔光
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    sapphire.copy(alpha = if (isDark) 0.06f else 0.08f),
                    mauve.copy(alpha = if (isDark) 0.05f else 0.07f),
                    Color.Transparent
                ),
                start = Offset(w * 0.75f, 0f),
                end = Offset(w * 0.15f, h * 0.7f)
            )
        )

        // 浮动微尘：很淡的小光点
        val dustAlpha = if (isDark) 0.22f else 0.10f
        val dustColor = if (isDark) Color.White else palette.text
        dust.forEach { (fx, fy, fr) ->
            val c = Offset(w * fx, h * fy)
            val r = w * (0.0009f + fr * 0.0016f)
            val a = dustAlpha * (0.4f + fr * 0.6f)
            drawCircle(
                color = dustColor.copy(alpha = a),
                radius = r,
                center = c
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(dustColor.copy(alpha = a * 0.35f), Color.Transparent),
                    center = c,
                    radius = r * 4f
                ),
                radius = r * 4f,
                center = c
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
    // 统一节流 280ms，防止手抖连点造成重复操作。用普通数组存，别为点击时间触发重组
    val lastClickAt = remember { longArrayOf(0L) }
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = interaction, indication = null) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastClickAt[0] >= 280L) {
                    lastClickAt[0] = now
                    onClick()
                }
            }
    ) {
        content()
    }
}

/** 渐变圆环，带弹性动画 */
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

/** 标题入场：淡入 + 微微上移，只播一次（和页面切换的淡入错开，不拖沓） */
@Composable
fun RevealOnce(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 4 },
        modifier = modifier
    ) { content() }
}

/** 数字变化时做一次轻快的过渡，数字不会硬跳；只在文本变化时才触发动画 */
@Composable
fun AnimatedNumberText(
    text: String,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal
) {
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = {
            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }) togetherWith
                (fadeOut(tween(130)) + slideOutVertically(tween(130)) { -it / 4 })
        },
        label = "animatedNumber"
    ) { t ->
        Text(
            text = t,
            fontSize = fontSize,
            color = color,
            fontWeight = fontWeight
        )
    }
}
