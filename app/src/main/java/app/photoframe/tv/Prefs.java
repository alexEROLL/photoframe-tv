package app.photoframe.tv;

import android.content.Context;
import android.content.SharedPreferences;
import java.math.BigInteger;
import java.security.SecureRandom;

final class Prefs {
    static final int[] INTERVALS = {5, 10, 15, 30, 60, 300, 900};
    private final SharedPreferences p;

    Prefs(Context c) { p = c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    int interval() { return p.getInt("interval", 15); }
    boolean shuffle() { return p.getBoolean("shuffle", true); }
    boolean motion() { return p.getBoolean("motion", true); }
    boolean clock() { return p.getBoolean("clock", true); }
    boolean crop() { return p.getBoolean("crop", false); }

    /** Stays the same, so a phone that scanned the code once can reconnect without it. */
    synchronized String lanKey() {
        String k = p.getString("lanKey", null);
        if (k == null) {
            k = new BigInteger(80, new SecureRandom()).setBit(79).toString(36);
            p.edit().putString("lanKey", k).commit();
        }
        return k;
    }

    void toggle(String key, boolean current) { p.edit().putBoolean(key, !current).apply(); }

    void nextInterval() {
        int next = INTERVALS[0];
        for (int v : INTERVALS) if (v > interval()) { next = v; break; }
        p.edit().putInt("interval", next).apply();
    }

    String intervalLabel() {
        int s = interval();
        return s < 60 ? s + " сек" : s / 60 + " мин";
    }
}
