# 小账本架构

## 状态与数据流

`MainActivity` 在 Compose 根层通过 `viewModel()` 取得当前 Activity 的 `AppViewModel`。`AppRoot` 管理页面、抽屉和弹层，界面按生命周期订阅设置、正式账单、分类和待确认列表。`XzbApp` 负责初始化崩溃记录和按设置恢复通知监听。服务与界面通过同一个 `AppDb` 和 DataStore 共享数据。

```text
支付通知 → CaptureService → PaymentNotice / Rules → signals + pendings
导入账单 → PendingActions → 预览及勾选 → signals + pendings

待确认 → PendingScreen → 用户确认 → transactions
首页或待确认页「记一笔」 → AddEditSheet → saveExpense → transactions
JSON 备份 → BackupFiles → BackupCodec → BackupStore.preview → 用户确认 → BackupStore.merge → transactions
```

- `data/Data.kt` 定义实体、DAO、数据库迁移、`SettingsStore` 和 `AppViewModel`。`txs`、`cats`、`pendings` 来自 Room，`settings` 来自 `xzb_settings`。新建界面读到的是当前状态，不能依靠列表长度变化判断用户刚保存了一笔。
- `MainActivity` 采用 `singleTop`。首次启动和 `onNewIntent` 共用路由。点击通知后通过 `page=pending` 打开待确认页，消费后移除参数。表单打开、待确认记录正在写入或回执展示期间，先延后跳转。
- `ui/Home.kt` 和统计页使用正式账单。`ExpensePeriod.kt` 统一周期与趋势计算，`ExpenseQuery.kt` 负责筛选和排序，`ExpenseCharts.kt` 绘制分类图表。首页支持跨周期搜索和从热力图跳转、补记。

## 数据模型与兼容性

Room 当前为 **v6**，金额使用 `Long`，单位为分。时间以毫秒记录，展示和导入按本地时间处理。

| 表 | 作用与约束 |
|---|---|
| `transactions` | `id` 为本机自增主键，`uid` 是跨设备稳定标识，带唯一索引。`at` 为发生时间，`created` 为写入时间。手动新增用 `src=0`，确认待处理支出用 `src=1`。`type=0` 表示支出。 |
| `categories` | `kind=0` 对应支出，`locked` 标识受保护的分类。建议和确认时仅选用有效支出分类。保留旧收入分类和类型字段以兼容历史库。 |
| `pendings` | 存放未入账的候选记录，包含渠道、金额、商户、建议分类、支付时间 `at` 和入队时间 `created`。界面按 `at` 排序、分组。 |
| `signals` | `key` 为主键，`seen` 为登记时间。通知事件签名与 `bill:` 开头的账单摘要共用该表。确认或丢弃候选时保留签名。 |
| `trips` | 旅程归纳界面已停用。保留该表、`Tx.tripId` 及既有迁移，避免旧版升级失败。 |

正式交易及分类采用 `deletedAt` 软删除，普通查询排除已删除记录。待确认记录是临时数据，确认时在同一事务内新增正式账单并移出队列。丢弃待确认项后可以短时撤销。

`MIGRATION_1_2` 到 `MIGRATION_5_6` 均为手写迁移。数据库开启 `exportSchema`，改表须同步迁移、核对 `app/schemas/` 并验证覆盖升级。当前自动记账扩展复用原表。

## 三种写入路径

1. **手动表单**在 `ui/Sheet.kt` 通过 `saveExpense` 提交。`ExpenseSave` 维护写入中、成功和失败状态，拦截重复提交，失败保留填写内容。编辑沿用原记录身份。
2. **支付通知和文件导入**共用待确认队列。`CaptureService` 监听支付通知，`ui/CaptureImport.kt` 中的 `PendingActions` 提供「记一笔」和「导入账单」。前者复用手动表单，后者读取 CSV 或单表 XLSX。候选去重、分类与复核见 [自动记账设计](auto-capture-design.md)。只有 `confirmPending` 或 `confirmAllPendings` 提交成功后才计入支出。
3. **JSON 备份**由 `BackupStore` 管理数据库快照、导入预览与确认合并，`AppViewModel` 持有 `BackupImportSession`。活跃抽屉、旧个人页和旧设置页统一调用 `BackupDialog`，旧版直接导入方法已移除。备份合并与支付平台明细的预览、入队保持独立。

### 备份预览与确认（v1.13.37，versionCode 132）

- `BackupFiles` 在 IO 线程打开、读写和关闭文件流，读取按实际字节限制为 10 MiB，超限最多多读一个字节，拒绝非法 UTF-8。空流、读写和权限异常明确失败。
- `BackupCodec` 在 Default 线程解析与校验 schema 1，检查应用标记、必要集合、字段类型、分类身份、交易类型、正数金额、总额溢出、时间及备注范围。嵌套最多 32 层，分类最多 2000 个，账目最多 50000 笔。这些是当前实现的处理上限，可按后续性能测试调整。
- 合法旧文件可以省略应用标记、schema 和各可选字段。兼容旧编码器省略空列表的行为，新的导出明确写出元数据与空列表。历史收入 `type` 和分类 `kind` 保留。
- `BackupStore.preview` 读取同一事务中的当前分类和交易 uid，随后用纯函数 `planBackup` 计算预计新增、重复和分类回退。此阶段不写数据库。
- `BackupImportSession` 以 StateFlow 表达读取、预览、写入、完成和失败。确认前取消不写库，重复确认只提交一次，合并失败保留预览供重试。配置变化期间由 ViewModel 保留已读取内容和处理状态。
- 确认时 `BackupStore.merge` 在单个 Room 事务内重新读取分类和 uid、重新计划、核对与本机合计金额、插入分类及账目，结果按实际插入数计算。使用全部分类及交易身份进行判重，包含软删除墓碑。同标识分类保留本机版本。分类缺失、已删除或与账目类型不匹配时归入对应的其他分类，在预览和结果中提示。
- `mergeBackup` 按 uid 比较本机及本批记录，旧文件没有 uid 时沿用稳定指纹。`Backup.kt` 保留模型、纯合并和导出转换。
- 导出仍在同一个 Room 事务读取全部分类与交易，过滤软删除记录。JSON 只含账目和分类，不包含头像、设置、待确认记录及软删除墓碑。


### 入账与回执（v1.13.34，versionCode 129）

`postPendings` 在单笔和批量确认事务前增加 `pendingWriteCount`，事务成功后先将实际新增的回执入队，最后在 `finally` 中减回计数。应用根层从写入开始拦截触摸与返回操作，避免确认弹窗关闭后误点底层页面。等待超过 500 毫秒时，`SaveReceiptOverlay` 显示进度圈。

正式账单写入成功后，`AppViewModel` 将回执加入 `data/SaveReceipts.kt` 管理的内存队列。独立提交按顺序显示。批量确认和 JSON 备份合并按每次提交实际新增的笔数与总额生成一张回执，`InsertedBills` 忽略冲突跳过的行。首次读取旧账本、仅加入待确认、取消、整批跳过和写入失败均不触发新增反馈。

应用根层统一展示 `SaveReceipt`，动画结束后才移出队列。白色半透明玻璃层遮住背景，阻止触摸、滚动和返回操作穿透。`withFrameNanos` 将反馈时机对齐到对勾的首帧。`SaveNotice.claimFeedback()` 确保同一回执只派发一次音效和震动，避免界面重建时重复播放。编辑已有记录仅显示「修改成功」。

抽屉「常用 → 记账音效」可试听并选择水晶叮、小铜铃、水滴、木鱼或关闭音效，选项存放在 `save_sound`，默认水晶叮。试听和成功提示共用 `SaveSoundPlayer.kt`，跟随媒体音量。`SoundPool` 尚未加载完成或无法播放时改用 `MediaPlayer`。`SaveHaptics.kt` 独立处理震动。待确认的系统通知使用独立通知渠道。

## 删除反馈

正式账单删除统一调用条件软删除，仅更新 `deletedAt IS NULL` 的记录并返回受影响行数。`DeleteFeedback` 在实际写入后发送无重播的事件，失败和重复操作不发送。前台界面消费事件，通过现有播放器播放约 260 毫秒的 `delete_whoosh.wav`。关闭记账音效同时关闭删除声音，使用媒体音量。资源由 `tools/make_delete_sound.py` 生成，属于无旋律的原创噪声音效。后台和页面重建不会补播旧事件。

## 统计与摘要

统计热力图的颜色由 `ExpenseHeatmap.kt` 根据金额、当月最大金额和未来日期状态计算。日期点击仅打开明细，不持久保存选中日期，不改变颜色或边框。明细弹层的列表使用剩余空间并允许滚动，头部与补记按钮保持可见。首页分类摘要默认三项，展开显示全量，收起时保留当前筛选分类。底部导航采用最小高度和标签行高，随放大字体容纳文字，并向读屏提供角色和选中状态。

## 外观主题

| 主题 | `ui_style` | `theme_mode` |
|---|---|---|
| 线条小狗 | `puppy` | `light` |
| 哆啦A梦 | `pocket` | `light` |
| 浅色 | `default` | `light` |
| 深色 | `default` | `dark` |
| 纸间小票 | `receipt` | `light` |

- `AppTheme.from` 读取原有两个偏好键，已移除的风格与跟随系统回退为浅色。`setTheme` 在同一次 DataStore 编辑中保存两个键。`UiStyle.DEFAULT` 由浅色和深色共用，插画主题各自使用固定配色。
- `ThemePickerOverlay` 使用两列等宽、统一预览和标题高度的卡片，选中边框不会改变布局尺寸。`XzbTheme` 提供颜色和 `LocalSkin`。新增界面复用 `SkinCard`、`BadgedIcon`、`MaterialTheme` 和 `skin.chart`，并核对五种主题；最后一行只有一张卡片时保留半宽，避免缩略图比例变化。
- `ThemeWatermark` 按比例绘制两个插画主题的淡色背景，摘要卡限制在右上区域，不覆盖图表与列表主体。该图层没有点击和朗读内容。
- `LedgerArt` 按页面选择本地插画和场景。`LocalArtMotion` 读取独立的 `art_motion` 偏好，默认开启。插画主题可在场景预览中点「记录成功」测试反馈，无需写入账单。

### 纸间小票（v1.13.38）

`ReceiptModel.kt` 接收 `HomePage` 已完成查询、筛选、排序的结果，不读写数据库。时间倒序按本地自然日汇票；自 v1.13.42 起，金额排序维持当前筛选结果的全局顺序，以一张连续长票展示，不按 20 笔、金额阈值或分类分票。票头显示日/月/年或搜索范围，日期章仍使用实际记录起止日期；范围内所有记录只合计一次，金额及数字动画终点保持 Long 分精度。

`Receipt.kt` 从 `MaterialTheme` / `LocalSkin` 获取纸张、墨色、印泥色及标题字体。纸纹、撕边、虚线、条码式装饰和卷角均为原生绘制；装饰无读屏语义，日期章提供完整日期描述。窄屏、大字体及长金额改为纵向布局。每张票的页眉、逐笔交易、页脚分别进入 LazyColumn，复用既有点击与左滑操作，不增加写入路径或业务状态。

### 稳定纸角与触点日票（v1.13.41）

`ReceiptPaperProfile.kt` 从日期（金额排序票为实际日期范围及固定标识）生成稳定的四角折叠/卷曲参数，日票不依赖记录数和筛选结果。`ReceiptPaper.kt` 为分段懒列表绘制共享轮廓和连续侧影；`PaperGeometry.kt` 提供可做 JVM 测试的连续圆柱卷曲几何。卷曲面真正接回原纸面，纸背、法线明暗与高度投影分开计算；按角深度预留内容区，不改变交易命中区和数据。

`Home.kt` 热力图明细按皮肤分流：纸票使用 `PinnedDayReceipt.kt`，其他四种外观保持原弹窗。纸票复用页眉、行及合计；图钉顶部留白、合计与操作区固定，页眉和明细一同进入受限高的 LazyColumn，避免大字体时页眉挤没正文，按窗口安全区布局；空票须明确指定选中日期。原有统计背景模糊、背景/返回关闭、补记所选日期和热力图色阶不变。

`HeatmapDayClick.kt` 旁听日期格真实触点，但不消费事件，保留横向翻月、纵向滚动和原生 clickable 的键盘/读屏语义；非触摸点击回退到格子中心。用 LayoutCoordinates 的窗口位置加 View 的屏幕/窗口原点差换算，统一 Activity 和 Dialog 的屏幕像素坐标，不硬编码状态栏高度。

`ReceiptPopupMotion.kt` 提供可做 JVM 测试的单一缩放/位移轨迹与逆变换。`PinnedDayReceipt.kt` 用未变换的外层测量最终布局，内层小票与图钉作为整体在 300ms 内从点击处放大居中，150ms 原路收起；不再保留纸团网格、位图采样或折面形变。禁用 Dialog 系统窗口动画和系统 dim，由同一进度驱动自绘背景遮罩，遵循系统动画时长设置。

票外关闭由全屏祖先上的点击手势处理，不再依赖被透明布局遮住的底层 sibling。命中测试复用当前动效逆变换、纸张左右留边及纸面轮廓，避免将未绘制的小票目标矩形当成遮挡层；按钮和滚动仍按 Compose 正常消费事件。返回和关闭按钮也走同一退场动画。图钉纯装饰，各部件共用斜轴，不接管触摸/读屏。所有动效状态仅存在内存，不截图、不持久化，不增加网络请求、数据库或偏好变更。

### 热力图月汇总（v1.13.42）

`ExpenseHeatMonth.kt` 从当前本地日期、热力图页码（0–36）和既有未删除支出的按日金额生成月标题、日期格、星期偏移及总额。日历通过 YearMonth / LocalDate 的本地午夜计算，覆盖跨年、闰日和夏令时；当月未来日不计入总额。`Home.kt` 的热力图标题、当前页格子与“当月总支出”共用该模型，横翻月份同步更新，不跟随上方独立的日/月/年统计或分类筛选。空月显示 ¥0.00，合计和动画端点均保持 Long 分，不新增设置或数据写入。

## 维护约定

权限跳转保留系统设置和应用详情的回退路径，不将设备型号或本机路径写入产品逻辑。Kotlin 源码中的表情符号通过 `emo` 和码点构造。测试使用匿名样例，覆盖升级前后核对历史交易及数据库完整性。
