package com.fs.traceweb.settings;

import android.content.Context;
import android.content.SharedPreferences;

public class SettingsManager {
    private static final String PREFS = "traceweb_pro_prefs";
    private final SharedPreferences prefs;

    // Search engines
    public static final String[] SEARCH_ENGINE_NAMES = {"Google", "DuckDuckGo", "Bing", "Brave"};
    public static final String[] SEARCH_ENGINE_URLS = {
            "https://www.google.com/search?q=",
            "https://duckduckgo.com/?q=",
            "https://www.bing.com/search?q=",
            "https://search.brave.com/search?q="
    };

    // Themes
    public static final String THEME_DARK = "dark";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_AMOLED = "amoled";
    public static final String THEME_SYSTEM = "system";

    // Update channels
    public static final String CHANNEL_STABLE = "stable";
    public static final String CHANNEL_BETA = "beta";

    public SettingsManager(Context context) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // Appearance
    public String getThemeMode() { return prefs.getString("theme_mode", THEME_DARK); }
    public void setThemeMode(String v) { prefs.edit().putString("theme_mode", v).apply(); }

    public int getAccentIndex() { return prefs.getInt("accent_idx", 0); }
    public void setAccentIndex(int v) { prefs.edit().putInt("accent_idx", v).apply(); }

    public int getToolbarColorIndex() { return prefs.getInt("toolbar_color_idx", 0); }
    public void setToolbarColorIndex(int v) { prefs.edit().putInt("toolbar_color_idx", v).apply(); }

    public float getFontScale() { return prefs.getFloat("font_scale", 1.0f); }
    public void setFontScale(float v) { prefs.edit().putFloat("font_scale", v).apply(); }

    public boolean isCompactMode() { return prefs.getBoolean("compact_mode", false); }
    public void setCompactMode(boolean v) { prefs.edit().putBoolean("compact_mode", v).apply(); }

    public boolean isBottomToolbar() { return prefs.getBoolean("bottom_toolbar", false); }
    public void setBottomToolbar(boolean v) { prefs.edit().putBoolean("bottom_toolbar", v).apply(); }

    public boolean isAnimationsEnabled() { return prefs.getBoolean("animations_enabled", true); }
    public void setAnimationsEnabled(boolean v) { prefs.edit().putBoolean("animations_enabled", v).apply(); }

    // Browser
    public String getHomeUrl() { return prefs.getString("home_url", "https://www.google.com"); }
    public void setHomeUrl(String v) { prefs.edit().putString("home_url", v).apply(); }

    public int getSearchEngineIndex() { return prefs.getInt("search_engine_idx", 0); }
    public void setSearchEngineIndex(int v) { prefs.edit().putInt("search_engine_idx", v).apply(); }

    public String getSearchUrlPrefix() {
        int i = Math.max(0, Math.min(getSearchEngineIndex(), SEARCH_ENGINE_URLS.length - 1));
        return SEARCH_ENGINE_URLS[i];
    }

    public boolean isDesktopMode() { return prefs.getBoolean("desktop_mode", false); }
    public void setDesktopMode(boolean v) { prefs.edit().putBoolean("desktop_mode", v).apply(); }

    public boolean isJavaScriptEnabled() { return prefs.getBoolean("js_enabled", true); }
    public void setJavaScriptEnabled(boolean v) { prefs.edit().putBoolean("js_enabled", v).apply(); }

    public boolean isCookiesEnabled() { return prefs.getBoolean("cookies_enabled", true); }
    public void setCookiesEnabled(boolean v) { prefs.edit().putBoolean("cookies_enabled", v).apply(); }

    public boolean isThirdPartyCookiesEnabled() { return prefs.getBoolean("third_party_cookies", true); }
    public void setThirdPartyCookiesEnabled(boolean v) { prefs.edit().putBoolean("third_party_cookies", v).apply(); }

    public int getTextZoom() { return prefs.getInt("text_zoom", 100); }
    public void setTextZoom(int v) { prefs.edit().putInt("text_zoom", Math.max(50, Math.min(200, v))).apply(); }

    public boolean isFullscreenEnabled() { return prefs.getBoolean("fullscreen_mode", false); }
    public void setFullscreenEnabled(boolean v) { prefs.edit().putBoolean("fullscreen_mode", v).apply(); }

    public boolean isBlockPopups() { return prefs.getBoolean("block_popups", true); }
    public void setBlockPopups(boolean v) { prefs.edit().putBoolean("block_popups", v).apply(); }

    public boolean isRestoreLastUrl() { return prefs.getBoolean("restore_last_url", true); }
    public void setRestoreLastUrl(boolean v) { prefs.edit().putBoolean("restore_last_url", v).apply(); }

    public String getLastUrl() { return prefs.getString("last_url", getHomeUrl()); }
    public void setLastUrl(String v) { prefs.edit().putString("last_url", v).apply(); }

    // Network Inspector & HAR
    public boolean isCaptureRequestBody() { return prefs.getBoolean("capture_req_body", true); }
    public void setCaptureRequestBody(boolean v) { prefs.edit().putBoolean("capture_req_body", v).apply(); }

    public boolean isCaptureResponseBody() { return prefs.getBoolean("capture_res_body", true); }
    public void setCaptureResponseBody(boolean v) { prefs.edit().putBoolean("capture_res_body", v).apply(); }

    public boolean isRedactSensitive() { return prefs.getBoolean("redact_sensitive", true); }
    public void setRedactSensitive(boolean v) { prefs.edit().putBoolean("redact_sensitive", v).apply(); }

    public boolean isWarnBeforeSensitive() { return prefs.getBoolean("warn_sensitive", true); }
    public void setWarnBeforeSensitive(boolean v) { prefs.edit().putBoolean("warn_sensitive", v).apply(); }

    public int getMaxEntries() { return prefs.getInt("max_entries", 5000); }
    public void setMaxEntries(int v) { prefs.edit().putInt("max_entries", Math.max(100, v)).apply(); }

    public int getMaxBodySizeKb() { return prefs.getInt("max_body_kb", 2048); }
    public void setMaxBodySizeKb(int v) { prefs.edit().putInt("max_body_kb", Math.max(64, v)).apply(); }

    public int getMaxRecordingSizeMb() { return prefs.getInt("max_rec_mb", 300); }
    public void setMaxRecordingSizeMb(int v) { prefs.edit().putInt("max_rec_mb", Math.max(10, v)).apply(); }

    public int getMaxDurationMinutes() { return prefs.getInt("max_dur_min", 60); }
    public void setMaxDurationMinutes(int v) { prefs.edit().putInt("max_dur_min", Math.max(1, v)).apply(); }

    public String getHarDefaultPrefix() { return prefs.getString("har_prefix", "traceweb"); }
    public void setHarDefaultPrefix(String v) { prefs.edit().putString("har_prefix", v).apply(); }

    public boolean isAutoSaveHar() { return prefs.getBoolean("har_auto_save", false); }
    public void setAutoSaveHar(boolean v) { prefs.edit().putBoolean("har_auto_save", v).apply(); }

    // Privacy
    public boolean isDoNotTrack() { return prefs.getBoolean("do_not_track", true); }
    public void setDoNotTrack(boolean v) { prefs.edit().putBoolean("do_not_track", v).apply(); }

    // Updates
    public String getUpdateChannel() { return prefs.getString("update_channel", CHANNEL_STABLE); }
    public void setUpdateChannel(String v) { prefs.edit().putString("update_channel", v).apply(); }

    public boolean isAutoCheckUpdates() { return prefs.getBoolean("auto_check_updates", true); }
    public void setAutoCheckUpdates(boolean v) { prefs.edit().putBoolean("auto_check_updates", v).apply(); }
}
