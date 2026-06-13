package com.fangcun.timeblock.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SheetBg = Color(0xF5FFFFFF)

/**
 * 自定义底部弹窗（替代 ModalBottomSheet）：
 * 只有顶部抓手条响应下拉手势，且必须下拉超过面板高度的 1/3 才关闭，否则弹回——
 * 解决"内容区不小心下滑一点点就退出"的误触问题。内容区照常滚动。
 */
@Composable
fun DragDismissSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.92f).dp

    // offsetY：0 = 完全展开；正值 = 向下拖动/隐藏。初值给个大数让面板先停在屏幕外。
    val offsetY = remember { Animatable(3000f) }
    var sheetHeight by remember { mutableFloatStateOf(0f) }
    var dismissed by remember { mutableStateOf(false) }

    fun close() {
        if (dismissed) return
        dismissed = true
        scope.launch {
            offsetY.animateTo(if (sheetHeight > 0f) sheetHeight else 3000f, tween(220))
            onDismiss()
        }
    }

    val scrimAlpha = if (sheetHeight > 0f)
        (1f - offsetY.value / sheetHeight).coerceIn(0f, 1f) * 0.32f else 0f

    Box(Modifier.fillMaxSize()) {
        // 遮罩，点击关闭
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha))
                .pointerInput(Unit) { detectTapGestures { close() } }
        )
        // 面板
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .offset { IntOffset(0, offsetY.value.roundToInt()) }
                .onSizeChanged {
                    if (sheetHeight == 0f && it.height > 0) {
                        sheetHeight = it.height.toFloat()
                        scope.launch {
                            offsetY.snapTo(it.height.toFloat())
                            offsetY.animateTo(0f, tween(300))
                        }
                    }
                }
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(SheetBg)
                .imePadding()
        ) {
            // 抓手条：唯一的下拉关闭触发区
            Box(
                Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                scope.launch {
                                    offsetY.snapTo((offsetY.value + dy).coerceAtLeast(0f))
                                }
                            },
                            onDragEnd = {
                                if (sheetHeight > 0f && offsetY.value > sheetHeight / 3f) close()
                                else scope.launch { offsetY.animateTo(0f, tween(200)) }
                            },
                            onDragCancel = {
                                scope.launch { offsetY.animateTo(0f, tween(200)) }
                            },
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .padding(vertical = 11.dp)
                        .width(40.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0x33505A82))
                )
            }
            content()
        }
    }
}
