# 小账本架构

## 状态与数据流

`MainActivity` 在 Compose 根层通过 `viewModel()` 取得当前 Activity 的 `AppViewModel`。`AppRoot` 管理页面、抽屉和弹层，界面按生命周期订阅设置、正式账单、分类和待确认列表。`XzbApp` 负责初始化崩溃记录和按设置恢复通知监听。服务与界面通过同一个 `AppDb` 和 DataStore 共享数据。

```text
支付通知 → CaptureService → PaymentNotice / Rules → signals + pendings
导入账单 → PendingActions → 预览及勾选 → signals + pendings

待确认 → PendingScreen → 用户确认 → transactions
首页或待确认页「记一笔」 → AddEditSheet → saveExpense → transactions
JSON 备份 → importJson → mergeBackup → transactions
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
3. **JSON 备份**由 `importJson` 合并分类及交易。活跃抽屉中的 `BackupDialog` 管理文件选择、处理与错误状态。`BackupFiles` 在 IO 线程打开、读写和关闭文件流，空流明确失败。`mergeBackup` 按 `uid` 比较本地账单和本批记录。旧备份缺少 `uid` 时用发生时间、金额、备注和分类生成稳定标识。备份合并与支付平台明细的预览、入队是两条独立路径。备份模型、纯合并和导出转换位于 `data/Backup.kt`。导出在同一个 Room 事务读取全部分类与交易，再过滤软删除记录，保留历史交易 `type` 与分类 `kind`。序列化与解码放在 Default 线程。当前 JSON 仅含账目和分类，不包含头像、设置与待确认记录。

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

- `AppTheme.from` 读取原有两个偏好键，已移除的风格与跟随系统回退为浅色。`setTheme` 在同一次 DataStore 编辑中保存两个键。`UiStyle.DEFAULT` 由浅色和深色共用，插画主题各自使用固定配色。
- `ThemePickerOverlay` 使用两列等宽、统一预览和标题高度的卡片，选中边框不会改变布局尺寸。`XzbTheme` 提供颜色和 `LocalSkin`。新增界面复用 `SkinCard`、`BadgedIcon`、`MaterialTheme` 和 `skin.chart`，并核对四种主题。
- `ThemeWatermark` 按比例绘制两个插画主题的淡色背景，摘要卡限制在右上区域，不覆盖图表与列表主体。该图层没有点击和朗读内容。
- `LedgerArt` 按页面选择本地插画和场景。`LocalArtMotion` 读取独立的 `art_motion` 偏好，默认开启。插画主题可在场景预览中点「记录成功」测试反馈，无需写入账单。

## 维护约定

权限跳转保留系统设置和应用详情的回退路径，不将设备型号或本机路径写入产品逻辑。Kotlin 源码中的表情符号通过 `emo` 和码点构造。测试使用匿名样例，覆盖升级前后核对历史交易及数据库完整性。
