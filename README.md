# 小账本 · Xiaozhangben

一款**纯本地、只记支出**的安卓记账 App。用 Kotlin + Jetpack Compose 写的个人项目，数据全部存在手机本地，不联网、不上传任何账目。

## 功能

- **记一笔**：数字键盘直接输入金额（元/角/分），支持备注、分类、发生时间
- **自动抓取**：读取微信 / 支付宝的支付通知，自动生成待确认账单，确认后入账（含去重与补录）
- **账单管理**：按时间段（本周 / 本月 / 本年 / 自定义）统计，环形图 + 分类明细，金额滚动动画
- **排序与搜索**：按时间或金额排序；关键字搜索备注与分类
- **四套皮肤**：默认 / 扁平插画 / 清新 / 复古，长按页面任意处唤出 3D 卡片轮播切换
- **导入导出**：JSON 备份，可跨设备迁移

## 构建

需要 JDK 17 与 Android SDK（compileSdk 35，minSdk 29）。

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

> 仓库里不含签名密钥与 `local.properties`（本机 SDK 路径），自行构建时请在本地补一个 `local.properties`：
>
> ```
> sdk.dir=/path/to/Android/Sdk
> ```

## 目录

| 路径 | 说明 |
|---|---|
| `app/src/main/java/com/catjiang/xiaozhangben/` | 源码（`data/` Room 数据层、`capture/` 通知抓取、`ui/` Compose 界面） |
| `app/schemas/` | Room 各版本 schema（迁移用） |
| `docs/` | 设计与风格参考 |
| `prototype/index.html` | HTML 交互原型 |
| `xzb-test/` | 模拟器回归脚本与假通知器（仅开发用） |
| `HANDOFF.md` | 开发交接文档：版本沿革、踩坑记录 |

## 隐私

App 无网络权限依赖，账单只落在本机 SQLite（`xzb.db`）。通知监听只解析支付类通知的标题与金额，不上传、不分享。
