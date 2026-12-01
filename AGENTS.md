# 协作约定

本仓库同时被人类和 AI 助手修改，请遵守以下约定。

## 每次改动都要闭环

1. **改代码**
2. **更新文档**：行为变化写进 [CHANGELOG.md](CHANGELOG.md)；踩到的坑与决策依据追加到 [HANDOFF.md](HANDOFF.md)；架构级变化同步 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
3. **构建验证**：`./gradlew assembleDebug`，有 UI 改动再跑一次真机冒烟
4. **提交并推送**：
   ```bash
   git add -A
   git commit -m "vX.Y.Z：一句话说清改了什么"
   git push
   ```
5. 发正式版时同步 bump `versionCode`/`versionName` 并挂 Release 附件

> 不要把「改了但没提交」的改动留在工作区——换台电脑就找不回来了。

## 提交信息格式

```
v<版本号>：<一句话概述>

- 具体改动 1
- 具体改动 2
```

纯文档/工具改动可不带版本号，如 `docs: 补充抓取链路说明`。

## 代码红线（违反会出事）

| 红线 | 原因 |
|---|---|
| 金额一律 `Long` 存「分」 | 浮点会累加误差 |
| 不写死机型 / 品牌 / 绝对路径 | APK 要发给各种手机，通用性第一 |
| Kotlin 源码不写 emoji 字面量，用码点 | 写文件工具会损坏 emoji，曾导致图标错乱 |
| 改数据库必须手写 `Migration` 并核对 `app/schemas/` | 否则老用户升级直接闪退 |
| 删除只用软删除（`deletedAt`） | 为跨设备合并保留墓碑 |
| 界面文案不出现机型/品牌名 | 产品要求通用 |
| 不提交 `keystore/`、`local.properties`、`*.apk`、`build/` | 签名泄漏 = 别人能签同签名假更新；其余是体积与本机路径 |

## 风格与交互约定

- 新增 UI 走皮肤入口（`SkinCard` / `BadgedIcon` / `skin.chart`），不写死颜色
- 界面宁简勿繁：不加不必要的入口、按钮、自动弹窗
- 动效要跟手：状态变化用动画过渡，数字从 0 滚到目标值
- 主题/皮肤相关改动，四套风格都要过一遍

## 文档语言

中文为主，代码注释可中英混排。技术名词保留英文原文（Room、Compose、DataStore、Pager 等）。
