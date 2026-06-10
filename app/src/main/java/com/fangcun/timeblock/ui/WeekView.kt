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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.data.DAY_START
import com.fangcun.timeblock.data.DAY_TOTAL
import com.fangcun.timeblock.data.Task
import java.time.LocalDate
import kotlin.math.roundToInt

/** 周缩略图：今起 7 天，只显示色块不显示文字，点击某天跳转 */
@Composable
fun WeekView(
    today: LocalDate,
    tasks: List<Task>,
    done: Map<Long, Set<String>>,
    onJump: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (k in 0..6) {
            val day = today.plusDays(k.toLong())
            val dayKey = day.toString()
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
                        .glass(RoundedCornerShape(9.dp))
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        FC.WeekdayNames[day.dayOfWeek.value - 1],
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (k == 0) FC.Danger else FC.Ink,
                    )
                    Text(
                        "${day.monthValue}/${day.dayOfMonth}",
                        fontSize = 9.sp,
                        color = FC.InkSoft,
                    )
                }
                Spacer(Modifier.height(4.dp))
                // 缩略时间轴
                val bodyShape = RoundedCornerShape(11.dp)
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
                    tasks.filter { it.occursOn(day) }.forEach { t ->
                        val finished = done[t.id]?.contains(dayKey) == true
                        val q = FC.quads[t.quadrant] ?: FC.quads[1]!!
                        val topPx =
                            (t.startMin - DAY_START).toFloat() / DAY_TOTAL * heightPx
                        val hPx =
                            ((t.endMin - t.startMin).toFloat() / DAY_TOTAL * heightPx - with(density) { 2.dp.toPx() })
                                .coerceAtLeast(with(density) { 3.dp.toPx() })
                        Box(
                            Modifier
                                .offset { IntOffset(0, topPx.roundToInt()) }
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp)
                                .height(with(density) { hPx.toDp() })
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.linearGradient(
                                        if (finished) FC.DoneGradient else q.gradient
                                    )
                                )
                                .border(
                                    0.5.dp,
                                    Color(0x8CFFFFFF),
                                    RoundedCornerShape(4.dp)
                                )
                        )
                    }
                }
            }
        }
    }
}
