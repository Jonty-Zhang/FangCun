package com.fangcun.timeblock.data

import android.content.Context
import com.fangcun.timeblock.alarm.AlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 数据仓库：内存中持有全部任务，每次变更同步写入内部存储的 JSON 文件。
 * 数据量很小（几十条任务），无需数据库。
 */
object TaskRepository {

    private const val FILE_NAME = "fangcun_data.json"

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks

    /** taskId -> 已完成的日期集合（重复任务按天记录完成） */
    private val _done = MutableStateFlow<Map<Long, Set<String>>>(emptyMap())
    val done: StateFlow<Map<Long, Set<String>>> = _done

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        appContext = context.applicationContext
        load()
        initialized = true
    }

    fun isDone(taskId: Long, dateKey: String): Boolean =
        _done.value[taskId]?.contains(dateKey) == true

    fun upsert(task: Task) {
        _tasks.value = _tasks.value.filter { it.id != task.id } + task
        persist()
    }

    fun delete(taskId: Long) {
        _tasks.value = _tasks.value.filter { it.id != taskId }
        _done.value = _done.value - taskId
        persist()
    }

    fun toggleDone(taskId: Long, dateKey: String): Boolean {
        val map = _done.value.toMutableMap()
        val set = (map[taskId] ?: emptySet()).toMutableSet()
        val nowDone = if (dateKey in set) { set.remove(dateKey); false } else { set.add(dateKey); true }
        map[taskId] = set
        _done.value = map
        persist()
        return nowDone
    }

    fun setNote(taskId: Long, note: String) {
        _tasks.value = _tasks.value.map { if (it.id == taskId) it.copy(note = note) else it }
        persist()
    }

    /** 把单次任务移到另一天 */
    fun moveTo(taskId: Long, dateKey: String) {
        _tasks.value = _tasks.value.map {
            if (it.id == taskId && it.repeat == REPEAT_ONCE) it.copy(date = dateKey) else it
        }
        persist()
    }

    /**
     * 未完成任务清单：
     * 前天/昨天 —— 未完成的单次任务（重复任务会自然再次出现，不列入）；
     * 今天 —— 已过结束时间但未标记完成的任务。
     */
    fun unfinished(): List<Pair<Task, LocalDate>> {
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val nowMin = now.hour * 60 + now.minute
        val out = mutableListOf<Pair<Task, LocalDate>>()
        for (off in -2L..0L) {
            val d = today.plusDays(off)
            for (t in _tasks.value) {
                if (!t.occursOn(d) || isDone(t.id, d.toString())) continue
                if (off < 0) {
                    if (t.repeat == REPEAT_ONCE) out.add(t to d)
                } else if (t.endMin <= nowMin) {
                    out.add(t to d)
                }
            }
        }
        return out
    }

    /* ---------------- 持久化 ---------------- */

    private fun file() = File(appContext.filesDir, FILE_NAME)

    private fun load() {
        val f = file()
        if (!f.exists()) {
            _tasks.value = seed()
            _done.value = emptyMap()
            writeFile()
            return
        }
        try {
            val root = JSONObject(f.readText())
            val taskArr = root.optJSONArray("tasks") ?: JSONArray()
            val list = mutableListOf<Task>()
            for (i in 0 until taskArr.length()) list.add(Task.fromJson(taskArr.getJSONObject(i)))
            _tasks.value = list

            val doneObj = root.optJSONObject("done") ?: JSONObject()
            val map = mutableMapOf<Long, Set<String>>()
            for (key in doneObj.keys()) {
                val dates = mutableSetOf<String>()
                val arr = doneObj.getJSONArray(key)
                for (i in 0 until arr.length()) dates.add(arr.getString(i))
                map[key.toLong()] = dates
            }
            _done.value = map
        } catch (e: Exception) {
            // 文件损坏时重置，避免应用无法启动
            _tasks.value = emptyList()
            _done.value = emptyMap()
        }
    }

    private fun writeFile() {
        val root = JSONObject()
        root.put("tasks", JSONArray().apply { _tasks.value.forEach { put(it.toJson()) } })
        root.put("done", JSONObject().apply {
            _done.value.forEach { (id, dates) -> put(id.toString(), JSONArray(dates.toList())) }
        })
        file().writeText(root.toString())
    }

    private fun persist() {
        writeFile()
        AlarmScheduler.refresh(appContext)
    }

    /** 首次启动的示例任务（可随时删除/修改） */
    private fun seed(): List<Task> = listOf(
        Task(1, "示例课程 A", 480, 575, 1, REPEAT_WEEKLY, setOf(1, 3), null, true, "教室 101"),
        Task(2, "示例课程 B", 600, 695, 2, REPEAT_WEEKLY, setOf(2, 4), null, true, "教室 102"),
        Task(3, "运动", 930, 1020, 4, REPEAT_WEEKLY, setOf(5), null, true, ""),
        Task(4, "午餐", 705, 750, 4, REPEAT_DAILY, emptySet(), null, false, ""),
        Task(5, "午休", 750, 795, 4, REPEAT_DAILY, emptySet(), null, false, ""),
    )
}
