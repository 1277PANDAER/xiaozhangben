# 架构说明

## 分层

```
┌──────────────────────────── UI (Compose) ────────────────────────────┐
│ Home / Sheet / Settings / Pending / ThemePicker / Calendar / Skin    │
└───────────────▲──────────────────────────────────────▲───────────────┘
                │ StateFlow<AppSettings> / Flow<List<Tx>>             │
┌───────────────┴──────────── AppViewModel ────────────┴───────────────┐
│ 设置读写（DataStore）、账单 CRUD、统计聚合、导入导出、抓取开关         │
└───────────────▲──────────────────────────────────────▲───────────────┘
                │                                     │
┌───────────────┴────── Room (SQLite) ────────────────┴───────────────┐
│ Tx / Category / Pending / Signal                                     │
└───────────────▲──────────────────────────────────────────────────────┘
                │ insert（确认后）
┌───────────────┴──── CaptureService（通知监听前台服务）───────────────┐
│ onNotificationPosted → Rules.parse() → 去重 → 入 pendings             │
└──────────────────────────────────────────────────────────────────────┘
```

状态集中在 `AppViewModel`（`XzbApp` 持有单例），UI 只读 `StateFlow` / `Flow`，不做跨屏全局变量。

## 数据模型（Room v6）

| 表 | 关键字段 | 说明 |
|---|---|---|
| `transactions` | `id`(自增)、`catId`、`amount`(**单位：分**)、`note`、`at`(发生时间)、`created`、`src`(0 手动 / 1 自动)、`uid`(32 位唯一)、`deletedAt` | 账单主表；`uid` 为跨设备唯一标识，删除走软删除 |
| `categories` | `id`(String，内置 `e1`…`e8`，自建 `c<时间戳>`)、`name`、`icon`(emoji 码点)、`locked`、`sort`、`updatedAt`、`deletedAt` | 「其他」`locked=1` 不可删 |
| `pendings` | `channel`、`amount`、`merchant`、`catId`、`at`(支付时间)、`created`(入队时间) | 待确认队列；**显示用 `at`，不是 `created`** |
| `signals` | `key` = `包名\|通知key\|时间戳\|金额` | 去重指纹；通过 `@Transaction acceptCaptured()` 与待确认插入原子提交 |
| `trips` | `id`、`name`、`startAt`、`endAt`、`created`、`updated`、`deletedAt` | v1.10.1 起界面已停用，但实体/表/迁移必须保留，不能回滚数据库版本 |

迁移：`MIGRATION_1_2` / `2_3` / `3_4` / `4_5` / `5_6` 均为手写 SQL，`exportSchema=true`，schema 快照在 `app/schemas/`。
**新增字段或改表必须同时写迁移并核对生成的 schema**，否则老用户升级会闪退。

## 自动抓取链路

```
支付 App 发通知
   ↓ NotificationListenerService.onNotificationPosted
标题白名单（payTitleRe，微信/支付宝的收款/付款类标题）
   ↓ 不匹配 → 记日志「忽略(原因)」后 return
金额解析（[￥¥]x.xx 或 x.xx元）
   ↓ 失败 → 忽略
支出词 / 排除词过滤（收款、退款、余额宝转入等排除）
   ↓
去重：signals 表 key = 包名|sbn.key|时间戳|金额，命中即丢弃
   ↓
分类猜测：商户 / 标题关键词 → catId（猜不到落「其他」）
   ↓
写入 pendings（带支付时间 at）
   ↓
用户确认 → 插入 transactions(src=1) → 删除该 pending
```

- 抓取服务是**前台服务 + 通知监听器**，从最近任务划掉不会死。
- 系统可能冻结进程：`MainActivity` 启动时 `ensureRunning() + sweepNow()` 会把积压通知补捞（窗口 12 小时），并给补录的记录打「补录」角标。
- 抓取日志：`Android/data/com.catjiang.xiaozhangben/files/capture_log.txt`，设置页可一键打开；调规则先看里面的「忽略(原因)」。

## 主题与皮肤

- `UiStyle`：`default` / `flat` / `fresh` / `retro` / `puppy` / `pocket`；`Skin` 描述该风格的卡片形状、描边、阴影、图标外框（SQUARE / CIRCLE / RING）、标题字体、导航配色、图表调色板。
- `XzbTheme(mode, accent, style)`：**非默认风格使用固定配色**，深浅模式与强调色只对「默认」生效（避免风格串味）。
- 新增 UI 必须走皮肤入口：卡片用 `SkinCard {}`、图标用 `BadgedIcon(on) { tint -> ... }`、图表色取 `skin.chart`；直接写死颜色会在不同皮肤下露馅。
- `ThemePickerOverlay` 是双列、可滚动的底部面板，八个选项使用实际 `XzbTheme` 预览。`ThemeShortcut`、抽屉和根层空白长按共用一个入口状态。`setTheme` 同一次 DataStore 编辑写入 `ui_style` 与 `theme_mode`。
- `LedgerArt` 分别加载页边和全身 VectorDrawable。`LocalArtMotion` 读取独立偏好 `art_motion`（默认开）；页面激活或保存成功触发短动画，关闭时只保留静态图案，无网络或后台循环。

## 记账和查询

- `ExpenseSave` 由 ViewModel 维护，界面仅在实际落库后通知成功；失败保留填写内容。金额输入校验后转换为 Long 分，不截断高位。
- `ExpensePeriod` 统一周期和趋势计算；`ExpenseQuery` 负责筛选和排序；`ExpenseCharts` 管理分类柱状图和环形图。首页支持跨周期搜索，热力图可跳转到某天或带入补记日期。

## 关键约束

1. **金额一律用「分」存整型**，只在显示层格式化成元。
2. **不写死机型/品牌逻辑**：APK 要发给不同手机，权限跳转用「候选组件探测 + 失败回退应用详情」。
3. **Kotlin 源码不写 emoji 字面量**，用码点构造（写文件工具会损坏 emoji）。
4. **删除是软删除**（`deletedAt`），为后续云同步合并保留墓碑。
5. 只记支出，没有收入模块。
