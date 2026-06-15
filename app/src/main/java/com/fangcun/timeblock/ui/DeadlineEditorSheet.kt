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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.data.Deadline
import com.fangcun.timeblock.data.fmtMin
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeadlineEditorSheet(
    existing: Deadline?,
    semStart: LocalDate?,
    onDismiss: () -> Unit,
    onSave: (Deadline) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val context = LocalContext.current
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var date by remember {
        mutableStateOf(
            existing?.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: semStart?.plusWeeks(15) ?: LocalDate.now().plusDays(7)
        )
    }
    var hasTime by remember { mutableStateOf(existing?.timeMin != null) }
    var timeMin by remember { mutableIntStateOf(existing?.timeMin ?: (18 * 60)) }
    var colorIndex by remember { mutableIntStateOf(existing?.colorIndex ?: 1) }
    var remindDays by remember { mutableIntStateOf(existing?.remindDaysBefore ?: 3) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    DragDismissSheet(onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            Text(
                if (existing == null) "新建倒计时" else "编辑倒计时",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = FC.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            FieldLabel("名称")
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 20) name = it },
                placeholder = { Text("例如：期末考试", fontSize = 13.sp, color = FC.InkSoft) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(11.dp))

            FieldLabel("目标日期")
            Box(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(12.dp), 0.5f, 0.35f)
                    .clickable { showDatePicker = true }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${date.year}年${date.monthValue}月${date.dayOfMonth}日 星期${FC.WeekdayNames[date.dayOfWeek.value - 1]}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FC.Ink,
                )
            }
            if (semStart != null) {
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .glass(RoundedCornerShape(10.dp), 0.45f, 0.3f)
                        .clickable { date = semStart.plusWeeks(15) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text("填入第 16 周末（约期末）", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = FC.Accent)
                }
            }
            Spacer(Modifier.height(11.dp))

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("指定具体时间", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = FC.InkSoft)
                Switch(
                    checked = hasTime,
                    onCheckedChange = { hasTime = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF34C759)),
                )
            }
            if (hasTime) {
                Spacer(Modifier.height(6.dp))
                TimeField(timeMin) { timeMin = it }
            }
            Spacer(Modifier.height(11.dp))

            FieldLabel("颜色")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (c in 1..4) {
                    val style = FC.quads[c]!!
                    Box(
                        Modifier
                            .weight(1f)
                            .height(34.dp)
                            .background(Brush.linearGradient(style.gradient), RoundedCornerShape(11.dp))
                            .border(
                                if (colorIndex == c) 2.dp else 1.dp,
                                if (colorIndex == c) Color(0x8C3C466E) else Color(0x66FFFFFF),
                                RoundedCornerShape(11.dp),
                            )
                            .clickable { colorIndex = c },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(10.dp).background(style.dot, CircleShape))
                    }
                }
            }
            Spacer(Modifier.height(11.dp))

            FieldLabel("临近提醒")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RemindPill("不提醒", remindDays == 0, Modifier.weight(1f)) { remindDays = 0 }
                RemindPill("提前1天", remindDays == 1, Modifier.weight(1f)) { remindDays = 1 }
                RemindPill("提前3天", remindDays == 3, Modifier.weight(1f)) { remindDays = 3 }
                RemindPill("提前7天", remindDays == 7, Modifier.weight(1f)) { remindDays = 7 }
            }
            Spacer(Modifier.height(11.dp))

            FieldLabel("备注（可选）")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("地点、范围、注意事项…", fontSize = 12.5.sp, color = FC.InkSoft) },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                SheetButton("取消", false, Modifier.weight(1f)) { onDismiss() }
                if (existing != null) {
                    SheetButton("删除", false, Modifier.weight(1f)) { onDelete(existing.id) }
                }
                SheetButton("保存", true, Modifier.weight(1f)) {
                    if (name.isBlank()) { toast("请输入名称"); return@SheetButton }
                    onSave(
                        Deadline(
                            id = existing?.id ?: System.currentTimeMillis(),
                            name = name.trim(),
                            date = date.toString(),
                            timeMin = if (hasTime) timeMin else null,
                            colorIndex = colorIndex,
                            note = note.trim(),
                            remindDaysBefore = remindDays,
                            done = existing?.done ?: false,
                        )
                    )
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
                    pickerState.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / 86_400_000L) }
                    showDatePicker = false
                }) { Text("确定") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("取消") } },
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun TimeField(value: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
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
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            for (m in 0..(23 * 60 + 45) step 15) {
                DropdownMenuItem(text = { Text(fmtMin(m), fontSize = 13.sp) }, onClick = { onChange(m); open = false })
            }
        }
    }
}

@Composable
private fun RemindPill(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier
            .then(
                if (selected) Modifier.background(Brush.linearGradient(listOf(FC.Accent, FC.Accent2)), shape)
                else Modifier.glass(shape, 0.45f, 0.3f)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Color.White else FC.InkSoft)
    }
}
