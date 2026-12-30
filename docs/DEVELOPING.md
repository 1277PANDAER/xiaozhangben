# 开发与发版

## 1. 新电脑从零跑起来

```bash
# 依赖
#   JDK 17（Temurin）
#   Android SDK：platforms;android-35、build-tools;34.0.0、platform-tools

git clone https://github.com/1277PANDAER/xiaozhangben.git
cd xiaozhangben
echo "sdk.dir=/absolute/path/to/Android/Sdk" > local.properties
export JAVA_HOME=/path/to/jdk-17

./gradlew assembleDebug --console=plain     # 首次会下载依赖，之后增量 10~30s
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

> `local.properties` 与 `keystore/` **不在仓库里**（见 `.gitignore`）。debug 构建若需与既有安装包同签名，需把自己的 `debug.keystore` 放到 `~/.android/debug.keystore`；否则签名不同，安装时会被系统拒绝覆盖，只能卸载重装（会丢数据）。

## 2. 单元测试

```bash
./gradlew testDebugUnitTest
```

v1.13.34 共 89 项测试，覆盖通知识别、文件导入、疑似重复、备份合并、入账回执、主题、周期、账单流程和搜索。

Windows 中文路径下，如果测试类已生成却全部报 `ClassNotFoundException`，先检查 JDK 的 `native.encoding`。使用 JDK 17 且本机编码为 GBK 时，可在 PowerShell 中为本次测试指定与 Java 启动器一致的参数文件编码。工程的默认 UTF-8 设置保持不变。

```powershell
.\gradlew.bat testDebugUnitTest --console=plain '-Dorg.gradle.jvmargs=-Xmx3072m -Dfile.encoding=GBK'
```

## 3. 装到真机

```bash
export PATH="$PATH:$ANDROID_HOME/platform-tools"
adb devices
adb install -r -t app/build/outputs/apk/debug/app-debug.apk

# 部分国产 ROM（如 Flyme）直接 adb install 会被拦：走 push + pm install
adb push app/build/outputs/apk/debug/app-debug.apk /data/local/tmp/x.apk
adb shell pm install -r -t /data/local/tmp/x.apk
```

覆盖安装（`-r`）保留数据。升级前后建议核对：

```bash
# 升级前备份（debug 包可用 run-as 读私有目录）
for f in xzb.db xzb.db-wal xzb.db-shm; do
  adb exec-out run-as com.catjiang.xiaozhangben cat databases/$f > $f
done

# 核对账目：笔数 / 合计 / 数据库版本
python -c "import sqlite3;c=sqlite3.connect('xzb.db');print(c.execute('PRAGMA user_version').fetchone(), c.execute('select count(*),sum(amount) from transactions').fetchone())"
```

## 4. 模拟器

`xzb-test/run-emulator-test.sh`（Windows + AVD）支持 `boot / install / app / shot / send / log / upgrade / geo / stop`。
其中 `upgrade` 会「先装老版本再覆盖装最新版」，专门验证数据库迁移不闪退。

## 5. 发版流程

1. 改 `app/build.gradle.kts`：`versionCode +1`、`versionName` 递增
2. `./gradlew assembleDebug`
3. 复制产物：`cp app/build/outputs/apk/debug/app-debug.apk "小账本-vX.Y.Z.apk"`
4. 更新 **[CHANGELOG.md](../CHANGELOG.md)** 与 **[HANDOFF.md](../HANDOFF.md)**
5. 提交并推送：
   ```bash
   git add -A && git commit -m "vX.Y.Z：一句话说明" && git push
   ```
6. 挂 Release 附件（手机可直接下载安装）：
   ```bash
   cp "小账本-vX.Y.Z.apk" xiaozhangben-vX.Y.Z.apk
   gh release create vX.Y.Z "xiaozhangben-vX.Y.Z.apk#xiaozhangben-vX.Y.Z.apk" --title "小账本 vX.Y.Z" --notes "更新说明"
   ```

> 国内网络推送 GitHub 需要代理：`export HTTPS_PROXY=http://127.0.0.1:7897`（按本机实际端口）。

## 6. 已知的坑

| 现象 | 原因 / 处理 |
|---|---|
| `testDebugUnitTest` 报 ClassNotFoundException | 参见第 2 节的编码设置，也可在纯 ASCII 路径复测 |
| `adb install` 提示 `INSTALL_FAILED_USER_RESTRICTED` | Flyme 等 ROM 限制，改 `push` + `pm install -r -t` |
| `adb shell input text 中文` 抛异常 | adb 不支持 CJK 输入，验证中文搜索请跑单测或改用 ASCII 备注 |
| 覆盖安装被拒（签名不一致） | 本机没有原 `debug.keystore`，只能卸载重装（先导出备份） |
| 打包报 `Unable to delete directory` | 有进程占着 `app-debug.apk`（如资源管理器预览），关掉重试 |
| 升级后闪退 | 数据库迁移没写或 schema 不一致，`adb logcat` 里搜 `room` 看报错 |
| 抓取「当场不弹、点开才有」 | 系统冻结了监听进程，属于 ROM 行为；靠启动时补捞兜底 + 加入电池白名单 |

## 7. 代码红线

- 金额一律存「分」（Long），显示时才除以 100
- 不写死机型 / 品牌 / 绝对路径（APK 要发给不同手机）
- Kotlin 源码不用 emoji 字面量，用码点
- 改数据库必须手写迁移 + 核对 `app/schemas/` 快照
- 删除走软删除（`deletedAt`），不做物理删除
