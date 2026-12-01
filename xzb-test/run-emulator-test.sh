#!/usr/bin/env bash
# ============================================================================
# 小账本 · 模拟器（AVD）回归脚本
#
# 用法：
#   bash run-emulator-test.sh boot        # 起模拟器并等待开机完成
#   bash run-emulator-test.sh install     # 装小账本 + 假微信/假支付宝，开通知使用权
#   bash run-emulator-test.sh send "微信支付" "你已支付￥18.80"   # 伪造一笔支付通知
#   bash run-emulator-test.sh log         # 拉取小账本的抓取日志与崩溃日志
#   bash run-emulator-test.sh upgrade     # 升级路径测试：装 v1.0.0 → 覆盖装最新版 → 查是否闪退
#   bash run-emulator-test.sh geo 121.47 31.23   # 模拟定位（App 目前不用定位，仅验证能力）
#   bash run-emulator-test.sh app                # 把「小账本」拉到模拟器前台（桌面图标在应用抽屉里，需上滑）
#   bash run-emulator-test.sh shot a.png         # 截图存到 out/a.png
#   bash run-emulator-test.sh stop
#
# 注意：本脚本调用原生 Windows 工具（adb/emulator），路径必须用 C:/ 形式。
# ============================================================================
set -u

SDK="$LOCALAPPDATA/Android/Sdk"
ADB="$SDK/platform-tools/adb.exe"
EMU="$SDK/emulator/emulator.exe"
AVD="${AVD:-xzb}"
PROJ="C:/Users/catjiang/Desktop/demo-project/小账本"
TEST="C:/Users/catjiang/Desktop/xzb-test/fakenotifier"
APP_PKG="com.catjiang.xiaozhangben"
LISTENER="$APP_PKG/$APP_PKG.capture.CaptureService"
OUT="$HOME/AppData/Local/Temp/xzb_out"                       # bash 用（MSYS 路径）
OUTW="C:/Users/catjiang/AppData/Local/Temp/xzb_out"          # adb 用（原生 Windows 路径，传 /c/... 会被 adb 拒绝）

mkdir -p "$OUT"

warn() { echo "!! $*"; }
say()  { echo "== $*"; }

tune() {   # 让模拟器更跟手 + 时间正确（wipe/fresh AVD 后会丢，所以每次开机重设）
  "$ADB" root >/dev/null 2>&1
  sleep 2
  "$ADB" shell setprop persist.sys.timezone Asia/Shanghai >/dev/null 2>&1
  for s in window_animation_scale transition_animation_scale animator_duration_scale; do
    "$ADB" shell settings put global "$s" 0 >/dev/null 2>&1
  done
  say "已设：时区 Asia/Shanghai、三项动画关闭"
}

boot() {
  say "启动 AVD：$AVD（窗口可见，Ctrl+C 可停）"
  # -gpu host = 走 Intel 核显（实测冷启动 190s→54s，滚动中位帧 32ms→25ms）
  # 渲染出问题时的退路：把 host 换成 swiftshader_indirect（纯 CPU，慢但稳）
  "$EMU" -avd "$AVD" -no-boot-anim -no-snapshot -no-audio -gpu host -memory 2048 -cores 2 &
  say "等待开机完成（sys.boot_completed=1）……"
  for i in $(seq 1 120); do
    b=$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r\n')
    if [ "$b" = "1" ]; then say "开机完成（第 ${i} 次探测）"; "$ADB" devices; tune; return 0; fi
    sleep 5
  done
  warn "等待超时，可能没装加速驱动（很慢）或 AVD 有问题"
  return 1
}

wait_dev() {
  "$ADB" wait-for-device
  for i in $(seq 1 60); do
    b=$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r\n')
    [ "$b" = "1" ] && return 0
    sleep 3
  done
  return 1
}

install_all() {
  wait_dev || { warn "设备未就绪"; return 1; }
  say "安装小账本"
  "$ADB" install -r -t "$PROJ/app/build/outputs/apk/debug/app-debug.apk"
  say "安装假微信 / 假支付宝（包名与真身一致，只能装在模拟器上）"
  "$ADB" install -r -t "$TEST/app/build/outputs/apk/wechat/debug/app-wechat-debug.apk"
  "$ADB" install -r -t "$TEST/app/build/outputs/apk/alipay/debug/app-alipay-debug.apk"
  say "授予通知权限（API 33+ 需要）"
  for p in "$APP_PKG" com.tencent.mm com.eg.android.AlipayGphone; do
    "$ADB" shell pm grant "$p" android.permission.POST_NOTIFICATIONS 2>/dev/null
  done
  say "免手动开启「通知使用权」（等价于系统设置里勾选）"
  "$ADB" shell cmd notification allow_listener "$LISTENER" 2>&1 | tr -d '\r'
  say "当前已授权监听器："
  "$ADB" shell settings get secure enabled_notification_listeners 2>&1 | tr -d '\r'
  say "启动小账本"
  "$ADB" shell monkey -p "$APP_PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  say "完成。接下来可跑：send / log / upgrade / geo"
}

send() {
  local title="${1:-微信支付}"
  local text="${2:-你已支付￥18.80}"
  local pkg="${3:-com.tencent.mm}"
  say "伪造通知：[$title] $text（包名 $pkg）"
  "$ADB" shell "am start -n $pkg/com.xzb.fakenotifier.MainActivity --es title '$title' --es text '$text' --ez send true" 2>&1 | tr -d '\r' | head -3
  sleep 3
  say "小账本抓取日志尾部："
  pull_log_quiet
}

pull_log_quiet() {
  "$ADB" shell cat "/sdcard/Android/data/$APP_PKG/files/capture_log.txt" 2>/dev/null \
    | tr -d '\r' | tail -8
}

log() {
  say "抓取日志 capture_log.txt"
  "$ADB" pull "/sdcard/Android/data/$APP_PKG/files/capture_log.txt" "$OUTW/capture_log.txt" 2>&1 | tail -1
  tr -d '\r' < "$OUT/capture_log.txt" 2>/dev/null | tail -40
  say "崩溃日志 crash.txt（无输出=没有崩溃）"
  "$ADB" shell cat "/sdcard/Android/data/$APP_PKG/files/crash.txt" 2>/dev/null | tr -d '\r' | tail -30
  say "待确认表内容（用 sqlite3 若有）："
  "$ADB" shell "run-as $APP_PKG ls databases 2>/dev/null" | tr -d '\r'
}

upgrade() {
  wait_dev || return 1
  say "先卸载，回到干净状态（否则同签名降级安装会被拒）"
  "$ADB" uninstall "$APP_PKG" >/dev/null 2>&1
  cp "$PROJ/小账本-v1.0.0.apk" "$OUT/xzb-v1.0.0.apk"
  cp "$PROJ/app/build/outputs/apk/debug/app-debug.apk" "$OUT/xzb-latest.apk"
  say "① 装旧版 v1.0.0（模拟老用户，DB user_version=1）"
  "$ADB" install -t "$OUTW/xzb-v1.0.0.apk" || { warn "装旧版失败"; return 1; }
  "$ADB" shell monkey -p "$APP_PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  sleep 8
  say "旧版进程 pid=$("$ADB" shell pidof "$APP_PKG" | tr -d '\r')  DB 版本=$("$ADB" shell "run-as $APP_PKG sqlite3 databases/xzb.db 'PRAGMA user_version;'" 2>/dev/null | tr -d '\r')"
  say "② 覆盖安装最新版（历史上这一步出过启动闪退）"
  "$ADB" install -r -t "$OUTW/xzb-latest.apk" || { warn "覆盖安装失败"; return 1; }
  "$ADB" shell monkey -p "$APP_PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  sleep 10
  local pid; pid=$("$ADB" shell pidof "$APP_PKG" | tr -d '\r')
  if [ -n "$pid" ]; then say "✅ 升级后进程存活 pid=$pid —— 无启动闪退"; else warn "❌ 升级后进程不存在（疑似闪退）"; fi
  say "迁移后 DB 版本（应为 4）：$("$ADB" shell "run-as $APP_PKG sqlite3 databases/xzb.db 'PRAGMA user_version;'" 2>/dev/null | tr -d '\r')"
  say "表清单：$("$ADB" shell "run-as $APP_PKG sqlite3 databases/xzb.db \"SELECT group_concat(name) FROM sqlite_master WHERE type='table';\"" 2>/dev/null | tr -d '\r')"
  say "崩溃日志（无内容=没崩）："
  "$ADB" shell cat "/sdcard/Android/data/$APP_PKG/files/crash.txt" 2>/dev/null | tr -d '\r' | tail -20
}

geo() {
  local lon="${1:-121.47}" lat="${2:-31.23}"
  say "模拟定位 经度=$lon 纬度=$lat（模拟器专用）"
  "$ADB" emu geo fix "$lon" "$lat" 2>&1 | tr -d '\r'
  say "当前模拟位置："
  "$ADB" shell dumpsys location 2>/dev/null | tr -d '\r' | grep -aiE "last location|gps" | head -5
}

app() {   # 把「小账本」拉到前台；可选传页：home / pending / settings
  local page="${1:-}"
  say "打开小账本${page:+（页=$page）}"
  if [ -n "$page" ]; then
    "$ADB" shell am start -n "$APP_PKG/.MainActivity" --es page "$page" >/dev/null 2>&1
  else
    "$ADB" shell monkey -p "$APP_PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
  fi
  sleep 2
  say "前台页面：$("$ADB" shell dumpsys activity activities 2>/dev/null | tr -d '\r' | grep -aom1 'MainActivity')"
}

shot() {   # 截图到 out/ 目录，文件名可自定义：shot 名字.png
  local name="${1:-shot-$(date +%H%M%S).png}"
  "$ADB" shell screencap -p /sdcard/_shot.png >/dev/null 2>&1
  "$ADB" pull /sdcard/_shot.png "$OUTW/$name" 2>&1 | tail -1
  say "已保存：$OUT/$name"
}

stop() {
  say "关闭模拟器"
  "$ADB" emu kill 2>&1 | tr -d '\r'
}

case "${1:-}" in
  boot)    boot ;;
  install) install_all ;;
  send)    shift; send "$@" ;;
  log)     log ;;
  upgrade) upgrade ;;
  geo)     shift; geo "$@" ;;
  app)     shift; app "$@" ;;
  shot)    shift; shot "$@" ;;
  stop)    stop ;;
  *) echo "用法: bash $0 {boot|install|app [home|pending|settings]|shot 名字.png|send \"标题\" \"正文\" [包名]|log|upgrade|geo 经度 纬度|stop}"; exit 1 ;;
esac
