package com.hq.skyweather.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

/** 最新 Release 摘要（来自 GitHub Releases API） */
data class ReleaseInfo(
    val version: String,
    val tagName: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val pageUrl: String,
    val apkUrl: String?,
    val apkSizeBytes: Long,
) {
    val apkSizeText: String
        get() = if (apkSizeBytes > 0L) {
            String.format(Locale.US, "%.1f MB", apkSizeBytes / 1024.0 / 1024.0)
        } else {
            ""
        }

    /** 发布日期（ISO 8601 取前 10 位，如 2026-12-25） */
    val publishedDateText: String
        get() = publishedAt.take(10)
}

sealed interface UpdateCheckResult {
    /** 当前已是最新版本 */
    data class UpToDate(val currentVersion: String, val latestVersion: String) : UpdateCheckResult

    /** 远端有更新的版本 */
    data class Available(val currentVersion: String, val release: ReleaseInfo) : UpdateCheckResult

    /** 检查失败（网络、限流、解析等），message 直接展示给用户 */
    data class Failed(val message: String) : UpdateCheckResult
}

/**
 * 检查更新：读取 GitHub Releases 的最新正式版，与当前 [com.hq.skyweather.BuildConfig.VERSION_NAME] 做语义化版本比较。
 *
 * 只做「发现与引导下载」：APK 下载交给系统浏览器，不在应用内静默安装，
 * 避免申请「安装未知来源应用」权限，也保证用户能看到真实的下载来源（GitHub Release）。
 */
object UpdateChecker {

    const val REPO = "zhhqiang3/sky-weather"
    const val RELEASES_PAGE_URL = "https://github.com/$REPO/releases"
    private const val LATEST_RELEASE_API = "https://api.github.com/repos/$REPO/releases/latest"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "SkyWeather/$currentVersion")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext UpdateCheckResult.Failed(describeHttpCode(response.code))
                }
                val body = response.body.string()
                val release = parseRelease(body)
                    ?: return@withContext UpdateCheckResult.Failed("更新信息解析失败，请稍后重试")
                if (isNewer(release.version, currentVersion)) {
                    UpdateCheckResult.Available(currentVersion, release)
                } else {
                    UpdateCheckResult.UpToDate(currentVersion, release.version)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: UnknownHostException) {
            UpdateCheckResult.Failed("网络不可用，请检查网络后重试")
        } catch (e: SocketTimeoutException) {
            UpdateCheckResult.Failed("检查更新超时，请稍后重试")
        } catch (e: Exception) {
            UpdateCheckResult.Failed("检查更新失败，请稍后重试")
        }
    }

    /** 语义化版本比较：忽略前缀 v、后缀（-beta / +build），缺位按 0 补齐 */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parseVersion(latest) ?: return false
        val b = parseVersion(current) ?: return false
        val size = maxOf(a.size, b.size)
        for (i in 0 until size) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun parseVersion(raw: String): List<Int>? {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
            .substringBefore(' ')
        if (cleaned.isEmpty()) return null
        val parts = cleaned.split('.').map { it.toIntOrNull() ?: return null }
        if (parts.isEmpty()) return null
        return parts
    }

    /** 解析 GitHub Releases latest 接口返回的 JSON；不是合法 Release 时返回 null */
    fun parseRelease(raw: String): ReleaseInfo? = runCatching {
        val root = json.parseToJsonElement(raw) as? JsonObject ?: return null
        val tag = root.str("tag_name")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val version = tag.removePrefix("v").removePrefix("V")
        val assets = (root["assets"] as? JsonArray).orEmpty()
        val apk = assets.mapNotNull { it as? JsonObject }.firstOrNull { asset ->
            val name = asset.str("name").orEmpty()
            name.endsWith(".apk", ignoreCase = true) && !asset.str("browser_download_url").isNullOrBlank()
        }
        ReleaseInfo(
            version = version,
            tagName = tag,
            title = root.str("name")?.takeIf { it.isNotBlank() } ?: "晴空天气 v$version",
            notes = root.str("body").orEmpty(),
            publishedAt = root.str("published_at").orEmpty(),
            pageUrl = root.str("html_url")?.takeIf { it.isNotBlank() } ?: "$RELEASES_PAGE_URL/tag/$tag",
            apkUrl = apk?.str("browser_download_url"),
            apkSizeBytes = (apk?.get("size") as? JsonPrimitive)?.longOrNull ?: 0L,
        )
    }.getOrNull()

    /** 把 Release 正文压成适合在手机上快速浏览的几行：跳过安装说明 / 校验值等长模板 */
    fun summaryLines(notes: String, maxLines: Int = 5): List<String> {
        return notes.lineSequence()
            .map { line ->
                line.trim()
                    .removePrefix("## ")
                    .removePrefix("### ")
                    .removePrefix("- ")
                    .removePrefix("* ")
                    .replace("**", "")
                    .trim()
            }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("晴空天气 v") &&
                    !line.startsWith("安装方式") &&
                    !line.startsWith("该 APK") &&
                    !line.startsWith("荣耀") &&
                    !line.startsWith("下载后") &&
                    !line.contains("SHA-256")
            }
            .take(maxLines)
            .toList()
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull

    private fun describeHttpCode(code: Int): String = when (code) {
        403, 429 -> "请求过于频繁，请稍后重试"
        404 -> "暂未找到发布版本"
        in 500..599 -> "更新服务暂时不可用，请稍后重试"
        else -> "检查更新失败（$code），请稍后重试"
    }
}