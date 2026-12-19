package com.fs.traceweb.tabs;

import android.webkit.WebView;

import java.util.UUID;

public class BrowserTab {
    public final String id;
    public final WebView webView;
    public final boolean isPrivate;
    public String title = "New Tab";
    public String url = "";
    public boolean isLoading = false;
    public int progress = 0;
    public boolean desktopMode = false;

    public BrowserTab(WebView webView, boolean isPrivate, String initialUrl) {
        this.id = UUID.randomUUID().toString().substring(0, 8);
        this.webView = webView;
        this.isPrivate = isPrivate;
        this.url = initialUrl != null ? initialUrl : "";
    }
}
