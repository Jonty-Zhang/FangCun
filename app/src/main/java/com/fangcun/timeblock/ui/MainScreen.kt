package com.fangcun.timeblock.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.fangcun.timeblock.MainActivity
import com.fangcun.timeblock.data.COURSE_PERIODS
import com.fangcun.timeblock.data.DAY_END
import com.fangcun.timeblock.data.DAY_START
import com.fangcun.timeblock.data.DAY_TOTAL
import com.fangcun.timeblock.data.REPEAT_COURSE
import com.fangcun.timeblock.data.REPEAT_ONCE
import com.fangcun.timeblock.data.SLOT_BOUNDS
import com.fangcun.timeblock.data.Task
import com.fangcun.timeblock.data.TaskRepository
import com.fangcun.timeblock.data.fmtMin
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

const val MIN_PAGE_OFFSET = -2
const val MAX_PAGE_OFFSET = 14

/** 新建/编辑请求：task 为空表示新建 */
data class EditorRequest(
    val task: Task? = null,
    val date: LocalDate,
    val presetStart: Int? = null,
    val presetEnd: Int? = null,
)

/** 从未完成面板拖出的任务的实时状态（pos 为根坐标） */
data class PanelDrag(val task: Task, val pos: Offset)

fun dayLabel(d: LocalDate, today: LocalDate): String =
    when (ChronoUnit.DAYS.between(today, d)) {
        -2L -> "前天"; -1L -> "昨天"; 0L -> "今天"; 1L -> "明天"; 2L -> "后天"
        else -> "${d.monthValue}月${d.dayOfMonth}日"
    }

/** 日程板块（原 FangCunRoot 主体）。now 由外层 Tab 容器统一驱动 */
@Composable
fun DayBoard(now: LocalDateTime) {
    val context = LocalContext.current
    val tasks by TaskRepository.tasks.collectAsState()
    val done by TaskRepository.done.collectAsState()

    // 用 rememberSaveable 保留浏览位置：切到倒计时再切回来仍停在原来那天/周视图
    var pageOffset by rememberSaveable { mutableIntStateOf(0) }
    var weekMode by rememberSaveable { mutableStateOf(false) }
    var weekOffset by rememberSaveable { mutableIntStateOf(0) } // 周视图的周偏移（0=本周）

    val today = now.toLocalDate()
    val nowMinute = now.hour * 60 + now.minute
    val days = listOf(
        today.plusDays(pageOffset.toLong()),
        today.plusDays(pageOffset + 1L)
    )

    var editor by remember { mutableStateOf<EditorRequest?>(null) }
    var detail by remember { mutableStateOf<Pair<Task, LocalDate>?>(null) }
    var showUnfinished by remember { mutableStateOf(false) }
    var showCourseSheet by remember { mutableStateOf(false) }

    // 学期设置（课表导入用）
    val semStart by TaskRepository.semesterStart.collectAsState()
    val semLabel by TaskRepository.semesterLabel.collectAsState()
    val currentWeek = remember(semStart, today) { TaskRepository.currentTeachingWeek(today) }

    // 两列在屏幕上的位置（根坐标），供未完成面板拖放时命中检测
    val columnBounds = remember { mutableStateMapOf<Int, Rect>() }
    var panelDrag by remember { mutableStateOf<PanelDrag?>(null) }

    // 22:00 通知点进来时自动打开未完成面板
    val unfSignal by MainActivity.openUnfinishedSignal.collectAsState()
    LaunchedEffect(unfSignal) {
        if (unfSignal) {
            weekMode = false
            showUnfinished = true
            MainActivity.openUnfinishedSignal.value = false
        }
    }

    // 小组件点击空白时段进来时，直接打开预填好时间的新建表单
    val editorSignal by MainActivity.openEditorSignal.collectAsState()
    LaunchedEffect(editorSignal) {
        editorSignal?.let {
            weekMode = false
            editor = it
            MainActivity.openEditorSignal.value = null
        }
    }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun page(delta: Int) {
        pageOffset = (pageOffset + delta).coerceIn(MIN_PAGE_OFFSET, MAX_PAGE_OFFSET)
    }

    /** 空白处双击：默认填入点击处所在"固定时段"内的空闲窗口 */
    fun onEmptyDoubleTap(day: LocalDate, minute: Int) {
        val m = minute.coerceIn(DAY_START, DAY_END - 1)
        var lo = DAY_START
        var hi = DAY_END
        for (i in 0 until SLOT_BOUNDS.size - 1) {
            if (m >= SLOT_BOUNDS[i] && m < SLOT_BOUNDS[i + 1]) {
                lo = SLOT_BOUNDS[i]; hi = SLOT_BOUNDS[i + 1]; break
            }
        }
        for (t in tasks) {
            if (!t.occursOn(day)) continue
            if (m >= t.startMin && m < t.endMin) { toast("这个时间已经有安排了"); return }
            if (t.endMin <= m) lo = maxOf(lo, t.endMin)
            if (t.startMin > m) hi = minOf(hi, t.startMin)
        }
        if (hi - lo < 15) { toast("这个时间已经有安排了"); return }
        editor = EditorRequest(date = day, presetStart = lo, presetEnd = hi)
    }

    /** 时间表内拖动色块：调整时间，必要时换天（单次任务） */
    fun onGridReschedule(task: Task, fromDay: LocalDate, toDay: LocalDate, requestedStart: Int) {
        if (done[task.id]?.contains(fromDay.toString()) == true) {
            toast("已完成的任务不能拖动，双击可恢复未完成")
            return
        }
        val dur = task.endMin - task.startMin
        val start = requestedStart.coerceIn(DAY_START, DAY_END - dur)
        val end = start + dur
        if (toDay != fromDay && task.repeat != REPEAT_ONCE) {
            if (start == task.startMin) { toast("重复任务不能换日期，可长按编辑"); return }
            TaskRepository.reschedule(task.id, null, start, end)
            toast("重复任务已整体调整为 ${fmtMin(start)}–${fmtMin(end)}")
            return
        }
        if (toDay == fromDay && start == task.startMin) return
        TaskRepository.reschedule(
            task.id,
            if (toDay != fromDay) toDay.toString() else null,
            start, end
        )
        toast("已调整到${dayLabel(toDay, today)} ${fmtMin(start)}–${fmtMin(end)}")
    }

    /** 未完成面板拖放：按落点确定日期与起止时间，只允许放进空闲时段 */
    fun resolvePanelDrop() {
        val dragState = panelDrag ?: return
        panelDrag = null
        val pos = dragState.pos
        val task = dragState.task
        val hit = columnBounds.entries.firstOrNull { it.value.contains(pos) }
        if (hit == null) { toast("拖到上方时间表的空白时段后松手"); return }
        val day = days[hit.key]
        if (day.isBefore(today)) { toast("只能安排到今天或以后"); return }
        val dur = task.endMin - task.startMin
        var newStart = DAY_START +
                (((pos.y - hit.value.top) / hit.value.height * DAY_TOTAL).toInt() / 15) * 15
        newStart = newStart.coerceIn(DAY_START, DAY_END - dur)
        val newEnd = newStart + dur
        val conflict = tasks.any {
            it.id != task.id && it.occursOn(day) && it.startMin < newEnd && it.endMin > newStart
        }
        if (conflict) { toast("该时段已被占用，请放到空白处"); return }
        TaskRepository.reschedule(task.id, day.toString(), newStart, newEnd)
        toast("「${task.name}」已安排到${dayLabel(day, today)} ${fmtMin(newStart)}–${fmtMin(newEnd)}")
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(FC.BgGradient))
    ) {
        BackgroundBlobs()

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 10.dp)
        ) {
            TopBar(
                weekMode = weekMode,
                currentWeek = currentWeek,
                semLabel = semLabel,
                onPrev = { page(-1) },
                onToday = { pageOffset = 0; weekOffset = 0; weekMode = false },
                onNext = { page(1) },
                onToggleWeek = { if (!weekMode) weekOffset = 0; weekMode = !weekMode },
                onCourse = { showCourseSheet = true },
                onUnfinished = { weekMode = false; showUnfinished = true },
            )
            Legend()
            Spacer(Modifier.height(6.dp))

            if (weekMode) {
                // 翻周动画：向后翻从右滑入，向前翻从左滑入（仿日视图）
                AnimatedContent(
                    targetState = weekOffset,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally(tween(280)) { it } + fadeIn(tween(280))) togetherWith
                                    (slideOutHorizontally(tween(280)) { -it } + fadeOut(tween(280)))
                        } else {
                            (slideInHorizontally(tween(280)) { -it } + fadeIn(tween(280))) togetherWith
                                    (slideOutHorizontally(tween(280)) { it } + fadeOut(tween(280)))
                        }
                    },
                    label = "weekFlip",
                ) { offset ->
                    // 周视图起点：昨天 + 周偏移；onJump 第 k 列相对今天天数 = offset*7 - 1 + k
                    val weekStart = today.minusDays(1).plusDays(offset * 7L)
                    WeekView(
                        startDay = weekStart,
                        today = today,
                        nowMinute = nowMinute,
                        tasks = tasks,
                        done = done,
                        onJump = { k ->
                            pageOffset = (offset * 7 - 1 + k).coerceIn(MIN_PAGE_OFFSET, MAX_PAGE_OFFSET)
                            weekMode = false
                        },
                        onWeekPage = { weekOffset = (weekOffset + it).coerceIn(-4, 8) },
                        onReschedule = ::onGridReschedule,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Hint("一周缩略图（可左右滑动翻周）· 点某天跳转 · 长按色块可拖动改期")
            } else {
                // 翻页动画：向后翻从右滑入，向前翻从左滑入
                AnimatedContent(
                    targetState = pageOffset,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally(tween(280)) { it } + fadeIn(tween(280))) togetherWith
                                    (slideOutHorizontally(tween(280)) { -it } + fadeOut(tween(280)))
                        } else {
                            (slideInHorizontally(tween(280)) { -it } + fadeIn(tween(280))) togetherWith
                                    (slideOutHorizontally(tween(280)) { it } + fadeOut(tween(280)))
                        }
                    },
                    label = "pageFlip",
                ) { offset ->
                    val pageDays = listOf(
                        today.plusDays(offset.toLong()),
                        today.plusDays(offset + 1L)
                    )
                    Column(Modifier.fillMaxSize()) {
                        DayHeaders(days = pageDays, today = today)
                        Spacer(Modifier.height(6.dp))
                        DayPager(
                            days = pageDays,
                            today = today,
                            tasks = tasks,
                            done = done,
                            nowMinute = nowMinute,
                            onPage = { page(it) },
                            onDetail = { t, d -> detail = t to d },
                            onToggle = { t, d ->
                                val nowDone = TaskRepository.toggleDone(t.id, d.toString())
                                toast(if (nowDone) "「${t.name}」已完成 ✓" else "「${t.name}」恢复未完成")
                            },
                            onEdit = { t -> editor = EditorRequest(task = t, date = today) },
                            onDelete = { t -> TaskRepository.delete(t.id); toast("已删除") },
                            onReschedule = ::onGridReschedule,
                            onEmptyDouble = ::onEmptyDoubleTap,
                            onColumnBounds = { index, rect -> columnBounds[index] = rect },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
                Hint("双击空白添加 · 单击看备注 · 双击完成 · 长按拖动调时间/换天 · 左右滑动翻天")
            }
        }

        // 悬浮新建按钮
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 34.dp)
                .size(56.dp)
                .glass(CircleShape, topAlpha = 0.68f, bottomAlpha = 0.38f)
                .clickable {
                    val defaultDate = if (pageOffset in -1..0) today else days[0]
                    editor = EditorRequest(date = defaultDate)
                },
            contentAlignment = Alignment.Center
        ) {
            Text("＋", fontSize = 26.sp, color = FC.Ink, fontWeight = FontWeight.Light)
        }

        // 未完成任务面板（非模态：上方时间表保持可见，可直接拖任务进去）
        if (showUnfinished && !weekMode) {
            UnfinishedPanel(
                items = remember(tasks, done, showUnfinished) { TaskRepository.unfinished() },
                today = today,
                dragInProgress = panelDrag != null,
                onMoveTo = { task, target ->
                    TaskRepository.moveTo(task.id, target.toString())
                    toast("「${task.name}」已移到${dayLabel(target, today)}")
                },
                onToggleDone = { task, day ->
                    TaskRepository.toggleDone(task.id, day.toString())
                    toast("「${task.name}」已完成 ✓")
                },
                onDismiss = { showUnfinished = false },
                onDragStart = { task, pos -> panelDrag = PanelDrag(task, pos) },
                onDragMove = { pos -> panelDrag = panelDrag?.copy(pos = pos) },
                onDragEnd = { resolvePanelDrop() },
                onDragCancel = { panelDrag = null },
            )
        }

        // 拖动跟随的悬浮标签
        panelDrag?.let { dragState ->
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            (dragState.pos.x - 50.dp.toPx()).roundToInt(),
                            (dragState.pos.y - 52.dp.toPx()).roundToInt()
                        )
                    }
                    .zIndex(100f)
                    .glass(RoundedCornerShape(10.dp), 0.92f, 0.8f)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                val dur = dragState.task.endMin - dragState.task.startMin
                val durText = buildString {
                    if (dur >= 60) append("${dur / 60}小时")
                    if (dur % 60 != 0) append("${dur % 60}分")
                }
                Text(
                    "${dragState.task.name} · $durText",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = FC.Ink,
                )
            }
        }
    }

    editor?.let { req ->
        TaskEditorSheet(
            request = req,
            onDismiss = { editor = null },
            onSave = { task ->
                val isNew = req.task == null
                TaskRepository.upsert(task)
                editor = null
                toast(if (isNew) "已添加任务" else "已保存修改")
            },
        )
    }

    if (showCourseSheet) {
        CourseSheet(
            semStart = semStart,
            semLabel = semLabel,
            currentWeek = currentWeek,
            onSetSemester = { d, label ->
                TaskRepository.setSemester(d, label)
                toast("学期已设置（自动对齐到周一）")
            },
            onSaveCourse = { name, entries ->
                val sem = TaskRepository.semesterStart.value
                if (sem == null) {
                    toast("请先选择开学日期")
                } else {
                    val base = System.currentTimeMillis()
                    val courseTasks = entries.mapIndexed { i, e ->
                        Task(
                            id = base + i,
                            name = name,
                            startMin = COURSE_PERIODS[e.periodIndex].second.first,
                            endMin = COURSE_PERIODS[e.periodIndex].second.second,
                            quadrant = 2, // 课程一律视作重要不紧急
                            repeat = REPEAT_COURSE,
                            weekdays = setOf(e.weekday),
                            date = null,
                            remindAtStart = true,
                            remindAhead = false,
                            note = "",
                            weeks = e.weeksSet(),
                            semStart = sem.toString(),
                        )
                    }
                    TaskRepository.upsertAll(courseTasks)
                    toast("已添加「$name」（${courseTasks.size} 个时间段）")
                }
            },
            onDismiss = { showCourseSheet = false },
        )
    }

    detail?.let { (t, d) ->
        DetailSheet(
            task = t,
            day = d,
            today = today,
            finished = done[t.id]?.contains(d.toString()) == true ||
                    t.autoCompleted(d, today, nowMinute),
            onDismiss = { detail = null },
            onEdit = { detail = null; editor = EditorRequest(task = t, date = d) },
            onSaveNote = { note ->
                TaskRepository.setNote(t.id, note)
                detail = null
                toast("备注已保存")
            },
        )
    }
}

/* ---------------- 应用入口：底部双板块 ---------------- */

@Composable
fun FangCunRoot() {
    // 每 30 秒刷新一次"现在"（两个板块共用）
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(30_000)
        }
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }

    // 通知/小组件唤起的信号 → 自动切到日程板块（由 DayBoard 消费具体动作）
    val unfSig by MainActivity.openUnfinishedSignal.collectAsState()
    val edSig by MainActivity.openEditorSignal.collectAsState()
    LaunchedEffect(unfSig, edSig) { if (unfSig || edSig != null) tab = 0 }

    Box(Modifier.fillMaxSize().background(Brush.linearGradient(FC.BgGradient))) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> DayBoard(now)
                    else -> CountdownBoard(now)
                }
            }
            BottomTabBar(tab = tab, onSelect = { tab = it })
        }
    }
}

@Composable
private fun BottomTabBar(tab: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp), 0.7f, 0.5f)
            .navigationBarsPadding()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabItem("📅", "日程", tab == 0) { onSelect(0) }
        TabItem("⏳", "倒计时", tab == 1) { onSelect(1) }
    }
}

@Composable
private fun TabItem(icon: String, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(icon, fontSize = 19.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            color = if (selected) FC.Accent else FC.InkSoft,
        )
    }
}

/* ---------------- 顶栏与装饰 ---------------- */

@Composable
private fun BackgroundBlobs() {
    Box(
        Modifier
            .offset((-120).dp, (-80).dp)
            .size(340.dp)
            .background(Brush.radialGradient(listOf(Color(0x66AAC4FF), Color(0x00AAC4FF))))
    )
    Box(
        Modifier
            .offset(220.dp, 300.dp)
            .size(300.dp)
            .background(Brush.radialGradient(listOf(Color(0x59FFC4CF), Color(0x00FFC4CF))))
    )
    Box(
        Modifier
            .offset(20.dp, 600.dp)
            .size(320.dp)
            .background(Brush.radialGradient(listOf(Color(0x59B8ECC8), Color(0x00B8ECC8))))
    )
}

@Composable
private fun TopBar(
    weekMode: Boolean,
    currentWeek: Int?,
    semLabel: String,
    onPrev: () -> Unit,
    onToday: () -> Unit,
    onNext: () -> Unit,
    onToggleWeek: () -> Unit,
    onCourse: () -> Unit,
    onUnfinished: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                "方寸",
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                color = FC.Ink,
                letterSpacing = 3.sp,
            )
            Text(
                if (currentWeek != null) "${semLabel}学期 · 第${currentWeek}周"
                else "方寸之间 · 从容不乱",
                fontSize = 9.sp,
                color = FC.InkSoft,
                letterSpacing = 2.sp,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CircleButton("‹", onPrev)
            CircleButton("今", onToday)
            CircleButton("›", onNext)
            CircleButton(if (weekMode) "日" else "周", onToggleWeek)
            CircleButton("课", onCourse)
            CircleButton("❗", onUnfinished)
        }
    }
}

@Composable
private fun CircleButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .glass(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = FC.Ink)
    }
}

@Composable
private fun Legend() {
    Row(
        Modifier.padding(top = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (q in 1..4) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(FC.quads[q]!!.dot, CircleShape)
                )
                Spacer(Modifier.size(3.dp))
                Text(FC.qNames[q]!!, fontSize = 9.5.sp, color = FC.InkSoft)
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text,
        fontSize = 9.sp,
        color = FC.InkSoft,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    )
}

@Composable
fun DayHeaders(days: List<LocalDate>, today: LocalDate) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 46.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        days.forEach { d ->
            val isToday = d == today
            Column(
                Modifier
                    .weight(1f)
                    .glass(RoundedCornerShape(14.dp))
                    .padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "${dayLabel(d, today)} ${d.monthValue}/${d.dayOfMonth}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isToday) FC.Danger else FC.Ink,
                )
                Text(
                    "星期${FC.WeekdayNames[d.dayOfWeek.value - 1]}",
                    fontSize = 9.5.sp,
                    color = FC.InkSoft,
                )
            }
        }
    }
}
