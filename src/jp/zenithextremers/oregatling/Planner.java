package jp.zenithextremers.oregatling;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** いつ・どの照準を・何ミリ秒押すかを決める。Android に依存しない（test/PlannerTest.java で確認）。 */
final class Planner {
    static final int WINDOW_MS = 200;   // 1回にまとめて送る長さの上限
    static final int MAX_BATCH = 10;    // 1つのジェスチャーに入れる押す動作の上限
    static final int RELEASE_MS = 8;    // 次に押すまで必ず指を離す時間

    static final class Tap {
        final int point; final long at; final int press;
        Tap(int point, long at, int press) { this.point = point; this.at = at; this.press = press; }
    }

    private final int interval, press, perPoint, points, jitter, maxCount;
    private final long maxMs;
    private final Random random;
    private long next = 0;
    private int made = 0;

    Planner(int interval, int press, int perPoint, int points, int jitterPercent, int maxCount, long maxMs, Random random) {
        this.interval = Math.max(20, interval);
        this.press = Math.max(1, press);
        this.perPoint = Math.max(1, perPoint);
        this.points = Math.max(1, points);
        this.jitter = jitterPercent;
        this.maxCount = maxCount;
        this.maxMs = maxMs;
        this.random = random;
    }

    boolean done() {
        return (maxCount > 0 && made >= maxCount) || (maxMs > 0 && next >= maxMs);
    }

    long nextAt() { return next; }
    int count() { return made; }

    /** now（開始からのミリ秒）以降に押す分をまとめて返す。遅れていたら今から数え直す。 */
    List<Tap> batch(long now) {
        if (next < now) next = now;
        List<Tap> out = new ArrayList<Tap>();
        long first = next;
        while (!done() && out.size() < MAX_BATCH && (out.isEmpty() || next - first < WINDOW_MS)) {
            double f = jitter == 0 ? 1 : 1 + (random.nextDouble() * 2 - 1) * jitter / 100.0;
            int gap = Math.max(16, (int) Math.round(interval * f));
            out.add(new Tap((made / perPoint) % points, next, Math.max(1, Math.min(press, gap - RELEASE_MS))));
            next += gap;
            made++;
        }
        return out;
    }

    /** 途中で取り消されたとき、押せなかった数だけ戻す。 */
    void undo(int missed) { made -= missed; }
}
