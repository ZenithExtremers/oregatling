package jp.zenithextremers.oregatling;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** 操作パネルの絵と、照準。 */
final class IconView extends View {
    static final int PLAY = 0, STOP = 1, PLUS = 2, MINUS = 3, SETTINGS = 4, CLOSE = 5, TARGET = 6;
    static final int INK = 0xFF0E2A2B, TEAL = 0xFF12A594, FIRE = 0xFFFF6A2B, GOLD = 0xFFFFD23F;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private int kind;
    private String number = "";

    IconView(Context c, int kind, String label) {
        super(c);
        this.kind = kind;
        d = c.getResources().getDisplayMetrics().density;
        setContentDescription(label);
    }

    void set(int kind, String label) { this.kind = kind; setContentDescription(label); invalidate(); }
    void number(int n) { number = String.valueOf(n); setContentDescription("照準" + n); invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float x = getWidth() / 2f, y = getHeight() / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setStrokeCap(Paint.Cap.ROUND);
        if (kind == TARGET) { target(c, x, y); return; }
        if (kind == PLAY || kind == STOP) {
            p.setColor(kind == PLAY ? TEAL : FIRE);
            c.drawCircle(x, y, 20 * d, p);
            p.setColor(0xFFFFFFFF);
            if (kind == STOP) c.drawRoundRect(new RectF(x - 7 * d, y - 7 * d, x + 7 * d, y + 7 * d), 2 * d, 2 * d, p);
            else {
                Path t = new Path();
                t.moveTo(x - 5 * d, y - 9 * d); t.lineTo(x + 10 * d, y); t.lineTo(x - 5 * d, y + 9 * d); t.close();
                c.drawPath(t, p);
            }
            return;
        }
        p.setColor(0xFFFFFFFF);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * d);
        float r = 8 * d;
        if (kind == PLUS || kind == MINUS) c.drawLine(x - r, y, x + r, y, p);
        if (kind == PLUS) c.drawLine(x, y - r, x, y + r, p);
        if (kind == CLOSE) {
            r = 6 * d;
            c.drawLine(x - r, y - r, x + r, y + r, p);
            c.drawLine(x - r, y + r, x + r, y - r, p);
        }
        if (kind == SETTINGS) {
            float[] k = {-4, 4, -1};
            for (int i = 0; i < 3; i++) {
                float ly = y + (i - 1) * 7 * d;
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(x - 9 * d, ly, x + 9 * d, ly, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x + k[i] * d, ly, 3.4f * d, p);
            }
        }
    }

    private void target(Canvas c, float x, float y) {
        float r = getWidth() / 2f - 3 * d;
        p.setColor(0x5512A594);
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFFFFFFFF);
        p.setStrokeWidth(5 * d);
        c.drawCircle(x, y, r, p);
        p.setColor(INK);
        p.setStrokeWidth(2.5f * d);
        c.drawCircle(x, y, r, p);
        for (int i = 0; i < 4; i++) {
            c.save();
            c.rotate(90 * i, x, y);
            c.drawLine(x, y - r, x, y - 7 * d, p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(FIRE);
        c.drawCircle(x, y, 3.5f * d, p);
        // 番号は右下の丸に出して、中心を隠さない
        float nx = x + r * .68f, ny = y + r * .68f;
        p.setColor(INK);
        c.drawCircle(nx, ny, 9 * d, p);
        p.setColor(GOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setFakeBoldText(true);
        p.setTextSize(12 * d);
        c.drawText(number, nx, ny + 4.3f * d, p);
    }
}
