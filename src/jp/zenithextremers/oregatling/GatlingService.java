package jp.zenithextremers.oregatling;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 照準と操作パネルを出して、照準の場所を連打する。 */
public final class GatlingService extends AccessibilityService {
    static final String TAG = "Oregatling";
    static GatlingService self;

    private final Handler h = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private float d;
    private final List<IconView> marks = new ArrayList<IconView>();
    private LinearLayout panel;
    private WindowManager.LayoutParams panelAt;
    private IconView fire;
    private TextView counter;
    private final List<View> extras = new ArrayList<View>();
    private boolean trying, running, eatVolumeUp;

    private Planner plan;
    private float[][] aim;
    private long began;
    private int fired, cancels, session;

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { stop("画面が消えたので止めました"); }
    };

    @Override protected void onServiceConnected() {
        self = this;
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        d = getResources().getDisplayMetrics().density;
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        Log.i(TAG, "connected");
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(Intent i) { shutdown(); return super.onUnbind(i); }
    @Override public void onDestroy() { shutdown(); super.onDestroy(); }

    private void shutdown() {
        if (self != this) return;
        hide();
        self = null;
        try { unregisterReceiver(screenOff); } catch (IllegalArgumentException ignored) {}
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (panel == null) return;
        stop("画面の向きが変わったので止めました");
        Point s = screen();
        for (IconView m : marks) {
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) m.getLayoutParams();
            keepIn(p, s, size(), size());
            wm.updateViewLayout(m, p);
        }
        keepIn(panelAt, s, dp(52), dp(260));
        wm.updateViewLayout(panel, panelAt);
    }

    /** 連打中は音量ダウンでも止まる。 */
    @Override protected boolean onKeyEvent(KeyEvent e) {
        if (e.getKeyCode() != KeyEvent.KEYCODE_VOLUME_DOWN) return false;
        if (e.getAction() == KeyEvent.ACTION_DOWN && running) {
            eatVolumeUp = true;
            stop("音量ダウンで止めました");
            return true;
        }
        if (eatVolumeUp) {
            if (e.getAction() == KeyEvent.ACTION_UP) eatVolumeUp = false;
            return true;
        }
        return false;
    }

    // ---- 表示 ----

    boolean visible() { return panel != null; }

    /** tryAt があるときは「試し撃ち」。照準1つをそこに出し、場所は保存しない。 */
    void show(int[] tryAt) {
        hide();
        trying = tryAt != null;
        Point s = screen();
        if (trying) addMark(tryAt[0] - size() / 2, tryAt[1] - size() / 2);
        else {
            int[][] pts = Config.load(this).points;
            if (pts.length == 0) addMark(s.x / 2 - size() / 2, s.y / 2 - size() / 2);
            for (int[] p : pts) addMark(p[0], p[1]);
        }
        buildPanel(s);
    }

    void hide() {
        stop(null);
        for (IconView m : marks) wm.removeView(m);
        marks.clear();
        if (panel != null) { wm.removeView(panel); panel = null; }
        extras.clear();
    }

    void hideIfTrying() { if (trying) { hide(); trying = false; } }

    private int dp(float v) { return Math.round(v * d); }
    private int size() { return dp(56); }

    private Point screen() {
        Point p = new Point();
        wm.getDefaultDisplay().getRealSize(p);
        return p;
    }

    private static void keepIn(WindowManager.LayoutParams p, Point s, int w, int hgt) {
        p.x = Config.clamp(p.x, 0, Math.max(0, s.x - w));
        p.y = Config.clamp(p.y, 0, Math.max(0, s.y - hgt));
    }

    private WindowManager.LayoutParams params(int w, int hgt, int x, int y) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, hgt,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.x = x;
        p.y = y;
        if (Build.VERSION.SDK_INT >= 28) {
            try { // カメラ穴の横にも置けるようにする（1 = SHORT_EDGES, 3 = ALWAYS）
                WindowManager.LayoutParams.class.getField("layoutInDisplayCutoutMode").setInt(p, Build.VERSION.SDK_INT >= 30 ? 3 : 1);
            } catch (ReflectiveOperationException ignored) {}
        }
        return p;
    }

    private void addMark(int x, int y) {
        final IconView m = new IconView(this, IconView.TARGET, "");
        m.number(marks.size() + 1);
        final WindowManager.LayoutParams p = params(size(), size(), x, y);
        keepIn(p, screen(), size(), size());
        m.setOnTouchListener(new View.OnTouchListener() {
            float rx, ry; int ox, oy;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { rx = e.getRawX(); ry = e.getRawY(); ox = p.x; oy = p.y; }
                else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                    p.x = ox + Math.round(e.getRawX() - rx);
                    p.y = oy + Math.round(e.getRawY() - ry);
                    keepIn(p, screen(), size(), size());
                    wm.updateViewLayout(m, p);
                } else if (e.getActionMasked() == MotionEvent.ACTION_UP) remember();
                return true;
            }
        });
        wm.addView(m, p);
        marks.add(m);
    }

    private void remember() {
        if (trying) return;
        Config c = Config.load(this);
        c.points = new int[marks.size()][];
        for (int i = 0; i < marks.size(); i++) {
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) marks.get(i).getLayoutParams();
            c.points[i] = new int[]{p.x, p.y};
        }
        c.save(this);
    }

    private void buildPanel(Point s) {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(dp(2), dp(4), dp(2), dp(4));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF00E2A2B);
        bg.setCornerRadius(dp(26));
        bg.setStroke(dp(1), 0x66FFFFFF);
        panel.setBackground(bg);

        fire = button(IconView.PLAY, "連打を始める", false);
        counter = new TextView(this);
        counter.setTextColor(0xFFFFFFFF);
        counter.setTextSize(12);
        counter.setGravity(Gravity.CENTER);
        counter.setVisibility(View.GONE);
        panel.addView(counter, new LinearLayout.LayoutParams(dp(48), dp(22)));
        if (!trying) {
            button(IconView.PLUS, "照準を増やす", true);
            button(IconView.MINUS, "照準を減らす", true);
            button(IconView.SETTINGS, "設定を開く", true);
            button(IconView.CLOSE, "照準を消す", true);
        }
        panelAt = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, s.x - dp(60), s.y / 4);
        wm.addView(panel, panelAt);
    }

    private IconView button(final int kind, String label, boolean extra) {
        final IconView b = new IconView(this, kind, label);
        b.setOnTouchListener(new View.OnTouchListener() {
            float rx, ry; int ox, oy; boolean moved, used;
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    // 連打は指の操作を打ち消すことがあるので、離すのを待たず触れた瞬間に止める
                    used = running;
                    if (running) stop(null);
                    moved = false;
                    rx = e.getRawX(); ry = e.getRawY(); ox = panelAt.x; oy = panelAt.y;
                } else if (a == MotionEvent.ACTION_MOVE && !used) {
                    float dx = e.getRawX() - rx, dy = e.getRawY() - ry;
                    if (Math.hypot(dx, dy) > dp(8)) moved = true;
                    if (moved && panel != null) {
                        panelAt.x = ox + Math.round(dx);
                        panelAt.y = oy + Math.round(dy);
                        keepIn(panelAt, screen(), panel.getWidth(), panel.getHeight());
                        wm.updateViewLayout(panel, panelAt);
                    }
                } else if (a == MotionEvent.ACTION_UP && !used && !moved) v.performClick();
                return true;
            }
        });
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                // 自分の窓を消す操作もあるので、タッチの処理が終わってから動かす
                h.post(new Runnable() { @Override public void run() { press(kind); } });
            }
        });
        panel.addView(b, new LinearLayout.LayoutParams(dp(48), dp(48)));
        if (extra) extras.add(b);
        return b;
    }

    private void press(int kind) {
        if (panel == null) return;
        if (kind == IconView.PLAY) { if (running) stop(null); else start(); }
        else if (kind == IconView.PLUS) {
            if (marks.size() >= Config.MAX_POINTS) { say("照準は" + Config.MAX_POINTS + "個までです"); return; }
            WindowManager.LayoutParams last = (WindowManager.LayoutParams) marks.get(marks.size() - 1).getLayoutParams();
            int step = dp(64), y = last.y + step;
            addMark(last.x, y > screen().y - size() ? last.y - step : y);
            remember();
        } else if (kind == IconView.MINUS) {
            if (marks.size() == 1) { say("照準は1個以上いります"); return; }
            wm.removeView(marks.remove(marks.size() - 1));
            remember();
        } else if (kind == IconView.SETTINGS) {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (kind == IconView.CLOSE) hide();
    }

    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    // ---- 連打 ----

    private void start() {
        final Config c = Config.load(this);
        int[] at = new int[2];
        panel.getLocationOnScreen(at);
        aim = new float[marks.size()][];
        for (int i = 0; i < aim.length; i++) {
            int[] m = new int[2];
            marks.get(i).getLocationOnScreen(m);
            float x = Math.max(0, m[0] + size() / 2f), y = Math.max(0, m[1] + size() / 2f);
            if (x >= at[0] && x <= at[0] + panel.getWidth() && y >= at[1] && y <= at[1] + panel.getHeight()) {
                say("照準" + (i + 1) + "がボタンに重なっています。ずらしてください");
                return;
            }
            aim[i] = new float[]{x, y};
        }
        plan = new Planner(c.interval, c.press, c.perPoint, aim.length, c.jitter,
                c.stop == Config.STOP_COUNT ? c.stopCount : 0, c.stop == Config.STOP_TIME ? c.stopSeconds * 1000L : 0, new Random());
        running = true;
        fired = cancels = 0;
        final int mine = ++session;
        look();
        Log.i(TAG, "start interval=" + c.interval + " points=" + aim.length);
        // 照準がタッチを通す状態に切り替わるのを待ってから撃つ
        h.postDelayed(new Runnable() { @Override public void run() {
            if (mine != session) return;
            began = SystemClock.uptimeMillis();
            shoot(mine);
        } }, 350);
    }

    private void shoot(final int mine) {
        if (!running || mine != session) return;
        final List<Planner.Tap> taps = plan.batch(SystemClock.uptimeMillis() - began, Math.min(20, GestureDescription.getMaxStrokeCount()));
        if (taps.isEmpty()) { stop(fired + "回で終わりました"); return; }
        final long first = taps.get(0).at;
        GestureDescription.Builder g = new GestureDescription.Builder();
        for (Planner.Tap t : taps) {
            Path path = new Path();
            path.moveTo(aim[t.point][0], aim[t.point][1]);
            g.addStroke(new GestureDescription.StrokeDescription(path, t.at - first, t.press));
        }
        final long sent = SystemClock.uptimeMillis();
        boolean ok = dispatchGesture(g.build(), new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription x) {
                if (!running || mine != session) return;
                fired += taps.size();
                cancels = 0;
                count();
                if (plan.done()) { stop(fired + "回で終わりました"); return; }
                later(mine, Math.max(0, began + plan.nextAt() - SystemClock.uptimeMillis()));
            }
            @Override public void onCancelled(GestureDescription x) {
                if (!running || mine != session) return;
                // 指で画面に触ると取り消される。押せた分だけ数えて、少し待って続ける
                long gone = SystemClock.uptimeMillis() - sent;
                int hit = 0;
                for (Planner.Tap t : taps) if (t.at - first + t.press <= gone) hit++;
                fired += hit;
                plan.undo(taps.size() - hit);
                count();
                if (++cancels >= 20) { stop("連打が続けられないので止めました"); return; }
                later(mine, 400);
            }
        }, h);
        if (!ok) stop("連打を送れませんでした。ユーザー補助を入れ直してください");
    }

    private void later(final int mine, long wait) {
        h.postDelayed(new Runnable() { @Override public void run() { shoot(mine); } }, wait);
    }

    private void count() {
        counter.setText(fired < 100000 ? String.valueOf(fired) : fired / 10000 + "万");
    }

    void stop(String why) {
        if (!running) return;
        running = false;
        session++;
        look();
        Log.i(TAG, "stop fired=" + fired + " ms=" + (SystemClock.uptimeMillis() - began));
        if (why != null) say(why);
    }

    /** 連打中は照準が自分で指を受けないようにし、パネルは■だけにする。 */
    private void look() {
        for (IconView m : marks) {
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) m.getLayoutParams();
            if (running) p.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            else p.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            m.setAlpha(running ? .45f : 1f);
            wm.updateViewLayout(m, p);
        }
        if (panel == null) return;
        fire.set(running ? IconView.STOP : IconView.PLAY, running ? "連打を止める" : "連打を始める");
        for (View v : extras) v.setVisibility(running ? View.GONE : View.VISIBLE);
        counter.setVisibility(running ? View.VISIBLE : View.GONE);
        if (running) count();
        if (running) panelAt.flags |= WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        else panelAt.flags &= ~WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
        wm.updateViewLayout(panel, panelAt);
    }
}
