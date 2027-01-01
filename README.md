# 小账本 · Xiaozhangben

> 一款**纯本地、只记支出**的安卓记账 App。Kotlin + Jetpack Compose + Room 写的个人项目。

数据全部存在手机本地的 SQLite 里，App 不联网、不上传、不需要账号。

---

## 这是什么

一个给自己用的记账工具，核心诉求是**「付完钱不用手动记」**：读取微信 / 支付宝的支付通知，自动生成一笔待确认账单，确认后入账。其余功能围绕「看得清花了多少」展开——分类环形图、时间段统计、金额排序、关键字搜索。

当前版本 **v1.13.42**（versionCode 137）。

## 功能一览

| 模块 | 说明 |
|---|---|
| **记一笔** | 数字键盘直接输入金额，选分类、写备注、改发生时间 |
| **自动抓取** | 监听支付类通知（微信 / 支付宝），解析金额与商户 → 待确认队列 → 一键入账；含去重指纹与 12 小时补捞 |
| **待确认与补录** | 可逐笔核对或批量确认。漏记时点「记一笔」直接记账，也可通过「导入账单」预览微信、支付宝的 CSV 或单表 XLSX 明细。 |
| **统计** | 本周 / 本月 / 本年 / 自定义区间，**四个时间段整块横向滑动切换**；总支出、环形图 + 分类明细，**支持上下/左右两种布局（左右模式用竖向占比柱）**；数字从 0 滚到目标值；热力图显示当前所翻月份的总支出 |
| **账单明细** | 按天分组，左滑编辑 / 删除；三横杠菜单按时间或金额排序。金额排序仅针对当前日期/分类/搜索范围，纸票主题展示为一张连续长票，不按笔数拆票 |
| **搜索** | 账单明细标题行的放大镜，自动聚焦键盘，匹配备注与分类名 |
| **屏幕方向** | 默认固定竖屏（横放不旋转），设置里可改为跟随系统 |
| **五套外观** | 线条小狗 / 哆啦A梦 / 浅色 / 深色 / 纸间小票；点击首页「主题」切换。纸间小票按日汇成带随机折/卷角和红色日期章的纸质账单；点击热力图日期，小票从实际点击处冒出并居中，右上斜插图钉；点击票外空白即可收起。 |
| **我的** | 头像（相册照片或 emoji）/昵称、**剩余资产（可点开校正，对齐真实钱包）**、总笔数/记账天数/日均、常用功能与抓取状态（原设置页已并入） |
| **导入导出** | JSON 备份（分类 + 账单，带跨设备 uid），换机/重复导入均不会丢单或重复 |

## 技术栈

| 项 | 版本 |
|---|---|
| Kotlin | 2.0.20 |
| AGP / Gradle | 8.6.1 / 8.9 |
| Compose BOM | 2024.09.02（Material 3） |
| Room | 2.6.1（KSP，schema 导出在 `app/schemas/`） |
| DataStore Preferences | 1.1.1 |
| kotlinx-serialization | 1.7.3 |
| minSdk / targetSdk | 29 / 35 |

## 快速开始

```bash
# 需要 JDK 17 与 Android SDK（compileSdk 35）
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
./gradlew assembleDebug
# 产物 app/build/outputs/apk/debug/app-debug.apk
```

更细的环境搭建、真机安装、发版流程见 **[docs/DEVELOPING.md](docs/DEVELOPING.md)**。

## 目录

```
app/src/main/java/com/catjiang/xiaozhangben/
├── MainActivity.kt          入口：长按唤肤、页面切换、权限状态
├── XzbApp.kt                Application：数据库与仓库单例
├── data/Data.kt             Room 实体 / DAO / 迁移 / 设置 / 备份模型
├── capture/
│   ├── CaptureService.kt    通知监听前台服务（抓取链路）
│   ├── Rules.kt             解析规则：标题白名单、金额正则、分类关键词
│   └── PermGuide.kt         通用权限跳转（自启动候选探测 + 回退）
└── ui/
    ├── Home.kt              主页：环形图、明细列表、搜索、悬浮待确认
    ├── Sheet.kt             记一笔 / 编辑账单 / 金额键盘
    ├── Settings.kt          设置页
    ├── Pending.kt           待确认列表
    ├── ThemePicker.kt       长按唤出的 3D 主题轮播
    ├── Skin.kt              四套皮肤的视觉参数（形状/描边/图标框/图表色）
    ├── Theme.kt             主题与配色
    ├── Calendar.kt          日期区间选择
    └── Util.kt              金额格式化 / 输入清洗
```

## 文档

| 文档 | 内容 |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | 分层结构、数据模型、抓取链路、主题系统、关键设计约束 |
| [docs/DEVELOPING.md](docs/DEVELOPING.md) | 新电脑从零跑起来、构建、测试、装机、发版、已知坑 |
| [CHANGELOG.md](CHANGELOG.md) | 版本沿革（每个版本改了什么） |
| [HANDOFF.md](HANDOFF.md) | 开发交接日志：踩坑记录与决策依据（按时间倒序追加） |
| [docs/auto-capture-design.md](docs/auto-capture-design.md) | 自动抓取的架构与每一次真机事故的根因分析 |
| [AGENTS.md](AGENTS.md) | 协作约定（提交规范、文档同步、代码红线） |
| `prototype/index.html` | 最早的 HTML 交互原型（设计基线） |

## 隐私

- 无网络请求，账单只写本机 `databases/xzb.db`
- 通知监听只解析支付类通知的标题与金额文本，不保存通知全文、不上传
- 备份文件由用户手动导出，App 不主动外发

## License

个人项目，未声明开源许可。仓库里的代码仅作学习参考，请勿直接用于商业分发。
