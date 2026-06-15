package com.fangcun.timeblock.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.data.CountdownItem
import com.fangcun.timeblock.data.TaskRepository
import com.fangcun.timeblock.data.fmtMin
import java.time.LocalDateTime

@Composable
fun CountdownBoard(now: LocalDateTime) {
    val context = LocalContext.current
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    val tasks by TaskRepository.tasks.collectAsState()
    val deadlines by TaskRepository.deadlines.collectAsState()
    val done by TaskRepository.done.collectAsState()
    val today = now.toLocalDate()

    val items = remember(tasks, deadlines, done, today) {
        TaskRepository.countdownItems().sortedBy { it.sortKey(today) }
    }

    var editorReq by remember { mutableStateOf<DeadlineEditReq?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 12.dp)
    ) {
        // 标题栏
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text("倒计时", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = FC.Ink, letterSpacing = 3.sp)
                Text("离目标还有多少天", fontSize = 9.sp, color = FC.InkSoft, letterSpacing = 2.sp)
            }
            Box(
                Modifier
                    .glass(RoundedCornerShape(14.dp), 0.6f, 0.42f)
                    .clickable { editorReq = DeadlineEditReq(null) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text("＋ 新建", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = FC.Ink)
            }
        }

        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "还没有倒计时\n点右上角「＋ 新建」，或在任务里勾「加入倒计时」",
                    fontSize = 12.5.sp,
                    color = FC.InkSoft,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp,
                )
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Spacer(Modifier.height(2.dp))
                items.forEach { item ->
                    CountdownCard(
                        item = item,
                        now = now,
                        onTap = {
                            if (item.deadlineId != null) {
                                editorReq = DeadlineEditReq(
                                    deadlines.find { it.id == item.deadlineId }
                                )
                            } else {
                                toast("这条来自任务，请到「日程」板块编辑")
                            }
                        },
                        onDoubleTap = {
                            if (item.fromTaskId != null) {
                                val nowDone = TaskRepository.toggleDone(
                                    item.fromTaskId, item.targetDate.toString()
                                )
                                toast(if (nowDone) "「${item.name}」已完成 ✓" else "「${item.name}」恢复未完成")
                            } else if (item.deadlineId != null) {
                                val nowDone = TaskRepository.toggleDeadlineDone(item.deadlineId)
                                toast(if (nowDone) "「${item.name}」已完成 ✓" else "「${item.name}」恢复未完成")
                            }
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    editorReq?.let { req ->
        DeadlineEditorSheet(
            existing = req.deadline,
            semStart = TaskRepository.semesterStart.collectAsState().value,
            onDismiss = { editorReq = null },
            onSave = { d -> TaskRepository.upsertDeadline(d); editorReq = null; toast("已保存") },
            onDelete = { id -> TaskRepository.deleteDeadline(id); editorReq = null; toast("已删除") },
        )
    }
}

data class DeadlineEditReq(val deadline: com.fangcun.timeblock.data.Deadline?)

@Composable
private fun CountdownCard(
    item: CountdownItem,
    now: LocalDateTime,
    onTap: () -> Unit,
    onDoubleTap: () -> Unit,
) {
    val today = now.toLocalDate()
    val days = item.daysLeft(today)
    val q = FC.quads[item.colorIndex] ?: FC.quads[1]!!

    // 紧迫度配色：已完成灰、过期红、≤3 警示红、≤7 暖红、其余用象限色点
    val stripe: Color = when {
        item.done -> Color(0xFFAAB0BC)
        days < 0 -> Color(0xFFE0475A)
        days <= 3 -> Color(0xFFFF5A66)
        days <= 7 -> Color(0xFFFF8A4D)
        else -> q.dot
    }

    val bigText: String
    val unitText: String
    when {
        item.done -> { bigText = "✓"; unitText = "已完成" }
        days < 0 -> { bigText = "${-days}"; unitText = "天前" }
        days == 0L -> {
            val h = item.hoursLeftWithin1Day(now)
            bigText = if (h != null) "$h" else "0"
            unitText = if (h != null) "小时" else "今天"
        }
        else -> { bigText = "$days"; unitText = "天后" }
    }

    val dateText = "${item.targetDate.monthValue}月${item.targetDate.dayOfMonth}日 " +
            "星期${FC.WeekdayNames[item.targetDate.dayOfWeek.value - 1]}" +
            (item.targetMin?.let { " ${fmtMin(it)}" } ?: "")

    Box(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(16.dp), if (item.done) 0.4f else 0.6f, 0.34f)
            .pointerInputTaps(onTap, onDoubleTap)
            .padding(start = 0.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 左侧紧迫度色条
            Box(
                Modifier
                    .padding(vertical = 12.dp)
                    .padding(start = 10.dp)
                    .width(5.dp)
                    .height(46.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(stripe)
            )
            // 大号天数
            Column(
                Modifier.width(74.dp).padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    bigText,
                    fontSize = if (bigText.length >= 3) 26.sp else 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (item.done) FC.DoneText else stripe,
                )
                Text(unitText, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = FC.InkSoft)
            }
            // 名称 + 日期
            Column(Modifier.weight(1f).padding(end = 14.dp, top = 12.dp, bottom = 12.dp)) {
                Text(
                    item.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.done) FC.DoneText else FC.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(dateText, fontSize = 11.sp, color = FC.InkSoft)
                if (item.note.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.note,
                        fontSize = 10.sp,
                        color = FC.InkSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.fromTaskId != null) {
                    Spacer(Modifier.height(3.dp))
                    Text("来自任务", fontSize = 8.5.sp, color = FC.InkSoft)
                }
            }
        }
    }
}

private fun Modifier.pointerInputTaps(onTap: () -> Unit, onDoubleTap: () -> Unit): Modifier =
    this.pointerInput(Unit) {
        detectTapGestures(onTap = { onTap() }, onDoubleTap = { onDoubleTap() })
    }
