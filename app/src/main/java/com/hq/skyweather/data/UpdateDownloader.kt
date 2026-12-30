package com.hq.skyweather.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * 应用内下载更新 APK：流式写入 filesDir/updates/，完成后校验 SHA-256，再交给系统安装器。
 * 不依赖浏览器，下载进度回调给设置页展示。
 */
object UpdateDownloader {

    sealed interface Result {
        data class Success(val file: File) : Result
        data class Failed(val message: String) : Result
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun updateDir(context: Context): File = File(context.filesDir, "updates")

    fun targetFile(context: Context, release: ReleaseInfo): File =
        File(updateDir(context), "SkyWeather-${release.tagName}.apk")

    /** 已有完整安装包时直接复用：有 SHA-256 就按校验值判断，没有则要求文件非空 */
    fun existingFile(context: Context, release: ReleaseInfo): File? {
        val file = targetFile(context, release)
        if (!file.isFile || file.length() <= 0L) return null
        val expected = release.apkSha256
        return if (expected.isNullOrBlank() || sha256Of(file).equals(expected, ignoreCase = true)) {
            file
        } else {
            file.delete()
            null
        }
    }

    /**
     * 下载到应用私有目录。进度回调可能从 IO 线程触发，由调用方切回主线程更新界面；
     * 未知总大小时进度为 -1f。
     */
    suspend fun download(
        context: Context,
        release: ReleaseInfo,
        onProgress: (Float) -> Unit,
    ): Result = withContext(Dispatchers.IO) {
        existingFile(context, release)?.let { return@withContext Result.Success(it) }
        val url = release.apkUrl?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.Failed("未找到安装包下载地址")
        val dir = updateDir(context).apply { mkdirs() }
        val target = targetFile(context, release)
        val temp = File(dir, target.name + ".part")
        // 清理旧版本安装包与上次中断留下的临时文件，避免私有目录越占越大
        dir.listFiles()?.forEach { file ->
            if (file.name != target.name) file.delete()
        }
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "SkyWeather/${release.version}")
                .header("Accept", "application/octet-stream")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@use Result.Failed(describeDownloadCode(response.code))
                }
                val body = response.body
                val contentLength = body.contentLength()
                val total = if (contentLength > 0L) contentLength else release.apkSizeBytes
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastPercent = -1
                var lastNotifyAt = 0L

                temp.outputStream().use { out ->
                    val source = body.source()
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = source.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        val progress = if (total > 0L) {
                            (downloaded.toFloat() / total).coerceIn(0f, 1f)
                        } else {
                            -1f
                        }
                        val percent = (progress * 100).toInt()
                        if (percent != lastPercent && (now - lastNotifyAt >= 120 || percent >= 100)) {
                            lastPercent = percent
                            lastNotifyAt = now
                            onProgress(progress)
                        }
                    }
                }

                if (contentLength > 0L && downloaded != contentLength) {
                    temp.delete()
                    return@use Result.Failed("下载中断，请重试")
                }

                val expectedSha = release.apkSha256
                if (!expectedSha.isNullOrBlank()) {
                    val actualSha = digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
                    if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                        temp.delete()
                        return@use Result.Failed("安装包校验失败，请重新下载")
                    }
                }

                if (target.exists()) target.delete()
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = true)
                    temp.delete()
                }
                onProgress(1f)
                Result.Success(target)
            }
        } catch (e: CancellationException) {
            temp.delete()
            throw e
        } catch (e: Exception) {
            temp.delete()
            Result.Failed("下载失败，请检查网络后重试")
        }
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
    }

    private fun describeDownloadCode(code: Int): String = when (code) {
        403, 429 -> "下载请求过于频繁，请稍后重试"
        404 -> "安装包不存在或已下架"
        in 500..599 -> "下载服务暂时不可用，请稍后重试"
        else -> "下载失败（$code），请稍后重试"
    }
}