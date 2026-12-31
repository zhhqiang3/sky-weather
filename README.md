# 晴空天气 (SkyWeather)

一款基于 Jetpack Compose 构建的轻量 Android 天气与空气质量应用。天气数据以 [和风天气](https://www.qweather.com/) 为主源（JWT / Ed25519 认证），失败时依次降级到腾讯天气网页接口与免费开放的 [Open-Meteo](https://open-meteo.com/)；内置全国省市区县离线坐标库，支持离线检索城市并实时查看天气与空气质量。

## 功能特性

- **天气实况与预报**
  - 按天气状态动态切换的天空渐变背景（晴日、晴夜、多云、雾、雨、雪、雷暴）与多层渐变 Canvas 矢量天气图标
  - 实况温度、体感温度、当日高低温及 WMO 天气现象中文映射
  - 24 小时逐小时温度与降水概率柱状条，昼夜图标按当日真实日出/日落时间判定
  - 实时指标面板：湿度、风速、风向罗盘、气压、能见度、日出/日落时间
  - 7 日预报：全局归一化温度区间条与紫外线（UV）等级提示
  - 支持下拉刷新（`PullToRefreshBox`），顶栏不再单独放刷新按钮；定位与同步进度显示在城市名下方副标题
  - 顶栏精简：点城市名（含副标题区域）进入「管理城市」页，顶栏只保留分享按钮
- **穿衣建议与分享卡片**
  - 首页实况下方「今天怎么穿」：按体感温度定主调，叠加降水、强风、昼夜温差提醒，说人话不堆指数
  - 顶栏分享按钮把当前城市天气（温度、现象、体感、高低温、AQI、穿衣建议）画成 1080×1350 卡片图片，经系统分享面板发出；离线缓存数据也能分享
- **多城市管理**
  - 首页左右滑动切换城市（`HorizontalPager`），页数大于 1 时顶部显示分页指示点
  - 点首页城市名进入「管理城市」页（按 Stitch 设计稿实现）：城市卡片展示天气图标、当前天气与体感、定位/当前徽标
  - 交互：点卡片切换城市；长按卡片进入管理态并震动反馈，可拖动卡片调整顺序；左滑卡片露出红色「删除」按钮；删除后 4 秒内可点「撤销」恢复原位置与缓存；至少保留 1 个城市
  - 底部「添加城市」和搜索框展开离线地区检索，点选即添加；搜索栏内「定位」可重新定位当前城市
  - 每个城市独立请求、独立缓存、独立错误态，切换城市按城市 Key 取消上一个城市的在途请求
- **深色 / 浅色主题**
  - 主题设置收进「设置」页：跟随系统 / 浅色 / 深色三态分段选择（原顶栏主题入口已移除）
  - 深色方案按「夜空」重新配色（非简单反色）：带蓝的深底、靠颜色抬升 + 1dp 描边表达层级、三档文字对比度约 13:1 / 7:1 / 4.5:1
  - AQI 分级色在深色下使用提亮变体，保证重污染紫、严重污染棕仍然清晰可辨
  - 状态栏 / 导航栏图标明暗随主题切换
- **设置与关于**
  - 天气页底部「设置与关于」卡片进入（位于 7 日预报下方；设计稿来自 Stitch：`晴空天气 - 设置与关于`）
  - 外观（主题）、提醒（天气提醒开关、通知权限、后台自动刷新间隔）、我的城市入口集中管理
  - 后台自动刷新默认关闭，可按 1 / 3 / 5 / 12 / 24 小时设置；关闭后不跑周期任务、不推天气突变提醒，打开 App / 手动刷新仍会同步桌面小组件
  - 关于卡片展示版本名、构建号与构建类型，提供「检查更新」：通过 GitHub Releases Atom 订阅读取最新正式版（不走有每小时 60 次限额的 GitHub API，避免共享出口 IP 报「请求过于频繁」），按语义化版本比较；有新版本时展示更新说明、发布日期与 APK 大小，可应用内直接下载并校验 SHA-256 后调起系统安装（首次需允许安装未知来源应用）
  - 数据来源说明与 GitHub 开源反馈入口
- **空气质量（AQI）**
  - 中国国标 AQI（和风 `cn-mee`）、6 级色彩刻度条与分级健康建议；兜底源只有美国标准时会在页面上明确标注口径
  - 6 项污染物实时浓度与限值进度条：PM2.5、PM10、O₃、NO₂、SO₂、CO
  - 未来 24 小时 AQI 趋势折线图与逐小时读数，支持下拉刷新
- **桌面小组件与变化提醒**
  - Glance 小组件（2×2 起，可拉宽）：城市、实况温度、天气图标、今日高低温、AQI 与更新时间，点按进入 App，右下角「⟳ 刷新」可原地拉一次最新数据不用打开 App
  - 后台自动刷新默认关闭：在设置页选择 1 / 3 / 5 / 12 / 24 小时后才启用 WorkManager 周期任务，网络可用才跑；失败按指数退避重试，最多 3 次
  - 开启后台刷新时，App 冷启动若快照超过 30 分钟会立即补刷一次，避免桌面挂着几天前的数据
  - 显著变化才提醒：天气现象变化、AQI 跨级、气温变化 ≥ 5℃；同一条信息 3 小时内不重复，任意两条通知至少间隔 90 分钟
  - 提醒文案更口语化：先说发生了什么（如「下起雨来了」「比刚才暖和了 5°」），再补一句能照着做的建议（带伞、加件衣服、戴口罩等），温度与 AQI 读数放第二行当参考
  - 打开 App 推送天气简报：每次冷启动首次拿到当前城市数据后，推送「当前实况（温度、体感、今日高低温、AQI、湿度、风）+ 近 12 小时变化（气温、天气现象、空气质量等级）」，变化描述同样使用日常说法
  - 观测历史：前台刷新与后台任务成功时记录轻量观测，保留 48 小时（10 分钟内重复刷新只更新数值）；没有 12 小时内的历史基线时只展示当前实况
  - 设置页的「天气变化提醒」为总开关，同时控制打开简报与后台变化提醒；系统通知权限同样在设置页查看与跳转
- **本地缓存与时效提示**
  - 持久化缓存所有已添加城市的天气与空气质量快照，再次启动即刻展示上次数据并在后台静默更新
  - 缓存数据会明确标注「离线缓存 · x 分钟前更新」，超过时效自动降级为骨架屏重新拉取
  - 城市列表、当前城市、主题模式一并持久化
- **全国地区选择（离线可用）**
  - APK 内置 `assets/china_regions.json`（3,450 条全国省 / 地级市 / 区县 / 街道镇坐标）
  - 支持关键词高亮搜索；在「管理城市」页点「添加城市」或搜索框后展开结果列表，点选即添加并返回天气页
- **自动定位（三级兜底）**
  - 先读 30 分钟内的系统缓存位置，再尝试 Google Play Services Fused Location，最后回退到系统 `LocationManager`（各带超时保护）
  - 无 GMS 的国产 ROM 也能定位；未授权或全部失败时回退默认城市（深圳 · 南山区）并明确提示原因

## 深色主题设计说明

深色模式不是把浅色调色板取反，而是按「夜空」重新设计了一层视觉语言：

- **底色** `#0B1322`：带蓝倾向的深黑，避免纯黑在 OLED 上的断层观感，也延续天空语义。
- **层级**：卡片 `#151F31` + 1dp 描边（深色下阴影不可见），卡内嵌块 `#1B2639` 再抬一层。
- **文字三档**：主文字 `#E8EEF9`（≈13:1）、次级 `#C0CCE0`（≈7:1）、弱化 `#8B99B0`（≈4.9:1，卡在 WCAG AA 底线之上）。
- **AQI 提亮**：重污染紫、严重污染棕在深底上对比度只有 2.9:1 / 1.7:1，因此单独维护一套提亮变体（`AqiTint.kt`），并有单测保证深色变体一定比浅色更亮。
- **Hero 天空卡**：白天天空渐变刻意做得比初版更深（晴日 `#1B4E9C → #2A66A8`、多云 `#3B4E66 → #5A7392`），使白色文字在所有停靠点都 ≥ 4.5:1，同时保持「天空是内容锚点」的设计意图；浅色与深色共用同一套渐变。
- 状态栏 / 导航栏图标颜色通过 `WindowInsetsControllerCompat` 跟随主题切换。

## 小组件与提醒设计说明

天气类 App 打开频率最高的入口是桌面小组件，所以它和主界面共用同一套数据与视觉，但刷新策略分开：

- **数据来源**：`WidgetSnapshot` 只存城市、温度、天气码、高低温、AQI 和更新时间这几个字段（原型为几十 KB 的完整响应，没必要常驻 SharedPreferences）。App 前台刷新成功时由 `WidgetBridge` 写入快照并立即刷新桌面；后台由 `WidgetRefreshWorker` 独立拉取，两者写的是同一份快照。
- **刷新节奏**：后台自动刷新默认关闭，用户可在设置页选择 1 / 3 / 5 / 12 / 24 小时；选择后由 WorkManager 周期任务按该间隔拉取，修改间隔会取消旧任务并重新计时，选「关闭」则取消周期任务。周期任务只在有网络时执行，失败按指数退避重试 3 次。开启后台刷新时，App 冷启动若快照超过 30 分钟会补刷一次，避免用户几天不开 App 后桌面还挂着旧数据。
- **通知只报「变化」，且说人话**：后台每次刷新都报温度会迅速被用户关掉通知权限，因此只在天气现象变化、AQI 跨级、气温变化 ≥ 5℃ 时提醒；同一条信息 3 小时内不重复，任意两条通知至少间隔 90 分钟。文案先说发生了什么、再给一句最要紧的建议（如带伞、加衣、戴口罩），数字与读数放在第二行；通知渠道为 `IMPORTANCE_DEFAULT`（会弹横幅），但去重规则保证不会变成骚扰，用户可在系统里改成静默。
- **检测基线与展示快照分离**：`WidgetStore` 另存一份 `observed_v1` 作为变化检测基线，前台刷新只更新展示快照，不会把基线一起冲掉，避免「App 里刚刷新过 → 后台再拉一次发现没变化 → 永远不推送」。
- **权限**：`POST_NOTIFICATIONS` 与定位权限分开申请，拒绝通知不影响任何主流程，只是收不到变化提醒。
- **国产 ROM（荣耀 / 华为 / 小米等）后台限制**：周期任务依赖 WorkManager，系统「应用启动管理」的自动管理会冻结后台任务。需要在 **设置 → 应用 → 应用启动管理 → 晴空天气** 关闭「自动管理」，打开「允许自启动 / 允许关联启动 / 允许后台活动」，并在 **电池 → 更多电池设置** 打开「休眠时始终保持网络连接」。可用 `adb logcat -s WidgetRefresh WeatherNotifier` 观察刷新与通知是否真的在跑。

## 技术栈

| 类别 | 选型 |
| --- | --- |
| 语言与构建 | Kotlin 2.4.21 · AGP 9.5.3 · Gradle 9.9.4 · Version Catalog (`libs.versions.toml`) |
| 平台兼容 | `minSdk 26` (Android 8.0) · `compileSdk 37.1` · `targetSdk 37` · JVM 17 |
| UI 框架 | Jetpack Compose (BOM `2026.12.00`) · Material 3 · 自绘 Canvas 组件 |
| 架构与异步 | ViewModel + `StateFlow` + Kotlin Coroutines（按城市 Key 管理 Job，天气与空气质量同属一个 `loadJob` 子协程） |
| 网络与序列化 | Retrofit 3.0 · OkHttp 5.5 · `kotlinx.serialization` |
| 定位服务 | 缓存位置 → Google Play Services Location (`FusedLocationProviderClient`) → Android `LocationManager` 三级兜底 |
| 主题 | Compose `CompositionLocal` 色板（`SkyPalette`）+ 语义色只读属性，浅/深两套方案共用组件 |
| 桌面与后台 | Glance 1.2（AppWidget）· WorkManager 2.11（周期刷新 + 一次性补刷）· `NotificationCompat` |
| 测试 | JUnit 4（和风 / 腾讯 / Open-Meteo 三源 DTO 映射与单位换算、天气现象族映射、Ed25519 签名、AQI 分级与深色变体、风向、缓存往返与 v2/v1 迁移、城市时钟、主题循环、变化检测、小组件文案、版本比较与 Release 解析、打开简报摘要、后台刷新间隔选项与回落、城市排序列表移动，共 32 例） |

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
    │   ├── WeatherApi.kt              # 和风天气 / 腾讯天气 / Open-Meteo 三套 Retrofit 定义与客户端
    │   ├── QWeatherAuth.kt            # 和风 JWT（Ed25519）签名与 token 缓存
    │   ├── QWeatherModels.kt          # 和风 v1 接口响应模型
    │   ├── TencentWeatherModels.kt    # 腾讯天气网页接口响应模型
    │   ├── ApiModels.kt               # Open-Meteo 接口响应序列化模型（含 utc_offset_seconds）
    │   ├── WeatherPayload.kt          # 缓存用的原始响应容器（记录命中的数据源）
    │   ├── DomainModels.kt            # 领域模型（WeatherData / AirData / City）
    │   ├── dto/Mappers.kt             # Open-Meteo DTO → 领域模型转换
    │   ├── dto/QWeatherMappers.kt     # 和风 DTO → 领域模型（单位换算、cn-mee 选取）
    │   ├── dto/TencentMappers.kt      # 腾讯 DTO → 领域模型
    │   ├── WeatherRepository.kt       # 三级数据源降级与缓存写入
    │   ├── WeatherCache.kt            # 多城市会话缓存（schema v3，含 v2/v1 城市列表迁移）
    │   ├── WeatherCodes.kt            # 天气现象族、AQI 分级与风向映射
    │   ├── CityClock.kt               # 按城市 utc_offset 计算「当地现在 / 当地今天」
    │   ├── ThemeMode.kt               # 系统 / 浅色 / 深色 三态主题偏好
    │   ├── UpdateChecker.kt           # GitHub Releases 检查更新：语义化版本比较、Release / APK 解析
    │   ├── WeatherBriefing.kt         # 打开 App 天气简报：观测模型、12 小时基线选择与变化摘要
    │   ├── ObservationStore.kt        # 观测历史本地持久化（48 小时 / 10 分钟去重）
    │   └── RegionDirectory.kt         # 离线地区加载、检索与排序
    ├── location/
    │   ├── LocationResolver.kt        # 缓存位置 → GMS → LocationManager 三级兜底定位
    │   └── RegionNames.kt             # 经纬度粗略反查主要城市名
    ├── ui/
        ├── SkyWeatherApp.kt           # 根 Composable、HorizontalPager、权限申请与底部导航栏
        ├── WeatherUiState.kt          # 多城市分页状态（CityPage 列表 + 当前页）
        ├── WeatherViewModel.kt        # 定位、刷新、分页、地区筛选与主题切换业务逻辑
        ├── Formatters.kt              # 温度、时间、数值、缓存时效格式化工具
        ├── AirTimeline.kt             # 空气质量分时数据过滤
        ├── screens/
        │   ├── WeatherScreen.kt       # 天气主页
        │   ├── AirQualityScreen.kt    # 空气质量详情页
        │   ├── CityManagerScreen.kt   # 管理城市：卡片切换、长按拖动排序、左滑删除撤销、添加与搜索城市
        │   └── SettingsScreen.kt      # 设置与关于：主题、提醒、城市入口、版本信息与检查更新
        ├── components/                # 自绘图标、天空背景、预报条、AQI 刻度等通用组件
        └── theme/                     # 浅色/深色色板（Palette.kt）、语义色（Color.kt）、AQI 提亮色（AqiTint.kt）

    └── widget/                          # 桌面小组件与后台刷新
    ├── SkyWidget.kt                   # Glance 2×2 小组件界面
    ├── SkyWidgetReceiver.kt           # AppWidget Provider
    ├── WidgetSnapshot.kt              # 小组件 / 通知共用的当前城市摘要
    ├── WidgetStore.kt                 # 快照与通知去重状态持久化
    ├── WidgetBridge.kt                # App 前台数据 → 小组件快照单向同步
    ├── WidgetRefreshWorker.kt         # 后台拉取 + 写快照 + 刷新桌面 + 按需通知
    ├── WidgetScheduler.kt             # 后台自动刷新调度（默认关闭，1/3/5/12/24 小时）+ 启动补刷
    ├── WeatherChangeDetector.kt       # 「值不值得打扰」判定（可单测）
    └── WeatherNotifier.kt             # 通知渠道、权限、去重与发送
```

## 本地开发与构建

### 环境要求

- JDK 17 或 JDK 21（CI 使用 Temurin JDK 21）
- Android SDK Platform `android-37.1` 及 `build-tools;37.0.0`
- 如需指定本机 JDK 路径，请在用户级 `~/.gradle/gradle.properties` 中设置 `org.gradle.java.home`（仓库内 `gradle.properties` 不硬编码本机路径）
- 仓库在 `settings.gradle.kts` 中已默认配置阿里云 Maven 镜像优先、官方仓库兜底

### 和风天气凭据（可选）

主源凭据不写进仓库，只放在已被 `.gitignore` 忽略的 `local.properties`，构建时转成 `BuildConfig` 字段；缺失时 App 自动只走兜底源：

```properties
qweather.privateKeyFile=D:/path/to/ed25519-private.pem
qweather.keyId=你的凭据ID
qweather.projectId=你的项目ID
qweather.developerId=你的开发者ID
qweather.apiHost=你的API Host
```

私钥是 OpenSSL 生成的 Ed25519 PKCS#8 PEM（`openssl genpkey -algorithm ED25519`），放在仓库之外；构建脚本只从中取出 32 字节种子，不会把 PEM 复制进仓库。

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

Release 构建使用固定签名 `~/.android/sky-weather.keystore`（PKCS12，密码 `android`，alias `skyweather`，证书 SHA-256 `3BC071B719A42DA6F01BB11FA96C1CD8107AD19876F47D907207C259D65576F1`）。该文件不进仓库：CI 从 GitHub Secret `SKY_WEATHER_KEYSTORE_BASE64` 还原，本地开发机放同一份即可产出签名一致的包，支持覆盖安装并保留数据。本地缺失该文件时 `assembleRelease` 会失败，向维护者索取或从备份（`D:\code\.tools\signing\sky-weather.keystore`）复制一份。

## CI 与发版

项目在 `.github/workflows/release.yml` 配置了自动构建与发布流水线：

1. 推送符合语义化版本格式的 Tag（如 `v1.0.0`），或在 GitHub Actions 页面手动触发 `workflow_dispatch` 并输入版本号（如 `1.0.0`）。
2. 工作流自动计算 `versionCode = major * 10000 + minor * 100 + patch`，运行单元测试并构建 Release APK。
3. 构建产物重命名为 `SkyWeather-vX.Y.Z.apk`，自动创建/更新对应的 GitHub Release 并上传附件。
4. 打包后再用 `apksigner` 补一次 v1+v2+v3 签名并硬校验；Release 正文附带 APK 的 SHA-256 便于比对下载完整性。

> Release 产物使用固定签名（证书 SHA-256 见上），仅用于测试分发，不可直接上架应用商店。

关于签名方案：`minSdk` 为 26 时 AGP 只产出 v2 签名（`META-INF` 中没有 `.SF`/`.RSA`），部分只认 JAR 签名的安装器会报「该安装包未包含任何证书」，所以 CI 会在 AGP 签名之后用 `apksigner sign --v1-signing-enabled true` 把 v1 补齐。本地直接 `assembleRelease` 得到的 APK 仍只有 v2+v3，需要交给旧设备安装时同样要补签：

```bash
apksigner sign --ks ~/.android/sky-weather.keystore --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias skyweather --v1-signing-enabled true \
  --out app-signed.apk app/build/outputs/apk/release/app-release.apk
```

## 数据来源

- 天气预报与空气质量数据由 [和风天气](https://www.qweather.com/) 提供，接口失败时依次降级到腾讯天气与 [Open-Meteo](https://open-meteo.com/)；腾讯与 Open-Meteo 只作兜底，Open-Meteo 的 AQI 为美国标准并在界面上标注。
- 全国省市区县坐标数据打包于 `app/src/main/assets/china_regions.json`。
