package com.fs.traceweb.tabs;

import android.graphics.Color;
import android.webkit.WebView;

import java.util.UUID;

public class BrowserTab {
    public static final String[] COLOR_NAMES = {"Sky", "Violet", "Emerald", "Amber", "Rose", "Indigo", "Teal", "Orange"};
    public static final int[] COLOR_VALUES = {
            Color.parseColor("#38BDF8"),
            Color.parseColor("#8B5CF6"),
            Color.parseColor("#22C55E"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#EF4444"),
            Color.parseColor("#6366F1"),
            Color.parseColor("#14B8A6"),
            Color.parseColor("#F97316")
    };

    public final String id;
    public final WebView webView;
    public final boolean isPrivate;
    public String title = "New Tab";
    public String customLabel = "";
    public String groupTag = "General";
    public int colorIndex = 0;
    public boolean pinned = false;
    public boolean autoRecord = false;
    public String url = "";
    public boolean isLoading = false;
    public int progress = 0;
    public boolean desktopMode = false;

    public BrowserTab(WebView webView, boolean isPrivate, String initialUrl) {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.webView = webView;
        this.isPrivate = isPrivate;
        this.url = initialUrl != null ? initialUrl : "";
        if (isPrivate) {
            this.colorIndex = 1; // Violet default for private tabs
            this.groupTag = "Private";
        }
    }

    public String getDisplayName() {
        if (customLabel != null && !customLabel.trim().isEmpty()) return customLabel.trim();
        if (title != null && !title.trim().isEmpty()) return title.trim();
        return isPrivate ? "Private Tab" : "New Tab";
    }

    public int getAccentColor() {
        int i = Math.max(0, Math.min(colorIndex, COLOR_VALUES.length - 1));
        return COLOR_VALUES[i];
    }
}
