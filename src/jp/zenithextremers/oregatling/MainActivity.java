package jp.zenithextremers.oregatling;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final int INK = 0xFF0E2A2B, SUB = 0xFF52696B, TEAL = 0xFF0B7A6E, TINT = 0xFFE3F4F1, LINE = 0xFFD5E0DF, WARN = 0xFFFFF1C9;
    private static final int[] SPEEDS = {20, 25, 33, 40, 50, 67, 100, 125, 200, 250, 333, 500, 1000, 2000, 3000, 5000, 10000, 30000, 60000};
    private Config c;
    private LinearLayout body;
    private ScrollView scroll;
    private TextView go;

    private interface Got { void value(String s); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFFFFFFF);
        scroll = new ScrollView(this);
        body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), dp(16), dp(20), dp(24));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        go = button("照準を出す", true, new View.OnClickListener() { @Override public void onClick(View v) { launch(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
        lp.setMargins(dp(20), dp(8), dp(20), dp(16));
        root.addView(go, lp);
        setContentView(root);
    }

    @Override protected void onResume() { super.onResume(); draw(); }

    @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); if (has) draw(); }

    private boolean ready() { return GatlingService.self != null; }

    private void launch() {
        if (!ready()) { openSettings(); return; }
        if (GatlingService.self.visible()) { GatlingService.self.hide(); draw(); return; }
        GatlingService.self.show(null);
        moveTaskToBack(true);
    }

    private void openSettings() { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }

    private void save() { c.save(this); draw(); }

    private void draw() {
        c = Config.load(this);
        int y = scroll.getScrollY();
        body.removeAllViews();
        TextView title = text("オレガトリング", 28, INK, true);
        body.addView(title);

        if (!ready()) setup();

        head("速さ");
        final TextView speed = text(speedText(c.interval), 34, TEAL, true);
        body.addView(speed);
        final TextView gap = text(gapText(), 15, SUB, false);
        body.addView(gap);
        SeekBar bar = new SeekBar(this);
        bar.setMax(SPEEDS.length - 1);
        int at = 0;
        for (int i = 0; i < SPEEDS.length; i++) if (Math.abs(SPEEDS[i] - c.interval) < Math.abs(SPEEDS[at] - c.interval)) at = i;
        bar.setProgress(SPEEDS.length - 1 - at);   // 右へ行くほど速い
        bar.setContentDescription("連打の速さ");
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) {
                if (!user) return;
                c.interval = SPEEDS[SPEEDS.length - 1 - p];
                speed.setText(speedText(c.interval));
                gap.setText(gapText());
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { save(); }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(48));
        bl.leftMargin = bl.rightMargin = -dp(8);
        body.addView(bar, bl);
        row("間隔を数字で決める", ms(c.interval), new View.OnClickListener() { @Override public void onClick(View v) {
            ask("間隔（ミリ秒、20〜60000）", String.valueOf(c.interval), true, new Got() { @Override public void value(String s) { c.interval = num(s, 20, 60000); save(); } });
        } });
        row("1回に押す長さ", ms(c.press), new View.OnClickListener() { @Override public void onClick(View v) {
            ask("押す長さ（ミリ秒、1〜10000）。間隔より長いと、間隔に収まる長さになります", String.valueOf(c.press), true, new Got() { @Override public void value(String s) { c.press = num(s, 1, 10000); save(); } });
        } });

        head("間隔のばらつき");
        choose(new String[]{"なし", "±10%", "±20%", "±30%"}, c.jitter / 10, new Pick() { @Override public void at(int i) { c.jitter = i * 10; save(); } });

        head("照準");
        body.addView(text("今は" + Math.max(1, c.points.length) + "か所。パネルの＋と−で増減し、番号の順に撃ちます。", 15, SUB, false));
        row("1か所で続けて押す回数", c.perPoint + "回", new View.OnClickListener() { @Override public void onClick(View v) {
            ask("1か所で続けて押す回数（1〜1000）", String.valueOf(c.perPoint), true, new Got() { @Override public void value(String s) { c.perPoint = num(s, 1, 1000); save(); } });
        } });

        head("自動停止");
        choose(new String[]{"なし", "回数", "時間"}, c.stop, new Pick() { @Override public void at(int i) { c.stop = i; save(); } });
        if (c.stop == Config.STOP_COUNT) row("止まる回数", c.stopCount + "回", new View.OnClickListener() { @Override public void onClick(View v) {
            ask("止まる回数（1〜1000000）", String.valueOf(c.stopCount), true, new Got() { @Override public void value(String s) { c.stopCount = num(s, 1, 1000000); save(); } });
        } });
        if (c.stop == Config.STOP_TIME) row("止まる時間", secs(c.stopSeconds), new View.OnClickListener() { @Override public void onClick(View v) {
            ask("止まる時間（秒、1〜86400）", String.valueOf(c.stopSeconds), true, new Got() { @Override public void value(String s) { c.stopSeconds = num(s, 1, 86400); save(); } });
        } });

        head("保存した設定");
        presets();
        space(button("今の設定と照準を保存", false, new View.OnClickListener() { @Override public void onClick(View v) {
            ask("設定の名前", c.name, false, new Got() { @Override public void value(String s) { keep(s); } });
        } }), 8);
        if (ready()) space(button("試し撃ち", false, new View.OnClickListener() { @Override public void onClick(View v) {
            GatlingService.self.hide();
            startActivity(new Intent(MainActivity.this, TryActivity.class));
        } }), 12);
        body.addView(text("止め方：■に触れる、音量ダウン、画面を消す\n対戦などのオンラインゲームでは、規約違反で利用停止になることがあります。", 14, SUB, false));

        go.setText(!ready() ? "ユーザー補助の設定を開く" : GatlingService.self.visible() ? "照準を消す" : "照準を出す");
        scroll.scrollTo(0, y);
        final int keepY = y;
        scroll.post(new Runnable() { @Override public void run() { scroll.scrollTo(0, keepY); } });
    }

    private void setup() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        box.setBackground(shape(WARN, 0));
        box.addView(text("使う前に1回だけ設定", 17, INK, true));
        box.addView(text("1. 下のボタンから「オレガトリング」を選んでオンにする\n2. 「制限付き設定」と出て押せないときは、アプリ情報を開き、右上の︙から「制限付き設定を許可」を選んで、もう一度1へ", 15, INK, false));
        TextView info = button("アプリ情報を開く", false, new View.OnClickListener() { @Override public void onClick(View v) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.topMargin = dp(10);
        box.addView(info, lp);
        space(box, 16);
    }

    // ---- 名前つき保存 ----

    private void presets() {
        final JSONArray a = Config.presets(this);
        if (a.length() == 0) body.addView(text("まだありません。", 15, SUB, false));
        for (int i = 0; i < a.length(); i++) {
            final int at = i;
            final Config x = Config.fromJson(a.optJSONObject(i) == null ? new JSONObject() : a.optJSONObject(i));
            row(x.name, speedText(x.interval) + "・" + Math.max(1, x.points.length) + "か所", new View.OnClickListener() { @Override public void onClick(View v) {
                new AlertDialog.Builder(MainActivity.this).setTitle(x.name)
                    .setPositiveButton("使う", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface q, int w) {
                        x.save(MainActivity.this);
                        if (ready() && GatlingService.self.visible()) GatlingService.self.show(null);
                        toast("「" + x.name + "」に切り替えました");
                        draw();
                    } })
                    .setNegativeButton("消す", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface q, int w) {
                        JSONArray n = new JSONArray();
                        for (int k = 0; k < a.length(); k++) if (k != at) n.put(a.opt(k));
                        Config.savePresets(MainActivity.this, n);
                        draw();
                    } })
                    .setNeutralButton("やめる", null).show();
            } });
        }
    }

    private void keep(String name) {
        name = name.trim();
        if (name.isEmpty()) { toast("名前を入れてください"); return; }
        c.name = name;
        JSONArray a = Config.presets(this), n = new JSONArray();
        boolean swapped = false;
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && name.equals(o.optString("name"))) { n.put(c.toJson()); swapped = true; } else n.put(a.opt(i));
        }
        if (!swapped) n.put(c.toJson());
        Config.savePresets(this, n);
        save();
        toast(swapped ? "「" + name + "」を上書きしました" : "「" + name + "」を保存しました");
    }

    // ---- 部品 ----

    private interface Pick { void at(int i); }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    static int num(String s, int lo, int hi) {
        try { return (int) Math.max(lo, Math.min(hi, Long.parseLong(s.trim()))); } catch (NumberFormatException e) { return lo; }
    }

    private String gapText() { return "間隔 " + ms(c.interval) + (c.interval < 50 ? "（機種によって少し遅くなります）" : ""); }

    static String speedText(int i) {
        if (i > 1000) return (i % 1000 == 0 ? String.valueOf(i / 1000) : String.format("%.1f", i / 1000f)) + "秒に1回";
        float r = 1000f / i;
        return "毎秒" + (Math.abs(r - Math.round(r)) < .08f ? String.valueOf(Math.round(r)) : String.format("%.1f", r)) + "回";
    }

    static String ms(int v) { return v >= 1000 && v % 1000 == 0 ? v / 1000 + "秒" : v + "ミリ秒"; }
    static String secs(int s) { return s >= 60 ? s / 60 + "分" + (s % 60 == 0 ? "" : s % 60 + "秒") : s + "秒"; }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private void head(String s) {
        TextView t = text(s, 18, INK, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(28);
        lp.bottomMargin = dp(4);
        body.addView(t, lp);
    }

    private void space(View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, v instanceof TextView ? dp(48) : -2);
        lp.topMargin = dp(top);
        if (v instanceof TextView) lp.bottomMargin = dp(4);
        body.addView(v, lp);
    }

    private GradientDrawable shape(int fill, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(12));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private TextView button(String s, boolean main, View.OnClickListener l) {
        TextView t = text(s, main ? 18 : 16, main ? 0xFFFFFFFF : TEAL, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33000000), main ? shape(TEAL, 0) : shape(0xFFFFFFFF, TEAL), null));
        t.setOnClickListener(l);
        return t;
    }

    private void row(String label, String value, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight(dp(52));
        r.addView(text(label, 16, INK, false), new LinearLayout.LayoutParams(0, -2, 1));
        TextView v = text(value, 16, TEAL, true);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-2, -2);
        vp.leftMargin = dp(12);
        r.addView(v, vp);
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(0x220B7A6E), null, new android.graphics.drawable.ColorDrawable(0xFFFFFFFF)));
        r.setOnClickListener(l);
        body.addView(r);
        View line = new View(this);
        line.setBackgroundColor(LINE);
        body.addView(line, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
    }

    private void choose(String[] names, int now, final Pick pick) {
        LinearLayout r = new LinearLayout(this);
        r.setPadding(dp(4), dp(4), dp(4), dp(4));
        r.setBackground(shape(TINT, 0));
        for (int i = 0; i < names.length; i++) {
            final int at = i;
            TextView t = text(names[i], 15, i == now ? 0xFFFFFFFF : INK, i == now);
            t.setGravity(Gravity.CENTER);
            if (i == now) t.setBackground(shape(TEAL, 0));
            t.setSelected(i == now);
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { pick.at(at); } });
            r.addView(t, new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        body.addView(r, lp);
    }

    private void ask(String title, String now, boolean number, final Got got) {
        final EditText e = new EditText(this);
        e.setText(now);
        e.setSingleLine();
        e.setInputType(number ? InputType.TYPE_CLASS_NUMBER : InputType.TYPE_CLASS_TEXT);
        e.setSelectAllOnFocus(true);
        FrameLayout f = new FrameLayout(this);
        f.setPadding(dp(20), dp(8), dp(20), 0);
        f.addView(e);
        AlertDialog a = new AlertDialog.Builder(this).setMessage(title).setView(f)
            .setPositiveButton("決定", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface q, int w) { got.value(e.getText().toString()); } })
            .setNegativeButton("やめる", null).create();
        a.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        a.show();
        e.requestFocus();
    }
}
