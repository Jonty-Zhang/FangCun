package com.fangcun.timeblock.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.data.DAY_END
import com.fangcun.timeblock.data.DAY_START
import com.fangcun.timeblock.data.REPEAT_DAILY
import com.fangcun.timeblock.data.REPEAT_ONCE
import com.fangcun.timeblock.data.REPEAT_WEEKLY
import com.fangcun.timeblock.data.Task
import com.fangcun.timeblock.data.fmtMin
import java.time.LocalDate

private val SheetColor = Color(0xF5FFFFFF)

/* =============== 新建 / 编辑任务 =============== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorSheet(
    request: EditorRequest,
    onDismiss: () -> Unit,
    onSave: (Task) -> Unit,
) {
    val context = LocalContext.current
    val initial = request.task

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var date by remember {
        mutableStateOf(initial?.date?.let(LocalDate::parse) ?: request.date)
    }
    var startMin by remember {
        mutableIntStateOf(request.presetStart ?: initial?.startMin ?: (19 * 60))
    }
    var endMin by remember {
        mutableIntStateOf(request.presetEnd ?: initial?.endMin ?: (20 * 60))
    }
    var quadrant by remember { mutableIntStateOf(initial?.quadrant ?: 1) }
    var repeat by remember { mutableStateOf(initial?.repeat ?: REPEAT_ONCE) }
    var weekdays by remember { mutableStateOf(initial?.weekdays ?: emptySet()) }
    var remind by remember { mutableStateOf(initial?.remind ?: true) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColor,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            Text(
                if (initial == null) "新建任务" else "编辑任务",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = FC.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            FieldLabel("任务名称")
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 20) name = it },
                placeholder = { Text("例如：高数作业", fontSize = 13.sp, color = FC.InkSoft) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(11.dp))

            if (repeat == REPEAT_ONCE) {
                FieldLabel("日期")
                Box(
                    Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(12.dp), 0.5f, 0.35f)
                        .clickable { showDatePicker = true }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "${date.monthValue}月${date.dayOfMonth}日 星期${FC.WeekdayNames[date.dayOfWeek.value - 1]}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FC.Ink,
                    )
                }
                Spacer(Modifier.height(11.dp))
            }

            FieldLabel("时间（15 分钟为单位）")
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeDropdownField(startMin, Modifier.weight(1f)) { startMin = it }
                Text("  →  ", fontSize = 12.sp, color = FC.InkSoft)
                TimeDropdownField(endMin, Modifier.weight(1f)) { endMin = it }
            }
            Spacer(Modifier.height(11.dp))

            FieldLabel("优先级（四象限）")
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    QuadrantButton(1, quadrant == 1, Modifier.weight(1f)) { quadrant = 1 }
                    QuadrantButton(2, quadrant == 2, Modifier.weight(1f)) { quadrant = 2 }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    QuadrantButton(3, quadrant == 3, Modifier.weight(1f)) { quadrant = 3 }
                    QuadrantButton(4, quadrant == 4, Modifier.weight(1f)) { quadrant = 4 }
                }
            }
            Spacer(Modifier.height(11.dp))

            FieldLabel("重复")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SegPill("单次", repeat == REPEAT_ONCE, Modifier.weight(1f)) { repeat = REPEAT_ONCE }
                SegPill("每天", repeat == REPEAT_DAILY, Modifier.weight(1f)) { repeat = REPEAT_DAILY }
                SegPill("每周", repeat == REPEAT_WEEKLY, Modifier.weight(1f)) { repeat = REPEAT_WEEKLY }
            }
            if (repeat == REPEAT_WEEKLY) {
                Spacer(Modifier.height(7.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (wd in 1..7) {
                        val selected = wd in weekdays
                        Box(
                            Modifier
                                .size(34.dp)
                                .then(
                                    if (selected) Modifier.background(
                                        Brush.linearGradient(listOf(FC.Accent, FC.Accent2)),
                                        CircleShape
                                    ) else Modifier.glass(CircleShape, 0.45f, 0.3f)
                                )
                                .clickable {
                                    weekdays =
                                        if (selected) weekdays - wd else weekdays + wd
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                FC.WeekdayNames[wd - 1],
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else FC.InkSoft,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(11.dp))

            FieldLabel("备注（可选）")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = {
                    Text("比如：教材页码、地点、注意事项…", fontSize = 12.5.sp, color = FC.InkSoft)
                },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(11.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("开始前 15 分钟提醒", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = FC.InkSoft)
                Switch(
                    checked = remind,
                    onCheckedChange = { remind = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759)),
                )
            }
            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                SheetButton("取消", false, Modifier.weight(1f)) { onDismiss() }
                SheetButton("保存", true, Modifier.weight(1f)) {
                    when {
                        name.isBlank() -> toast("请输入任务名称")
                        endMin <= startMin -> toast("结束时间要晚于开始时间")
                        repeat == REPEAT_WEEKLY && weekdays.isEmpty() -> toast("每周重复请至少选一天")
                        else -> onSave(
                            Task(
                                id = initial?.id ?: System.currentTimeMillis(),
                                name = name.trim(),
                                startMin = startMin,
                                endMin = endMin,
                                quadrant = quadrant,
                                repeat = repeat,
                                weekdays = if (repeat == REPEAT_WEEKLY) weekdays else emptySet(),
                                date = if (repeat == REPEAT_ONCE) date.toString() else null,
                                remind = remind,
                                note = note.trim(),
                            )
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.toEpochDay() * 86_400_000L
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        date = LocalDate.ofEpochDay(it / 86_400_000L)
                    }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/* =============== 任务详情 / 备注 =============== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(
    task: Task,
    day: LocalDate,
    today: LocalDate,
    finished: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onSaveNote: (String) -> Unit,
) {
    var note by remember(task.id) { mutableStateOf(task.note) }
    val q = FC.quads[task.quadrant] ?: FC.quads[1]!!

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColor,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(9.dp).background(q.dot, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(
                    task.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = FC.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (finished) {
                    Spacer(Modifier.width(4.dp))
                    Text("✓ 已完成", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E9E57))
                }
            }
            Spacer(Modifier.height(4.dp))

            val repeatText = when (task.repeat) {
                REPEAT_DAILY -> "每天重复"
                REPEAT_WEEKLY -> "每周" + task.weekdays.sorted()
                    .joinToString("、") { FC.WeekdayNames[it - 1] }
                else -> dayLabel(day, today)
            }
            Text(
                "${fmtMin(task.startMin)}–${fmtMin(task.endMin)} · ${FC.qNames[task.quadrant]} · $repeatText" +
                        if (task.remind) " · 提前15分钟提醒" else "",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = FC.InkSoft,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            FieldLabel("备注")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("点这里添加备注…", fontSize = 12.5.sp, color = FC.InkSoft) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                SheetButton("关闭", false, Modifier.weight(1f)) { onDismiss() }
                SheetButton("编辑任务", false, Modifier.weight(1f)) { onEdit() }
                SheetButton("保存备注", true, Modifier.weight(1f)) { onSaveNote(note.trim()) }
            }
        }
    }
}

/* =============== 未完成任务 =============== */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnfinishedSheet(
    items: List<Pair<Task, LocalDate>>,
    today: LocalDate,
    onDismiss: () -> Unit,
    onMoveTo: (Task, LocalDate) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColor,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            Text(
                "未完成任务",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = FC.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            if (items.isEmpty()) {
                Text(
                    "没有未完成的任务，干得漂亮 🎉",
                    fontSize = 12.sp,
                    color = FC.InkSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                )
            } else {
                items.forEachIndexed { index, (task, day) ->
                    if (index > 0) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(FC.Hairline)
                        )
                    }
                    val q = FC.quads[task.quadrant] ?: FC.quads[1]!!
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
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
                                "${dayLabel(day, today)} ${fmtMin(task.startMin)}–${fmtMin(task.endMin)}",
                                fontSize = 9.5.sp,
                                color = FC.InkSoft,
                            )
                        }
                        if (task.repeat == REPEAT_ONCE) {
                            if (day != today) {
                                MoveChip("移到今天") { onMoveTo(task, today) }
                            }
                            MoveChip("移到明天") { onMoveTo(task, today.plusDays(1)) }
                        } else {
                            Text("重复任务", fontSize = 9.5.sp, color = FC.InkSoft)
                        }
                    }
                }
            }

            Text(
                "提示：也可以在时间表里长按色块，直接拖到另一天",
                fontSize = 9.5.sp,
                color = FC.InkSoft,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Spacer(Modifier.height(14.dp))
            SheetButton("知道了", true, Modifier.fillMaxWidth()) { onDismiss() }
        }
    }
}

/* =============== 小组件 =============== */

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

@Composable
private fun FieldLabel(text: String) {
    Text(
        text,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = FC.InkSoft,
        modifier = Modifier.padding(bottom = 5.dp),
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color(0xFF8AA8FF),
    unfocusedBorderColor = Color(0xE6FFFFFF),
    focusedContainerColor = Color(0xCCFFFFFF),
    unfocusedContainerColor = Color(0x8CFFFFFF),
    focusedTextColor = FC.Ink,
    unfocusedTextColor = FC.Ink,
)

@Composable
private fun TimeDropdownField(value: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Box(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(11.dp), 0.5f, 0.35f)
                .clickable { open = true }
                .padding(vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(fmtMin(value), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = FC.Ink)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            for (m in DAY_START..DAY_END step 15) {
                DropdownMenuItem(
                    text = { Text(fmtMin(m), fontSize = 13.sp) },
                    onClick = { onChange(m); open = false },
                )
            }
        }
    }
}

@Composable
private fun QuadrantButton(q: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val style = FC.quads[q]!!
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .height(38.dp)
            .background(Brush.linearGradient(style.gradient), shape)
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) Color(0x8C3C466E) else Color(0x66FFFFFF),
                shape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).background(style.dot, CircleShape))
            Spacer(Modifier.width(6.dp))
            Text(
                FC.qNames[q]!!,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = style.text,
            )
        }
    }
}

@Composable
private fun SegPill(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier
            .then(
                if (selected) Modifier.background(
                    Brush.linearGradient(listOf(FC.Accent, FC.Accent2)), shape
                ) else Modifier.glass(shape, 0.45f, 0.3f)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else FC.InkSoft,
        )
    }
}

@Composable
private fun SheetButton(label: String, primary: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier
            .then(
                if (primary) Modifier.background(
                    Brush.linearGradient(listOf(FC.Accent, FC.Accent2)), shape
                ) else Modifier.glass(shape, 0.55f, 0.4f)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (primary) Color.White else FC.InkSoft,
        )
    }
}
