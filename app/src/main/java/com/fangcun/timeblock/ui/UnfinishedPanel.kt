package com.fangcun.timeblock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.data.Task
import com.fangcun.timeblock.data.fmtMin
import java.time.LocalDate

/**
 * 未完成任务面板（v2）：非模态地停靠在屏幕底部，上方时间表保持可见。
 * 长按列表项拖到上方时间表的空闲位置，按落点确定日期与起止时间。
 * 拖动过程中面板自动隐去，方便看清放置位置。
 */
@Composable
fun UnfinishedPanel(
    items: List<Pair<Task, LocalDate>>,
    today: LocalDate,
    dragInProgress: Boolean,
    onMoveTo: (Task, LocalDate) -> Unit,
    onToggleDone: (Task, LocalDate) -> Unit,
    onDismiss: () -> Unit,
    onDragStart: (Task, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .graphicsLayer { alpha = if (dragInProgress) 0.12f else 1f }
                .glass(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), 0.88f, 0.74f)
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp, bottom = 16.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .background(Color(0x40505A82), RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "未完成任务（昨天及更早）",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = FC.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "双击条目标记完成 · 长按拖到上方时间表的空闲时段安排",
                fontSize = 9.5.sp,
                color = FC.InkSoft,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 3.dp, bottom = 6.dp),
            )

            if (items.isEmpty()) {
                Text(
                    "之前的任务都完成了，干得漂亮 🎉",
                    fontSize = 12.sp,
                    color = FC.InkSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                )
            } else {
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    items.forEachIndexed { index, (task, day) ->
                        if (index > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(FC.Hairline)
                            )
                        }
                        PanelItem(
                            task = task,
                            day = day,
                            today = today,
                            onMoveTo = onMoveTo,
                            onToggleDone = onToggleDone,
                            onDragStart = onDragStart,
                            onDragMove = onDragMove,
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragCancel,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            SheetButton("知道了", true, Modifier.fillMaxWidth()) { onDismiss() }
        }
    }
}

@Composable
private fun PanelItem(
    task: Task,
    day: LocalDate,
    today: LocalDate,
    onMoveTo: (Task, LocalDate) -> Unit,
    onToggleDone: (Task, LocalDate) -> Unit,
    onDragStart: (Task, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) {
    var originInRoot by remember { mutableStateOf(Offset.Zero) }
    val q = FC.quads[task.quadrant] ?: FC.quads[1]!!

    Row(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { originInRoot = it.positionInRoot() }
            .pointerInput(task.id, day) {
                detectTapGestures(onDoubleTap = { onToggleDone(task, day) })
            }
            .pointerInput(task.id, day) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { offset -> onDragStart(task, originInRoot + offset) },
                    onDrag = { change, _ ->
                        change.consume()
                        onDragMove(originInRoot + change.position)
                    },
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragCancel() },
                )
            }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).background(q.dot, CircleShape))
        Column(Modifier.weight(1f)) {
            Text(
                task.name,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = FC.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "原定${dayLabel(day, today)} ${fmtMin(task.startMin)}–${fmtMin(task.endMin)}",
                fontSize = 9.5.sp,
                color = FC.InkSoft,
            )
        }
        MoveChip("移到今天") { onMoveTo(task, today) }
        MoveChip("移到明天") { onMoveTo(task, today.plusDays(1)) }
    }
}

@Composable
private fun MoveChip(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .glass(RoundedCornerShape(10.dp), 0.55f, 0.4f)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = FC.Ink)
    }
}
