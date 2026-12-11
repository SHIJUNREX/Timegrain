package com.timegrain.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timegrain.ui.theme.Ink

/**
 * 滚轮选择器：中间一项是当前值，上下滑动选择，松手吸附。
 * 上下留一格 padding，让首尾项也能转到中间。
 */
@Composable
fun NumberWheel(
    values: List<Int>,
    initialIndex: Int,
    suffix: String,
    onCenterChange: (Int) -> Unit
) {
    val itemHeight = 46.dp
    val safeInitial = initialIndex.coerceIn(0, values.lastIndex.coerceAtLeast(0))
    val state = rememberLazyListState(initialFirstVisibleItemIndex = safeInitial)
    val fling = rememberSnapFlingBehavior(state)

    // 上下各留一格 padding，第一个可见项正好落在中间高亮区
    val centerIndex by remember {
        derivedStateOf {
            state.firstVisibleItemIndex.coerceIn(0, values.lastIndex.coerceAtLeast(0))
        }
    }

    // 中心项变了就通知外面，少了这句滚轮选了也不生效
    LaunchedEffect(centerIndex) {
        onCenterChange(centerIndex)
    }

    Box(Modifier.fillMaxWidth().height(itemHeight * 3)) {
        // 中间选中高亮带
        Box(
            Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .align(Alignment.Center)
                .background(Ink.Cyan.copy(alpha = 0.10f))
        )
        LazyColumn(
            state = state,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = itemHeight),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(values.size) { i ->
                val selected = i == centerIndex
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${values[i]} $suffix".trim(),
                        color = if (selected) Ink.Cyan else Ink.TextDim,
                        fontSize = if (selected) 20.sp else 15.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .alpha(if (selected) 1f else 0.5f)
                            .scale(if (selected) 1f else 0.9f)
                    )
                }
            }
        }
    }
}
