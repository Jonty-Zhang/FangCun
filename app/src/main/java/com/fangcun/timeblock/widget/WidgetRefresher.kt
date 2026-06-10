package com.fangcun.timeblock.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** 让桌面小组件跟随数据变化刷新 */
object WidgetRefresher {

    /** 应用进程内调用：异步刷新即可 */
    fun refresh(context: Context) {
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            runCatching {
                TwoDayWidget().updateAll(app)
                TodayWidget().updateAll(app)
            }
        }
    }

    /** 广播接收器里调用：同步刷新，避免进程提前结束 */
    fun refreshBlocking(context: Context) {
        val app = context.applicationContext
        runBlocking {
            runCatching {
                TwoDayWidget().updateAll(app)
                TodayWidget().updateAll(app)
            }
        }
    }
}
