package com.fangcun.timeblock.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.fangcun.timeblock.MainActivity
import com.fangcun.timeblock.data.DAY_END
import com.fangcun.timeblock.data.DAY_START
import com.fangcun.timeblock.data.DAY_TOTAL
import com.fangcun.timeblock.data.SLOT_BOUNDS
import com.fangcun.timeblock.data.Task
import com.fangcun.timeblock.data.TaskRepository
import com.fangcun.timeblock.data.fmtMin
import com.fangcun.timeblock.data.fmtMinShort
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/* ---------------- 小组件定义 ---------------- */

/** 两日小组件：默认 4×4，可纵向拉成 4×6 */
class TwoDayWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        TaskRepository.init(context)
        provideContent { WidgetContent(context, dayCount = 2) }
    }
}

class TwoDayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TwoDayWidget()
}

/** 今日小组件：2×4，只显示今天 */
class TodayWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        TaskRepository.init(context)
        provideContent { WidgetContent(context, dayCount = 1) }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

/* ---------------- 配色（实色，便于小尺寸渲染） ---------------- */

private data class WQuad(val bg: Color, val text: Color)

private val W_QUADS = mapOf(
    1 to WQuad(Color(0xFFFFC9CF), Color(0xFF7A2730)),
    2 to WQuad(Color(0xFFFFE3A8), Color(0xFF6E4E07)),
    3 to WQuad(Color(0xFFBCD9FF), Color(0xFF1A4D80)),
    4 to WQuad(Color(0xFFC2E9CF), Color(0xFF1D5E34)),
)
private val W_DONE = WQuad(Color(0xFFDBDEE3), Color(0xFF787E8A))
private val W_INK = Color(0xFF2B3045)
private val W_INK_SOFT = Color(0x8C2B3045)
private val W_RED = Color(0xFFE0475A)

/* ---------------- 重叠分列（与 App 内一致的简化版） ---------------- */

private data class WPlaced(val task: Task, val col: Int, val cols: Int)

private fun layoutDay(list: List<Task>): List<WPlaced> {
    val sorted = list.sortedWith(compareBy({ it.startMin }, { -it.endMin }))
    val placed = mutableListOf<WPlaced>()
    data class Tmp(val t: Task, val col: Int)

    var cluster = mutableListOf<Tmp>()
    var clusterEnd = -1
    fun flush() {
        if (cluster.isEmpty()) return
        val n = cluster.maxOf { it.col } + 1
        cluster.forEach { placed.add(WPlaced(it.t, it.col, n)) }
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

/* ---------------- 渲染 ---------------- */

private fun widgetDayLabel(d: LocalDate, today: LocalDate): String =
    when (ChronoUnit.DAYS.between(today, d)) {
        0L -> "今天"; 1L -> "明天"
        else -> "${d.monthValue}/${d.dayOfMonth}"
    }

@Composable
private fun WidgetContent(context: Context, dayCount: Int) {
    val size = LocalSize.current
    val now = LocalDateTime.now()
    val today = now.toLocalDate()
    val nowMinute = now.hour * 60 + now.minute
    // 用 collectAsState 订阅数据：app 内增删改后小组件实时重组刷新（v4.7 修复）
    val tasks by TaskRepository.tasks.collectAsState()
    val done by TaskRepository.done.collectAsState()
    val days = (0 until dayCount).map { today.plusDays(it.toLong()) }

    val rootPad = 8.dp
    val gutterW = 24.dp
    val colGap = 4.dp
    val headerH = 16.dp
    val bodyH = size.height - rootPad * 2f - headerH - 2.dp
    val colW = (size.width - rootPad * 2f - gutterW - colGap * (dayCount - 1).toFloat()) / dayCount.toFloat()

    val openApp = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    )

    Column(
        GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(Color(0xF0FFFFFF)))
            .cornerRadius(18.dp)
            .padding(rootPad)
    ) {
        // 表头：日期，可点开 App
        Row(GlanceModifier.fillMaxWidth().height(headerH)) {
            Box(GlanceModifier.width(gutterW).height(headerH).clickable(openApp)) {
                Text(
                    "方",
                    style = TextStyle(
                        color = ColorProvider(W_INK_SOFT),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            days.forEachIndexed { i, d ->
                if (i > 0) Spacer(GlanceModifier.width(colGap))
                Box(
                    GlanceModifier.width(colW).height(headerH).clickable(openApp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${widgetDayLabel(d, today)} ${d.monthValue}/${d.dayOfMonth} 周${"一二三四五六日"[d.dayOfWeek.value - 1]}",
                        style = TextStyle(
                            color = ColorProvider(if (d == today) W_RED else W_INK),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(GlanceModifier.height(2.dp))

        // 主体：左侧刻度 + 每天一列
        Row(GlanceModifier.fillMaxWidth().height(bodyH)) {
            TimeGutterColumn(gutterW, bodyH)
            days.forEachIndexed { i, d ->
                if (i > 0) Spacer(GlanceModifier.width(colGap))
                DayColumnWidget(
                    context = context,
                    day = d,
                    today = today,
                    tasks = tasks,
                    done = done,
                    nowMinute = nowMinute,
                    colW = colW,
                    colH = bodyH,
                )
            }
        }
    }
}

@Composable
private fun TimeGutterColumn(gutterW: Dp, colH: Dp) {
    val children = mutableListOf<@Composable () -> Unit>()
    SLOT_BOUNDS.forEach { m ->
        val y = colH * ((m - DAY_START).toFloat() / DAY_TOTAL)
        children.add {
            Box(GlanceModifier.padding(top = if (y > 4.dp) y - 4.dp else 0.dp)) {
                Text(
                    fmtMinShort(m),
                    style = TextStyle(
                        color = ColorProvider(W_INK_SOFT),
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
    Box(GlanceModifier.width(gutterW).height(colH)) {
        Layered(children)
    }
}

@Composable
private fun DayColumnWidget(
    context: Context,
    day: LocalDate,
    today: LocalDate,
    tasks: List<Task>,
    done: Map<Long, Set<String>>,
    nowMinute: Int,
    colW: Dp,
    colH: Dp,
) {
    val dayKey = day.toString()
    val dayTasks = tasks.filter { it.occursOn(day) }
    val children = mutableListOf<@Composable () -> Unit>()

    fun yOf(min: Int): Dp = colH * ((min - DAY_START).toFloat() / DAY_TOTAL)
    fun hOf(dur: Int): Dp = colH * (dur.toFloat() / DAY_TOTAL)

    // 1) 空闲时段的透明点击层（按固定时段切分，点击 = 预填该空窗的新建表单）
    for (k in 0 until SLOT_BOUNDS.size - 1) {
        val slotLo = SLOT_BOUNDS[k]
        val slotHi = SLOT_BOUNDS[k + 1]
        var cur = slotLo
        val busy = dayTasks.filter { it.startMin < slotHi && it.endMin > slotLo }
            .sortedBy { it.startMin }
        for (b in busy) {
            if (b.startMin > cur && b.startMin - cur >= 15) {
                addGapTarget(children, context, day, cur, minOf(b.startMin, slotHi), colW, ::yOf, ::hOf)
            }
            cur = maxOf(cur, b.endMin)
            if (cur >= slotHi) break
        }
        if (slotHi - cur >= 15) {
            addGapTarget(children, context, day, cur, slotHi, colW, ::yOf, ::hOf)
        }
    }

    // 2) 任务色块（双击完成：由 WidgetClickReceiver 判定两次点击；课程过时自动完成）
    layoutDay(dayTasks).forEach { p ->
        val t = p.task
        val finished = done[t.id]?.contains(dayKey) == true ||
                t.autoCompleted(day, today, nowMinute)
        val style = if (finished) W_DONE else (W_QUADS[t.quadrant] ?: W_QUADS[1]!!)
        val top = yOf(t.startMin)
        val rawH = hOf(t.endMin - t.startMin) - 1.dp
        val h = if (rawH < 4.dp) 4.dp else rawH
        val w = colW / p.cols.toFloat()
        val x = w * p.col.toFloat()
        val toggle = actionSendBroadcast(
            Intent(context, WidgetClickReceiver::class.java)
                .setAction(WidgetClickReceiver.ACTION_TOGGLE)
                .setData(Uri.parse("fangcun://toggle/${t.id}/$dayKey"))
                .putExtra(WidgetClickReceiver.EXTRA_TASK_ID, t.id)
                .putExtra(WidgetClickReceiver.EXTRA_DATE, dayKey)
        )
        children.add {
            Box(GlanceModifier.padding(start = x + 1.dp, top = top)) {
                Box(
                    GlanceModifier
                        .size(width = w - 2.dp, height = h)
                        .background(ColorProvider(style.bg))
                        .cornerRadius(5.dp)
                        .clickable(toggle)
                        .padding(horizontal = 3.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (h >= 11.dp) {
                        val label = if (h >= 26.dp)
                            "${t.name}\n${fmtMin(t.startMin)}–${fmtMin(t.endMin)}"
                        else t.name
                        Text(
                            label,
                            style = TextStyle(
                                color = ColorProvider(style.text),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (finished) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }

    // 3) 当前时间线（仅今天）
    if (day == today && nowMinute in DAY_START..DAY_END) {
        children.add {
            Box(GlanceModifier.padding(top = yOf(nowMinute))) {
                Box(
                    GlanceModifier
                        .size(width = colW, height = 2.dp)
                        .background(ColorProvider(Color(0xFFFF3B30)))
                ) {}
            }
        }
    }

    Box(
        GlanceModifier
            .width(colW)
            .height(colH)
            .background(ColorProvider(Color(0x1A8090C0)))
            .cornerRadius(10.dp)
    ) {
        Layered(children)
    }
}

private fun addGapTarget(
    children: MutableList<@Composable () -> Unit>,
    context: Context,
    day: LocalDate,
    lo: Int,
    hi: Int,
    colW: Dp,
    yOf: (Int) -> Dp,
    hOf: (Int) -> Dp,
) {
    val add = actionStartActivity(
        Intent(context, MainActivity::class.java)
            .setData(Uri.parse("fangcun://add/$day/$lo/$hi"))
            .putExtra(MainActivity.EXTRA_NEW_DATE, day.toString())
            .putExtra(MainActivity.EXTRA_NEW_START, lo)
            .putExtra(MainActivity.EXTRA_NEW_END, hi)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    )
    children.add {
        Box(GlanceModifier.padding(top = yOf(lo))) {
            Box(GlanceModifier.size(width = colW, height = hOf(hi - lo)).clickable(add)) {}
        }
    }
}

/**
 * Glance（RemoteViews）的容器最多 10 个子元素，
 * 把任意数量的"绝对定位"子元素按 9 个一组装进嵌套的满尺寸 Box。
 */
@Composable
private fun Layered(children: List<@Composable () -> Unit>) {
    Box(GlanceModifier.fillMaxSize()) {
        children.chunked(9).take(10).forEach { chunk ->
            Box(GlanceModifier.fillMaxSize()) {
                chunk.forEach { it() }
            }
        }
    }
}
