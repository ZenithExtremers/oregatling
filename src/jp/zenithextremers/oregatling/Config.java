package jp.zenithextremers.oregatling;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** 設定1組。今の設定も、名前つきの保存も同じ形。 */
final class Config {
    static final int STOP_NONE = 0, STOP_COUNT = 1, STOP_TIME = 2;
    static final int MAX_POINTS = 10;

    String name = "";
    int interval = 100, press = 20, perPoint = 1, jitter = 0;
    int stop = STOP_NONE, stopCount = 100, stopSeconds = 60;
    int[][] points = new int[0][];   // 照準の窓の左上（px）

    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    JSONObject toJson() {
        try {
            JSONObject o = new JSONObject();
            o.put("name", name).put("interval", interval).put("press", press).put("perPoint", perPoint)
             .put("jitter", jitter).put("stop", stop).put("stopCount", stopCount).put("stopSeconds", stopSeconds);
            JSONArray a = new JSONArray();
            for (int[] p : points) a.put(new JSONArray().put(p[0]).put(p[1]));
            return o.put("points", a);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    static Config fromJson(JSONObject o) {
        Config c = new Config();
        c.name = o.optString("name", "");
        c.interval = clamp(o.optInt("interval", 100), 20, 60000);
        c.press = clamp(o.optInt("press", 20), 1, 10000);
        c.perPoint = clamp(o.optInt("perPoint", 1), 1, 1000);
        c.jitter = clamp(o.optInt("jitter", 0), 0, 30);
        c.stop = clamp(o.optInt("stop", 0), 0, 2);
        c.stopCount = clamp(o.optInt("stopCount", 100), 1, 1000000);
        c.stopSeconds = clamp(o.optInt("stopSeconds", 60), 1, 86400);
        JSONArray a = o.optJSONArray("points");
        int n = a == null ? 0 : Math.min(a.length(), MAX_POINTS);
        c.points = new int[n][];
        for (int i = 0; i < n; i++) {
            JSONArray p = a.optJSONArray(i);
            c.points[i] = p == null ? new int[]{0, 0} : new int[]{p.optInt(0), p.optInt(1)};
        }
        return c;
    }

    private static SharedPreferences prefs(Context x) { return x.getSharedPreferences("gatling", Context.MODE_PRIVATE); }

    static Config load(Context x) {
        try { return fromJson(new JSONObject(prefs(x).getString("now", "{}"))); }
        catch (JSONException e) { return new Config(); }
    }

    void save(Context x) { prefs(x).edit().putString("now", toJson().toString()).apply(); }

    static JSONArray presets(Context x) {
        try { return new JSONArray(prefs(x).getString("presets", "[]")); }
        catch (JSONException e) { return new JSONArray(); }
    }

    static void savePresets(Context x, JSONArray a) { prefs(x).edit().putString("presets", a.toString()).apply(); }
}
