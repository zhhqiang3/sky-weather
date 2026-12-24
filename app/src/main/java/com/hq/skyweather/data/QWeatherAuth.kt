package com.hq.skyweather.data

import com.hq.skyweather.BuildConfig
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.EdDSAPrivateKey
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable
import net.i2p.crypto.eddsa.spec.EdDSAPrivateKeySpec
import java.util.Base64

/**
 * 和风天气 JWT（Ed25519）签名与 token 缓存。
 *
 * 凭据（kid / iss / sub / 私钥 / API Host）全部来自 local.properties → BuildConfig，
 * 源码与仓库里不出现明文；Android 13 以下没有内置 Ed25519，这里用 net.i2p.crypto:eddsa 签名。
 */
object QWeatherAuth {

    /** token 有效期 15 分钟：和风允许 24 小时，但短一点更安全，也省得每次请求都重签 */
    private const val TOKEN_TTL_SECONDS = 900L

    /** 剩余有效期不足 2 分钟就重新签发，避免请求在途中过期 */
    private const val RENEW_AHEAD_SECONDS = 120L

    val apiHost: String = BuildConfig.QWEATHER_API_HOST

    private val keyId: String = BuildConfig.QWEATHER_KEY_ID
    private val projectId: String = BuildConfig.QWEATHER_PROJECT_ID
    private val developerId: String = BuildConfig.QWEATHER_DEVELOPER_ID

    private val seed: ByteArray? = runCatching {
        Base64.getDecoder().decode(BuildConfig.QWEATHER_PRIVATE_KEY)
    }.getOrNull()?.takeIf { it.size == 32 }

    /** 凭据齐全才启用和风主源，否则直接走兜底 */
    val isConfigured: Boolean
        get() = seed != null &&
            keyId.isNotBlank() &&
            projectId.isNotBlank() &&
            developerId.isNotBlank() &&
            apiHost.isNotBlank()

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedExpiresAtSeconds: Long = 0L

    fun token(nowSeconds: Long = System.currentTimeMillis() / 1000): String? {
        val key = seed ?: return null
        val cached = cachedToken
        if (cached != null && cachedExpiresAtSeconds - nowSeconds > RENEW_AHEAD_SECONDS) {
            return cached
        }
        val issuedAt = nowSeconds - 30
        val expiresAt = nowSeconds + TOKEN_TTL_SECONDS
        val fresh = runCatching {
            sign(key, keyId, developerId, projectId, issuedAt, expiresAt)
        }.getOrNull() ?: return null
        cachedToken = fresh
        cachedExpiresAtSeconds = expiresAt
        return fresh
    }

    /** header.payload.signature，签名算法 EdDSA(Ed25519)，Base64URL 不带填充 */
    internal fun sign(
        seed: ByteArray,
        keyId: String,
        developerId: String,
        projectId: String,
        issuedAtSeconds: Long,
        expiresAtSeconds: Long,
    ): String {
        val header = """{"alg":"EdDSA","kid":"$keyId"}"""
        val payload = """{"sub":"$projectId","iss":"$developerId",""" +
            """"iat":$issuedAtSeconds,"exp":$expiresAtSeconds}"""
        val signingInput = base64Url(header.toByteArray()) + "." + base64Url(payload.toByteArray())
        return signingInput + "." + base64Url(signMessage(seed, signingInput.toByteArray()))
    }

    /** RFC 8032 的 Ed25519 签名；单独拆出来便于用官方测试向量做单测 */
    internal fun signMessage(seed: ByteArray, message: ByteArray): ByteArray {
        val engine = EdDSAEngine()
        engine.initSign(
            EdDSAPrivateKey(EdDSAPrivateKeySpec(seed, EdDSANamedCurveTable.ED_25519_CURVE_SPEC)),
        )
        engine.update(message)
        return engine.sign()
    }

    private fun base64Url(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}
