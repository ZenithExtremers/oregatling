package jp.zenithextremers.oregatling;
import java.util.*;
public class PlannerTest {
    static void ok(boolean b, String m) { if (!b) throw new AssertionError(m); }
    static List<Planner.Tap> run(Planner p, int lag) {
        List<Planner.Tap> all = new ArrayList<Planner.Tap>(); long now = 0;
        while (!p.done() && all.size() < 100000) {
            List<Planner.Tap> b = p.batch(now, 20); if (b.isEmpty()) break;
            ok(b.size() <= 20, "batch"); all.addAll(b);
            Planner.Tap l = b.get(b.size() - 1); now = Math.max(p.nextAt(), l.at + l.press + lag);
        }
        for (int i = 1; i < all.size(); i++) ok(all.get(i).at > all.get(i - 1).at + all.get(i - 1).press, "overlap " + i);
        return all;
    }
    public static void main(String[] a) {
        for (int iv : new int[]{20, 33, 100, 1000}) for (int j : new int[]{0, 30}) for (int pr : new int[]{1, 20, 10000}) {
            ok(run(new Planner(iv, pr, 1, 3, j, 137, 0, new Random(1)), 15).size() == 137, "count");
            List<Planner.Tap> t = run(new Planner(iv, pr, 1, 1, j, 0, 10000, new Random(2)), 5);
            ok(t.get(t.size() - 1).at < 10000, "time");
            if (pr == 20) System.out.println("interval " + iv + " jitter " + j + " 10s -> " + t.size());
        }
        StringBuilder s = new StringBuilder();
        for (Planner.Tap t : run(new Planner(100, 20, 2, 3, 0, 8, 0, new Random()), 5)) s.append(t.point);
        ok(s.toString().equals("00112200"), s.toString());
        Planner p = new Planner(20, 10, 1, 4, 0, 30, 0, new Random());
        p.batch(0, 10); p.undo(7); ok(p.count() == 3 && p.batch(500, 10).get(0).point == 3, "undo");
        System.out.println("OK");
    }
}
