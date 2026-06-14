package com.fangcun.timeblock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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
import com.fangcun.timeblock.data.fmtMin
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

/** 重叠任务的分列布局结果 */
private data class Placed(val task: Task, val col: Int, val cols: Int)

private fun layoutDay(list: List<Task>): List<Placed> {
    val sorted = list.sortedWith(compareBy({ it.startMin }, { -it.endMin }))
    val placed = mutableListOf<Placed>()
    data class Tmp(val t: Task, val col: Int)

    var cluster = mutableListOf<Tmp>()
    var clusterEnd = -1
    fun flush() {
        if (cluster.isEmpty()) return
        val n = cluster.maxOf { it.col } + 1
        cluster.forEach { placed.add(Placed(it.t, it.col, n)) }
        cluster = mutableListOf()
    }
    for (t in sorted) {
        if (t.startMin >= clusterEnd) { flush(); clusterEnd = t.endMin }
        else clusterEnd = maxOf(clusterEnd, t.endMin)
        val used = cluster.filter { it.t.endMin > t.startMin }.map { it.col }.toSet()
        var c = 0
        while (c in used) c++
        cluster.add(Tmp(t, c))
    }
    flush()
    return placed
}

@Composable
fun DayPager(
    days: List<LocalDate>,
    today: LocalDate,
    tasks: List<Task>,
    done: Map<Long, Set<String>>,
    nowMinute: Int,
    onPage: (Int) -> Unit,
    onDetail: (Task, LocalDate) -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onReschedule: (Task, LocalDate, LocalDate, Int) -> Unit,
    onEmptyDouble: (LocalDate, Int) -> Unit,
    onColumnBounds: (Int, Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    // 正在拖动色块的那一列；拖动时整列提升 zIndex，使色块能浮到邻列之上（v4.6）
    var draggingCol by remember { mutableIntStateOf(-1) }
    Row(
        modifier.pointerInputSwipe(onPage)
    ) {
        TimeGutter(Modifier.width(46.dp).fillMaxHeight())
        Row(
            Modifier.weight(1f).fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            days.forEachIndexed { index, day ->
                DayColumn(
                    day = day,
                    otherDay = days[1 - index],
                    today = today,
                    isToday = day == today,
                    tasks = tasks,
                    done = done,
                    nowMinute = nowMinute,
                    onDetail = onDetail,
                    onToggle = onToggle,
                    onEdit = onEdit,
                    onDelete = onDelete,
                    onReschedule = onReschedule,
                    onEmptyDouble = onEmptyDouble,
                    onBounds = { rect -> onColumnBounds(index, rect) },
                    onDragStateChange = { d -> draggingCol = if (d) index else -1 },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .zIndex(if (draggingCol == index) 1f else 0f),
                )
            }
        }
    }
}

private fun Modifier.pointerInputSwipe(onPage: (Int) -> Unit): Modifier =
    this.pointerInput(Unit) {
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onHorizontalDrag = { _, dragAmount -> total += dragAmount },
            onDragEnd = {
                if (total <= -60f) onPage(1) else if (total >= 60f) onPage(-1)
            },
        )
    }

@Composable
private fun TimeGutter(modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val h = maxHeight
        SLOT_BOUNDS.forEach { m ->
            Text(
                fmtMin(m),
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = FC.InkSoft,
                modifier = Modifier
                    .offset(y = h * ((m - DAY_START).toFloat() / DAY_TOTAL) - 6.dp)
                    .padding(start = 2.dp),
            )
        }
    }
}

@Composable
private fun DayColumn(
    day: LocalDate,
    otherDay: LocalDate,
    today: LocalDate,
    isToday: Boolean,
    tasks: List<Task>,
    done: Map<Long, Set<String>>,
    nowMinute: Int,
    onDetail: (Task, LocalDate) -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onReschedule: (Task, LocalDate, LocalDate, Int) -> Unit,
    onEmptyDouble: (LocalDate, Int) -> Unit,
    onBounds: (Rect) -> Unit,
    onDragStateChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    BoxWithConstraints(
        modifier
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            // 不裁剪：拖动中的色块要能越过列边界浮到邻列之上（v4.6）
            .background(Color(0x4DFFFFFF), shape)
            .border(1.dp, Color(0x80FFFFFF), shape)
            .pointerInput(day) {
                detectTapGestures(
                    onDoubleTap = { pos ->
                        val minute = DAY_START + (pos.y / size.height * DAY_TOTAL).toInt()
                        onEmptyDouble(day, minute)
                    }
                )
            }
    ) {
        val density = LocalDensity.current
        val heightPx = constraints.maxHeight.toFloat()
        val widthPx = constraints.maxWidth.toFloat()
        fun frac(min: Int) = (min - DAY_START).toFloat() / DAY_TOTAL

        // 时段底纹（隔行）与分隔线
        for (k in 0 until SLOT_BOUNDS.size - 1) {
            if (k % 2 == 1) {
                Box(
                    Modifier
                        .offset { IntOffset(0, (frac(SLOT_BOUNDS[k]) * heightPx).roundToInt()) }
                        .fillMaxWidth()
                        .height(with(density) {
                            ((SLOT_BOUNDS[k + 1] - SLOT_BOUNDS[k]).toFloat() / DAY_TOTAL * heightPx).toDp()
                        })
                        .background(Color(0x29FFFFFF))
                )
            }
            if (k > 0) {
                Box(
                    Modifier
                        .offset { IntOffset(0, (frac(SLOT_BOUNDS[k]) * heightPx).roundToInt()) }
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .height(1.dp)
                        .background(FC.Hairline)
                )
            }
        }

        // 任务色块。dayTasks 每次取当前数据，layoutDay 随之重算；
        // 每块用 key(任务id) 绑定稳定身份，删除后不会残留旧组件子树（v4.2 修复）。
        val dayKey = day.toString()
        val dayTasks = tasks.filter { it.occursOn(day) }
        val placed = remember(dayTasks) { layoutDay(dayTasks) }
        placed.forEach { p ->
            key(p.task.id) {
                TaskBlock(
                    placed = p,
                    day = day,
                    otherDay = otherDay,
                    isToday = isToday,
                    finished = done[p.task.id]?.contains(dayKey) == true ||
                            p.task.autoCompleted(day, today, nowMinute),
                    colWidthPx = widthPx,
                    colHeightPx = heightPx,
                    onDetail = onDetail,
                    onToggle = onToggle,
                    onEdit = onEdit,
                    onDelete = onDelete,
                    onReschedule = onReschedule,
                    onDragStateChange = onDragStateChange,
                )
            }
        }

        // 当前时间线（仅今天）
        if (isToday && nowMinute in DAY_START..DAY_END) {
            Box(
                Modifier
                    .offset { IntOffset(0, (frac(nowMinute) * heightPx).roundToInt()) }
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    .height(2.dp)
                    .background(FC.NowLine, RoundedCornerShape(1.dp))
                    .zIndex(5f)
            )
        }
    }
}

@Composable
private fun TaskBlock(
    placed: Placed,
    day: LocalDate,
    otherDay: LocalDate,
    isToday: Boolean,
    finished: Boolean,
    colWidthPx: Float,
    colHeightPx: Float,
    onDetail: (Task, LocalDate) -> Unit,
    onToggle: (Task, LocalDate) -> Unit,
    onEdit: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onReschedule: (Task, LocalDate, LocalDate, Int) -> Unit,
    onDragStateChange: (Boolean) -> Unit,
) {
    val t = placed.task
    val density = LocalDensity.current
    val q = FC.quads[t.quadrant] ?: FC.quads[1]!!
    val dur = t.endMin - t.startMin

    val gapPx = with(density) { 3.dp.toPx() }
    val padPx = with(density) { 4.dp.toPx() }
    val topPx = (t.startMin - DAY_START).toFloat() / DAY_TOTAL * colHeightPx
    val rawHeightPx = dur.toFloat() / DAY_TOTAL * colHeightPx - gapPx
    val minHeightPx = with(density) { 14.dp.toPx() }
    val blockHeightPx = maxOf(rawHeightPx, minHeightPx)
    val slotWidthPx = colWidthPx / placed.cols
    val leftPx = slotWidthPx * placed.col + padPx
    val blockWidthPx = slotWidthPx - 2 * padPx

    var drag by remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(12.dp)
    val textColor = if (finished) FC.DoneText else q.text
    val gradient = if (finished) FC.DoneGradient else q.gradient

    val pxPer15 = colHeightPx * 15f / DAY_TOTAL
    Box(
        Modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .width(with(density) { blockWidthPx.toDp() })
            .height(with(density) { blockHeightPx.toDp() })
            .zIndex(if (dragging) 10f else 1f)
            // 手势层固定不动：命中区不随色块漂移，拖动落点才精准（v4.5 修复）
            .pointerInput(t.id, day) {
                detectTapGestures(
                    onTap = { onDetail(t, day) },
                    onDoubleTap = { onToggle(t, day) },
                )
            }
            .pointerInput(t.id, day) {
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
                        if (abs(dx) < 24f && abs(dy) < 24f) {
                            menuOpen = true
                        } else {
                            // 横向过半列宽 → 换天；纵向按 15 分钟取整 → 调时间
                            val threshold = colWidthPx * 0.45f
                            val toDay = when {
                                dx > threshold && otherDay > day -> otherDay
                                dx < -threshold && otherDay < day -> otherDay
                                else -> day
                            }
                            val dyMin = (dy / pxPer15).roundToInt() * 15
                            onReschedule(t, day, toDay, t.startMin + dyMin)
                        }
                    },
                    onDragCancel = { dragging = false; onDragStateChange(false); drag = Offset.Zero },
                )
            }
    ) {
        // 视觉层：跟手移动，纵向实时吸附到 15 分钟格（所见即所得）
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = drag.x
                    translationY = if (dragging) (drag.y / pxPer15).roundToInt() * pxPer15 else 0f
                    if (dragging) {
                        shadowElevation = 24f
                        alpha = 0.96f
                    } else if (!isToday) {
                        alpha = 0.55f
                    }
                }
                .clip(shape)
                .background(Brush.linearGradient(gradient))
                .border(1.dp, Color(0xB3FFFFFF), shape)
        ) {
        if (dur <= 45) {
            // 短任务：单行排版
            Row(
                Modifier.fillMaxSize().padding(horizontal = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    t.name,
                    fontSize = if (dur <= 20) 8.sp else 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (finished) TextDecoration.LineThrough else null,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    "${fmtMin(t.startMin)}–${fmtMin(t.endMin)}" + blockIcons(t, finished),
                    fontSize = if (dur <= 20) 7.5.sp else 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        } else {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    t.name,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 14.sp,
                    textDecoration = if (finished) TextDecoration.LineThrough else null,
                )
                Text(
                    "${fmtMin(t.startMin)}–${fmtMin(t.endMin)}" + blockIcons(t, finished),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }

            if (finished) {
                Text(
                    "✓",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 5.dp),
                )
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("✏️ 编辑") },
                onClick = { menuOpen = false; onEdit(t) },
            )
            DropdownMenuItem(
                text = { Text("🗑 删除", color = FC.Danger) },
                onClick = { menuOpen = false; onDelete(t) },
            )
        }
    }
}

private fun blockIcons(t: Task, finished: Boolean): String {
    var s = ""
    if (t.hasReminder && !finished) s += " 🔔"
    if (t.note.isNotBlank()) s += " 📝"
    return s
}
