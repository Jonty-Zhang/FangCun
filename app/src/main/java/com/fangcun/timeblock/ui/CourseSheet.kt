package com.fangcun.timeblock.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.data.COURSE_PERIODS
import com.fangcun.timeblock.data.SEMESTER_WEEKS
import com.fangcun.timeblock.data.fmtMin
import java.time.LocalDate
import kotlin.math.roundToInt

/** 一门课的一个上课时间段 */
data class CourseEntry(
    val weekday: Int,       // 1=周一 .. 7=周日
    val periodIndex: Int,   // COURSE_PERIODS 下标
    val weekMode: Int,      // 0=每周 1=单周 2=双周
    val weekFrom: Int,
    val weekTo: Int,
) {
    fun weeksSet(): Set<Int> = (weekFrom..weekTo).filter {
        when (weekMode) {
            1 -> it % 2 == 1
            2 -> it % 2 == 0
            else -> true
        }
    }.toSet()

    fun describe(): String {
        val (label, time) = COURSE_PERIODS[periodIndex]
        val mode = when (weekMode) { 1 -> "单周 "; 2 -> "双周 "; else -> "" }
        val range = if (weekFrom == 1 && weekTo == SEMESTER_WEEKS) "" else " 第${weekFrom}-${weekTo}周"
        return "周${FC.WeekdayNames[weekday - 1]} $label ${fmtMin(time.first)}-${fmtMin(time.second)} $mode$range".trim()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseSheet(
    semStart: LocalDate?,
    semLabel: String,
    currentWeek: Int?,
    onSetSemester: (LocalDate, String) -> Unit,
    onSaveCourse: (String, List<CourseEntry>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    var name by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf(listOf<CourseEntry>()) }

    // 当前正在编辑的时间段
    var weekday by remember { mutableIntStateOf(1) }
    var periodIndex by remember { mutableIntStateOf(0) }
    var weekMode by remember { mutableIntStateOf(0) }
    var weekFrom by remember { mutableIntStateOf(1) }
    var weekTo by remember { mutableIntStateOf(SEMESTER_WEEKS) }
    var showDatePicker by remember { mutableStateOf(false) }

    fun currentEntry() = CourseEntry(weekday, periodIndex, weekMode, weekFrom, weekTo)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xF5FFFFFF),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            Text(
                "导入课表",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = FC.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))

            /* ---------- 学期设置 ---------- */
            FieldLabel("学期（每学期 ${SEMESTER_WEEKS} 周）")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillBtn("春季学期", semLabel == "春季", Modifier.weight(1f)) {
                    semStart?.let { onSetSemester(it, "春季") }
                        ?: toast("先在下面选开学日期")
                }
                PillBtn("秋季学期", semLabel == "秋季", Modifier.weight(1f)) {
                    semStart?.let { onSetSemester(it, "秋季") }
                        ?: toast("先在下面选开学日期")
                }
            }
            Spacer(Modifier.height(7.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(12.dp), 0.5f, 0.35f)
                    .clickable { showDatePicker = true }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (semStart == null) "点击选择开学第一周的日期（任选其一天）"
                    else "第一周周一：${semStart.monthValue}月${semStart.dayOfMonth}日" +
                            (currentWeek?.let { " · 本周是第${it}周" } ?: ""),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (semStart == null) FC.InkSoft else FC.Ink,
                )
            }
            Spacer(Modifier.height(14.dp))

            /* ---------- 课程录入 ---------- */
            FieldLabel("课程名称")
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 20) name = it },
                placeholder = { Text("例如：高等数学", fontSize = 13.sp, color = FC.InkSoft) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(11.dp))

            // 已添加的时间段
            if (entries.isNotEmpty()) {
                FieldLabel("已添加的时间段")
                entries.forEachIndexed { index, e ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp)
                            .glass(RoundedCornerShape(10.dp), 0.5f, 0.35f)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            e.describe(),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FC.Ink,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "✕",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = FC.Danger,
                            modifier = Modifier
                                .clickable {
                                    entries = entries.filterIndexed { i, _ -> i != index }
                                }
                                .padding(4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            FieldLabel("上课时间（星期 + 节数）")
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                for (wd in 1..7) {
                    val selected = wd == weekday
                    Box(
                        Modifier
                            .size(34.dp)
                            .then(
                                if (selected) Modifier.background(
                                    Brush.linearGradient(listOf(FC.Accent, FC.Accent2)),
                                    CircleShape
                                ) else Modifier.glass(CircleShape, 0.45f, 0.3f)
                            )
                            .clickable { weekday = wd },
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
            Spacer(Modifier.height(7.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (rowStart in 0 until COURSE_PERIODS.size step 3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (i in rowStart until minOf(rowStart + 3, COURSE_PERIODS.size)) {
                            val (label, time) = COURSE_PERIODS[i]
                            PillBtn(
                                "$label\n${fmtMin(time.first)}-${fmtMin(time.second)}",
                                periodIndex == i,
                                Modifier.weight(1f),
                                small = true,
                            ) { periodIndex = i }
                        }
                    }
                }
            }
            Spacer(Modifier.height(11.dp))

            FieldLabel("周次")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillBtn("每周", weekMode == 0, Modifier.weight(1f)) { weekMode = 0 }
                PillBtn("单周", weekMode == 1, Modifier.weight(1f)) { weekMode = 1 }
                PillBtn("双周", weekMode == 2, Modifier.weight(1f)) { weekMode = 2 }
            }
            RangeSlider(
                value = weekFrom.toFloat()..weekTo.toFloat(),
                onValueChange = { r ->
                    weekFrom = r.start.roundToInt().coerceIn(1, SEMESTER_WEEKS)
                    weekTo = r.endInclusive.roundToInt().coerceIn(1, SEMESTER_WEEKS)
                    if (weekTo < weekFrom) weekTo = weekFrom
                },
                valueRange = 1f..SEMESTER_WEEKS.toFloat(),
                steps = SEMESTER_WEEKS - 2,
                colors = SliderDefaults.colors(
                    activeTrackColor = FC.Accent,
                    inactiveTrackColor = Color(0x33505A82),
                    thumbColor = Color.White,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            )
            Text(
                "第 $weekFrom - $weekTo 周" + when (weekMode) {
                    1 -> "（单周）"; 2 -> "（双周）"; else -> ""
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = FC.Accent,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            SheetButton("＋ 再加一个时间段（一周多次课时用）", false, Modifier.fillMaxWidth()) {
                if (currentEntry().weeksSet().isEmpty()) {
                    toast("这个周次组合下没有任何上课周")
                } else {
                    entries = entries + currentEntry()
                    toast("已添加，继续选下一个时间段")
                }
            }
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                SheetButton("完成", false, Modifier.weight(1f)) { onDismiss() }
                SheetButton("保存这门课", true, Modifier.weight(1f)) {
                    val all = entries + currentEntry()
                    when {
                        semStart == null -> toast("请先选择开学第一周的日期")
                        name.isBlank() -> toast("请输入课程名称")
                        all.all { it.weeksSet().isEmpty() } -> toast("请检查周次设置")
                        else -> {
                            onSaveCourse(name.trim(), all.filter { it.weeksSet().isNotEmpty() })
                            name = ""
                            entries = listOf()
                        }
                    }
                }
            }
            Text(
                "保存后表单会清空，可以继续录入下一门课",
                fontSize = 9.5.sp,
                color = FC.InkSoft,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (semStart ?: LocalDate.now()).toEpochDay() * 86_400_000L
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        onSetSemester(LocalDate.ofEpochDay(it / 86_400_000L), semLabel)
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

@Composable
private fun PillBtn(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier
            .then(
                if (selected) Modifier.background(
                    Brush.linearGradient(listOf(FC.Accent, FC.Accent2)), shape
                ) else Modifier.glass(shape, 0.45f, 0.3f)
            )
            .clickable(onClick = onClick)
            .padding(vertical = if (small) 6.dp else 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = if (small) 10.sp else 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else FC.InkSoft,
            textAlign = TextAlign.Center,
            lineHeight = if (small) 12.sp else 14.sp,
        )
    }
}
