# 引き継ぎ

- PWA ではなく Android アプリ（他アプリを押すにはユーザー補助の `dispatchGesture` が必要なため）
- Java のみ・外部ライブラリなし。`build.sh` が Ubuntu の apt の道具だけで APK を作る（Gradle 不使用）。古い dx を使うのでラムダ式は書けない
- `stubs/`：apt の android.jar（API 23）に無いクラスのコンパイル用の型だけ。APK には入らない
- `Planner.java` が撃つ順番と時刻、`GatlingService.java` が照準・パネル・連打、`MainActivity.java` が設定、`TryActivity.java` が試し撃ち
- 連打は実際の指の操作を打ち消すので、■は触れた瞬間（ACTION_DOWN）に止める。離したときの判定に変えないこと
- 座標は窓の位置でなく `getLocationOnScreen` で取る（カメラ穴のぶんずれるため）
- push のたびに GitHub Actions がエミュレーター（API 34・36）で連打・停止を確認し、画像と記録を `test-results` ブランチへ入れる
- 版を上げるときは `AndroidManifest.xml` の versionCode と versionName を両方上げる
- 署名鍵（oregatling-signing-key.zip）はナギが持っている。リポジトリに入れない。前と同じ鍵で署名しないと上書き更新できないので、新しい版を作るときは鍵のファイルをもらう
- 配る APK はリポジトリ直下の `oregatling.apk`（手元で署名して置きかえる）
