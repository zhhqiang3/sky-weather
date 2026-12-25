import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * 和风天气凭据只从 local.properties（已被 .gitignore 忽略）读取：
 *   qweather.privateKeyFile=D:/path/to/ed25519-private.pem
 *   qweather.keyId=...
 *   qweather.projectId=...
 *   qweather.developerId=...
 *   qweather.apiHost=...
 * 读不到就让 BuildConfig 里留空，App 自动只走 Open-Meteo 兜底源。
 */
val qweatherProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun qweatherProp(key: String): String = qweatherProps.getProperty(key)?.trim().orEmpty()

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

fun ByteArray.indexOfSlice(slice: ByteArray): Int {
    if (slice.isEmpty() || size < slice.size) return -1
    outer@ for (start in 0..(size - slice.size)) {
        for (offset in slice.indices) if (this[start + offset] != slice[offset]) continue@outer
        return start
    }
    return -1
}

/** 从 PKCS#8 PEM 里取出 Ed25519 的 32 字节种子（Base64），私钥本身不进任何源码文件 */
fun readEd25519Seed(): String {
    val rawPath = qweatherProp("qweather.privateKeyFile")
    if (rawPath.isEmpty()) return ""
    val pem = rootProject.file(rawPath).takeIf { it.exists() }
        ?: file(rawPath).takeIf { it.exists() }
        ?: return ""
    val body = pem.readText()
        .lineSequence()
        .filterNot { it.startsWith("-----") }
        .joinToString("")
    val der = runCatching { Base64.getMimeDecoder().decode(body) }.getOrNull() ?: return ""
    // PKCS#8 结构：... 04 22 04 20 <32 字节私钥> ...
    val marker = byteArrayOf(0x04, 0x22, 0x04, 0x20)
    val start = der.indexOfSlice(marker)
    if (start < 0 || der.size < start + marker.size + 32) return ""
    return Base64.getEncoder()
        .encodeToString(der.copyOfRange(start + marker.size, start + marker.size + 32))
}

android {
    namespace = "com.hq.skyweather"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.hq.skyweather"
        minSdk {
            version = release(26)
        }
        targetSdk {
            version = release(37)
        }
        // 版本号由 CI 从 tag 注入（-PversionName=1.3.0 -PversionCode=10300），
        // 默认值跟随最近一次发布的 tag，保证本地直接构建也拿到递增的版本号
        versionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 10300
        versionName = (project.findProperty("versionName") as String?) ?: "1.3.0"

        // 和风天气凭据：只来自 local.properties，仓库里不出现任何明文
        buildConfigField("String", "QWEATHER_API_HOST", buildConfigString(qweatherProp("qweather.apiHost")))
        buildConfigField("String", "QWEATHER_KEY_ID", buildConfigString(qweatherProp("qweather.keyId")))
        buildConfigField("String", "QWEATHER_PROJECT_ID", buildConfigString(qweatherProp("qweather.projectId")))
        buildConfigField("String", "QWEATHER_DEVELOPER_ID", buildConfigString(qweatherProp("qweather.developerId")))
        buildConfigField("String", "QWEATHER_PRIVATE_KEY", buildConfigString(readEd25519Seed()))
    }

    signingConfigs {
        // 固定发布签名：密钥文件不进仓库（keystore 由 CI 从 GitHub Secret
        // SKY_WEATHER_KEYSTORE_BASE64 还原到 ~/.android/sky-weather.keystore），
        // 本地开发机放置同一份文件即可产出签名一致的包，支持覆盖安装保留数据。
        // 证书 SHA-256：3BC071B719A42DA6F01BB11FA96C1CD8107AD19876F47D907207C259D65576F1
        create("releaseDebug") {
            storeFile = file(System.getProperty("user.home") + "/.android/sky-weather.keystore")
            storePassword = "android"
            keyAlias = "skyweather"
            keyPassword = "android"
            // 签名方案：minSdk 26 时 AGP 只会产出 v2 签名，APK 的 META-INF 里连 .SF/.RSA
            // 都没有，只认 JAR 签名的旧系统或第三方安装器会报「该安装包未包含任何证书」。
            // v3 在这里显式打开；v1 实测被 AGP 跳过（minSdk ≥ 24 时强制不签 v1），
            // 因此 CI 会在打包后再用 apksigner 补一次 v1+v2+v3 签名兜底。
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            // 走 minify 后若出现反射类找不到，先在 proguard-rules.pro 补 keep 规则
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("releaseDebug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.eddsa)

    implementation(libs.play.services.location)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
}