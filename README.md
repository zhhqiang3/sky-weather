# 晴空天气 (SkyWeather)

一款基于 Jetpack Compose 构建的轻量 Android 天气与空气质量应用。应用接入免费开放的 [Open-Meteo](https://open-meteo.com/) 气象接口，无需 API Key；内置全国省市区县离线坐标库，支持离线检索城市并实时查看天气与空气质量。

## 功能特性

- **天气实况与预报**
  - 按天气状态动态切换的天空渐变背景（晴日、晴夜、多云、雾、雨、雪、雷暴）与多层渐变 Canvas 矢量天气图标
  - 实况温度、体感温度、当日高低温及 WMO 天气现象中文映射
  - 24 小时逐小时温度与降水概率柱状条
  - 实时指标面板：湿度、风速、风向罗盘、气压、能见度、日出/日落时间
  - 7 日预报：全局归一化温度区间条与紫外线（UV）等级提示
  - 支持下拉刷新（`PullToRefreshBox`）与手动刷新
- **空气质量（AQI）**
  - 美国 AQI 标准指数、6 级色彩刻度条与分级健康建议
  - 6 项污染物实时浓度与限值进度条：PM2.5、PM10、O₃、NO₂、SO₂、CO
  - 未来 24 小时 AQI 趋势折线图与逐小时读数，支持下拉刷新
- **本地缓存与上次打开记忆**
  - 持久化缓存上次打开的城市、天气与空气质量快照，再次启动即刻展示上次数据并在后台静默更新
  - 手动切换的城市自动记住，支持随时在地区选择页一键切回「当前定位」
- **全国地区选择（离线可用）**
  - APK 内置 `assets/china_regions.json`（3,450 条全国省 / 地级市 / 区县 / 街道镇坐标）
  - 支持关键词高亮搜索与最近搜索历史（自动去重、最近置顶、至多保留 16 条，支持单条移除与一键清空）
- **自动定位**
  - 启动时优先读取系统最近缓存位置，缺失时调用 FusedLocationProvider 请求当前位置（带超时保护）
  - 未授权定位或定位失败时平滑回退至默认城市（深圳 · 南山区）

## 技术栈

| 类别 | 选型 |
| --- | --- |
| 语言与构建 | Kotlin 2.4.21 · AGP 9.5.3 · Gradle 9.9.4 · Version Catalog (`libs.versions.toml`) |
| 平台兼容 | `minSdk 26` (Android 8.0) · `compileSdk 37.1` · `targetSdk 37` · JVM 17 |
| UI 框架 | Jetpack Compose (BOM `2026.12.00`) · Material 3 · 自绘 Canvas 组件 |
| 架构与异步 | ViewModel + `StateFlow` + Kotlin Coroutines（天气与空气质量并发拉取） |
| 网络与序列化 | Retrofit 3.0 · OkHttp 5.5 · `kotlinx.serialization` |
| 定位服务 | Android `LocationManager` + Google Play Services Location (`FusedLocationProviderClient`) |
| 测试 | JUnit 4（DTO 映射、WMO 天气码、AQI 分级、风向计算单元测试） |

## 项目结构

```text
app/src/main/
├── AndroidManifest.xml
├── assets/
│   └── china_regions.json             # 离线全国行政区划经纬度坐标表
└── java/com/hq/skyweather/
    ├── MainActivity.kt                # Edge-to-Edge 入口 Activity
    ├── SkyWeatherApp.kt               # Application 类
    ├── data/
    │   ├── WeatherApi.kt              # Open-Meteo Forecast / AirQuality / Geocoding Retrofit 定义
    │   ├── ApiModels.kt               # 接口响应序列化模型
    │   ├── DomainModels.kt            # 领域模型（WeatherData / AirData / City）
    │   ├── dto/Mappers.kt             # DTO → 领域模型转换
    │   ├── WeatherRepository.kt       # 数据仓库
    │   ├── WeatherCache.kt            # 上次打开数据缓存与搜索历史（至多 16 条）
    │   ├── WeatherCodes.kt            # WMO 天气码、AQI 分级与风向映射
    │   └── RegionDirectory.kt         # 离线地区加载、检索与排序
    ├── location/
    │   ├── LocationResolver.kt        # 权限检查与带超时定位封装
    │   └── RegionNames.kt             # 经纬度粗略反查主要城市名
    └── ui/
        ├── SkyWeatherApp.kt           # 根 Composable、权限申请与底部导航栏
        ├── WeatherUiState.kt          # 页面不可变状态
        ├── WeatherViewModel.kt        # 定位、刷新、地区筛选业务逻辑
        ├── Formatters.kt              # 温度、时间、数值格式化工具
        ├── AirTimeline.kt             # 空气质量分时数据过滤
        ├── screens/
        │   ├── WeatherScreen.kt       # 天气主页
        │   ├── AirQualityScreen.kt    # 空气质量详情页
        │   └── RegionPickerScreen.kt  # 全国地区搜索与筛选页
        ├── components/                # 自绘图标、天空背景、预报条、AQI 刻度等通用组件
        └── theme/                     # 颜色、字体与 Material 3 主题
```

## 本地开发与构建

### 环境要求

- JDK 17 或 JDK 21（CI 使用 Temurin JDK 21）
- Android SDK Platform `android-37.1` 及 `build-tools;37.0.0`
- 如需指定本机 JDK 路径，请在用户级 `~/.gradle/gradle.properties` 中设置 `org.gradle.java.home`（仓库内 `gradle.properties` 不硬编码本机路径）
- 仓库在 `settings.gradle.kts` 中已默认配置阿里云 Maven 镜像优先、官方仓库兜底

### 常用命令

```bash
# 运行单元测试
./gradlew :app:testDebugUnitTest

# 构建 Debug APK
./gradlew :app:assembleDebug

# 构建 Release APK（开启 R8 代码压缩与资源缩减）
./gradlew :app:assembleRelease -PversionName=1.0.0 -PversionCode=10000
```

> Windows PowerShell / CMD 下请将 `./gradlew` 替换为 `.\gradlew.bat`。

Release 构建默认使用 `~/.android/debug.keystore`（密码 `android`，alias `androiddebugkey`）进行调试签名。如果本地尚无该密钥文件，可先通过 Android Studio 运行一次或用 `keytool` 生成。

## CI 与发版

项目在 `.github/workflows/release.yml` 配置了自动构建与发布流水线：

1. 推送符合语义化版本格式的 Tag（如 `v1.0.0`），或在 GitHub Actions 页面手动触发 `workflow_dispatch` 并输入版本号（如 `1.0.0`）。
2. 工作流自动计算 `versionCode = major * 10000 + minor * 100 + patch`，运行单元测试并构建 Release APK。
3. 构建产物重命名为 `SkyWeather-vX.Y.Z.apk`，自动创建/更新对应的 GitHub Release 并上传附件。

> Release 产物采用工作流动态生成的调试签名，仅用于测试分发，不可直接上架应用商店。

## 数据来源

- 天气预报与空气质量数据由 [Open-Meteo](https://open-meteo.com/) 提供（免费开放气象 API，AQI 采用美国标准）。
- 全国省市区县坐标数据打包于 `app/src/main/assets/china_regions.json`。
