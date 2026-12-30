package com.xiqueer.android.repository

import android.content.Context
import com.xiqueer.android.data.CacheStore
import com.xiqueer.protocol.Timetable
import com.xiqueer.protocol.XqFeatures
import com.xiqueer.protocol.XqJson

/**
 * 不依赖 ViewModel 的课表缓存读取。
 *
 * 闹钟接收器、Worker 这些后台入口拿不到 ViewModel,但都需要课表 ——
 * 统一从这里读,保证「当前学期」永远有一份可直接用的缓存。
 *
 * 读取时**再验一次**"像不像课表":老版本可能已经把空 `{}` 写进来了,
 * 那东西读到界面上一张空表,比没有更糟(用户会以为课表被清空了)。
 * 不合规就当没有,并且退到备份那一份。
 */
object TimetableCache {

    /** 当前学期的课表缓存键。刷新时会同时写这个键,后台入口只认它。 */
    const val KEY_CURRENT = "timetable_current"

    /** 与 [KEY_CURRENT] 配套的学期代码 —— 缓存的 JSON 里没有这个信息。 */
    const val KEY_CURRENT_TERM = "timetable_current_term"

    /**
     * 上一份**确认可用**的课表。
     *
     * 写 [KEY_CURRENT] 之前先把旧的那份挪到这里。它不是"历史记录",
     * 而是"被坏数据覆盖时的退路":读的时候主缓存不像课表就退到这里。
     */
    const val KEY_BACKUP = "timetable_current_bak"

    fun read(context: Context): Timetable? {
        val store = CacheStore(context)
        return parse(store.read(KEY_CURRENT)) ?: parse(store.read(KEY_BACKUP))
    }

    fun savedAt(context: Context): Long {
        val store = CacheStore(context)
        val main = store.savedAt(KEY_CURRENT)
        return if (main > 0) main else store.savedAt(KEY_BACKUP)
    }

    /** 读到空课表 / 坏 JSON 一律当没有 —— 宁可不显示,也不显示一张假空表。 */
    private fun parse(text: String?): Timetable? {
        if (text == null) return null
        val t = runCatching { XqFeatures.parseTimetable(XqJson.parseObject(text), "") }.getOrNull()
            ?: return null
        return if (t.looksLikeTimetable()) t else null
    }
}
