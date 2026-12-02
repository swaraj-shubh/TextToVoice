package com.bhashavoice.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.bhashavoice.app.BuildConfig;

/** Small persisted settings: backend URL and the last-used choices. */
public final class Prefs {
    private static final String KEY_URL = "backend_url";
    private static final String KEY_SOURCE = "source_lang";
    private static final String KEY_TARGET = "target_lang";
    private static final String KEY_SPEED = "speed";
    private static final String KEY_NIGHT = "night_mode";

    private final SharedPreferences sp;

    public Prefs(Context context) {
        sp = context.getApplicationContext().getSharedPreferences("bhashavoice", Context.MODE_PRIVATE);
    }

    public String backendUrl() {
        return sp.getString(KEY_URL, BuildConfig.DEFAULT_BACKEND_URL);
    }

    public void setBackendUrl(String url) {
        sp.edit().putString(KEY_URL, url).apply();
    }

    /** AppCompatDelegate.MODE_NIGHT_* value; -1 = follow system. */
    public int nightMode() { return sp.getInt(KEY_NIGHT, -1); }
    public void setNightMode(int mode) { sp.edit().putInt(KEY_NIGHT, mode).apply(); }

    public String sourceLanguage() { return sp.getString(KEY_SOURCE, "en-IN"); }
    public String targetLanguage() { return sp.getString(KEY_TARGET, "hi-IN"); }
    public float speed() { return sp.getFloat(KEY_SPEED, 1.0f); }

    public void saveChoices(String source, String target, float speed) {
        sp.edit().putString(KEY_SOURCE, source).putString(KEY_TARGET, target).putFloat(KEY_SPEED, speed).apply();
    }

    /** Normalises a user-typed URL: adds http:// and a trailing slash. Returns null if unusable. */
    public static String normalizeUrl(String raw) {
        if (raw == null) return null;
        String url = raw.trim();
        if (url.isEmpty()) return null;
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "http://" + url;
        if (!url.endsWith("/")) url += "/";
        return okhttp3.HttpUrl.parse(url) == null ? null : url;
    }
}
