package com.fangcun.timeblock.ui

import android.widget.Toast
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.MainActivity
import com.fangcun.timeblock.data.DAY_END
import com.fangcun.timeblock.data.DAY_START
import com.fangcun.timeblock.data.REPEAT_ONCE
import com.fangcun.timeblock.data.Task
import com.fangcun.timeblock.data.TaskRepository
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

const val MIN_PAGE_OFFSET = -2
const val MAX_PAGE_OFFSET = 14

/** 新建/编辑请求：task 为空表示新建 */
data class EditorRequest(
    val task: Task? = null,
    val date: LocalDate,
    val presetStart: Int? = null,
    val presetEnd: Int? = null,
)

fun dayLabel(d: LocalDate, today: LocalDate): String =
    when (ChronoUnit.DAYS.between(today, d)) {
        -2L -> "前天"; -1L -> "昨天"; 0L -> "今天"; 1L -> "明天"; 2L -> "后天"
        else -> "${d.monthValue}月${d.dayOfMonth}日"
    }

@Composable
fun FangCunRoot() {
    val context = LocalContext.current
    val tasks by TaskRepository.tasks.collectAsState()
    val done by TaskRepository.done.collectAsState()

    var pageOffset by remember { mutableIntStateOf(0) }
    var weekMode by remember { mutableStateOf(false) }

    // 每 30 秒刷新一次"现在"（驱动当前时间线、跨天刷新）
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(30_000)
        }
    }
    val today = now.toLocalDate()
    val nowMinute = now.hour * 60 + now.minute
    val days = listOf(
        today.plusDays(pageOffset.toLong()),
        today.plusDays(pageOffset + 1L)
    )

    var editor by remember { mutableStateOf<EditorRequest?>(null) }
    var detail by remember { mutableStateOf<Pair<Task, LocalDate>?>(null) }
    var showUnfinished by remember { mutableStateOf(false) }

    // 22:00 通知点进来时自动打开未完成面板
    val unfSignal by MainActivity.openUnfinishedSignal.collectAsState()
    LaunchedEffect(unfSignal) {
        if (unfSignal) {
            showUnfinished = true
            MainActivity.openUnfinishedSignal.value = false
        }
    }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    fun page(delta: Int) {
        pageOffset = (pageOffset + delta).coerceIn(MIN_PAGE_OFFSET, MAX_PAGE_OFFSET)
    }

    /** 空白处双击：找出点击位置所在的空闲时段 */
    fun onEmptyDoubleTap(day: LocalDate, minute: Int) {
        val m = (minute / 15 * 15).coerceIn(DAY_START, DAY_END - 15)
        val intervals = tasks.filter { it.occursOn(day) }
            .map { it.startMin to it.endMin }
            .sortedBy { it.first }
        // 合并重叠区间
        val merged = mutableListOf<IntArray>()
        for ((s, e) in intervals) {
            val last = merged.lastOrNull()
            if (last != null && s <= last[1]) last[1] = maxOf(last[1], e)
            else merged.add(intArrayOf(s, e))
        }
        var lo = DAY_START
        var hi = DAY_END
        for (iv in merged) {
            if (m >= iv[0] && m < iv[1]) { toast("这个时间已经有安排了"); return }
            if (iv[1] <= m) lo = maxOf(lo, iv[1])
            if (iv[0] > m) { hi = iv[0]; break }
        }
        if (hi - lo < 15) { toast("这个时间已经有安排了"); return }
        editor = EditorRequest(date = day, presetStart = lo, presetEnd = hi)
    }

    fun onMoveTask(task: Task, target: LocalDate) {
        if (task.repeat != REPEAT_ONCE) {
            toast("重复任务不能拖动，可长按编辑")
            return
        }
        TaskRepository.moveTo(task.id, target.toString())
        toast("「${task.name}」已移到${dayLabel(target, today)}")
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
                .systemBarsPadding()
                .padding(horizontal = 10.dp)
        ) {
            TopBar(
                weekMode = weekMode,
                onPrev = { page(-1) },
                onToday = { pageOffset = 0; weekMode = false },
                onNext = { page(1) },
                onToggleWeek = { weekMode = !weekMode },
                onUnfinished = { showUnfinished = true },
            )
            Legend()
            Spacer(Modifier.height(6.dp))

            if (weekMode) {
                WeekView(
                    today = today,
                    tasks = tasks,
                    done = done,
                    onJump = { k ->
                        pageOffset = k.coerceIn(MIN_PAGE_OFFSET, MAX_PAGE_OFFSET)
                        weekMode = false
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                Hint("一周任务缩略图 · 点击某天可跳转到该天")
            } else {
                DayHeaders(days = days, today = today)
                Spacer(Modifier.height(6.dp))
                DayPager(
                    days = days,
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
                    onMove = ::onMoveTask,
                    onEmptyDouble = ::onEmptyDoubleTap,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                Hint("双击空白处快速添加 · 单击看备注 · 双击完成 · 长按拖动或编辑 · 左右滑动翻天")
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

    detail?.let { (t, d) ->
        DetailSheet(
            task = t,
            day = d,
            today = today,
            finished = done[t.id]?.contains(d.toString()) == true,
            onDismiss = { detail = null },
            onEdit = { detail = null; editor = EditorRequest(task = t, date = d) },
            onSaveNote = { note ->
                TaskRepository.setNote(t.id, note)
                detail = null
                toast("备注已保存")
            },
        )
    }

    if (showUnfinished) {
        val items = remember(tasks, done, showUnfinished) { TaskRepository.unfinished() }
        UnfinishedSheet(
            items = items,
            today = today,
            onDismiss = { showUnfinished = false },
            onMoveTo = { task, target -> onMoveTask(task, target) },
        )
    }
}

/* ---------------- 顶栏与装饰 ---------------- */

@Composable
private fun BackgroundBlobs() {
    // 弥散光斑：径向渐变圆，低版本系统无需 blur 也柔和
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
    onPrev: () -> Unit,
    onToday: () -> Unit,
    onNext: () -> Unit,
    onToggleWeek: () -> Unit,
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
                "方寸之间 · 从容不乱",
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
