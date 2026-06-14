package com.fangcun.timeblock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.fangcun.timeblock.data.DAY_END
import com.fangcun.timeblock.data.DAY_START
import com.fangcun.timeblock.data.DAY_TOTAL
import com.fangcun.timeblock.data.SLOT_BOUNDS
import com.fangcun.timeblock.data.Task
import com.fangcun.timeblock.data.fmtMinShort
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

private val HEADER_HEIGHT = 40.dp
private val GUTTER_WIDTH = 32.dp
private val COL_GAP = 3.dp

/**
 * 周缩略图（v4.6）：从昨天起共 7 天；左侧时段刻度；色块内显示任务名。
 * 新增：色块可长按拖动改时间/跨列改日期；整体左右滑动翻看上一周/下一周。
 */
@Composable
fun WeekView(
    startDay: LocalDate,
    today: LocalDate,
    nowMinute: Int,
    tasks: List<Task>,
    done: Map<Long, Set<String>>,
    onJump: (Int) -> Unit,
    onWeekPage: (Int) -> Unit,
    onReschedule: (Task, LocalDate, LocalDate, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draggingCol by remember { mutableIntStateOf(-1) }

    BoxWithConstraints(modifier.weekSwipe(onWeekPage)) {
        val density = LocalDensity.current
        val colWidth = (maxWidth - GUTTER_WIDTH - COL_GAP * 7) / 7
        val colSpanPx = with(density) { (colWidth + COL_GAP).toPx() }

        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(COL_GAP)) {
            // 左侧时段刻度
            Column(Modifier.width(GUTTER_WIDTH).fillMaxHeight()) {
                Spacer(Modifier.height(HEADER_HEIGHT))
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val h = maxHeight
                    SLOT_BOUNDS.forEach { m ->
                        Text(
                            fmtMinShort(m),
                            fontSize = 7.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FC.InkSoft,
                            modifier = Modifier
                                .offset(y = h * ((m - DAY_START).toFloat() / DAY_TOTAL) - 5.dp)
                                .padding(start = 1.dp),
                        )
                    }
                }
            }

            for (k in 0..6) {
                val day = startDay.plusDays(k.toLong())
                val dayKey = day.toString()
                val isToday = day == today
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .zIndex(if (draggingCol == k) 1f else 0f)
                ) {
                    // 表头（点击跳转那天）
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .height(HEADER_HEIGHT - 4.dp)
                            .glass(RoundedCornerShape(9.dp))
                            .clickable { onJump(k) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            FC.WeekdayNames[day.dayOfWeek.value - 1],
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isToday) FC.Danger else FC.Ink,
                        )
                        Text(
                            "${day.monthValue}/${day.dayOfMonth}",
                            fontSize = 8.5.sp,
                            color = FC.InkSoft,
                        )
                    }
                    Spacer(Modifier.height(4.dp))

                    // 缩略时间轴（不裁剪，便于拖动色块越界）
                    val bodyShape = RoundedCornerShape(10.dp)
                    BoxWithConstraints(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0x4DFFFFFF), bodyShape)
                            .border(1.dp, Color(0x80FFFFFF), bodyShape)
                    ) {
                        val heightPx = constraints.maxHeight.toFloat()
                        val pxPer15 = heightPx * 15f / DAY_TOTAL

                        // 时段分隔线
                        for (i in 1 until SLOT_BOUNDS.size - 1) {
                            Box(
                                Modifier
                                    .offset {
                                        IntOffset(
                                            0,
                                            ((SLOT_BOUNDS[i] - DAY_START).toFloat() / DAY_TOTAL * heightPx).roundToInt()
                                        )
                                    }
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color(0x14505A82))
                            )
                        }

                        tasks.filter { it.occursOn(day) }.forEach { t ->
                            key(t.id) {
                                WeekTaskBlock(
                                    task = t,
                                    day = day,
                                    colIndex = k,
                                    startDay = startDay,
                                    finished = done[t.id]?.contains(dayKey) == true ||
                                            t.autoCompleted(day, today, nowMinute),
                                    heightPx = heightPx,
                                    pxPer15 = pxPer15,
                                    colSpanPx = colSpanPx,
                                    onJump = onJump,
                                    onReschedule = onReschedule,
                                    onDragStateChange = { d -> draggingCol = if (d) k else -1 },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekTaskBlock(
    task: Task,
    day: LocalDate,
    colIndex: Int,
    startDay: LocalDate,
    finished: Boolean,
    heightPx: Float,
    pxPer15: Float,
    colSpanPx: Float,
    onJump: (Int) -> Unit,
    onReschedule: (Task, LocalDate, LocalDate, Int) -> Unit,
    onDragStateChange: (Boolean) -> Unit,
) {
    val density = LocalDensity.current
    val q = FC.quads[task.quadrant] ?: FC.quads[1]!!
    val topPx = (task.startMin - DAY_START).toFloat() / DAY_TOTAL * heightPx
    val hPx = ((task.endMin - task.startMin).toFloat() / DAY_TOTAL * heightPx -
            with(density) { 2.dp.toPx() }).coerceAtLeast(with(density) { 4.dp.toPx() })

    var drag by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)

    Box(
        Modifier
            .offset { IntOffset(0, topPx.roundToInt()) }
            .fillMaxWidth()
            .height(with(density) { hPx.toDp() })
            .zIndex(if (dragging) 20f else 0f)
            .pointerInput(task.id, day) {
                detectTapGestures(onTap = { onJump(colIndex) })
            }
            .pointerInput(task.id, day) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { dragging = true; drag = Offset.Zero; onDragStateChange(true) },
                    onDrag = { change, amount ->
                        change.consume()
                        drag += amount
                    },
                    onDragEnd = {
                        dragging = false
                        onDragStateChange(false)
                        val dx = drag.x
                        val dy = drag.y
                        drag = Offset.Zero
                        if (abs(dx) < 16f && abs(dy) < 16f) {
                            onJump(colIndex)
                        } else {
                            val colDelta = (dx / colSpanPx).roundToInt()
                            val targetCol = (colIndex + colDelta).coerceIn(0, 6)
                            val targetDay = startDay.plusDays(targetCol.toLong())
                            val dyMin = (dy / pxPer15).roundToInt() * 15
                            onReschedule(task, day, targetDay, task.startMin + dyMin)
                        }
                    },
                    onDragCancel = { dragging = false; onDragStateChange(false); drag = Offset.Zero },
                )
            }
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 1.5.dp)
                .graphicsLayer {
                    translationX = drag.x
                    translationY = if (dragging) (drag.y / pxPer15).roundToInt() * pxPer15 else 0f
                    if (dragging) { shadowElevation = 18f; alpha = 0.96f }
                }
                .clip(shape)
                .background(Brush.linearGradient(if (finished) FC.DoneGradient else q.gradient))
                .border(0.5.dp, Color(0x8CFFFFFF), shape)
        ) {
            Text(
                task.name,
                fontSize = 6.5.sp,
                lineHeight = 7.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (finished) FC.DoneText else q.text,
                overflow = TextOverflow.Clip,
                softWrap = true,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 2.dp, vertical = 1.dp),
            )
        }
    }
}

private fun Modifier.weekSwipe(onWeekPage: (Int) -> Unit): Modifier =
    this.pointerInput(Unit) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onHorizontalDrag = { _, dragAmount -> total += dragAmount },
            onDragEnd = {
                if (total <= -60f) onWeekPage(1) else if (total >= 60f) onWeekPage(-1)
            },
        )
    }
