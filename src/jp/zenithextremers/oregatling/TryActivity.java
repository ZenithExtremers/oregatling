package jp.zenithextremers.oregatling;

import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 試し撃ち：この画面が受けた連打を数える。 */
public final class TryActivity extends Activity {
    private final long[] recent = new long[512];
    private int hits;
    private TextView big, rate;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF12A594);
        getWindow().setStatusBarColor(0xFF12A594);
        getWindow().setNavigationBarColor(0xFF12A594);
        getWindow().getDecorView().setSystemUiVisibility(0);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        big = text("0", 88, true);
        rate = text("▶で連打、指でも押せます", 18, false);
        col.addView(big);
        col.addView(rate);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        lp.topMargin = Math.round(48 * getResources().getDisplayMetrics().density);
        root.addView(col, lp);
        root.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_POINTER_DOWN) hit();
                return true;
            }
        });
        setContentView(root);
    }

    private TextView text(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(bold ? 0xFFFFFFFF : 0xFF0E2A2B);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    private void hit() {
        long now = SystemClock.uptimeMillis();
        recent[hits++ % recent.length] = now;
        int n = 0;
        for (int i = 0; i < Math.min(hits, recent.length); i++) if (now - recent[i] < 1000) n++;
        big.setText(String.valueOf(hits));
        rate.setText("直前の1秒で " + n + "回");
        if (hits % 10 == 0) Log.i(GatlingService.TAG, "hits=" + hits + " rate=" + n);
    }

    /** 補助の接続や画面の準備が遅れても照準が出るように、表示中は見張る。 */
    private final Runnable watch = new Runnable() {
        @Override public void run() {
            View v = getWindow().getDecorView();
            GatlingService s = GatlingService.self;
            if (s != null && !s.visible() && v.getWidth() > 0 && hasWindowFocus())
                s.show(new int[]{v.getWidth() / 2, v.getHeight() * 3 / 5});
            big.postDelayed(this, 250);
        }
    };

    @Override protected void onResume() { super.onResume(); big.post(watch); }

    @Override protected void onPause() {
        super.onPause();
        big.removeCallbacks(watch);
        if (GatlingService.self != null) GatlingService.self.hideIfTrying();
    }
}
