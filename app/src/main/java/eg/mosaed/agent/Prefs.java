package eg.mosaed.agent;

import android.content.Context;
import android.content.SharedPreferences;

/** The only settings. No keys are stored here: the model key lives on our backend. */
final class Prefs {

    private static final String FILE = "mosaed";
    private final SharedPreferences p;

    private Prefs(Context c) { p = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE); }

    static Prefs get(Context c) { return new Prefs(c); }

    String endpoint() { return p.getString("endpoint", "").trim(); }
    void setEndpoint(String v) { p.edit().putString("endpoint", v == null ? "" : v.trim()).apply(); }

    String token() { return p.getString("token", "").trim(); }
    void setToken(String v) { p.edit().putString("token", v == null ? "" : v.trim()).apply(); }

    String lang() { return p.getString("lang", "en"); }
    void setLang(String v) { p.edit().putString("lang", v == null ? "en" : v).apply(); }

    boolean wifiOnly() { return p.getBoolean("wifi_only", false); }
    void setWifiOnly(boolean v) { p.edit().putBoolean("wifi_only", v).apply(); }

    String extraBlocked() { return p.getString("extra_blocked", "").trim(); }
    void setExtraBlocked(String v) { p.edit().putString("extra_blocked", v == null ? "" : v.trim()).apply(); }

    /** Text-only is not a setting. The app has no screenshot code at all. */
    static boolean textOnly() { return true; }
}
