#!/usr/bin/env bash
# エミュレーターで、実際に連打・停止できるかを確かめる。結果は shots/
set -u
mkdir -p shots; PKG=jp.zenithextremers.oregatling; SVC=$PKG/$PKG.GatlingService; FAIL=0
exec > >(tee shots/log.txt) 2>&1
shot() { adb exec-out screencap -p > "shots/$1.png"; }
check() { if eval "$2"; then echo "OK   $1"; else echo "FAIL $1"; FAIL=1; fi; }
logs() { adb logcat -d -s Oregatling:I | grep -v beginning; }
fired() { logs | grep -o 'stop fired=[0-9]*' | tail -1 | grep -o '[0-9]*$'; }
# adb の input は押すと離すが同時刻の擬似タッチで、API 36 では連打中に落ちることがある。画面デバイス経由で押す
touchhw() { adb emu event mouse $1 $2 0 1 >/dev/null; sleep .08; adb emu event mouse $1 $2 0 0 >/dev/null; }
adb root; sleep 3; adb wait-for-device
adb shell settings put system screen_off_timeout 1800000
read -r W H < <(adb shell wm size | tail -1 | grep -o '[0-9]*x[0-9]*' | tr x ' ')
D=$(adb shell wm density | tail -1 | grep -o '[0-9]*$'); dp() { echo $(( $1 * D / 160 )); }
PX=$(( W - $(dp 60) + $(dp 26) )); PY=$(( H / 4 + $(dp 28) ))   # ▶/■ の場所
echo "screen $W x $H density $D play $PX $PY"
adb install -r build/oregatling.apk
phase() { # $1 = 設定
  adb shell am force-stop $PKG; adb shell pm clear $PKG >/dev/null
  local dir=/data/data/$PKG/shared_prefs own; own=$(adb shell stat -c %U /data/data/$PKG)
  printf '<?xml version="1.0" encoding="utf-8"?><map><string name="now">%s</string></map>' "$(sed 's/"/\&quot;/g' <<<"$1")" > /tmp/p.xml
  adb shell mkdir -p $dir; adb push /tmp/p.xml $dir/gatling.xml >/dev/null
  adb shell chown -R $own:$own $dir; adb shell restorecon -R $dir
  adb logcat -c; adb shell settings delete secure enabled_accessibility_services >/dev/null; sleep 1
  adb shell settings put secure enabled_accessibility_services $SVC; adb shell settings put secure accessibility_enabled 1
  for n in $(seq 30); do logs | grep -q connected && break; sleep 1
    if [ $((n % 8)) = 0 ]; then echo "  補助を入れ直す"; adb shell settings delete secure enabled_accessibility_services >/dev/null; sleep 2; adb shell settings put secure enabled_accessibility_services $SVC; adb shell settings put secure accessibility_enabled 1; fi
  done; sleep 1; adb logcat -c
}
echo "== 1 補助オフの画面"; adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; shot 1_off
echo "== 2 補助オンの画面"; phase '{}'; adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3; shot 2_on
adb shell input swipe $((W/2)) $((H*3/4)) $((W/2)) $((H/5)) 300; sleep 1; shot 3_scroll
echo "== 3 毎秒10回、■で停止"
adb shell am start -W -n $PKG/.TryActivity >/dev/null; sleep 3; shot 4_try
adb shell input tap $PX $PY; sleep 6; shot 5_firing; touchhw $PX $PY; sleep 2; logs; shot 6_stopped
check "10回/秒で数十回" '[ "$(fired)" -ge 40 ]'
a=$(fired); sleep 2; check "止まったまま" '[ "$(fired)" = "$a" ] && [ "$(logs | grep -c start)" = 1 ]'
echo "== 4 毎秒50回、300回で自動停止"
phase '{"interval":20,"press":8,"stop":1,"stopCount":300}'; adb shell am start -W -n $PKG/.TryActivity >/dev/null; sleep 3
adb shell input tap $PX $PY; sleep 12; logs; shot 7_fast
check "300回で停止" '[ "$(fired)" = 300 ]'
check "300回届いた" 'logs | grep -q "hits=300 "'
echo "== 5 時間で停止＋ばらつき"
phase '{"interval":100,"jitter":30,"stop":2,"stopSeconds":3}'; adb shell am start -W -n $PKG/.TryActivity >/dev/null; sleep 3
adb shell input tap $PX $PY; sleep 6; logs; check "3秒で約30回" '[ "$(fired)" -ge 24 ] && [ "$(fired)" -le 34 ]'
echo "== 6 音量ダウンで停止"
phase '{}'; adb shell am start -W -n $PKG/.TryActivity >/dev/null; sleep 3
adb shell input tap $PX $PY; sleep 3; KD=$(adb shell getevent -pl | awk '/^add device/{d=$NF} /KEY_VOLUMEDOWN/{print d; exit}'); echo "key device $KD"
adb shell "sendevent $KD 1 114 1; sendevent $KD 0 0 0; sendevent $KD 1 114 0; sendevent $KD 0 0 0"; sleep 2; logs; check "音量ダウン" '[ -n "$(fired)" ]'
echo "== 7 ほかのアプリの上で複数の照準"
phase '{"points":[[300,1200]]}'; adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3
adb shell input tap $((W/2)) $((H - $(dp 24) - $(dp 44))); sleep 3; shot 8_overlay
for i in 1 2; do adb shell input tap $PX $((PY + $(dp 48))); sleep 1; done
adb shell input swipe $((300 + $(dp 28))) $((1200 + $(dp 28))) $((W/2)) $((H/2)) 400; sleep 1; shot 9_three
adb shell input tap $PX $PY; sleep 4; shot 10_three_fire; touchhw $PX $PY; sleep 3; logs
check "3か所で連打" 'logs | grep -q "points=3" && [ "$(fired)" -ge 20 ]'
for iv in 100 20; do for how in hw; do
  echo "== 8 ■で必ず止まるか 間隔$iv 押し方$how"
  phase "{\"interval\":$iv,\"points\":[[300,1200],[500,1300]]}"; adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 3
  adb shell input tap $((W/2)) $((H - $(dp 24) - $(dp 44))); sleep 3
  good=0
  for i in $(seq 1 20); do
    adb shell input tap $PX $PY; sleep 1.$((i * 7 % 10))
    n=$(logs | grep -c 'stop fired'); touchhw $PX $PY
    sleep 1.5; m=$(logs | grep -c 'stop fired')
    if [ "$m" -gt "$n" ]; then good=$((good+1)); else echo "  $i 回目で止まらず"; adb shell input tap $PX $PY; sleep 2; echo "  もう一度押した後: $(logs | tail -1)"; fi
  done
  check "■で停止 $good/20" '[ $good = 20 ]'
done; done
echo "== 落ちた記録"; adb logcat -d -b crash | tail -30; check "落ちていない" '! adb logcat -d -b crash | grep -q oregatling'
echo "RESULT $FAIL"; sleep 1; exit $FAIL
