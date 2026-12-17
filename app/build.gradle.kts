plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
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
        // 版本号由 CI 从 tag 注入（-PversionName=v1.0.0 -PversionCode=1），
        // 本地开发保持默认值 1.0.0
        versionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("versionName") as String?) ?: "1.0.0"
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

    implementation(libs.play.services.location)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
}