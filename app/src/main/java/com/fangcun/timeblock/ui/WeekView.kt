package com.fangcun.timeblock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.data.DAY_START
import com.fangcun.timeblock.data.DAY_TOTAL
import com.fangcun.timeblock.data.SLOT_BOUNDS
import com.fangcun.timeblock.data.Task
import com.fangcun.timeblock.data.fmtMinShort
import java.time.LocalDate
import kotlin.math.roundToInt

private val HEADER_HEIGHT = 40.dp

/**
 * 周缩略图（v2）：从昨天起共 7 天；左侧有时段刻度；
 * 色块内显示任务名——能放几个字显示几个字，超出直接裁掉（不打省略号）。
 */
@Composable
fun WeekView(
    startDay: LocalDate,
    today: LocalDate,
    nowMinute: Int,
    tasks: List<Task>,
    done: Map<Long, Set<String>>,
    onJump: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        // 左侧时段刻度（与各列的列体对齐：先空出表头高度）
        Column(Modifier.width(32.dp).fillMaxHeight()) {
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
                    .clickable { onJump(k) }
            ) {
                // 表头
                Column(
                    Modifier
                        .fillMaxWidth()
                        .height(HEADER_HEIGHT - 4.dp)
                        .glass(RoundedCornerShape(9.dp)),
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

                // 缩略时间轴
                val bodyShape = RoundedCornerShape(10.dp)
                BoxWithConstraints(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(bodyShape)
                        .background(Color(0x4DFFFFFF))
                        .border(1.dp, Color(0x80FFFFFF), bodyShape)
                ) {
                    val density = LocalDensity.current
                    val heightPx = constraints.maxHeight.toFloat()

                    // 时段分隔线（帮助对齐刻度）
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
                        val finished = done[t.id]?.contains(dayKey) == true ||
                                t.autoCompleted(day, today, nowMinute)
                        val q = FC.quads[t.quadrant] ?: FC.quads[1]!!
                        val topPx =
                            (t.startMin - DAY_START).toFloat() / DAY_TOTAL * heightPx
                        val hPx =
                            ((t.endMin - t.startMin).toFloat() / DAY_TOTAL * heightPx - with(density) { 2.dp.toPx() })
                                .coerceAtLeast(with(density) { 4.dp.toPx() })
                        Box(
                            Modifier
                                .offset { IntOffset(0, topPx.roundToInt()) }
                                .fillMaxWidth()
                                .padding(horizontal = 1.5.dp)
                                .height(with(density) { hPx.toDp() })
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.linearGradient(
                                        if (finished) FC.DoneGradient else q.gradient
                                    )
                                )
                                .border(0.5.dp, Color(0x8CFFFFFF), RoundedCornerShape(4.dp))
                        ) {
                            // 任务名：能显示几个字显示几个字，超出直接裁切、不打省略号
                            Text(
                                t.name,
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
            }
        }
    }
}
