package com.hq.skyweather.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.TimeUnit

/** 最新 Release 摘要（来自 GitHub Releases Atom 订阅与附件列表页） */
data class ReleaseInfo(
    val version: String,
    val tagName: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val pageUrl: String,
    val apkUrl: String?,
    val apkSizeBytes: Long,
    val apkSha256: String? = null,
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
 * 不再调用 api.github.com：未登录的 GitHub API 每个 IP 每小时只有 60 次额度，
 * 移动网络大量用户共用出口 IP 时很容易直接 403（「请求过于频繁」）。
 * 改为读取不占用 API 额度的 Releases Atom 订阅（拿到版本、标题、更新说明）+ expanded_assets 页面（拿到 APK 地址、大小与 SHA-256）。
 */
object UpdateChecker {

    const val REPO = "zhhqiang3/sky-weather"
    const val RELEASES_PAGE_URL = "https://github.com/$REPO/releases"
    private const val RELEASES_ATOM_URL = "https://github.com/$REPO/releases.atom"
    private const val EXPANDED_ASSETS_URL = "https://github.com/$REPO/releases/expanded_assets"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .callTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    private class HttpStatusException(val code: Int) : Exception("HTTP $code")

    private val entryRegex = Regex("<entry>(.*?)</entry>", RegexOption.DOT_MATCHES_ALL)
    private val linkRegex = Regex("<link[^>]*href=\"([^\"]+)\"")
    private val tagRegex = Regex("/releases/tag/([^\"?#/]+)")
    private val titleRegex = Regex("<title>(.*?)</title>", RegexOption.DOT_MATCHES_ALL)
    private val updatedRegex = Regex("<updated>(.*?)</updated>", RegexOption.DOT_MATCHES_ALL)
    private val contentRegex = Regex("<content[^>]*>(.*?)</content>", RegexOption.DOT_MATCHES_ALL)
    private val stableVersionRegex = Regex("\\d+(?:\\.\\d+)*")
    private val apkLiRegex = Regex(
        "<li[^>]*>.*?href=\"([^\"]+\\.apk[^\"]*)\".*?</li>",
        RegexOption.DOT_MATCHES_ALL,
    )
    private val apkHrefRegex = Regex("href=\"([^\"]+\\.apk[^\"]*)\"")
    private val sha256Regex = Regex("sha256:([0-9a-fA-F]{64})")
    private val sizeRegex = Regex(">\\s*(\\d+(?:\\.\\d+)?)\\s*(KB|MB|GB)\\s*<", RegexOption.IGNORE_CASE)
    private val notesShaRegex = Regex("SHA-256[^0-9A-Fa-f]*([0-9A-Fa-f]{64})")

    suspend fun check(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val userAgent = "SkyWeather/$currentVersion"
            val atom = fetchText(RELEASES_ATOM_URL, "application/atom+xml", userAgent)
            val base = parseAtomRelease(atom)
                ?: return@withContext UpdateCheckResult.Failed("更新信息解析失败，请稍后重试")
            // 附件列表单独失败时仍能用命名规则兜底出 APK 地址，不影响检查版本
            val assetsHtml = runCatching {
                fetchText("$EXPANDED_ASSETS_URL/${base.tagName}", "text/html", userAgent)
            }.getOrNull()
            val release = resolveRelease(base, assetsHtml)
            if (isNewer(release.version, currentVersion)) {
                UpdateCheckResult.Available(currentVersion, release)
            } else {
                UpdateCheckResult.UpToDate(currentVersion, release.version)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpStatusException) {
            UpdateCheckResult.Failed(describeHttpCode(e.code))
        } catch (e: UnknownHostException) {
            UpdateCheckResult.Failed("网络不可用，请检查网络后重试")
        } catch (e: SocketTimeoutException) {
            UpdateCheckResult.Failed("检查更新超时，请稍后重试")
        } catch (e: Exception) {
            UpdateCheckResult.Failed("检查更新失败，请稍后重试")
        }
    }

    private fun fetchText(url: String, accept: String, userAgent: String): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("User-Agent", userAgent)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw HttpStatusException(response.code)
            return response.body.string()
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

    /**
     * 解析 Releases Atom 订阅：按顺序取第一条正式版（跳过 -beta / -rc 这类预发布标签）。
     * Atom 里正文是 XML 转义过的 HTML，转成按行排版的纯文本供界面摘要使用。
     */
    fun parseAtomRelease(xml: String): ReleaseInfo? {
        for (match in entryRegex.findAll(xml)) {
            val block = match.groupValues[1]
            val link = linkRegex.find(block)?.groupValues?.get(1) ?: continue
            val tag = tagRegex.find(link)?.groupValues?.get(1) ?: continue
            val version = tag.removePrefix("v").removePrefix("V")
            if (!stableVersionRegex.matches(version)) continue
            val title = decodeAtomText(titleRegex.find(block)?.groupValues?.get(1).orEmpty()).trim()
            val updated = decodeAtomText(updatedRegex.find(block)?.groupValues?.get(1).orEmpty()).trim()
            val contentHtml = decodeAtomText(contentRegex.find(block)?.groupValues?.get(1).orEmpty())
            return ReleaseInfo(
                version = version,
                tagName = tag,
                title = title.ifBlank { "晴空天气 v$version" },
                notes = htmlToText(contentHtml),
                publishedAt = updated,
                pageUrl = link,
                apkUrl = null,
                apkSizeBytes = 0L,
                apkSha256 = null,
            )
        }
        return null
    }

    /** 解析 Releases 页面里的附件列表（expanded_assets）：拿到 APK 地址、大小与 SHA-256 */
    fun parseExpandedAssets(html: String, base: ReleaseInfo): ReleaseInfo {
        val apkLi = apkLiRegex.find(html)?.value
        val href = apkLi?.let { apkHrefRegex.find(it) }?.groupValues?.get(1)
            ?: apkHrefRegex.find(html)?.groupValues?.get(1)
        val scope = apkLi ?: html
        val sha = sha256Regex.find(scope)?.groupValues?.get(1)?.lowercase()
        val size = sizeRegex.find(scope)?.let { match ->
            val value = match.groupValues[1].toDoubleOrNull() ?: return@let 0L
            val factor = when (match.groupValues[2].uppercase(Locale.US)) {
                "GB" -> 1024.0 * 1024.0 * 1024.0
                "MB" -> 1024.0 * 1024.0
                else -> 1024.0
            }
            (value * factor).toLong()
        } ?: 0L
        val fullUrl = href?.let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://github.com$it"
        }
        return base.copy(
            apkUrl = fullUrl,
            apkSha256 = sha,
            apkSizeBytes = if (size > 0L) size else base.apkSizeBytes,
        )
    }

    /** 合并附件信息：附件页拿不到时按仓库固定命名补 APK 地址，SHA-256 从更新说明兜底提取 */
    internal fun resolveRelease(base: ReleaseInfo, assetsHtml: String?): ReleaseInfo {
        val parsed = assetsHtml?.let { parseExpandedAssets(it, base) } ?: base
        val apkUrl = parsed.apkUrl
            ?: "https://github.com/$REPO/releases/download/${base.tagName}/SkyWeather-${base.tagName}.apk"
        val sha = parsed.apkSha256 ?: sha256FromNotes(base.notes)
        return parsed.copy(apkUrl = apkUrl, apkSha256 = sha)
    }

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

    private fun sha256FromNotes(notes: String): String? =
        notesShaRegex.find(notes)?.groupValues?.get(1)?.lowercase()

    private fun decodeAtomText(raw: String): String {
        val unwrapped = raw.trim()
            .removePrefix("<![CDATA[")
            .removeSuffix("]]>")
        return unescapeEntities(unwrapped)
    }

    private fun htmlToText(html: String): String {
        val withBreaks = html
            .replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("</(p|li|h[1-6]|div|ul|ol)>", RegexOption.IGNORE_CASE), "\n")
        return unescapeEntities(withBreaks.replace(Regex("<[^>]+>"), ""))
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
    }

    private fun unescapeEntities(text: String): String = text
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")

    private fun describeHttpCode(code: Int): String = when (code) {
        403, 429 -> "请求过于频繁，请稍后重试"
        404 -> "暂未找到发布版本"
        in 500..599 -> "更新服务暂时不可用，请稍后重试"
        else -> "检查更新失败（$code），请稍后重试"
    }
}