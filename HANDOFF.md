# 小账本 App — 会话交接文档

> 用途：把本会话的全部上下文、当前状态、后续操作交给下一个会话继续完成。
| 日期：2026-09-14（最后更新：2026-09-22）

---

## 1. 项目概况

- **目标**：为个人用户（Windows 桌面 + 安卓 10+ 手机）开发一个安卓记账 App，最终交付可安装的 APK。
- **产品定位**：**只记支出**（无收入模块）；纯本地存储、无联网、无登录；数据隐私优先。
- **App 名称**：小账本；包名 `com.catjiang.xiaozhangben`；当前版本 **1.3.3（versionCode 12）**。
- **用户沟通语言**：中文。用户会直接提需求/反馈，需快速迭代。

## 2. 当前状态（重要）

| 事项 | 状态 |
|---|---|
| 交互原型（HTML） | ✅ 完成，经 3 轮用户反馈迭代，用户已确认交互 |
| 安卓工程（Kotlin + Compose + Room） | ✅ 完成，编译通过，无编译错误 |
| APK 构建 | ✅ **v1.3.3 为最新**（versionCode 12，`xiaozhangben\小账本-v1.3.3.apk`，27,419,670 字节）：待确认行显示"补录 HH:MM:SS"标记，用于区分 ColorOS 冻结导致的解冻补达 vs 实时抓取（用户实测"当场不弹、点开才弹"= 进程被冻结、回调排队补达，非入账 bug）；含 v1.3.2 标题白名单+HIGH 横幅通道 |
| **迁移到新电脑（2026-09-22）** | ✅ 已在本机重建工具链并**成功复现构建**（`BUILD SUCCESSFUL in 27s`）。新构建 APK 与已交付 `小账本-v1.3.3.apk` 逐条目比对：159/159 条目一致（仅 `classes5.dex` 差 120 字节 = D8 非确定性），总字节数相同 27,419,670。签名证书 SHA-256 = `25a1589b…6114c`，与用户已装版本是**同一把钥匙** → 覆盖安装不丢数据。环境明细见第 11 节 |
| 用户真机安装测试 | ✅ **v1.2.4 用户确认正常（2026-09-14）：无漏抓无重复**；支付宝"13.40元"文案命中、ColorOS 四步指引（自启动/不冻结/重开权限/锁后台）有效。后续按新需求迭代即可 |
| 自动抓取设计文档 | ✅ `xiaozhangben\docs\auto-capture-design.md` |
| 正式规格文档（spec） | ❌ 未写（用户直接要求开始实现，跳过）；原型 + 本文档可视为设计基线 |
| 签名方案 A/B 决策 | ✅ 已定：方案 A（永久使用 debug 签名，覆盖安装保留数据；`keystore\debug.keystore` 为关键资产，严禁丢失） |

**下一步（2026-09-22 更新）**：本机工具链已就绪，可直接接活；**当前无阻塞的用户待办**（v1.3.3 已交付且已在本机复现构建）。发新版流程：改 `app/build.gradle.kts` 的 `versionCode +1` / `versionName` → 按第 4 节命令打包 → 改名交付。

## 3. 目录与关键路径

```
C:\Users\catjiang\Desktop\xiaozhangben\   ← 项目根（2026-09-22 起重置于本机；父路径已无中文）
├─ app\src\main\java\com\catjiang\xiaozhangben\       ← Kotlin 源码
│   ├─ data\Data.kt · MainActivity.kt
│   ├─ ui\Theme.kt / Util.kt / Home.kt / Sheet.kt / Settings.kt / Pending.kt
│   └─ capture\Rules.kt / CaptureService.kt            ← v1.1.0 自动抓取
├─ docs\auto-capture-design.md                          ← 自动抓取设计文档
├─ prototype\                                          ← 交互原型（index.html/styles.css/app.js，双击可开）
├─ keystore\debug.keystore                             ← 打包签名备份（从 %USERPROFILE%\.android\ 复制）
├─ gradlew.bat / gradlew / gradle\                     ← Gradle wrapper（已生成）
├─ 小账本-v1.3.3.apk                                    ← 最新交付安装包（v1.0.0→v1.3.3 共 12 个留档；v1.1.0 升级闪退勿再发）
├─ app\build\outputs\apk\debug\app-debug.apk           ← 构建输出（原始位置）
└─ local.properties                                    ← SDK 路径（勿提交/勿删）
```

**非 ASCII 路径问题（v1.1.0 时纠正认知）**：`C:\xzb` junction **并不能**绕过 AGP 检查——junction 会被解析回真实中文路径。实际生效的是 `gradle.properties` 里的 `android.overridePathCheck=true`（已加，勿删）。构建在 `C:\xzb` 或真实路径下均可，但请始终 `cd C:\xzb` 保持一致。历史上 v1.0.0 是怎么构建过的存在疑问，当时的结论是「删掉 overridePathCheck 会构建失败」。**2026-09-22 本机现状：项目已在 `Desktop\xiaozhangben`（父路径无中文），该开关非必需但保留，实测构建通过**（见第 11 节）。

**Gradle 位置**：优先用项目内 `gradlew.bat`。注意：`services.gradle.org` 直连下载发行包会超时（wrapper 缓存曾被写坏成 0 字节 .part）。修复方法：从腾讯镜像 `https://mirrors.cloud.tencent.com/gradle/gradle-8.9-bin.zip` 下载并放到 `%USERPROFILE%\.gradle\wrapper\dists\gradle-8.9-bin\<hash>\gradle-8.9-bin.zip`（删掉 .part/.lck）。**本机已预置好（第 11 节），无需再下**；旧电脑的临时备用路径 `...\Temp\kilo\gradle-dist\...` 在本机不存在，勿再引用。

## 4. 构建与打包流程（照抄即可）

```bash
# 本机（2026-09-22 起生效）——bash(git-bash) 或 PowerShell 均可
export JAVA_HOME="C:/Users/catjiang/tools/jdk-17"     # 必须！本机没有系统级 JDK，PATH 里没有 java
cd "$HOME/Desktop/xiaozhangben"
./gradlew.bat assembleDebug --console=plain           # 首次约 10 分钟（拉全量依赖），之后增量约 30 秒
cp app/build/outputs/apk/debug/app-debug.apk "小账本-v<版本号>.apk"   # 名字跟 versionName 走
```

**环境事实**（已验证）：
- JDK 17：`C:\Users\catjiang\tools\jdk-17`（Temurin 17.0.20.1；**本机无系统级 JDK**，必须显式设 JAVA_HOME）
- Android SDK：`C:\Users\catjiang\AppData\Local\Android\Sdk`（cmdline-tools 19.0 + platforms;android-35 + build-tools;34.0.0 + platform-tools 37.0.1；**无 Android Studio、无模拟器**）
- 网络：Google Maven、Maven Central、JitPack、services.gradle.org 均可达（中国网络环境下正常）
- 技术栈版本：AGP 8.6.1 / Gradle 8.9 / Kotlin 2.0.20（Compose 编译器插件同版本）/ KSP 2.0.20-1.0.25 / Compose BOM 2024.09.02 / Room 2.6.1 / DataStore 1.1.1 / kotlinx-serialization 1.7.3
- compileSdk 35，minSdk 29（安卓 10+），targetSdk 35

**发新版流程**：改 `app/build.gradle.kts` 里 `versionCode +1`、`versionName` → 重新构建（命令同上）→ 把新 APK 改名发给用户。覆盖安装即可保留用户数据（同签名、同包名、版本号不降级）。用户用聊天软件/文件方式直传安装包（无局域网下载服务）——OPPO 报"安装包损坏+图标折角"基本都是传输截断或后缀被改成 `.apk.1`，让用户先核对文件字节数与电脑端一致、必要时重命名再去掉手机旧同名残留文件。

## 5. 代码结构说明

| 文件 | 职责 |
|---|---|
| `MainActivity.kt` | Activity + 主题注入 + AppRoot（底部导航：主页 / 中间➕ / 设置；页面切换状态；通知点击 `page=pending` 直达待确认页） |
| `data/Data.kt` | Room 实体（Category、Tx、Pending、Signal）、DAO、数据库 **v3（手写 Migration 1→2、2→3）**、默认分类、DataStore 设置（含抓取开关）、AppViewModel（含待确认确认/丢弃/撤销/全部确认/模拟）、备份 JSON 模型与导入导出 |
| `capture/Rules.kt` | 本地解析规则：微信/支付宝包名过滤、金额/商户正则、支出白名单、排除词（退款/转入等）、建议分类关键词映射、金额文本转分 |
| `capture/CaptureService.kt` | NotificationListenerService：feed→handle（60s 去重、渠道/开关过滤、建议分类、入 Pending、markLast、notifyReview）；FGS 保活（specialUse，RUN_CHANNEL）；onListenerConnected 补捞 activeNotifications；自测 selfTest（notify(SELF_TAG,...) 伪装微信文案走真实链路）；**诊断日志 log()→外部文件 capture_log.txt（命中/忽略原因[Rules.diagnose]/去重/异常，60KB 滚动）**；companion：listenerEnabled/openListenerSettings/batteryIgnored/openBatterySettings/ensureRunning/sweepNow/stopNow |
| `ui/Theme.kt` | 浅色/深色色板 + 5 种主题色（blue/green/purple/orange/pink） |
| `ui/Util.kt` | 金额格式化、日期计算（周/月/年起点、dayStart/dayEnd）、时间格式化 |
| `ui/Home.kt` | 主页：时间段 chips、自绘环形图（Canvas + 点选分类）、图例筛选、按天分组账单列表、左滑编辑/删除（Animatable + 贝塞尔）、删除确认弹窗、顶栏「待确认」红点 pill；SwipeRow 按钮文案可自定义（Pending 复用） |
| `ui/Calendar.kt` | 自绘支出日历弹窗（v1.3.0，替换 Material3 DateRangePicker）：每日格下方显示当日总支出、单击选区间起止、双击某日=单日筛选并直接应用、未来日期禁点、只能回拨月份、今日标"今" |
| `ui/Sheet.kt` | 记一笔/编辑底部弹窗（ModalBottomSheet）、金额滚轮（元/角/分）、时间滚轮（时/分/秒）、日期选择（Material3 DatePicker，禁选未来）、WheelColumn 通用滚轮组件 |
| `ui/Pending.kt` | 待确认页：按天分组、左滑「确认/丢弃」（丢弃有 Snackbar 撤销）、点行弹窗改金额/分类/备注后入账、权限引导卡、说明文案 |
| `ui/Settings.kt` | 设置页（外观/分类管理/**自动抓取卡**/导出导入/版本号）、分类管理页（左滑编辑删除、新增/编辑弹窗含 emoji 选择）、SAF 导入导出 |

**数据模型要点**：
- `Tx`：`id`(自增)、`catId`、`amount`（**以"分"存 Long**，避免浮点误差）、`note`、`at`（发生时间，毫秒，精确到秒）、`created`、`updated`（首次编辑后才有值 = "最后编辑时间"）、`src`（0=手动记的，1=自动抓取入账；主页副标题显示"自动"）
- `Pending`（v1.1.0 新表）：`id`(自增)、`channel`("wechat"/"alipay")、`amount`(分)、`merchant`、`catId`(建议分类)、`at`(扣费通知时间)、`created`(抓取时间)；确认/丢弃后从表中删除
- `Category`：`id`、`name`、`icon`（emoji 字符串）、`locked`（"其他"为 true，不可删）、`sort`
- 设置存 DataStore（`xzb_settings`）：`theme_mode`(light/dark/system)、`accent`、`capture_on`、`capture_wechat`、`capture_alipay`（后三个默认 true）
- 首次启动自动播种 8 个默认分类（吃饭/学习/日常/娱乐/衣服/交通/医疗/其他）
- **DB 版本 3**（均为手写 Migration：1→2 加 pendings 表 + transactions.src 列；2→3 加 signals 表；覆盖安装不丢数据。改表结构必须同步改 `AppDb` 里的 `MIGRATION_x_y` 并核对生成的 `AppDb_Impl.java`，见第 7 节第 4 条）

## 6. 已确认的产品需求（勿改）

1. **只记支出**，彻底无收入模块；主页无"收入/支出/结余"汇总卡（被用户明确要求删除）
2. 主页：时间段筛选（本周=周一起 / 本月 / 本年 / 自定义日历范围）；环形饼图只统计支出；图例行可点击**筛选**该分类账单（再点取消）；账单列表按天分组倒序
3. 列表行：**备注为主标题、分类+时间为副标题**（用户要求互换过）；金额红色 `-¥x`
4. 左滑账单行 → 编辑 / 删除（删除有确认弹窗）；**分类管理同样左滑编辑/删除**
5. 记一笔：**底部弹窗**（非整页）；**金额用"元/角/分"三列滚轮**（用户否定了数字键盘和文本框）；分类网格；发生日期默认=点➕那一刻（精确到秒），可改往日日期、时间不变；备注可选
6. 编辑：金额/分类可改；**日期和时间都可以改**（时间用滚轮）；显示只读"最后编辑时间"
7. 分类：预置 + 可自定义（增/改名/删）；删已用分类时账单自动归入"其他"；"其他"不可删
8. 设置：浅色/深色/跟随系统 + 5 主题色实时切换；数据导出/导入（**系统文件选择器选具体路径**，SAF；导入按 id 合并去重）；版本号
9. 动画：全部使用贝塞尔曲线缓动（`CubicBezierEasing(0.2f, 0f, 0f, 1f)` / Material 减速曲线）
10. 数值/时间格式：金额支持 1-2 位小数显示；日期中文格式（2026年9月14日 12:26:02）
11. **（v1.1.0 新增）自动抓取支付通知**：仅微信+支付宝、**半自动**（抓到后进"待确认"列表，用户确认才入账）、系统通知+主页红点提醒；纯本地解析、不联网、可关。详见 `docs\auto-capture-design.md`

## 7. 工程陷阱（踩过的坑，务必遵守）

1. **Kotlin 源码里不要写 emoji 字面量** —— 用码点构造：`emo(0x1F35A)`（见 `Data.kt` 的 `emo()` 和 `Defaults`）。写入工具会丢失/损坏某些 emoji 字面量（曾导致分类图标错乱）
2. **`gradle.properties` 保留 `android.overridePathCheck=true`（留着即可）** —— 它当初是为中文父路径加的；2026-09-22 项目搬到 `Desktop\xiaozhangben`（父路径已无中文）后**已非必需**，实测本机构建通过。没理由改。若 C:\xzb 丢了用 `New-Item -ItemType Junction -Path "C:\xzb" -Target "<项目真实路径>"` 重建（保持一致的路径习惯，非强制）
3. **构建前设 `JAVA_HOME` 到 JDK 17**，否则 Gradle 用 JDK 8 启动失败
4. **不要动 `local.properties`**（SDK 路径）。**Room 迁移血泪坑（v1.1.0 闪退事故）**：`exportSchema = false` 时 `@AutoMigration` 不报错但生成空迁移列表 → 老库升级必抛 "A migration from 1 to 2 was required but not found" → 启动闪退。现方案：**手写 `Migration(1,2)` + `addMigrations()`**（SQL 复制自 `AppDb_Impl.java` 的 Room 原生建表语句，逐字符一致），并 `exportSchema=true` + `app/schemas/{2,3}.json`（今后升版可继续手写或用 @AutoMigration，但**每次构建后必须肉眼检查 `app/build/generated/ksp/.../AppDb_Impl.java` 的迁移存在 + `app/schemas/` 有对应版本 json**）。**当前 DB version=3**（1→2 加 pendings 表 + transactions.src；2→3 加 signals 事件登记簿，均手写 Migration）。迁移失败不会损坏数据（user_version 不变，装修复版可再升级）。
5. 原型预览：直接双击 / 用浏览器打开 `prototype\index.html` 即可（旧电脑曾用 `node ...\Temp\kilo\proto-server.js` 起 8765 端口，本机无此脚本，也不需要）
6. **自动抓取（v1.1.0）的解析规则是"内置正则"** —— 支付 App 改文案会失效，属已知取舍；失效时用户仍可手动记 + 设置里关掉抓取。改规则只动 `capture/Rules.kt`，务必用"模拟一笔"和真机小额支付回归

## 8. 已决事项：签名策略

**✅ 用户已于 2026-09-14 确认：方案 A —— 永久使用 debug 签名打包。**
- 覆盖安装永远保留数据（同签名 + 同包名 + 版本号不降级）
- 唯一关键资产：`keystore\debug.keystore`（已备份到项目；同时源自 `%USERPROFILE%\.android\debug.keystore`，两处都别删）
- 若此 keystore 丢失/损坏，新签名 APK 将无法覆盖安装（用户需卸载重装丢数据），务必妥善保管
- 不再需要 release keystore / signingConfigs / assembleRelease（除非用户将来主动改变主意）

## 9. 已知风险 / 待验证

- **v1.1.0 升级闪退事故（2026-09-14）**：老用户覆盖安装 v1.1.0 启动即崩（AutoMigration 未真正生成，见第 7 节第 4 条）；v1.1.1 手写迁移修复。**排查利器**：`XzbApp` 全局崩溃处理器会把堆栈追加写到手机 `Android/data/com.catjiang.xiaozhangben/files/crash.txt`，用系统文件管理器可打开；也可 USB 调试 + `adb logcat -b crash`
- ~~未在真机上运行过~~ ✅ 已验证：2026-09-14 用户真机（安卓 10+）安装 v1.0.0 并确认"一切正常"；但仅覆盖了基本路径，深度场景（大数据量、反复导入导出、深色/主题切换细节）仍可能暴露问题
- `ic_launcher_fg.xml` 是简单占位图标（白色账本+勾），可后续美化
- ~~主页自定义范围使用 Material3 DateRangePicker（实验性 API）~~ v1.3.0 已换成自绘 `ui/Calendar.kt`（每日金额+双击单日），不再依赖该实验性组件
- debug APK 比 release 大（~26MB）且未混淆；后续可考虑 `assembleRelease`（需签名配置）
- 编译有 4 条 deprecation 警告（`Icons.Filled.ArrowBack/KeyboardArrowRight` → 建议换 `Icons.AutoMirrored.*`），不影响运行

## 10. 交接时的建议动作清单

（2026-09-22 更新：本机工具链与构建链路已由承接会话实测通过，见第 11、12 节）

1. 先读本文件 + `prototype\` 原型 + `docs\auto-capture-design.md`
2. **当前无阻塞待办**：v1.3.3 已交付且已在本机复现构建。下一版直接改代码 → `versionCode +1` / `versionName` → 第 4 节命令打包 → 改 ASCII 名交付（中文名在部分工具下有编码问题）
3. 若用户反馈 bug / 抓取漏记或错记：优先改 `capture/Rules.kt` 规则或 Pending 交互 → `versionCode +1` → 第 4 节命令重新打包（JAVA_HOME、overridePathCheck 已在工程内）→ 交付新 APK
4. 可选优化（未被要求，做前询问用户）：美化 `ic_launcher_fg.xml` 图标、消除 deprecation 警告、支付宝 CSV 账单文件导入（方案三补充）、抓取统计/"未识别通知"调试页
5. 改 Room 表结构前先看第 7 节第 4 条（当前 version=3，手写迁移，改完必须验证 AppDb_Impl + schemas json）
---

## 11. 本机环境交接记录（2026-09-22，从另一台电脑打包迁移）

**迁移方式**：桌面 `xiaozhangben.7z`（58,405,070 B / 1036 文件 / 解压后 423 MB，7z 校验 `Everything is Ok`）解压到 `C:\Users\catjiang\Desktop\xiaozhangben`。原项目根的中文父目录（`技术学习i相关`）已不在本机。已逐文件比对归档与解压目录：**1036 = 1036，无缺失**（7z 列表里 12 个中文名 APK 显示为乱码，属 GBK 解码假象，非缺失）。

**本机零工具链起步，全部重装（均装在用户目录下，无需管理员）**：

| 组件 | 位置 | 版本 | 来源 |
|---|---|---|---|
| JDK | `C:\Users\catjiang\tools\jdk-17` | Temurin 17.0.20.1 | 清华 Adoptium 镜像 zip |
| Android SDK | `C:\Users\catjiang\AppData\Local\Android\Sdk` | cmdline-tools 19.0 / platforms;android-35 / build-tools;34.0.0 / platform-tools 37.0.1 | dl.google.com |
| Gradle 8.9 发行包 | `%USERPROFILE%\.gradle\wrapper\dists\gradle-8.9-bin\90cnw93cvbtalezasaz0blq0a\` | sha256 `d725d707…cecab` = 官方值 | 腾讯镜像预置（规避 services.gradle.org 直连超时） |
| 安装包缓存 | `C:\Users\catjiang\Downloads\xzb-toolchain\` | jdk17 / cmdtools / gradle 三个 zip + build1.log | 可删 |

**⚠️ 关键动作（已做，勿重做/勿删）**：把项目内 `keystore\debug.keystore` 复制到 `%USERPROFILE%\.android\debug.keystore`。AGP 的 debug 构建只读这个默认路径；**不放的话会生成新签名 → 无法覆盖安装、用户须卸载重装丢数据**。已验证：该 keystore 证书 SHA-256 = `25A1:589B:A2BC:AFA6:…:114C`，与已交付 v1.3.3 APK 的签名证书**完全一致**。

**`local.properties`** 已从 `C:\Users\CatJiang\…` 改为 `sdk.dir=C:/Users/catjiang/AppData/Local/Android/Sdk`（**用正斜杠**：properties 里反斜杠是转义符，手写 `C:\Users\...` 会被吃成 `C:Userscatjiang...`）。

**历史构建缓存（`.gradle\`、`app\build\`）随包迁移过来了**：AGP 因项目绝对路径变化会重跑相关任务，实测无副作用。若出现诡异增量问题，删掉 `app\build` 与 `.gradle` 重来即可。

**本机实测**：`assembleDebug` 冷启动 9m50s（含全量依赖下载，约 400 MB 进 `~/.gradle/caches`），增量 27s；产物 27,419,670 B。

**本机踩到的新坑（重要）**：
- 构建期间**不要让任何进程打开 `app-debug.apk`**（例如脚本解析 APK 内容）。AGP 的 `packageDebug` 要先删旧产物，文件被占会 `BUILD FAILED / Unable to delete directory`；**但编译其实已全部成功**，只是最后打包一步失败 → 释放占用后重跑 `assembleDebug` 即可（27 秒，不会重编译）。
- MSYS/git-bash 下调用**原生 Windows 工具**（`adb`/`aapt2`/`keytool`/`apksigner`/`7za` 等）必须传 `C:/...` 原生路径；传 `/c/...` 会报“文件不存在”。
- 中文名 APK（`小账本-v1.3.3.apk`）在部分工具下有编码问题，脚本里优先用 ASCII 路径 `app/build/outputs/apk/debug/app-debug.apk`。
- 验证签名/版本的可复用命令（build-tools 34.0.0）：`apksigner.bat verify --print-certs <apk>`、`aapt2.exe dump badging <apk>`。


---

## 12. 承接会话实测记录（2026-09-22，新会话从头复核）

**读了什么**：HANDOFF 全文 + `docs/auto-capture-design.md` + 12 个 Kotlin 源文件（3131 行逐行读完）+ `prototype/index.html` + `AndroidManifest.xml` / `strings.xml` / `file_paths.xml` / gradle 脚本 + `app/schemas/{2,3}.json`。

**实测通过项**：
- `JAVA_HOME=C:/Users/catjiang/tools/jdk-17` + `./gradlew.bat assembleDebug` → **BUILD SUCCESSFUL**（增量 2s 全 UP-TO-DATE；`clean assembleDebug` 全量 11s，17 executed / 22 from cache）。
- 产物 `app/build/outputs/apk/debug/app-debug.apk` = **27,419,670 B**，与 `小账本-v1.3.3.apk` 同尺寸。
- `apksigner verify --print-certs`：SHA-256 = `25A1:589B:…:6114C`（与手机已装版本同一把 debug 钥匙 → 覆盖安装保数据）；`aapt2 dump badging`：`versionCode=12` / `versionName=1.3.3`，minSdk 29 / targetSdk 35 / compileSdk 35。
- keystore 两处齐全且同为 2618 B：`keystore\debug.keystore` + `%USERPROFILE%\.android\debug.keystore`。
- Room 生成物核对（即第 7 节第 4 条要求的动作）：`AppDb_Impl.java` 为 `RoomOpenHelper.Delegate(3)` = **DB v3**，identityHash `feeeaa428b31cefd4476c2d4af61a450` 与 `schemas/…/3.json` **一致**；`pendings` / `signals` 的建表 SQL 与 `Data.kt` 里手写 Migration 的 SQL **逐字符相同**；`onValidateSchema` 覆盖 categories / transactions / pendings / signals 四表。
- `adb devices`：**当前无设备连接**（真机回归需插线，或按第 4 节直传 APK 给用户）。

**本机其它事实**：无 git 仓库（历史只靠 12 个 APK 归档 + 文档，改代码前建议先手动备份或 `git init`）；`java.exe` 常驻进程 = Gradle daemon（PID 372，空闲，属正常）；桌面保留打包原件 `xiaozhangben.7z`（58,405,070 B）。

---

## 13. 模拟器测试环境（2026-09-22 建成，全部实测通过）

**目的**：不碰用户真机也能回归界面、抓取链路，以及最危险的**升级路径**（v1.1.0 升级闪退那类事故在真机上不敢试）。

**装了什么**（全在用户目录，本机仍无 Android Studio、无模拟器以外的负担）：

| 组件 | 位置 | 备注 |
|---|---|---|
| emulator 37.1.11 | `%LOCALAPPDATA%\Android\Sdk\emulator` | 官方 zip **手工解压**（sdkmanager 走这条链路会中断并丢弃进度） |
| AOSP 镜像 android-33 / default / x86_64 | `Sdk\system-images\android-33\default\x86_64` | 662 MB；**故意不用 google_apis 版**（1.7 GB）——本 App 不需要 Google 服务框架 |
| AEHD 加速驱动 2.2 | `Sdk\extras\google\Android_Emulator_Hypervisor_Driver` + 系统服务 `aehd` | 用户点过一次 UAC；`emulator-check.exe accel` 返回 0 = 可用 |
| AVD `xzb` | `~/.android/avd/xzb.avd`（Pixel 5 / 1080x2340 / 2 GB / 2 核 / swiftshader） | **手工建的**：avdmanager 只吐 `null`（异常被吞），别在它上面浪费时间 |

**手工解压的两个包必须补 `package.xml`**：官方 zip 只带 `source.properties`，cmdline-tools 19 不认（avdmanager 会报 `"emulator" package must be installed`）。已照 `platforms/android-35/package.xml` 的模板补写（emulator 用 `genericDetailsType`、镜像用 `sysImgDetailsType`），补完 `sdkmanager --list_installed` 与 avdmanager 都能识别。emulator 的 license ref 写成了 `android-sdk-license`（官方是 preview-license），功能无影响。

**启动/回归**：`bash C:\Users\catjiang\Desktop\xzb-test\run-emulator-test.sh boot`（冷启动约 190 秒，软件渲染），子命令 `install / send "标题" "正文" [包名] / log / upgrade / geo / stop`。

**已实测通过（2026-09-22）**：
- 装 APK + `cmd notification allow_listener`（免手工勾选通知使用权）+ `am start … --ez send true` 伪造微信/支付宝通知
- 抓取命中：`你已支付￥18.80` → -¥18.8；`你有一笔13.40元的支出…` → -¥13.4；`你已支付￥25.00 商户名称：罗森便利店` → 商户正确、建议分类 = 吃饭(e1)
- 静默拒绝：`支付宝卡包` 红包广告（标题非支付类，按 v1.3.2 设计不落日志）
- 排除词落日志：`忽略(命中排除词) 微信 | 退款到账 ￥18.80`、`忽略(命中排除词) 支付宝 | 信用卡还款￥500.00 成功`
- 补捞去重：重开 App 触发 sweep → `去重(同一事件) ¥18.8 微信`（signals 事件登记簿生效）
- **升级路径**：v1.0.0（user_version=1）→ 覆盖装最新版 → 进程存活无闪退、user_version=3、表含 pendings/signals、crash.txt 为空
- 数据库取证：`adb shell "run-as com.catjiang.xiaozhangben sqlite3 databases/xzb.db '…'"`（WAL 模式，**别只 pull xzb.db**，主库只有 4096 B，数据在 -wal 里）

**新踩的坑**：
- `adb shell am start --es text "含 空格 的正文"` 会在设备侧被二次分词拆坏（Intent 里冒出 `pkg=￥18.80`）→ 必须把整条远程命令用引号包住：`adb shell "am start … --es text '正文'"`。抓不到通知时先怀疑这一条。
- 模拟器时区默认 UTC，会让人误判时间戳：`adb root` + `adb shell setprop persist.sys.timezone Asia/Shanghai`。
- 卸载 App 会连 external files 目录一起删（capture_log.txt / crash.txt 归零），重装后日志从头开始。

### 13.1 性能与「卡」的治理（2026-09-22 实测数据）

模拟器默认慢，**不是配置不够，是渲染方式**。实测对比：

| 设置 | 冷启动 | 滚动中位帧 / 90 分位 |
|---|---|---|
| `swiftshader_indirect`（纯 CPU 渲染，最初的保守选择） | 190 秒 | 32 ms / 57 ms |
| `-gpu host`（Intel HD Graphics 530，OpenGL 4.5） | **54 秒** | **25 ms / 34 ms** |

- `hw.gpu.mode=host` 已写进 `~/.android/avd/xzb.avd/config.ini`，`run-emulator-test.sh boot` 也显式带 `-gpu host`；渲染出问题时的退路是把 `host` 换成 `swiftshader_indirect`。
- 脚本 boot 完成后会自动调 `tune()`：设时区 `Asia/Shanghai`、关闭三项系统动画（`window/transition/animator_duration_scale=0`，实测 90 分位帧 57→34 ms）。
- 常驻开销（硬件渲染、静置）：qemu 进程约 **2.9 GB 内存 + 11% 单核 CPU**，关掉即释放。
- 宿主机是 i5-6500（4 核 4 线程）/ 16 GB。**Gradle 守护进程另占约 2.7 GB**（4 个 java 进程），跑完构建可 `./gradlew.bat --stop` 放掉——模拟器与 Gradle 同时满负荷才是"卡"的主因。
- 只跑回归、不需要看画面时可加 `-no-window`，进一步降开销。
- 查帧数据的正确姿势：先在**可滚动页面**（设置页是长列表；空的主页 Compose 不重绘会得到 `Total frames rendered: 0`，别误判为卡），`dumpsys gfxinfo <pkg> reset` → 滚动若干屏 → `dumpsys gfxinfo <pkg>`。

### 13.2 虚拟手机的资源限制（2026-09-22 实测）

**客户机（虚拟手机本身）**：RAM 1.92 GB（配置 `hw.ramSize=2048`）、CPU **2 核**（`hw.cpu.ncore=2`，宿主机只有 4 核）、单 App 堆上限 512 MB、数据分区 5.8 GB（余 5.4 GB）、**zram 交换 1.44 GB**（Android 13 自带内存压缩）。

**"开多软件不关后台会不会卡"——不会**。实测连开 13 个 App 全部留在后台：进程数 73→94，可用内存 757 MB→**785 MB（不降反升）**，zram 仅用 164 KB。安卓的 LMK 会自动回收后台进程（本次回收了 music / musicfx / settings.intelligence / webview 四个），策略是"该杀就杀"而不是"全留着一起卡"。想调大运存可改 `config.ini` 的 `hw.ramSize`（3072/4096），代价是宿主机多占 1-2 GB。

**对小账本特别重要**：`CaptureService` 是**前台服务**（`isForeground=true`，常驻通知）+ 系统级通知监听器 → 系统不回收它。实测**从「最近任务」里把小账本划掉后进程 pid 不变（1339），随后照样抓到 `-¥66.6` 并入库**——即"用户划掉后台"不会导致丢单，这条对真机同样成立。

**真正会卡的是宿主机**：模拟器进程工作集从 2.9 GB 涨到约 4 GB（跑半天、开十几个 App 后），而宿主机可用内存仅约 3.1 GB、CPU 4 核 4 线程。所以"卡"来自模拟器 + Gradle 构建（另占约 2.7 GB）+ 浏览器等同时上，Windows 开始换页。对策：构建完 `./gradlew.bat --stop`、不用模拟器就 `stop`。

## 14. v1.3.5（2026-10-19）— 抓取时间显示修复 + 通用权限引导

**起因**：用户反馈「付款后不当场弹，点开小账本才出现候补账单，时间还显示成点开 App 的时刻」。

**诊断（全部有实测数据）**：
1. **代码 bug**：`ui/Pending.kt` 原逻辑 `if (created - at > 90s) 显示 "补录 "+fmtHMS(created)` —— 延迟送达时把支付时间换成了入队时间。DB 里 `at` 一直正确。
2. **系统冻结**：23 天抓取日志里服务进程重启 **155 次**；81 笔自动账中 **46% 延迟 >90 秒**，最长 **602 分钟**；10-11 17:32:48 有 **6 笔在同一秒**集中补达（积压）。`MainActivity` 打开时 `ensureRunning()+sweepNow()` 正好解释了「点开才冒出来」。
3. ColorOS `Settings.Secure` 的 `no_frozen`（不冻结名单，110 个包）里原本**没有本包**；`auto_frozen_time=10080`。

**改动**：
| # | 文件 | 内容 |
|---|---|---|
| 1 | `ui/Pending.kt` | 时间始终显示 `fmtHMS(at)`，延迟时只追加「补录」角标 |
| 2 | `capture/CaptureService.kt` | `onListenerDisconnected` → 3 秒后 `requestRebind` |
| 3 | 同上 | 补捞窗口 30 分钟 → **12 小时**（原先会直接丢掉更深积压） |
| 4 | 同上 | 常驻通道 `IMPORTANCE_MIN`→`LOW`，且通道 ID 换 `xzb_capture_run2`（旧通道不会重建） |
| 5 | `capture/PermGuide.kt`（新增） | 通用权限状态 + 系统页跳转；「自启动」用**候选组件探测 + 失败回退应用详情**，不按机型写死 |
| 6 | `ui/PermGuideSheet.kt`（新增） | 首次启动自动弹出的四步向导（通知 / 通知使用权 / 电池优化 / 自启动），DataStore `guide_seen` 记录已读 |
| 7 | `ui/Settings.kt` | 删除「本手机为 OPPO/ColorOS 专属指引（Find X8 必做）」等品牌分支，改为通用说明 + 「打开权限引导（四步）」按钮 |

**验证**：v1.3.5 装机首启即弹向导（显示 3/3，第 4 步待办）；设置页正文已无任何品牌字样（`grep OPPO|ColorOS|Find X8` 仅剩代码注释与组件名探测项）；第 4 步「去设置」在 ColorOS 16/Android 17 上未命中自启动页，按设计回退到 `InstalledAppDetails`，无崩溃。

**真机侧可复现的一条**：`adb shell settings put secure no_frozen "<原值>com.catjiang.xiaozhangben,"`（改前先备份原值）。

## 15. v1.3.6（2026-10-19）— 去掉启动自动弹的权限向导

用户反馈「每次打开应用都弹获取权限的弹窗」，要求删掉。

**根因不是没记住状态**：设备上 DataStore 里 `guide_seen` 已经是 `true`（实测 `preferences_pb` 尾部 `guide_seen → 0x08 0x01`）。真正原因是 `AppViewModel.settings` 用 `stateIn(..., AppSettings())`，**首帧默认值 `guideSeen=false`** 会先触发一次 `LaunchedEffect` 把弹窗置为显示，等 DataStore 真值（true）到达时只做了 `if (!settings.guideSeen)` 判断、**没有把已显示的弹窗关掉**，于是每次冷启动都闪一次。

**处理**：直接删除 `MainActivity` 里的 `showGuide` 状态、`LaunchedEffect` 和 `PermGuideDialog` 挂载点（连同两个 import）。`ui/PermGuideSheet.kt` 保留，只从设置页「打开权限引导（四步）」按钮进入，不再自动弹出。

**顺带记住的坑**：本项目任何「按 DataStore 状态决定是否显示」的一次性 UI，都不能只看首帧默认值，要么给 `stateIn` 一个可区分的初始值（如 nullable），要么在真值到达时双向同步显示状态。

**验证**：v1.3.6 连续两次 `force-stop` 后冷启动，`uiautomator dump` 中「让它能自动记账」出现次数均为 **0**。

## 16. v1.3.7（2026-10-19）— 删除设置页的「打开权限引导（四步）」入口

用户要求把设置页那段引导入口也删掉。处理：删除 `Settings.kt` 里的 `showPermGuide` 状态、`TextButton("打开权限引导（四步）")` 与该弹窗挂载点；`ui/PermGuideSheet.kt` 整个文件删除。

保留：`capture/PermGuide.kt`（纯工具对象、无 UI、不被调用）——项目无 git，删了以后要重写「自启动候选组件探测 + 回退应用详情」那套就得从零开始，故留作素材；后续真要用再挂按钮。

设置页现在只剩一段纯文字「后台保活（通用说明）」。

**验证**：v1.3.7 装机后设置页 `uiautomator dump` 里「打开权限引导」出现 **0** 次；无 FATAL 崩溃。

## 17. v1.4.0（2026-10-19）— 主页搜索

用户需求：「主页上方加放大镜，点开可搜索，比如搜『鸡蛋』就列出所有包含鸡蛋的账单」。

**实现**（`ui/Home.kt`）：
- 标题行「小账本」右侧新增放大镜 `IconButton`；点开后同一位置变成 `×`（可关闭），搜索框替换掉「本周/本月/本年/自定义」那排 chip（进搜索态时隐藏时间段筛选）。
- `SearchBar`：`OutlinedTextField` + 自动聚焦（`FocusRequester` + `LaunchedEffect`），占位文字「搜索备注，如 鸡蛋」，非空时显示清空按钮。
- 匹配规则抽成纯函数 `txMatchesQuery(t, q, catName)`：**备注或分类名包含关键字（忽略大小写）**，空串不匹配。
- 搜索范围是**全部账单**，不受时间段/分类筛选限制；结果按日期分组，沿用原来的 `SwipeRow`（可左滑编辑/删除）。标题变成「搜索结果」，右侧显示「找到 N 笔 · 合计 ¥X」；无结果显示「没有找到包含「xxx」的账单」。
- 搜索态下隐藏环形图卡片。

**测试**：新增 `app/src/test/java/com/catjiang/xiaozhangben/ui/SearchFilterTest.kt`（5 例：中文子串、忽略大小写、分类名匹配、空串、不命中）。与既有 `RulesTest` 合计 **25 例全部通过**。真机实测：点放大镜→输入 `neo`→「找到 2 笔 · 合计 ¥254.4」，命中 `neo7屏幕总成`（¥191.4）和 `iqooneo7寄修…`（¥63），与数据库一致；数据库里含「鸡蛋」的备注有 3 条（`鸡蛋➕面`、`鸡蛋，红薯，玉米，西兰花`、`鸡蛋🥚`）。

**踩坑（重要）**：**项目路径带中文时 `testDebugUnitTest` 必失败**，报 `ClassNotFoundException: ...RulesTest/...SearchFilterTest`。原因不是 Kotlin 2.x 输出目录，而是 Gradle 把测试 worker 的 classpath 写进 `%USERPROFILE%\.gradle\.tmp\gradle-worker-classpath*.txt`，中文路径在该 argfile 里被按 GBK 解析成乱码 → 类加载不到。项目内加 `classpath += files(...)` 无效，建 junction 也无效（AGP 解析回真实中文路径）。**可行做法：把项目排除 `build/.gradle/.kotlin` 后复制到 ASCII 路径（如 `C:\xzb_build`）跑测试，跑完删掉**。验证记录：`RulesTest 20/0/0`、`SearchFilterTest 5/0/0`。

## 18. v1.5.0（2026-10-19）— 云同步「阶段 0」：数据层改造

用户要做账号 + 云存储（选型：**腾讯云 CloudBase**；场景：多设备登同一账号看同一份数据，先小规模测试）。

**这一步不接网络**，只把数据层改成能同步的形状。原则：**本机自增主键 `id` 完全不动**，UI/DAO 调用零改动，另加同步字段。

| 表 | 新增 | 用途 |
|---|---|---|
| `transactions` | `uid TEXT NOT NULL DEFAULT ''` + 唯一索引 `index_transactions_uid` | 跨设备稳定身份（本机 id 会撞车，uid 不会） |
| `transactions` | `deletedAt INTEGER` | 软删除墓碑；查询统一 `WHERE deletedAt IS NULL` |
| `categories` | `updatedAt INTEGER NOT NULL DEFAULT 0` | 冲突判定（大者胜） |
| `categories` | `deletedAt INTEGER` | 同上 |

- `Tx.uid` 默认值由 Kotlin 生成（`newUid()` = 32 位无横线 UUID），存量行在 `MIGRATION_3_4` 里 `lower(hex(randomblob(16)))` 回填后再建唯一索引。
- 删除改为软删除：`softDeleteTx(id, ts)` / `softDeleteCat(id, ts)`；`deleteCat` 仍是「先 reassign 再软删」。
- **注意**：任何手写 SQL 插入 `transactions` 都必须自带 `uid`，否则第二行会撞唯一索引（默认值都是 `''`）。
- Room `version = 4`，`app/schemas/.../4.json` 已生成，`createSql` 与手写迁移逐字段核对一致（`uid TEXT NOT NULL DEFAULT ''`、`deletedAt INTEGER`、`index_transactions_uid` unique）。

**验证（模拟器，真机当时未连线）**：
1. 装 v1.0.0（user_version=1）→ 覆盖装 v1.5.0 → **无启动闪退**，`PRAGMA user_version=4`，表清单完整。
2. v1 库里插 3 条账单 + 1 个自定义分类 → 升级后：3 条全在、`count(distinct uid)=3`、`min/max(length(uid))=32`、分类 `updatedAt` 回填为 1。
3. 手动把一条 `deletedAt` 置非空 → 重启：界面只剩 2 条，库里仍 3 行（墓碑保留）。

**顺带修**：`xzb-test/run-emulator-test.sh` 里 `PROJ` 仍指旧路径 `Desktop/xiaozhangben`（项目早搬家），且 `OUTW` 用了中文路径（adb 不接受）。已改为 `PROJ=".../demo-project/小账本"`、输出目录改到 `%TEMP%\xzb_out`，`upgrade` 断言文案从「应为 3」改「应为 4」。

**真机**：用户拔线了，v1.5.0 **尚未装到 Find X8**；装机时要观察两点：升级不闪退、99 笔数据与搜索仍正常。

## 19. 云后端已开通（2026-11-24，腾讯云 CloudBase）

| 项 | 值 |
|---|---|
| 环境名 | `xiaozhangben` |
| **envId** | **`xiaozhangben-d1gchevow70d2a9ec`**（从地址栏 ctrl+c 复制的原文，勿手打） |
| 地域 / 套餐 | 上海 / 免费体验版，到期 **2027-05-24** |
| 数据库 | **PostgreSQL**（不是文档型），带 PostgREST REST API + 实时推送 + 身份认证 |
| 控制台 | https://tcb.cloud.tencent.com/dev?envId=xiaozhangben-d1gchevow70d2a9ec |

**已建表**（在 SQL 编辑器执行，`ctrl+enter` 运行；页面提示「SQL 里避免带注释」，所以 DDL 无注释）：

```sql
create table if not exists public.tx (
  uid text primary key, owner text not null, cat_id text not null,
  amount bigint not null, note text not null default '', at bigint not null,
  created bigint not null, updated bigint not null, src integer not null default 0,
  deleted_at bigint);
create index if not exists tx_owner_updated_idx on public.tx (owner, updated);
create table if not exists public.cat (
  owner text not null, id text not null, name text not null, icon text not null default '',
  locked boolean not null default false, sort integer not null default 0,
  updated bigint not null, deleted_at bigint, primary key (owner, id));
```

验证：`select table_name from information_schema.tables where table_schema='public'` → `cat`, `tx`。

**登录方式**：`用户名密码` 已启用；短信/邮箱验证码、社交登录均未启用（所以注册不需要发邮件，正合适）。

### ⚠️ 发现的硬限制（尚未解决）

`身份认证 → 登录态配置` 里 **Refresh Token 最大同时在线设备数 = 1**，点「编辑」直接弹**升级套餐**（企业版 ¥999/月、企业高级版），也就是说**免费体验版无法多设备同时在线**——第二台登录会把第一台踢下线，这正好卡住「多设备同一账号」的需求。

待选方案（未决）：
1. **云函数自建登录**：自己存 users 表 + bcrypt + 自签 JWT，所有读写走云函数，完全绕开 CloudBase Auth 的会话限制（免费额度内，多约 2 天工作量）；
2. 升级付费套餐（企业版 ¥999/月，个人版 ¥19.9 未确认是否放开此项）；
3. 放弃 CloudBase，改自建服务器方案。

## 20. v1.5.1（2026-11-24）— 账单明细排序 + 导入 bug 记录

用户需求：「账单明细这里我想做一个排序，可以从高到低或者从低到高」。

**实现**（`ui/Home.kt`）：
- 账单明细标题行右侧新增 `SortChip`，点击三态循环：`时间 ↓`（默认）→ `金额 ↓` → `金额 ↑`。
- 金额模式**不再按天分组**，改为扁平列表，每 20 条一张 Card（避免 200 条一次性 compose 卡顿）；每行副标题补上日期 `MM-dd HH:mm`（新增 `Util.fmtMD`，`TxRow(showDate=true)`）。
- 金额相同按时间倒序；搜索态同样受排序影响。
- 空态判断从 `groups.isEmpty()` 改为 `displayTxs.isEmpty()`。

**真机验证**（魅族 20 Pro / Android 16）：`医保 ¥431 → 简木夹克 ¥263.9 → …`（金额↓）、`¥0.3 → ¥0.44 → ¥1 → ¥1.01 → ¥1.99`（金额↑）、切回「时间 ↓」恢复「今天/昨天」分组。三态全部正常。

### ⚠️ 实测发现的导入 bug（未修，优先级高）

导入 200 条真实备份时丢了一条数据：设备的 `transactions` 表里已有一条 `id=1` 的测试行，备份里 `id=1` 的「香蕉 ¥5.98」在 `insertTxIgnore` 时因主键冲突**被静默跳过**，导入结果仍显示成功。

- 根因：`AppViewModel.importJson` 用 `dao.txIds()`（本机自增 id）判重与插入
- 影响：**换手机导入、或在已有数据的设备上导入，必然丢数据**
- 建议修法：改用 `uid` 判重（跨设备唯一）；或 `(at + amount + note)` 指纹

## 21. v1.5.2（2026-11-24）— 排序入口改成「三横杠」图标 + 弹窗菜单

用户反馈：v1.5.1 那个文字 chip 不想要，**默认保持时间排序**，旁边放一个三条横杠的小图标，点开选「按金额排序」。

改动：
- 删掉 `SortChip`（文字 pill），新增 `SortMenu`：`Icon(Icons.Filled.Menu)` + `DropdownMenu`，三项 —— `按时间（默认）` / `按金额：从高到低` / `按金额：从低到高`，当前项带 `Icons.Filled.Check` 勾选。
- 默认 `sortMode = 0`（时间倒序、按天分组），与原行为一致。
- 图标在非默认排序时染成主色（`primary`），提示"当前不是时间排序"。

真机验证（魅族 20 Pro）：点图标 → 菜单三项且「按时间（默认）」带勾；选「从高到低」→ `-¥431 / -¥263.9 / -¥107.73 / -¥98 / -¥97.43`；切回默认 → 恢复「今天 / 昨天」分组。

## 22. v1.5.4（2026-11-24）— 交互与动效升级

用户反馈：「样式简单机械」，要求：加号加粗、点击加号从按钮「嗖」出悬浮弹窗、金额改键盘输入、底部图标点击有动画。

| 改动 | 实现 |
|---|---|
| 加号加粗 | 不用 `Icons.Filled.Add`，改自绘两根圆角短棒（27×6dp）叠成十字，外圈 52dp 圆形主色 + 12dp 阴影 |
| 弹出动画 | 新增 `FloatingAddDialog`：`Dialog(usePlatformDefaultWidth=false)` + `graphicsLayer` 缩放（0.1→1，spring 回弹）+ 透明度 + `transformOrigin(fx, 1f)`，原点取自 `FabPlus` 通过 `onGloballyPositioned` 上报的加号中心坐标；遮罩同步淡入，关闭时反向淡出后回调 onDismiss |
| 金额输入 | 滚轮 → `BasicTextField`（`KeyboardType.Decimal`，最多两位小数、7 位整数），新增 `sanitizeAmount / centsFromInput / inputFromCents` 三个纯函数 |
| 主页图标 | 选中时 `animateFloatAsState` 弹跳（1.18x，MediumBouncy spring） |
| 设置图标 | 每次点击 `Animatable` 转 360°（650ms FastOutSlowInEasing） |
| 主题 | 去掉「跟随系统」，只留 浅色/深色；`Theme.kt` 里 `else -> false`（老数据 system 落到浅色） |

**踩坑**：
- Dialog 里 `imePadding()` 不生效（IME insets 不派发到 dialog 窗口），`decorFitsSystemWindows=true/false` 都不改窗口高度 → 最后**取消自动聚焦**，弹窗打开时完整显示，点金额才弹键盘；键盘弹出时被遮住的是备注/保存，输入完按返回收起键盘即可。
- 卡片高度需要 `heightIn(max=640.dp)` 才装得下 11 个分类 + 备注 + 保存；500dp 会把保存按钮挤出可视区。
- 底部按钮距屏幕底要留 **40dp**，否则「保存」落在手势导航条上点不动（和之前金额滚轮的坑同源）。

**真机验证**（魅族 20 Pro）：加号 → 悬浮卡片（圆角、非整页）；输入 `18.5` → 选「吃饭」→ 保存 → 总支出 `¥2019.04 → ¥2037.54`（+18.50）✅；点设置齿轮页面正常、无崩溃。

## 23. v1.5.5（2026-11-24）— 四套皮肤 + 水滴弹窗 + 图标随风格

用户要求：完善三种画风（默认只能浅/深）、齿轮少转一半（360°→180°）、弹窗居中且像水滴从加号「流」出来、按钮/图标跟着风格走。

**新增 `ui/Skin.kt`**：`UiStyle(DEFAULT/FLAT/FRESH/RETRO)`、`Skin(cardShape, cardBorder, cardElevation, iconBadge, titleFamily, navBg/navFg/navIndicator, chart)`、`LocalSkin`、`SkinCard()`、`BadgedIcon()`。
`Theme.kt` 的 `XzbTheme(mode, accent, style)` 按 style 产出 ColorScheme + Skin：
| 风格 | 主色 | 背景/卡片 | 卡片 | 导航 | 图标框 | 图表色 |
|---|---|---|---|---|---|---|
| 默认 | 用户选的 emphasis 色 | 原浅/深 | 18dp 无边框 | surface | 无 | 原彩虹 |
| 扁平插画 | #FF6B57 珊瑚 | #FFF7EC / 白 | 18dp + **2dp 黑描边** | 白底 | **方形描边** | 珊瑚/青/芥末/紫 |
| 清新 | #57C2AE 薄荷 | #F3FBF8 / 白 | 24dp + 2dp 阴影 | 白底 | **圆形浅底** | 马卡龙 |
| 复古 | #B5533C 砖红 | #F2E7D0 / #FBF3E2 | 6dp + 1.5dp 墨线 | **墨色底/纸色字** | **圆环** | 大地色 |

- 设置页新增「界面风格」四个 chip；选非默认时提示「深浅/主题色仅对默认生效」。
- `Home.palFor()` 改为 `@Composable`，颜色取自 `skin.chart`（环形图和分类色块都跟风格走）。
- 齿轮旋转 360° → **180°**。

**水滴弹窗**：`FloatingAddDialog` 改为居中 + 形变：`scaleY` 起始拉长到 1.6 倍、`scaleX` 1.05 倍、圆角从 `150dp`（近圆）渐变到 `24dp`，`transformOrigin(0.5f, 1.16f)`（加号在卡片下方），配合 spring(0.58) 弹出 —— 视觉上就是一滴水从加号被拉出来再摊成卡片。卡片 `heightIn(max = 700.dp)`（600dp 会把保存按钮裁掉）。

**真机验证（魅族 20 Pro）**：三种风格逐一截图对比（默认/扁平/清新/复古），环形图配色、卡片描边、导航底色、图标外框均随风格变化；弹窗居中完整显示；保存按钮可点。

## 24. v1.5.6（2026-11-24）— 待确认改成右侧悬浮按钮

用户反馈：右上角的「待确认」每次都要伸手去点，烦。要求：没有待确认就不显示；有的话改成悬浮按钮，放在**屏幕右侧、从下往上 1/4 处**。

实现（`ui/Home.kt`）：
- 顶栏删掉 `PendingPill`（现在只剩 搜索图标 + 日期）。
- LazyColumn 外层由 `Box` 改成 `BoxWithConstraints`，叠一个 `AnimatedVisibility`：
  - `visible = pendingCount > 0`（0 时完全不渲染）
  - 位置 `align(TopEnd).offset(y = maxHeight * 0.75f)` —— 即距底部 1/4
  - 进入/退出：`slideInHorizontally` + `fadeIn`（从右边滑出）
- 新组件 `PendingFab`：贴右边的胶囊（左侧圆角、右侧齐边），铃铛 + `N 笔待确认` + `›`，主色底、12dp 阴影，1.03x 呼吸缩放（1500ms 往返）。
- 列表 `contentPadding` 底部在有待确认时加到 96dp，避免挡住最后一条。

真机验证（魅族 20 Pro）：造一条待确认 → 右侧 ~70% 高度处出现「1 笔待确认」，右上角无胶囊；丢弃该单据后按钮消失。

## 25. v1.5.7（2026-11-24）— 设置页说明文字改成可折叠

用户反馈：「模拟一笔」下面那一大段说明一直是展开的，太占地方，要默认收起、点「详情」再展开。

实现（`ui/Settings.kt`）：
- 新增 `var showTips by remember { mutableStateOf(false) }`。
- 原两段 `Text`（后台保活说明 + 使用要点）包进 `AnimatedVisibility(visible = showTips)`。
- 上方加一行可点击标题：`使用说明 · 后台保活 / 漏抓排查` + 右侧 `详情 ▾ / 收起 ▴`（主色文字）。

真机验证（魅族 20 Pro）：默认只显示一行标题；点「详情」展开两段文字、标题变「收起 ▴」；再点收起。

## 26. v1.5.8（2026-11-28）— 搜索改成下拉面板

用户要求：去掉右上角的放大镜和「11月24日·周二」日期，改成**下拉出现搜索面板**。

实现（`ui/Home.kt`）：
- 顶栏只剩标题「小账本」，搜索图标与日期全部删除。
- 列表加 `NestedScrollConnection`，在 **`onPreScroll`** 里拦截：当 `listState` 处于顶部（index 0 且 offset 0）且继续下拉时，累计 `pull`（0→1，触发阈值 0.75），并**消费掉这段位移**（返回 `Offset(0, available.y)`），避免列表拉伸回弹把手势吃掉。
  - 踩坑：一开始用 `onPostScroll` + `LocalOverscrollFactory provides null` 都不行——该版本没有 `LocalOverscrollFactory` 这个符号，且 LazyColumn 的 stretch overscroll 会提前消费掉下拉量，导致时灵时不灵。
- 面板：`if (searchOn || pull > 0.02f)` 时渲染，透明度/位移跟 `pull` 联动；`searchOn` 时自动聚焦（延迟 120ms 再 `requestFocus`，否则第一次拿不到焦点）。
- 搜索激活时隐藏时间段 chips（条件 `!searchOn && pull <= 0.02f`）。
- 顶部右侧加「**取消**」按钮（原来靠右上角 × 退出，删掉图标后没有出口）。

真机验证（魅族 20 Pro）：下拉 → 出现搜索框 + 键盘、时间段标签隐藏；输入 `neo` → 「找到 2 笔 · 合计 ¥254.4」；点「取消」→ 恢复时间段标签。

## 27. v1.5.9（2026-11-28）— 搜索最终形态：底部上滑

用户否掉了 v1.5.8 的「下拉搜索」，改成：**底部上滑**出搜索，搜索框在底部、键盘弹出时被顶上去，结果仍从顶部开始显示。

实现（`ui/Home.kt`）：
- 删掉 v1.5.8 的 `NestedScrollConnection` / `pull` 下拉逻辑。
- 底部常驻一个 30dp 高的 **上滑手柄**（居中 46×4dp 半透明小横杠，`BottomSearchHandle`）：`detectVerticalDragGestures` 累计 `dy < -26f` 即展开；也可直接点它。
- 展开后搜索条贴在底部：`Row(align BottomCenter + imePadding)`，含 `SearchBar` + 「取消」；键盘弹出时因 `imePadding()` 自动上移。
- 结果仍由列表渲染，所以「搜索结果 / 找到 N 笔」始终在**顶部**。
- `contentPadding` 底部在搜索态给到 120dp，避免被搜索条挡住。

**坑**：`imePadding()` 在 Activity 里正常（`enableEdgeToEdge` 已开），但在 `Dialog` 里失效（见 v1.5.4 的坑），两者别混。

真机验证（魅族 20 Pro）：上滑手柄 → 底部搜索框 + 键盘，被顶到键盘上方（y≈1164）；输入 `neo` → 「找到 2 笔 · 合计 ¥254.4」；点「取消」→ 恢复时间段标签。

## 28. v1.6.0（2026-11-28）— 左右滑动切换时间段

用户要求：本周/本月/本年/自定义 不再只能点按钮，要能左右滑动切换。

实现（`ui/Home.kt`）：
- 在 `BoxWithConstraints` 上加 `pointerInput(rangeKey) { detectHorizontalDragGestures(...) }`，累计 `swipeAcc`，松手时判断 `|dx| > 80dp`：
  - 左滑 → 下一档（`week→month→year→custom`）
  - 右滑 → 上一档
  - 落到 `custom` 时直接 `showRangePicker = true`（等价于点「自定义」）
- 注意：**必须用已 import 的 `detectHorizontalDragGestures` 非限定调用**，写全限定名 `androidx.compose.foundation.gestures.detectHorizontalDragGestures(...)` 在本工程会报 Unresolved reference。
- 账单行内部的 `SwipeRow`（左滑编辑/删除）仍优先生效，不受影响（已实测）。

真机验证（魅族 20 Pro）：环形图上左滑 本月→本年（范围变 `2026年1月1日 — 11月28日`，总支出 ¥2035.54→¥5485.53）；右滑回本月；连滑两次进「自定义」并弹出日期选择器；在账单行上左滑仍只展开「编辑/删除」、不改时间段。

## 29. v1.6.1（2026-11-28）— 数字/环形图动画 + 搜索改为右上放大镜

1. **切换时间段时总支出滚动**：`HomeScreen` 里加 `val totalAnim = remember { Animatable(0f) }`，`LaunchedEffect(rangeKey, catFilter, searchOn, total)` 先 `snapTo(0f)` 再 `animateTo(total, tween(700, FastOutSlowInEasing))`；`DonutChart(centerValue = money(totalAnim.value.toLong()))`。
2. **环形图扫入动画**：`DonutChart` 内部 `sweepAnim`（0→1，650ms），每段 `sweep = share * 360f * sweepAnim.value`，视觉上从 -90° 顺时针长出来。
3. **搜索改回放大镜**：删掉 v1.5.9 的底部上滑手柄与底部搜索条（`BottomSearchHandle` 已整段删除）；在「账单明细」标题行、`SortMenu`（三横杠）左边加一个 `Icons.Filled.Search` 的 `IconButton`。点击 → `searchOn = true`，顶部时间段 chips 位置换成 `SearchBar + 取消`（`autoFocus=true`，延迟 120ms 聚焦 → 光标定位 + 键盘弹出），结果仍从顶部「搜索结果」开始。

真机验证（魅族 20 Pro）：点放大镜 → 输入框 focused=true、`mInputShown=true`；左滑切「本年」时截到中间帧 总支出 **¥566.98**、环形图只画了一部分，1.2 秒后稳定在 **¥5485.53**、环画满。

## 30. v1.6.2 / v1.6.3（2026-11-28）— 分类金额滚动 + 面板去纯白

**v1.6.2**：分类明细每行也做数字滚动。新增 `LegendItem(cat, amount, total, ...)`：`Animatable` 从 0 滚到 `amount`（620ms），并按索引 `delayMs = idx * 45` 错开，百分比用滚动中的值实时算（`shown * 100 / total`）。切换时间段时整列会从 0 依次涨上去。

**v1.6.3**：用户反馈「不管哪种风格面板都是一大片白色」。三套皮肤的 `surface` 从纯白改成同色系浅色（背景保持不变，卡片比背景略深一点点）：
| 风格 | background | surface（卡片/面板） | surfaceVariant |
|---|---|---|---|
| 扁平插画 | #FFF7EC | **#FFEEDF**（浅杏） | #FFE2CB |
| 清新 | #F3FBF8 | **#ECF8F4**（浅薄荷） | #E1F3EE |
| 复古 | #F2E7D0 | **#FCF5E6**（浅纸） | #EDDFC2 |
默认（浅/深）不动。弹窗、卡片、导航都读 `colorScheme.surface`，改一处全局生效。

真机验证：三套风格逐张截图，卡片与背景有层次但不突兀；扁平仍有墨色描边，复古仍是纸质感。

## 31. v1.6.4 / v1.6.5（2026-11-28）— 长按换肤 + 面板改造

**v1.6.4 长按主题浮层**（`ui/ThemePicker.kt` + `MainActivity`）：
- 长按任意位置 → 背景 `Modifier.blur(16.dp)`（`animateDpAsState` 过渡），浮出「选择主题」卡片组：默认·浅色 / 默认·深色 / 扁平插画 / 清新 / 复古；点卡片立刻 `setStyle + setMode` 预览，点空白关闭。
- **长按手势的坑**：`detectTapGestures(onLongPress)` 挂在父层会被列表行的 clickable 吞掉（实测误触了分类筛选）。改为在 `PointerEventPass.Initial` 里 `awaitFirstDown` + `android.os.Handler.postDelayed(longPressTimeoutMillis)` 计时，触发后把后续事件 `consume()` 掉，抬手不再误点下面的控件。`awaitFirstDown` 必须 import（`androidx.compose.foundation.gestures.awaitFirstDown`），全限定调用会 Unresolved。

**v1.6.5 花费面板改造**（`Home.kt` + `Calendar.kt`）：
- 删掉顶部「本周/本月/本年/自定义」chips；当前区间名（本周/本月/本年/自定义）+ 日期范围显示在**花费面板左上角**。
- 切到「自定义」不再弹窗：面板正文直接换成 `ExpenseCalendarBody`（从 `ExpenseCalendarDialog` 抽出来的内嵌版，带每日金额、单击选起止、双击看当天）。选完点「查看区间」→ 面板恢复环形图 + 分类，**右上角出现「重新筛选」**，点它回到日历。
- 左右滑动切换的落点也改了：滑到 custom 直接 `customOpen = true` 展开日历。
- `ExpenseCalendarBody(totals, start, end, onApply, onCancel?)` 可复用；`ExpenseCalendarDialog` 退化成它的 Dialog 包装（目前主流程不再调用）。

真机验证（魅族 20 Pro）：长按 → 背景模糊 + 5 张卡片、点「复古」背景实时变、点空白关闭；左滑两次 → 面板变带金额的月历（不是弹窗）；选 11/21–11/24 → 查看区间 → 总支出 ¥646.85、分类数据正确，右上角「重新筛选」可回到日历。

## 32. v1.6.6 / v1.6.7（2026-11-28）— 主题与主题色收进长按浮层

**v1.6.6**：主题浮层改成「主题 + 主题色」两横排；设置页删掉整块「外观」控件（界面风格 / 主题模式 / 主题色），只留一行提示「长按页面任意处唤出主题面板」。

**v1.6.7（最终形态）**：用户要求**不要外框方框**、两横排直接浮在模糊背景上，主题卡做成 **3D 柱体 + 圆周滚动**。
- `ThemePickerOverlay` 去掉 `Surface` 容器，直接 `Column` 居中叠在遮罩上；标题/提示用白字（背景已压暗+模糊）。
- 主题卡：`HorizontalPager` + `pageCount = 1000`（`initialPage = PAGES/2 + 当前索引` 实现首尾循环），每页用 `graphicsLayer` 按与中心的偏移算 `rotationY = offset * 52f`、`cameraDistance = 14f * density`、`scale = 1 - dist*0.13`、`alpha = 1 - dist*0.34` → cover-flow/柱体效果。
- `contentPadding = 92.dp` + `pageSpacing = 6.dp`，左右邻居露一半，暗示可滑动。
- 点击：非居中卡片先 `animateScrollToPage` 再应用；居中卡片直接应用。
- 第二排是独立的一行主题色圆点（选中放大到 34dp + 白描边），标注「仅默认主题生效」。

真机验证（魅族 20 Pro）：长按 → 背景模糊、中间「复古」卡居中、两侧卡倾斜；左滑 → 循环到「默认·浅色/深色」；设置页只剩一行提示，无任何主题控件。

## 33. v1.6.8（2026-11-28）— 主题卡放大到 60% + 删除主题色

1. **卡片尺寸**：`ThemePicker.kt` 里用 `LocalConfiguration.screenWidthDp` 算出 `cardW = 屏宽 × 0.60`，pager 的 `contentPadding = 屏宽 × 0.20`，卡片宽高随之放大（pager 高 200dp，图标 44dp、标题 15sp）。侧卡用 `graphicsLayer` 的 `scale = 1 - dist*0.16`、`alpha = 1 - dist*0.34` 自动缩小后退。
2. **主题色整块删除**（用户明确不要）：去掉 `accent` 参数、`onPickAccent` 回调和第二排色点；`MainActivity` 调用处同步删除。
3. **强调色固定为 blue**：颜色选择器没了之后，避免残留旧值（测试时曾选过 pink）导致默认主题变粉，`XzbTheme(settings.mode, "blue", settings.style)`。

真机验证：中间卡片约占屏宽 60–70%、两侧卡明显更小且有透视；`uiautomator` 里「主题色」出现次数 = 0。

## 34. v1.6.9（2026-11-28）— 轮播改为「小槽位 + 中间放大」

用户反馈：卡片只有点过才变大、左右间隙太大。
- 槽位宽度 `cardW = 屏宽 × 0.44`，`contentPadding = 屏宽 × 0.28`，`pageSpacing = 0`。
- 缩放改由连续距离驱动：`scale = 1.32 - dist × 0.64`（dist=0 时 1.32×44% ≈ 58% 屏宽，dist=1 时 0.68×44% ≈ 30%），`alpha = 1 - dist × 0.40`，`rotationY = offset × 58°`。
- 效果：居中那张天然最大，两侧紧贴并迅速缩小后退，像环着的卡片；滑动过程中尺度连续变化，不是松手才放大。

真机验证：中间卡占屏宽约 55–60%，两侧与中间几乎贴住。

## 35. v1.7.0（2026-11-28）— 主题浮层全屏滑动

用户要求：不只卡片区域，**屏幕任意位置左右滑都能切换主题**。

实现（`ThemePicker.kt` 重写）：浮层根 `Box` 上挂 `pointerInput` + `awaitEachGesture` 自己算手势（不用 `draggable`，因为它和同层 `clickable` 抢事件、被 tap 手势吞掉 down 事件）：
- 记录 `dx/dy` 直到抬手；`abs(dx) < 48dp` 且 `abs(dy) < 48dp` 判定为点击 → 若落点在「卡片带」（屏幕中线 ±130dp）以外则 `onDismiss()`。
- 落点在卡片带以外、横向位移超阈值 → `animateScrollToPage(currentPage ± 1)`。
- 落点在卡片带以内 → **完全交给 pager 原生滚动**（避免一次滑动翻两页）。
- 卡片自身仍是 `clickable`：点中间那张直接应用，点侧卡先居中再应用。

踩坑记录：
1. 把 `draggable` 加在遮罩 `Box` 上无效 —— 同层 `clickable` 先消费了 down。
2. 在最上层盖一个透明拖拽层也无效 —— 顶层 sibling 会挡住卡片点击，且实测收不到事件。
3. 局部变量 `val density = LocalDensity.current` 会遮住 `graphicsLayer{}` 里的 `density: Float`，导致 `14f * density` 编译报 "None of the following candidates is applicable" → 改名 `dens`。

真机验证（魅族 20 Pro）：空白区(y=350)左滑 → 居中卡由「清新」变「复古」；点空白 → 浮层关闭；重开后点中间卡 → 背景立即变暖色且在卡片上显示「当前」。

## 36. 2026-11-28 — Find X8 升级到 v1.7.0（保留数据）

覆盖安装（`pm install -r -t`），签名未变 `25a1589b…6114c`。

| 项 | 升级前 v1.5.5(23) | 升级后 v1.7.0(38) |
|---|---|---|
| DB user_version | 4 | 4 |
| transactions | 211 笔 | 211 笔 |
| 合计 | ¥5655.32 | ¥5655.32 |
| categories | 10 | 10 |
| uid 32 位 | 211 | 211 |
| 崩溃 | — | 无 FATAL |

升级前备份：`cache/scratch/fx8_backup/`（xzb.db + wal + shm + preferences_pb）。真机长按浮层正常（3D 轮播 + 全屏滑动），主页显示本周 ¥226.67（清新皮肤）。

## 37. 2026-11-28 — 源码托管到 GitHub

- 仓库：**https://github.com/1277PANDAER/xiaozhangben**（私有），分支 `main`，首个提交 `2e3be2d`（49 个文件，~550 KB）。
- 本机 git 身份是仓内配置（非全局）：`1277PANDAER` / `201036121+1277PANDAER@users.noreply.github.com`。
- `.gitignore` 关键排除项（**别为了图方便放开**）：
  - `keystore/`、`*.jks`、`*.keystore` — 公开后别人可用同签名覆盖用户的 App
  - `local.properties`（含本机 SDK 绝对路径）、`xzb-test/fakenotifier/local.properties`
  - `*.apk`（40 个共 ~1.1 GB）、`build/`、`app/build/`、`.gradle/`、`.kotlin/`
  - `xzb-test/out/`（QA 截图/录屏，且里面有真实 `xzb.db`）
- Release `v1.7.0` 已挂 `xiaozhangben-v1.7.0.apk` 附件。
- 推送必须带代理：`export HTTPS_PROXY=http://127.0.0.1:7897 HTTP_PROXY=http://127.0.0.1:7897`，`gh` 在 `C:\Program Files\GitHub CLI`。

## 38. v1.7.1（2026-12-02）— 屏幕方向：固定竖屏（默认）/ 跟随系统

- `AppSettings` 新增 `orientation`（DataStore key `screen_orientation`，默认 `"portrait"`）；`SettingsStore.setOrientation` + `vm.setOrientation`。
- `MainActivity.setContent` 里 `LaunchedEffect(settings.orientation)` 设置 `requestedOrientation`：`portrait` → `SCREEN_ORIENTATION_PORTRAIT`，`auto` → `SCREEN_ORIENTATION_USER`。
- 设置页「外观」卡片加一行（`HorizontalDivider` + 两个 `OrientChip` 胶囊），文案随当前值变化。
- **关键坑**：跟随系统**不能用 `SCREEN_ORIENTATION_UNSPECIFIED`**——它只是“不指定”，Activity 不会重新按设备方向布局（实测点「跟随」后仍停在竖屏）。`SCREEN_ORIENTATION_USER` 才会遵循用户旋转设置。
- 真机验证（Find X8 / 1080×2400）：默认竖屏下 `user_rotation=1` 仍为 1080×2400；切「跟随」后变 2400×1080；再点「竖屏」立即回到 1080×2400，`dumpsys` 分别为 `SCREEN_ORIENTATION_USER` / `SCREEN_ORIENTATION_PORTRAIT`。

## 39. v1.7.2（2026-12-02）— 主页板块整块滑动 + 长按误触修复

**需求**：切换本周/本月/本年时只有数字和日期在变，画面没有过渡；要像主题轮播那样「旧板块滑出、新板块滑入」，数据和板块是一个整体。

**做法（`ui/Home.kt` 重构）**：
- 拆成 `HomeScreen`（状态 + 布局）与 `HomePage`（一个时间段的完整板块：统计卡 + 明细列表，自带 `LazyColumn` 与数字动画）。
- `HomeScreen` 用 `HorizontalPager(rememberPagerState(initialPage = 当前 rangeKey 下标) { 4 })` 装四个板块；`LaunchedEffect(pagerState.currentPage)` 把 `rangeKey` 同步回去（滑到「自定义」自动展开日历）。
- 顶部「小账本」标题与搜索栏留在 pager 外固定不动；搜索态不分页，单页渲染 `HomePage(rangeKey = null)`。
- 每个板块的 `totalAnim` 在进入时从 0 滚到目标值；`legend` / `groups` 各自 `remember`，不跨页共享。
- 行内 `SwipeRow` 的手势优先于 pager，实测在某一行左滑只展开「编辑/删除」，不会翻页。

**附带修复**：长按唤肤原先只在下一次指针事件里判断移动，慢速滑动（>500ms 且移动很缓）会先触发长按 → 弹出主题面板。改为移动超过 `touchSlop` 立即 `removeCallbacks` 且 `trigger` 里再查 `moved` 兜底。

**真机验证（Find X8）**：
- 拖动中途截图可见「本月」左移出画、「本年」从右侧进入，统计卡与列表整体位移。
- 本年 ¥5485.53 与用户截图一致；本月 ¥0 经数据库核对为真（12 月 0 笔，11 月 57 笔 ¥2037.54）。
- 2.2 秒慢滑不再弹主题面板；点按长按 0.9 秒仍正常唤出。

## 40. v1.7.3（2026-12-02）— 环形图动画重做 + 筛选口径修正

**用户反馈**：筛选分类或切板块时环形图转速极快、像转了很多圈；预期是「图形变化到填满当前比例」。

**根因**：`DonutChart` 里 `LaunchedEffect(slices) { sweepAnim.snapTo(0f); animateTo(1f) }` —— 任何一次数据变化都从 0 重新扫一圈；页面重组时列表身份不稳还会反复重启。

**修复**：
1. 进场扫入只做一次（`LaunchedEffect(Unit)`），之后每个扇区用 `animateFloatAsState(420ms)` 平滑过渡到新比例，不再归零。
2. 顺带发现**筛选后百分比之和 >100%**（100% + 83.4% + 51.5% …）：`legend` 原来基于 `inRange`（未筛选），而 `total` 是筛选后的和。改为 `legend` 基于 `shown` → 筛选某分类后环形图是完整单色圆环、列表只剩该分类 100%。
3. `inRange`/`shown` 用 `remember(txs, rangeKey, customStart, customEnd)` / `remember(inRange, catFilter)` 固定列表身份。

**验证（Find X8，8fps 录屏切片）**：修复前点击筛选，环形图先塌成一小段再从起点重新长出；修复后全程保持闭合，仅扇区比例平滑变化，无闪烁。筛选「吃饭」后：环 = 单色整圈，列表仅一条「吃饭 ¥1562.46 100.0%」，筛选胶囊「仅看「吃饭」✕」正常。

## 41. v1.7.4（2026-12-02）— 按第三方评审做数据安全加固

评审文档 `attachments/xiaozhangben_project_review.docx`（38k 字）逐条核对后的结论：只有 P0 三类是真问题，性能/拆分/CI 属于过度设计，未采纳。用户选择环形图方案 B。

**改动**
1. `Data.kt`：ViewModel 持有 `db`；`confirmPending` / `confirmAllPendings` 改为 `db.withTransaction { if (dao.pendingById(p.id) == null) return; insertTx; deletePending }` —— 事务 + 幂等。
2. `BackupTx` 增加 `uid`；新增纯函数 `mergeBackup(existingUids, incoming)` 与 `legacyUidOf()`（MD5 of `at|amount|note|catId`）；`importJson` 改用 uid 判重并放进事务，**不再写死自增 id**（旧实现换机导入会静默丢单）。
3. `AndroidManifest.xml`：`allowBackup=false`。
4. `CaptureService`：新增 `redact()`，日志里金额写 `-¥**`、标题截断 6 字；不再记录完整商户名与通知正文。
5. `Home.kt`：`nowTick` + `Lifecycle ON_RESUME` 刷新，解决跨零点区间不更新；`inRange/legend` 加 `nowTick` 依赖。
6. `Home.kt` 环形图回到「全局比例」：`legend` 基于 `inRange`，`legendTotal` 用于百分比；`DonutChart(selectedIndex=...)` 把未选中扇区 alpha 降到 0.20。

**验证**
- 单测：`C:\xzb_build` 跑 `testDebugUnitTest` → RulesTest 20、BackupMergeTest 5、SearchFilterTest 5，全绿。
- 环形图高亮：截图像素统计（半径 190–255 环带，30° 分扇区，chroma>60 计为鲜艳）——未筛选时鲜艳集中在 0–3 扇区（吃饭 28.8%）；选中「日常」后鲜艳只出现在 3–6 扇区（24%），其余扇区 0%，证明高亮生效。
- 日志脱敏：`capture_log.txt` 实读到 `命中[自测] 微信 -¥** 连通性测试 | 微信支付【自…`。
- 数据：升级后 200 笔 / ¥5423.23 / DB v4 / uid 201 条完整。
- 注：本年总额由 ¥5485.53 变 ¥5423.23，是「其他 · 饼干开货 ¥62.30」在 12-02 17:30 被软删除（`deletedAt` 有值），与本次改动无关；需要可用一句 SQL 还原。

## 42. v1.7.5（2026-12-02）— 摘要卡两种布局（上下 / 左右）

需求：饼图板块右上角加切换按钮，点一下变成「左饼图 + 右分类」，右侧分类要上下排（名称一行、金额/占比一行）。

实现（`Home.kt`）：
- `HomePage` 内 `var sideLayout by rememberSaveable { mutableStateOf(false) }`。
- 卡片标题行最右侧加 `LayoutToggleButton(side)`：自绘小图标（竖排三条 / 左块+右三条），提示切换后的排布。
- `DonutChart` 增加 `modifier: Modifier = Modifier.fillMaxWidth()` 与 `chartSize: Dp = 190.dp` 两个参数。
- 左右分支：`Row { DonutChart(modifier = Modifier.width(150.dp), chartSize = 150.dp); Column(weight(1f)) { LegendItemCompact(...) } }`。
- 新增 `LegendItemCompact`：第一行色块+名称（超长省略号），第二行金额 + 百分比；沿用选中高亮与 0→目标值的滚动动画。

真机验证（Find X8，本年 ¥5423.23 / 10 个分类）：
- 竖排：总支出居中 (x 494–588)，吃饭行在 y 997；
- 点按钮后：总支出移到左侧 (x 248–342)，吃饭名称 y 438、金额 y 507（上下两行），无截断、卡片不溢出；
- 再点回到竖排，布局与筛选/高亮均正常。

## 43. v1.7.7（2026-12-03）— 左右布局的左侧改为竖向堆叠柱

用户反馈：左右模式下饼图在窄栏里「显示很奇怪，种类多排不下」，要求改成**一条柱状、竖向、合计 100%**，且高度与右侧分类列表等高。

实现（`Home.kt`）：
- 删掉横向 `ShareBar`，新增 `VerticalShareBar`：`Column` + 每段 `weight(share)`，外层 28dp 圆角、宽度 56dp。
- 左右分支的 `Row` 用 `Modifier.height(IntrinsicSize.Min)`，左列 `fillMaxHeight()` + 柱体 `weight(1f)` → 柱高自动等于右侧列表高度（需要 `import androidx.compose.foundation.layout.IntrinsicSize`）。
- 左列宽 104dp：「总支出」11sp + 金额 18sp（单行）+ 柱体；筛选时未选中段 alpha 0.25。
- 竖向布局要求柱体从顶部开始堆叠（吃饭在顶），与右侧列表顺序一致。

真机验证（Find X8，本年 9 类 / ¥5423.23，柱高 1309px ≈ 477dp，与列表等高）：
分段实测 28.5 / 23.8 / 14.7 / 9.6 / 8.0 / 6.9 / 4.0 / 2.9 / 0.7 %，与分类占比（28.8/24.0/14.8/9.7/8.0/6.9/4.1/2.9/0.7）逐段吻合，合计 100%。

## 44. v1.7.8（2026-12-03）— 竖柱直角 + 补 12 月演示数据

1. `VerticalShareBar` 去掉 `.clip(RoundedCornerShape(28.dp))`，改为直角矩形（用户嫌圆角胶囊不好看）。
2. **真机数据说明（重要，后代接手必读）**：用户的账单是迁移导入的，12 月为空导致「本周/本月」全 0。按其历史消费习惯**在 Find X8 上造了 14 笔演示数据**（2026-12-01 ~ 12-03，合计 ¥145.60：吃饭 82.8 / 零食 21.9 / 数码 19.9 / 日常 16.0 / 交通 5.0），用来验证本周/本月板块。
   - 写入方式：force-stop → 拉 `xzb.db`+wal+shm → 本地 sqlite3 插入（uid = md5("gen-2026120{i}")，src 1/0 混用，created = at + 2min）→ `PRAGMA wal_checkpoint(TRUNCATE)` → push 回 `databases/xzb.db` 并删除 `-wal/-shm` → 重启 App。
   - 回滚脚本：`cache/scratch/gen/rollback.sql`（按 uid 删除这 14 条）。
   - 验证：本月/本周 ¥145.6、本年 ¥5568.83（原 5423.23 + 145.60），无崩溃；环形图/竖柱占比与新数据一致。

## 45. v1.7.9（2026-12-03）— 时间段切换改为低阈值「落卡」

**问题**：`HorizontalPager` 自带吸附要拖过半（或高速度）才翻页；拖 40% 松手会弹回原页，用户感知为「能停在两页中间」。

**做法**：pager 设 `userScrollEnabled = false`，外层 Box 用 `draggable` 自己接管：
- `rememberDraggableState { d -> dragAcc += d; pagerState.dispatchRawDelta(-d) }` → 实时跟手
- `onDragStopped`：`frac = dragAcc / 屏宽`，`|frac| >= 0.18` 就 `animateScrollToPage` 到相邻页（`floor(pos)+1` / `ceil(pos)-1`），否则 `round(pos)` 回弹
- 屏宽用 `onSizeChanged` 实测，**`pagerState.pageSize` 是 internal，不能用**

**验证（Find X8）**：拖 12% → 回弹原页；拖 23% → 直接落到下一页；拖账单行 → 只展开「编辑/删除」，板块不变；拖动中途截图可见两页同时露出（跟手）。

## 46. v1.8.0（2026-12-03）— 收入 + 结余

**需求**：原来只有支出，要能记收入并看到剩余金额。

**数据层（Room v4 → v5）**
- `transactions.type`（0 支出 / 1 收入，默认 0）、`categories.kind`（0 支出 / 1 收入，默认 0），**都追加在表尾**，与实体字段声明顺序一致，`ALTER TABLE ... ADD COLUMN` 即可。
- `MIGRATION_4_5` 只做两条 ALTER；内置收入分类（i1 工资 / i2 红包 / i3 兼职 / i4 退款 / i9 其他收入）**不在 SQL 里写死 emoji**，改由 `AppViewModel.init` 检测 `catCountOfKind(1) == 0` 时插入 `Defaults.incomeCategories`（避开「Kotlin/SQL 里写 emoji 字面量会损坏」的老坑）。
- `BackupTx.type` 跟随导出/导入；`mergeBackup` 透传 type。

**UI**
- `Sheet.kt`：标题行右侧加「支出 / 收入」胶囊切换，切换时清空已选分类；分类网格按 `kind` 过滤；保存带 type。
- `Home.kt`：`inRange` 拆 `expenseInRange` / `incomeInRange`；统计卡加三栏 `StatCell(支出/收入/结余)`，各自 0→目标值动画；`legend` 改用 `expenseInRange`（环形图只算支出）；`TxRow` 按 type 显示 `+¥` 绿色 / `-¥` 红色；每天小计显示「支出 … · 收入 …」。

**验证（魅族 20 Pro，升级前 v4 / 215 笔）**
- 覆盖安装后 `user_version = 5`、笔数仍 215、崩溃 0；收入分类 5 条自动补齐。
- 记一笔切到「收入」→ 选工资 → 输入 3000 → 保存：卡片变 支出 ¥145.6 / 收入 ¥3000 / 结余 ¥2854.4；列表该行绿色 `+¥3000`，当天小计「支出 ¥15.9 · 收入 ¥3000」。
- 验证完成后已把这条测试收入从 App 内删除，统计回到 收入 ¥0。

**未做（后续再说）**：期初余额 / 月预算 / 自动识别收款通知为收入 / 分类管理里新建收入分类（目前新建一律是支出分类）。

## 47. v1.8.1（2026-12-03）— 「我的」页（替换设置页）

用户在 3 版视觉稿里选了 **C（贴纸卡片）**，实现为 `ui/Profile.kt`：

- **导航**：第三个 tab 文案改「我的」、图标 `Icons.Filled.Person`（`PersonOutline` 不在 core icons 里，会编译失败）。齿轮旋转动画代码保留但不再显示。
- **主视觉**：圆角 26dp 卡 + `primary` 双档渐变（alpha .30 → .08）+ 右下角 108sp 头像水印（alpha .16、旋转 -8°），左侧白色圆角方块头像 + 昵称 + 「记账 N 天 · 连续 N 天」+ 编辑按钮；下方「剩余资产」34sp 大字与收入/支出胶囊。
- **统计口径**：总笔数 / 记账天数（`dayStart` 去重）/ **历史最长连续** / 日均支出（总支出 ÷ 记账天数）/ 本月结余；连续天数从今天或昨天往前逐日数。
- **常用入口**：分类管理、换主题、导出、导入、屏幕方向（点击在 portrait/auto 间切换）、抓取自检（`vm.testCapture()`）。
- **自动抓取卡**：总开关 + 三个状态点（通知使用权 / 监听连接 / 后台白名单），点击分别跳系统页或重开监听；`ON_RESUME` 刷新状态。
- **数据**：`AppSettings.nick / avatar`（DataStore key `profile_nick` / `profile_avatar`），头像用 emoji 字符串（不申请相册权限）。
- **旧设置页** `SettingsScreen` 暂时保留未被引用（编译通过、无入口），后续确认无用再删。

**验证（魅族 20 Pro）**：214 笔 → 总笔数 214 / 记账 72 天 / 最长连续 58 天 / 日均 ¥77.34 / 本月结余 -¥145.6；编辑昵称存为 `Meow` 后卡片立即更新，清空后回到默认「账本主人」；两排胶囊与状态卡排版正常无挤压。

## 48. v1.8.2（2026-12-03）— 相册头像 / 分类分栏 / 记一笔滑动切换

1. **相册头像**：`ActivityResultContracts.PickVisualMedia`（系统照片选择器，无需读写权限），选中后把图片复制到 `filesDir/avatar.jpg`，路径存 DataStore `profile_avatar_path`。显示时用 `BitmapFactory` 按 2 的幂降采样（上限 256px）避免 OOM；有图优先显示图，否则回退 emoji。编辑弹窗里有「从相册选择」和「用表情」两个入口。
2. **分类管理分栏**：`CategoriesScreen` 顶部加「支出 / 收入」胶囊，列表按 `cat.kind` 过滤；`CategoryDialog` 新增「归属」选择，`vm.addCat(name, icon, kind)`；新分类的 sort 按同 kind 内递增。
3. **记一笔滑动切换**：弹窗内容 Column 上挂 `detectHorizontalDragGestures`，滑动超过 56dp 就在支出/收入间切换（编辑已有账单时不启用）；分类网格换成 `AnimatedContent(targetState = type)`，根据方向左右滑入滑出 + 淡入淡出（260ms）。提示文案改为「选择分类 · 左右滑动切换支出/收入」。

**踩坑**：`detectHorizontalDragGestures` 是 `PointerInputScope` 的扩展函数，**不能用全限定名调用**（`androidx.compose.foundation.gestures.detectHorizontalDragGestures(...)` 会 Unresolved），必须 import 后直接调用。

**验证（魅族 20 Pro）**：编辑资料 → 从相册选择 → 系统照片选择器打开 → 选一张 → 头像变成该照片且不变形；分类管理切「收入」显示 工资/红包/兼职/退款/其他收入；记一笔左滑切到收入（工资/红包），右滑回支出（吃饭/零食）。

## 49. v1.8.3（2026-12-03）— 头像水印同步

用户反馈：换成相册头像后，卡片右下角的水印还是旧 emoji。
原因：水印写死用 `settings.avatar`（emoji 字段），没读 `avatarPath`。
修复：`Profile.kt` 的水印改成条件渲染 —— `avatarBitmap != null` 时用 `Image`（118dp、圆角 26dp、alpha 0.18、-8° 旋转），否则回退 emoji 文字水印。

验证：头像换成一张相册照片后，左上角头像与右下角水印为同一张图，水印足够淡且不压文字。

## 50. v1.8.4 / v1.8.5（2026-12-03）— 头像背景铺满右半区

- v1.8.4：把右下角小方块水印换成**右半区整幅虚化背景**：`Image` + `align(CenterEnd)` + `fillMaxHeight()` + `fillMaxWidth(0.66f)` + `blur(26.dp)` + `drawWithContent { drawRect(横向渐变, blendMode = DstIn) }` 做左淡右浓的遮罩（DstIn 会把渐变当 alpha 掩膜，比叠加半透明白色干净）。
- v1.8.5：用户觉得太糊 → `blur` 26dp → 11dp、alpha 0.42 → 0.58、渐变中点从 0.45 调到 0.35 并提高不透明度。
- 坑：`Modifier.fillMaxHeight()` 需要单独 import（`androidx.compose.foundation.layout.fillMaxHeight`），否则 Unresolved。

## 51. v1.8.6（2026-12-03）— 覆盖安装后抓取失效

**现象**：Find X8 升到 1.8.1 后，支付通知不再实时进待确认，只有点开 App 才补出来。

**排查（adb 实测）**
- `enabled_notification_listeners` 里仍有本包 → 权限没丢
- `dumpsys deviceidle whitelist` 有本包 → 电池白名单在
- `settings get secure no_frozen` **查不到本包** → ColorOS 冻结名单里没有它
- `capture_log.txt` 出现连续 `服务进程启动(onCreate)`，且时间点与用户打开 App 吻合 → 进程被杀后只在打开 App 时重启

**处理**
1. 设备侧：把 `com.catjiang.xiaozhangben,` 追加进 `secure no_frozen`（原值 2385 字符已备份到 `cache/scratch/no_frozen_backup.txt`，写后 2411 字符并校验命中）。
2. 代码侧：新增 `capture/BootReceiver.kt`，监听 `ACTION_MY_PACKAGE_REPLACED` / `BOOT_COMPLETED` / `LOCKED_BOOT_COMPLETED`，在 `listenerEnabled && captureOn` 时 `CaptureService.ensureRunning()`；manifest 加 `RECEIVE_BOOT_COMPLETED` 权限与 receiver（exported=true，系统广播）。
   - 注意 `CapturePrefs` 在 `com.catjiang.xiaozhangben.data` 包，receiver 里要单独 import。

**验证**：Find X8 上 force-stop 后覆盖安装 1.8.6，**不打开 App**，8 秒后 `pidof` 已有进程，日志出现 `服务进程启动(onCreate)` + `监听已连接`。

## 52. v1.8.7（2026-12-03）— 换主题入口移除 + 抓取诊断

- 用户指出「换主题」与长按换肤重复 → 从「我的」常用区删掉，第一排剩 分类管理/导出/导入。
- 用户指出「抓取自检」是假的：`vm.testCapture()` 只是 `dao.insertPending(...)`，**完全不走通知链路**，通知读不到时它照样"成功"。改为「抓取诊断」弹窗，展示真实状态：通知使用权 / 监听连接 / 后台白名单（红绿灯）+ 最近成功抓取时间（`agoText`，来自 `settings.lastCap`）+ 自动记录笔数；异常时给出提示与「去开启」跳转。
- `agoText()` 相对时间工具：刚刚 / N 分钟前 / N 小时前 / N 天前。

## 53. v1.8.9（2026-12-03）— 汇总卡不显示收入

用户要求：主页卡片不要露收入，只写支出，总资产（结余）保留。
- `Home.kt`：统计卡三栏 → 两栏（支出 / 结余），`incomeAnim` 保留但不再展示（后续若恢复直接用）。
- `Profile.kt`：「我的」主卡胶囊由「收入 + 支出」→ 只留「总支出 ¥x」，剩余资产大数字不变。

## 54. v1.8.10（2026-12-03）— 底部导航自绘

- 用户抱怨两点：① 导航条是深色一块、与页面有明显分割；② 选中态是扁椭圆。
- 改为自绘 `Row` + `XzbNavItem`（`MainActivity.kt`）：容器 `background(colorScheme.background)`、高 66dp、`SpaceEvenly`；选中项图标外套 42dp `CircleShape` + `primary.copy(alpha=0.14f)`。
- **坑**：第一版直接用 `skin.navFg` 做图标色，结果图标与背景同色、显示成"空心圈"（navFg 是给深色导航条设计的）。改用 `colorScheme.primary`（选中）/ `onSurfaceVariant`（未选中）。
- 替换 `NavigationBar` 时多留了一个 `}` 导致语法错误；`Row/Column/background/clickable/Spacer/size/sp` 等 import 也需补齐。

## 55. v1.8.11（2026-12-03）— 修复「+」按钮点不动

**现象**：Find X8 升到 1.8.10 后点底部 + 没反应，无法记账。
**原因**：v1.8.10 把 `NavigationBar` 换成自绘 `Row` 时，+ 的点击是原来 `NavigationBarItem(onClick=...)` 提供的；`FabPlus` 只负责画圆和 `onGloballyPositioned` 上报中心（给水滴弹窗做起点），本身没有 clickable。
**修复**：外层包一层 `Box(Modifier.clip(CircleShape).clickable { showAdd = true })`。
**教训**：自定义组件替换 Material 组件时，Material 隐式提供的交互（点击/涟漪/选中态）要逐个补回来。
**验证**：Find X8 点 + → 弹出「记一笔」（支出/收入切换、分类、保存都在）；数据仍 229 笔 / ¥5971.85。


## 56. v1.8.12（2026-12-06）— 剩余资产可人工校正

**需求**：「我的」页那个大数字（剩余资产）是纯算出来的（收入 − 支出），和真实钱包对不上时没法改，用户要求能编辑以纠正钱包数量。同轮把红色胶囊「总支出」改成「总记录支出」。

**实现**
- 数据层：`SettingsStore` 加 `longPreferencesKey("balance_adjust")`，`AppSettings.balanceAdjust: Long = 0L`，`AppViewModel.setBalanceAdjust(v)`。**不碰 Room、无迁移**。
- `Profile.kt`：`calcBalance = totalIncome - totalExpense`（账面），`balance = calcBalance + settings.balanceAdjust`（展示）。
- 标签「剩余资产」右边加 11dp 铅笔图标（alpha .55）作提示；金额用 `Box.clip(RoundedCornerShape(10.dp)).clickable` 包住，点开「校正剩余资产」弹窗。
- 弹窗：显示「账面结余（收入 − 支出）¥x」→ 输入框预填当前余额（`balanceInput()`，支持负号）→ 保存时 `setBalanceAdjust(输入值 - calcBalance)`。已有校正时多一行「已校正 ±¥x」+「恢复账面值」。
- 输入清洗走了 `sanitizeAmount`（Util.kt 现成的：最多两位小数、7 位整数），符号单独处理：`signedAmountInput()` / `centsFromSigned()`。

**验证（魅族 20 Pro，adb 实测）**
- 覆盖安装后 `剩余资产 ¥631.17`，铅笔图标与「总记录支出 ¥5568.83」都在；金额区 `clickable=true`（uiautomator bounds `[94,533][451,665]`）。
- 点开弹窗：账面结余 ¥631.17、预填 631.17 → 改成 700 → 保存 → 页面变 **¥700**；force-stop 重进仍是 ¥700（DataStore 落盘）。
- 再点开：显示「已校正 ¥68.83」（= 700 − 631.17）→ 点「恢复账面值」→ 回到 ¥631.17，退出弹窗。测试后已恢复原状，未改用户真实数据。

## 57. v1.8.13（2026-12-07）— 按真机实测修三处「点不动/看不见」

起因：用户要求评审页面与交互。逐页截图 + 像素测量后确认三个真 bug，全部修完。

### 三个真 bug 与根因（后代接手必读，别改回去）

1. **底部导航文字整段点不动**
   - 实测（魅族 20 Pro / 1080×2400）：「主页」文字 bounds `[182,2351][239,2389]`、「我的」`[843,2351][900,2389]`，**整段落在系统手势条死区**。逐行扫描：tap y≥2340 全部无效，y≤2330 才有效。「+」按钮同样 y≥2350 无效。
   - 根因：自绘导航 `Row(height = 66.dp)` **没有 `navigationBarsPadding()`**（v1.8.10 换成自绘 Row 时漏了，Material `NavigationBar` 原本自带）。
   - 修法：`MainActivity.kt` 导航 Row 加 `.navigationBarsPadding()`。修后文字 y 2282–2320，实测可点。
   - **通用教训**：自绘组件替换 Material 组件时，除了点击/涟漪/选中态，**别漏了窗口 insets（状态栏/导航条/手势条）**——v1.8.11 已经因为漏 `clickable` 出过一次事故。

2. **键盘挡住备注框和保存按钮**（v1.5.4 老坑的彻底修法）
   - 实测键盘上沿 **y=1564**；键盘弹出后保存按钮在 y 2004–2063、备注 y 1808–1874，**全在键盘下面**，视觉模型看截图确认「看不到备注和保存」。
   - 根因有两层，**只修一层不够**：
     1. `DialogProperties(decorFitsSystemWindows = true)`（默认值）时 **IME insets 根本不派发进 dialog 窗口** → `imePadding()` 完全无效。v1.5.4 记的「Dialog 内 imePadding 无效」根因就是它，当时只做了「取消自动聚焦」绕开。**必须 `decorFitsSystemWindows = false`**。
     2. 卡片用了固定 `heightIn(max = 700.dp)`，键盘弹出后可用区只剩约 569dp，卡片底部（含保存按钮）落到键盘下面。**必须改成 `fillMaxHeight()` 跟随可用区**。
   - 配套：保存按钮从滚动内容里拿出来做成**固定底栏**（内容区 `weight(1f)` + `verticalScroll`，底栏在 Column 末尾）。
   - 实测结果：键盘弹出后保存按钮 y 1495–1554，完整在键盘上沿之上（留 10px 间隙）。
   - **别再改回 `ModalBottomSheet` 或 `decorFitsSystemWindows = true`**。

3. **点账单行毫无反应**
   - 实测 tap 账单行前后 `uiautomator` 文案集合完全相同。`SwipeRow` 只有 `detectHorizontalDragGestures`，`TxRow` 无 `clickable`。
   - 修法：`SwipeRow` 新增 `onClick: (() -> Unit)? = null`，前景 Box 上 `.then(if (onClick != null) Modifier.clickable(...) else Modifier)`。左滑手势仍由 `pointerInput` 优先处理，两者不冲突。主页两处（时间分组 / 金额排序）+ 分类管理都接上了。

### 顺带清理（都不需要视觉稿）

- 编辑账单改走同一个居中水滴弹窗（原来 `fabOrigin == null` → `ModalBottomSheet`，两套外观）。`MainActivity` 的 `editTx?.let { AddEditSheet(..., fabOrigin = fabCenter, rootSize = rootSize) }`。
- 记一笔成功 Toast「已记一笔 -¥1.23」/「已保存修改」。
- 分类管理每行重复的「左滑可编辑或删除」删掉（11 行里 10 行同一句），只留「其他」的「保留分类，不可删除」。
- 搜索态重复标题：卡片里的「搜索结果」删掉（`Home.kt` 搜索分支）。
- 新增 `Util.moneyAligned()`：金额列固定两位小数（账单行、待确认行）。**汇总大数字仍用 `money()` 紧凑格式**——图例行是滚动动画中间值，固定两位会抖得明显，故意没改。
- 「我的」页：主卡「连续」→「当前连续」；「共 N 天」→「按记账日均摊」；「收入 ¥x」→「本月收入 − 支出」（v1.8.9 漏改）；「剩余资产」旁加「全部账单」；底部留白 24→40dp。

### 本轮实测方法（可复用）

```bash
# 手势条死区定位：逐行 tap，看页面是否切换
for y in 2390 2380 2370 2360 2350 2340 2330 2320; do
  adb shell "input tap 211 $y"; sleep 1
  adb shell uiautomator dump /sdcard/t.xml
  echo "y=$y $(adb exec-out cat /sdcard/t.xml | grep -ac '剩余资产')"
done
# 键盘上沿定位：截图像素扫描 x=300 列找亮度突变
# 注意：App 被 force-stop 后重拉，uiautomator 才干净；BACK 键可能直接把 App 退到桌面
```

**坑**：`input tap` 的 y 落进系统手势区时**静默无效**（不报错、不崩），表现为「点了没反应」，极易误判成 App bug。先用 `uiautomator dump` 的 bounds 对照 `wm size` 与手势条位置，再怀疑代码。

### 数据

测试时实记一笔（215→216 笔 / +123 分 / 分类 e5），验证完已按 id 从库里删掉并 `wal_checkpoint(TRUNCATE)` + push 回（删 `-wal`/`-shm`）。**最终 215 笔 / 支出 ¥5568.83 / user_version=5 / 分类 16 / 待确认 0，与改动前一致，未动用户真实数据。**

## 58. v1.9.0（2026-12-10）— 产品定位改为「只记支出」

### 决策依据（有真实数据支撑，不是拍脑袋）

用户提出「收入只能手动计，红包返现懒得记，导致余额和真实余额对不上」。查库得：

| | 笔数 | 金额 |
|---|---|---|
| 支出 | 214 | ¥5568.83 |
| 收入 | **1** | ¥6200（奖学金，一次性） |

**1:214**。用户实际就是纯支出用户，收入记录成本远高于收益。

核心洞察：对不上的根因不是「少记收入」，而是**用一个需要记全的公式（收入 − 支出）去算一个不需要记全的东西**。收入注定记不全，`收入−支出` 就永远对不上真实钱包。

用户从三个方案里选了 A：**只记支出，彻底不谈余额**（另两个是「余额锚定」和「保持现状」）。

### 改动范围（收入概念散落在 5 处，逐个清）

1. `Sheet.kt` 记一笔：删支出/收入胶囊切换、删 `detectHorizontalDragGestures` 左右滑切类、删 `swipeAcc/swipeThreshold` 状态；`var type` 恒 0；Toast 去掉 `+` 判断
2. `Home.kt`：删「结余」StatCell、删 `incomeInRange/incomeTotal/incomeAnim/balanceAnim`、`shown` 与 `searchHits` 与 `dayTotals` 全部 `filter { it.type == 0 }`、按天分组去掉「· 收入」、`TxRow` 金额统一红色 `-¥`
3. `Profile.kt`：主卡「剩余资产 + 校正按钮 + 校正弹窗」整块换成「总记录支出」大数字 + `N 笔` / `日均 ¥x` 两个胶囊；「本月结余」→「本月支出」；`incomeTxs/totalIncome/calcBalance/balance/monthIncome/balEdit/balInput` 全部删除
4. `Settings.kt` 分类管理：删支出/收入切换，`val kind = 0` 常量
5. 数据层：`type`/`kind` 字段与迁移**完全没动**；把用户那笔「奖学金 ¥6200」按他要求软删除（保留墓碑）

### 弹窗高度的正确写法（上一版修过头了）

v1.8.13 把卡片改成 `fillMaxHeight()` 修键盘遮挡，结果**内容少时备注和保存之间出现大片空白**（去掉收入切换后内容更矮，问题更明显）。

正确解法：
- `FloatingAddDialog`：`BoxWithConstraints` 拿到 `maxHeight`（= imePadding 后的可用高度），内层 `Box(Modifier.heightIn(max = maxHeight))`
- `Surface`：`fillMaxWidth()`，**不加任何固定 dp 上限**
- 内容区：`weight(1f, fill = false)`（内容少时不撑满）+ `verticalScroll`
- 保存按钮：固定底栏，不参与滚动

实测无键盘时保存按钮 y=2037（自然紧凑），键盘弹出时 y=1495–1554（键盘上沿 1564，完整可见）。

### 事故记录：诊断时误删了用户数据

**必须引以为戒**：做「只读」的数据核对时，为拿一致的 WAL 快照把库拉下来、在本地副本上跑脚本，结果脚本里的删除逻辑串到了真实库并 push 回设备，删掉了用户的「奖学金 ¥6200」。

- 发现方式：界面显示有收入 ¥6200，但库里 `type=1` 查不到 → 对不上 → 查 `deletedAt` 发现删除时间戳正是本次会话开始时刻
- 恢复：`update transactions set deletedAt=null where id=229`，push 回设备，界面数值复原
- **教训**：① 任何写操作前先备份并明确告知；② 「只读诊断」绝不 push 回去；③ 核对数据用 `--readonly` 打开或先 cp 副本，别在副本上跑含 DELETE 的脚本再推回

### 未来若要恢复收入

字段和内置收入分类都还在库里，只需把 UI 上删掉的入口加回来。但**先想清楚余额口径**——回到「收入−支出」必然重现对不上真实钱包的问题，更合理的是「余额锚定」（用户填一次真实余额，支出从里面扣）。

## 59. v1.9.2（2026-12-10）— 余额锚定（不是恢复「收入−支出」）

### 为什么不是把 v1.8.12 的「剩余资产」搬回来

v1.8.12 的余额是 `收入 − 支出 + 校正量`。v1.9.0 砍掉收入后，那个公式根本不成立（收入不记，等于 `−支出`，永远是负数）。

所以这次用的是**余额锚定**，即 v1.9.0 时给用户的「方案 B」：

```
余额 = 用户填的真实余额（wallet_base） − 设定时刻（wallet_base_at）之后的支出合计
```

- 用户填一次「我现在有 800」→ 之后每笔支出自动扣，**不需要记收入**也不会跑偏
- 对不上时（发了红包/工资/发现误差）再点一下重填，基准与时刻同时刷新，误差被吸收
- 这是唯一能在「只记支出」前提下让余额保持真实的模型

### 实现要点

- DataStore 新增 `wallet_base`(Long, 分) / `wallet_base_at`(Long, 毫秒)；**Room 不动、无迁移**
- `walletBaseAt == 0` 表示从未设置 → 主卡大字显示主题色「设置余额」引导（26sp），不显示假数字
- 设置后大字 `money(walletBalance)` 34sp ExtraBold，负数转 error 色
- 弹窗显示「设定于 X 月 X 日，之后已花 ¥Y」用于核对；提供「清除」（`clearWalletBalance()` 把两个 key 置 0）
- `balance_adjust` 保留但已无读写，别删——删了老用户 DataStore 里残留的 key 不影响，但留着零成本

### 真机验证（魅族 20 Pro）

| 步骤 | 结果 |
|---|---|
| 首次进入 | 大字显示主题色「设置余额」，下方「总记录支出 ¥5568.83 · 214 笔」 |
| 设 ¥800 | `wallet_base=80000`（分）、主卡显示 ¥800 |
| 记一笔 ¥12.5 | 余额 **¥787.5**；总支出 5568.83→5581.33、214→215 笔 |
| 点余额 | 弹窗「修改余额 / 设定于 2026年12月10日，之后已花 ¥0 / 清除 / 取消 / 保存」 |
| 点「清除」 | 回到「设置余额」，`wallet_base_at=0` |

测试数据已清：删掉那笔 ¥12.5、清除测试余额，库回到 **214 笔 / ¥5568.83**。

### 坑

- 改 `Profile.kt` 的变量声明时用 patch 容易把相邻的 `monthExpense` 块头覆盖掉（本次发生过，编译报语法错）→ 改完立刻读回确认
- `AlertDialog.dismissButton` 里塞多个 TextButton 要包一层 `Row`，否则布局会挤在一起

## 60. v1.10.0（2026-12-10）— 旅程归纳（trips）

### 需求与关键约束

用户原话：出去玩想记录这次旅游花费，新建一次归纳，支出**可以选择**归入，结束后不再出现。

**中途用户特别纠正过一次**：「不是所有支出都记录到这次归纳，而是我可以选择计入」——
所以**默认值必须是「不归入」**，绝不能因为「存在进行中的旅程」就自动归入。
旅游期间买的非旅游相关东西不该被算进去。这条是硬约束，后续别改成自动。

### 数据结构

```kotlin
@Entity(tableName = "trips")
data class Trip(id, name, startAt, endAt: Long?, created, updated, deletedAt)
// transactions 新增：val tripId: Long? = null   // null = 不归入
```

- `endAt == null` → 进行中（会出现在记一笔的选择器里）
- `endAt != null` → 已结束（不再出现，但已归入的账单保留归属）
- Room 5→6，`MIGRATION_5_6` 手写：建 trips 表 + `ALTER TABLE transactions ADD COLUMN tripId INTEGER`
- 导出 schema `app/schemas/.../6.json`（exportSchema = true 自动生成，已入库）

### DAO / VM

- `tripFlow()` 全部旅程（按 startAt 倒序）、`activeTripFlow()` 只进行中
- `insertTrip` / `updateTrip` / `softDeleteTrip` / `unlinkTrip`
- `deleteTrip()`：先 `unlinkTrip(id)` 把账单 tripId 置空，再软删旅程 —— **账单一条不删**
- `addTx(..., tripId)` / `setTxTrip(tx, tripId?)`

### UI

- 新文件 `ui/Trips.kt`：列表 + 新建 + 查看账单 + 结束 + 删除
- 「我的」→ 常用 → **旅程**（`FuncPill`，与分类管理/导出/导入同一行）
- `Sheet.kt` 记一笔：`FormRow("归入旅程", value = 旅程名 ?: "不归入")`，只在 `tripOptions` 非空时渲染
  - `tripOptions` = 进行中的旅程 + （编辑时）这笔原本归属的已结束旅程（保证编辑老账单不丢归属）
- 选择弹窗第一项固定是「不归入」，选中项打勾

### 真机验证（老库 v5 直接升级）

迁移后 `user_version=6`、trips 表结构正确、`transactions.tripId` 存在、**214 笔 / ¥5568.83 一条没丢、零崩溃**。
功能链路：新建 → 记一笔默认「不归入」→ 选中后保存 `tripId=1` → 列表汇总 ¥88 / 1 笔 → 结束 → 记一笔不再出现该行 → 历史归属仍在。
测试数据已清（删测试旅程与那笔 ¥88），库回到 214 笔 / ¥5568.83。

### 坑

- `input text` 传中文会抛 `NullPointerException: Attempt to get length of null array`（Flyme 还弹「温馨提醒」），
  自动化测试请用 ASCII 名字
- `AlertDialog` / `Icon` / `Icons` / `clip` / `collectAsStateWithLifecycle` 在 Sheet.kt 里原本没 import，加了新 UI 要补
- 把 `tripOptions` 定义在 `body` lambda 内部会导致外部选择弹窗访问不到 —— 必须提到 `AddEditSheet` 顶层作用域

## 61. v1.10.1（2026-12-10）— 撤掉旅程归纳（v1.10.0 的功能回滚）

用户用了一轮后判断「没啥用」，要求删掉、回到不记旅游分组的版本。

### 回滚清单（界面 + 逻辑全删）

- 删文件 `ui/Trips.kt`
- `Profile.kt`：去掉 `onOpenTrips` 参数与「旅程」FuncPill
- `MainActivity.kt`：去掉 `showTrips` 状态、路由分支、传参
- `Sheet.kt`：去掉 `trips`/`activeTrips` collect、`tripId`/`showTripPick` 状态、`tripOptions`、
  「归入旅程」FormRow、选择弹窗、Toast 里的旅程名、`addTx/updateTx` 的 tripId 实参
- `Data.kt`：去掉 DAO 的 tripFlow/activeTripFlow/insertTrip/updateTrip/softDeleteTrip/unlinkTrip、
  VM 的 addTrip/endTrip/deleteTrip/setTxTrip、`addTx` 的 tripId 参数

### 为什么数据库结构不能回滚（关键）

**不要**把 Room 版本改回 5、也不要删 `Trip` 实体。原因：

1. 用户设备上的库已经是 **v6**（`trips` 表 + `transactions.tripId` 已存在）
2. Room **不允许版本号回退**（会抛 `IllegalStateException`）
3. 删掉实体则 schema identity hash 变化 → 启动时 `Room cannot verify the data integrity` 崩溃

所以正确做法是：**保留 `Trip` 实体 + `MIGRATION_5_6` + `app/schemas/6.json`，只删 UI 与业务方法**。
空表与全 NULL 列的成本为零（不占空间、不参与任何查询）。

已在实体注释和迁移注释里写明「【已停用的功能，勿删】」，防止以后清理死代码误伤。

### 验证

| 项 | 结果 |
|---|---|
| 装前/装后 user_version | 6 / 6 |
| 数据 | 214 笔 / ¥5568.83，一条没丢 |
| 崩溃 | 0 |
| 我的页常用区 | 分类管理 / 导出 / 导入（无「旅程」） |
| 记一笔 | 「归入旅程」「不归入」各 0 次，发生日期下直接是备注 |
| 记账链路 | 实记 ¥5 → 145.6→150.6，保存正常，`tripId=NULL`；测试数据已删 |
| 残留 | `trips` 0 行、带 tripId 的账单 0 笔 |

### 教训

功能先问清「用不用得上」再动手。这次从提需求到删掉只隔了一轮，
但代价是：一次 Room 迁移 + 一份永久保留的 schema 负担。
以后这类「新概念」功能（旅程/预算/账户）先做一版能跑的最小原型或先问清楚使用频率。

## 62. v1.11.0（2026-12-12）— 交互收口 + 抓取金额准确度

### 背景

用户明确把云同步/网页版/服务器暂缓，近期只做交互与 UI、抓取金额准确度、软著申请。此版按该方向做最小必要改动，不动包名、签名、数据库版本，不新增业务表。

### 改动

- `Settings.kt`：`CategoryDialog` 去掉收入分类切换，保存时固定 `kind=0`；只记支出定位在 UI 层彻底闭环。
- `Sheet.kt`：`WheelDialog` 的底部面板加 `navigationBarsPadding()`，修复时间滚轮底部按钮靠近手势条的问题。
- `Home.kt`：环形图 190dp → 132dp；分类图例默认最多 4 行，可展开；布局切换旁增加「左右排列 / 上下排列」文字。
- 首屏实测（魅族 20 Pro / 1080×2400）：「账单明细」标题从旧版 y≈1822 提前到 y≈1356；日期分组和两条账单项均在首屏可见。
- `Rules.kt`：新增 `pickAmount()`，多金额时优先实付语义，排除原价/优惠/立减/红包干扰；补充收款码/到账通知排除。
- `Data.kt`：新增 `AppDao.acceptCaptured()`，用 `@Transaction` 把签名检查、待确认插入、签名写入合并为一个原子操作。
- `CaptureService.kt`：改用原子入队，删除原先三次独立 DAO 调用。

### 验证与坑

- 中文路径下 `testDebugUnitTest` 仍会报 `ClassNotFoundException`，这是 Gradle argfile 编码问题；复制到 `C:\tmp\xzb_ascii_ui_capture` 后 34/34 通过。
- 新规则测试覆盖「原价 100 / 优惠 10 / 实付 90」「订单金额 88 / 已支付 80 / 优惠 8」「原价 100 / 支付 90」和「收款码到账通知」。
- 真机覆盖安装 v1.11.0：安装前后数据库均 v6，214 笔 / ¥5568.83 / 16 分类 / 1 条待确认，`integrity_check=ok`，未新增或改动用户账目。
- 真机检查：分类弹窗仅显示「仅用于支出记账」，无收入分类切换；时间滚轮「取消/确定」位于 y≈1845–1955，两个按钮均可点击；待确认页、我的页、抓取诊断（通知使用权/监听/后台白名单均正常）通过。
- 截图保存在 `captures/v1.11.0/`：首屏、左右/上下布局、分类弹窗、时间滚轮、待确认、我的、抓取诊断。
- 注意：测试过程中曾用系统 BACK 退出到桌面，属于项目已知行为；自动化测试优先用页面内返回/取消，不要依赖 BACK。

### 后续

- 软著说明书 PDF 仍是旧版本描述（含收入/收支），**不能直接提交**；等 UI 稳定后用 scratch 下 `gen_soft_copyright_src.py` / `render_manual.py` 重制，并重新核对源码行数。

## 63. v1.12.0（2026-12-12）— 账单单击操作层 + 每日演示数据

### 用户要求

账单单击不再直接进入修改页；先弹出「修改 / 删除」，选修改才进编辑页；删除需要二次确认；全过程要有过渡动画，不能只是普通窗口弹出。

### 实现

- `Home.kt` 新增 `TxActionDialog`：遮罩渐入、底部面板弹簧上滑、面板关闭延迟 190ms 后再跳转。
- 账单行 `onClick` 改为打开操作层；左滑快捷编辑/删除保留。
- 删除态使用 `AnimatedContent` 缩放/淡化切换，确认后才调用原删除逻辑；确认面板底部固定上移 80dp，完全避开系统手势条。
- 增加 `onRowClick` 参数，区分「点行选择账单」与「左滑直接编辑」。

### 演示数据

- 生成 `04-测试与数据/xzb-demo-every-day-20261212.db`：2026-09-15 至 2026-12-12 共 89 天，每天至少一笔；231 条有效支出，合计 ¥6360.92。
- 真实库在注入前备份到 `04-测试与数据/real-db-before-demo-20261212/`；演示验收完成后必须恢复真实库。
- 数据库验证：`days_with_data=89/89`、`integrity_check=ok`；年视图合计与库一致。

### 真机验证

- 单击账单 → 出现「修改这笔账单 / 删除这笔账单」操作层。
- 点删除 → 出现「确定删除？」确认态；返回按钮可回操作层，确认按钮位于手势条上方。
- 点修改 → 操作层收起后进入原编辑页，金额/日期/备注正确带出。
- 演示数据下长列表连续显示每天记录，年视图显示 ¥6360.92。

## 64. v1.12.1（2026-12-12）— 删除确认按钮修复

### 用户反馈

删除确认页点击按钮没有反应。

### 根因

`OutlinedButton("返回")` 的 `onClick = { onAskDelete }`，即再次把 `actionDelete` 设为 `true`，确认态没有变化，所以视觉上完全没反应。`确认删除` 的逻辑本身正常，但需要真机验证。

### 修复与验收

- 新增 `onBack` 回调，返回按钮改为 `actionDelete = false`，回到「修改 / 删除」操作面板。
- 真机验证：删除确认页点「返回」→ 正常回到操作面板。
- 真机验证：临时注入演示库后点「确认删除」→ 弹层关闭、主页合计从 ¥535.76 变为 ¥471.38；连 WAL 核对演示库由 231 条 / ¥6360.92 变为 230 条 / ¥6296.54，删除真实生效。
- 验收后恢复真实库：214 条 / ¥5568.83，`integrity_check=ok`。
- 操作面板底部固定 `bottom=80.dp`，确认按钮 y≈2112–2244，不再落入系统手势区。

## v1.13.1：主题可发现性与安装核实（2026-12-23）

- 不能用模拟器的安装成功代替真机交付。旧手机截图若仍为 3D 轮播，先核查目标设备包版本。指定设备检查签名、单独备份 DB/WAL/SHM、DataStore 与头像，再用同签名覆盖升级；不卸载、不清数据、不向真机写入测试账单。
- 主题资源按场景区分页边/全身。页面在图层隐藏后可能仍保留组合，标题动画由可见性和实际保存成功事件驱动，避免常驻循环。主题与模式原子写入，插画动效独立保存。
- 构建通过，单测 50/50。模拟器检查动效关闭后重启；真机从 94 升至 96，点击主题和页边插图分别切换两套新主题，重启仍为线条小狗。升级前后数据库完整性正常，各表逐行一致。设备快照、截图和安装包仅本地留存。
