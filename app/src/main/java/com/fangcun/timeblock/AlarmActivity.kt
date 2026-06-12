package com.fangcun.timeblock

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangcun.timeblock.ui.FC
import com.fangcun.timeblock.ui.glass
import kotlinx.coroutines.delay

/**
 * 熄屏/锁屏时的全屏提醒页：由通知的 full-screen intent 触发，
 * 系统会自动点亮屏幕并把本页显示在锁屏之上。
 * 亮屏使用手机时系统不会进入本页，而是显示悬浮横幅通知。
 */
class AlarmActivity : ComponentActivity() {

    companion object {
        const val EXTRA_TITLE = "alarm_title"
        const val EXTRA_BODY = "alarm_body"
        private const val AUTO_DISMISS_SECONDS = 60
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 锁屏之上显示 + 点亮屏幕
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "任务提醒"
        val body = intent.getStringExtra(EXTRA_BODY) ?: ""

        setContent {
            AlarmScreen(
                title = title,
                body = body,
                onDismiss = { finish() },
                onOpenApp = {
                    startActivity(
                        android.content.Intent(this, MainActivity::class.java)
                            .setFlags(
                                android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                        android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                            )
                    )
                    finish()
                },
            )
        }
    }

    @Composable
    private fun AlarmScreen(
        title: String,
        body: String,
        onDismiss: () -> Unit,
        onOpenApp: () -> Unit,
    ) {
        // 一分钟无操作自动关闭
        LaunchedEffect(Unit) {
            delay(AUTO_DISMISS_SECONDS * 1000L)
            onDismiss()
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(FC.BgGradient)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .glass(RoundedCornerShape(26.dp), 0.75f, 0.55f)
                    .padding(horizontal = 22.dp, vertical = 26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("⏰", fontSize = 40.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = FC.Ink,
                    textAlign = TextAlign.Center,
                )
                if (body.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        body,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FC.InkSoft,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AlarmButton("知道了", false, Modifier.weight(1f), onDismiss)
                    AlarmButton("打开方寸", true, Modifier.weight(1f), onOpenApp)
                }
            }
        }
    }

    @Composable
    private fun AlarmButton(
        label: String,
        primary: Boolean,
        modifier: Modifier,
        onClick: () -> Unit,
    ) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            modifier
                .then(
                    if (primary) Modifier.background(
                        Brush.linearGradient(listOf(FC.Accent, FC.Accent2)), shape
                    ) else Modifier.glass(shape, 0.55f, 0.4f)
                )
                .clickable(onClick = onClick)
                .padding(vertical = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = if (primary) Color.White else FC.InkSoft,
            )
        }
    }
}
