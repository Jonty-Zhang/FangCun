package com.fangcun.timeblock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** 方寸的配色与玻璃风格（与 HTML 原型一致） */
object FC {
    val Ink = Color(0xFF2B3045)
    val InkSoft = Color(0x8C2B3045)
    val Hairline = Color(0x24505A82)
    val Accent = Color(0xFF5B7CFA)
    val Accent2 = Color(0xFF7A96FF)
    val Danger = Color(0xFFE0475A)
    val NowLine = Color(0xFFFF3B30)

    data class Quad(val gradient: List<Color>, val text: Color, val dot: Color)

    val quads: Map<Int, Quad> = mapOf(
        1 to Quad(listOf(Color(0x80FF636E), Color(0x4DFF808C)), Color(0xFF7A2730), Color(0xFFFF5A66)),
        2 to Quad(listOf(Color(0x85FFC42A), Color(0x4DFFD666)), Color(0xFF6E4E07), Color(0xFFF5B30A)),
        3 to Quad(listOf(Color(0x75409CFF), Color(0x4778BAFF)), Color(0xFF1A4D80), Color(0xFF2E8BFF)),
        4 to Quad(listOf(Color(0x7548C774), Color(0x4782DEA0)), Color(0xFF1D5E34), Color(0xFF34C46A)),
    )
    val qNames: Map<Int, String> = mapOf(
        1 to "重要紧急", 2 to "重要不紧急", 3 to "紧急不重要", 4 to "不重要不紧急"
    )

    val DoneGradient = listOf(Color(0x66AAAEB8), Color(0x42C4C8D0))
    val DoneText = Color(0xFF787E8A)

    val BgGradient = listOf(
        Color(0xFFDCE6FB), Color(0xFFE9E1F7), Color(0xFFFBE3E7), Color(0xFFE2F3E7)
    )

    val WeekdayNames = listOf("一", "二", "三", "四", "五", "六", "日") // ISO 1..7
}

/** 半透明白玻璃卡片 */
fun Modifier.glass(shape: Shape, topAlpha: Float = 0.60f, bottomAlpha: Float = 0.32f): Modifier =
    this
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = topAlpha),
                    Color.White.copy(alpha = bottomAlpha)
                )
            )
        )
        .border(1.dp, Color.White.copy(alpha = 0.65f), shape)
