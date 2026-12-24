package com.hq.skyweather.widget

import android.content.Context
import kotlinx.serialization.json.Json

/**
 * 小组件快照与通知去重状态的持久化。
 *
 * 用独立的 SharedPreferences 文件，避免和 App 的会话缓存互相干扰：
 * 即使 App 缓存被清空，桌面小组件仍然能显示最后一次成功的数据。
 */
class WidgetStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun snapshot(): WidgetSnapshot? {
        val raw = prefs.getString(KEY_SNAPSHOT, null) ?: return null
        return runCatching { json.decodeFromString<WidgetSnapshot>(raw) }.getOrNull()
    }

    fun saveSnapshot(snapshot: WidgetSnapshot) {
        val raw = runCatching { json.encodeToString(snapshot) }.getOrNull() ?: return
        prefs.edit().putString(KEY_SNAPSHOT, raw).apply()
    }

    /**
     * 上次用于「变化检测」的基线快照。
     *
     * 不能直接用展示快照当基线：App 前台每次刷新都会覆盖展示快照，
     * 后台任务再拿它对比时会发现「没有变化」，通知就永远发不出来。
     */
    fun lastObserved(): WidgetSnapshot? {
        val raw = prefs.getString(KEY_LAST_OBSERVED, null) ?: return null
        return runCatching { json.decodeFromString<WidgetSnapshot>(raw) }.getOrNull()
    }

    fun saveObserved(snapshot: WidgetSnapshot) {
        val raw = runCatching { json.encodeToString(snapshot) }.getOrNull() ?: return
        prefs.edit().putString(KEY_LAST_OBSERVED, raw).apply()
    }

    /** 上次推送的内容指纹：同样的天气 / 空气质量不重复打扰 */
    fun lastNotifiedFingerprint(): String? = prefs.getString(KEY_LAST_FINGERPRINT, null)

    fun lastNotifiedAtMs(): Long = prefs.getLong(KEY_LAST_NOTIFIED_AT, 0L)

    fun saveNotified(fingerprint: String, atMs: Long) {
        prefs.edit()
            .putString(KEY_LAST_FINGERPRINT, fingerprint)
            .putLong(KEY_LAST_NOTIFIED_AT, atMs)
            .apply()
    }

    private companion object {
        private const val PREFS_NAME = "sky_widget"
        // 快照结构随数据源一起改过（天气码 → 现象族），键名一并升版，避免旧快照被误读
        private const val KEY_SNAPSHOT = "snapshot_v2"
        private const val KEY_LAST_OBSERVED = "observed_v2"
        private const val KEY_LAST_FINGERPRINT = "notify_fingerprint"
        private const val KEY_LAST_NOTIFIED_AT = "notify_at_ms"
    }
}