package com.timegrain.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 液态玻璃：给指定内容挂一颗 AGSL 边缘折射着色器（边缘折射 + 轻微色散 + 顶部高光）。
 *
 * 只在 Android 13+ (API 33) 生效；低版本、或着色器创建失败时直接返回原 Modifier，
 * 自动回退到现有 GlassCard 样式，不会崩。只作用在调用它的组件上（目前只有月历卡片）。
 */
@Composable
fun Modifier.liquidGlass(radius: Dp = 32.dp): Modifier {
    if (Build.VERSION.SDK_INT < 33) return this
    val pair = remember {
        runCatching {
            val shader = RuntimeShader(LIQUID_GLASS_AGSL)
            val effect = RenderEffect
                .createRuntimeShaderEffect(shader, "content")
                .asComposeRenderEffect()
            shader to effect
        }.getOrNull()
    } ?: return this
    val shader = pair.first
    val effect = pair.second
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    return this
        .onSizeChanged { size ->
            runCatching {
                shader.setFloatUniform("resolution", size.width.toFloat(), size.height.toFloat())
                shader.setFloatUniform("radius", radiusPx)
            }
        }
        .graphicsLayer {
            renderEffect = effect
        }
}

private const val LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float radius;

float sdRoundRect(float2 p, float2 halfSize, float r) {
    float2 q = abs(p) - halfSize + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 coord) {
    float2 c = coord - resolution * 0.5;
    float d = sdRoundRect(c, resolution * 0.5, radius);
    float edge = 1.0 - smoothstep(0.0, 22.0, -d);
    float2 dir = normalize(c + float2(0.0001, 0.0001));
    // 很轻的折射 + 微弱色散，只在边缘，避免内容被扯出块或把底边拉暗
    float2 offset = -dir * edge * 2.5;
    half4 base = content.eval(coord + offset);
    float chroma = edge * 1.2;
    half rch = content.eval(coord + offset + dir * chroma).r;
    half bch = content.eval(coord + offset - dir * chroma).b;
    half4 col = half4(rch, base.g, bch, base.a);
    // 边缘均匀细高光：不分上下，避免底边相对发暗、和下一张卡片过渡突兀
    float rim = (1.0 - smoothstep(0.0, 2.5, abs(d))) * 0.20;
    col.rgb += rim * col.a;
    return col;
}
"""
