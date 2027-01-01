#!/usr/bin/env bash
# 必要: apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java android-framework-res openjdk
# 署名鍵: KEYSTORE（ファイル）と KEYPASS を環境変数で渡す。鍵はリポジトリに入れない
set -euo pipefail
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS
SDK=/usr/lib/android-sdk/platforms/android-23/android.jar
RES=/usr/share/android-framework-res/framework-res.apk
rm -rf build; mkdir -p build/{stubs,classes,test,gen,dex}
J="javac -nowarn -source 8 -target 8 -encoding UTF-8 -Xlint:-options"
$J -bootclasspath "$SDK" -d build/stubs $(find stubs -name '*.java')
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$RES"
$J -bootclasspath "build/stubs:$SDK" -d build/classes $(find src build/gen -name '*.java')
javac -encoding UTF-8 -d build/test src/jp/zenithextremers/oregatling/Planner.java test/PlannerTest.java
java -cp build/test jp.zenithextremers.oregatling.PlannerTest
dalvik-exchange --dex --min-sdk-version=26 --output=build/dex/classes.dex build/classes
aapt package -f -0 arsc -M AndroidManifest.xml -S res -I "$RES" -F build/raw.apk build/dex
zipalign -f 4 build/raw.apk build/aligned.apk
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYPASS --min-sdk-version 26 --out build/oregatling.apk build/aligned.apk
apksigner verify --verbose build/oregatling.apk | head -4
