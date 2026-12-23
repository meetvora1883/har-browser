package com.fs.harbrowser;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.data.AccountManager;
import com.fs.traceweb.security.SecurityUtils;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.tabs.BrowserTab;
import com.fs.traceweb.ui.components.UiComponents;
import com.fs.traceweb.ui.screens.AccountsScreen;
import com.fs.traceweb.ui.screens.AnalyticsScreen;
import com.fs.traceweb.ui.screens.AnalyzerScreen;
import com.fs.traceweb.ui.screens.BookmarksHistoryScreen;
import com.fs.traceweb.ui.screens.DashboardView;
import com.fs.traceweb.ui.screens.DownloadsScreen;
import com.fs.traceweb.ui.screens.InspectorScreen;
import com.fs.traceweb.ui.screens.RecordingsScreen;
import com.fs.traceweb.ui.screens.ResourcesScreen;
import com.fs.traceweb.ui.screens.SettingsScreen;
import com.fs.traceweb.ui.screens.TabsDialog;
import com.fs.traceweb.updates.UpdateManager;

import java.io.File;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private AppContainer app;
    private LinearLayout rootLayout;
    private LinearLayout toolbar;
    private HorizontalScrollView tabStripScroll;
    private LinearLayout tabStripRow;
    private LinearLayout statsBar;
    private TextView statsText;
    private TextView secBadge;
    private TextView recBadge;
    private TextView tabBadge;
    private TextView profileBadge;
    private TextView updBadge;
    private EditText urlInput;
    private ProgressBar progressBar;
    private TextView pullBanner;
    private FrameLayout contentFrame;
    private View dashboardView;

    private final List<BrowserTab> tabs = new ArrayList<>();
    private int activeTabIdx = 0;
    private boolean showingDashboard = true;
    private boolean fullscreen = false;
    private float touchStartY = 0f;
    private boolean pulling = false;

    private static final String HAR_HOOK_JS =
            "(function(){"
            + "if(window.__twHooked) return; window.__twHooked=true;"
            + "function hdrObj(h){var o={};try{if(h&&h.forEach){h.forEach(function(v,k){o[k]=v;});}else if(h){for(var k in h){o[k]=h[k];}}}catch(e){}return JSON.stringify(o);}"
            + "var origFetch=window.fetch;"
            + "window.fetch=function(input,init){"
            + "  var t0=Date.now();"
            + "  var url=(typeof input==='string')?input:(input&&input.url?input.url:'');"
            + "  var method=(init&&init.method)?init.method:((input&&input.method)?input.method:'GET');"
            + "  var reqHdrs=(init&&init.headers)?hdrObj(init.headers):'{}';"
            + "  var reqBody=(init&&init.body)?String(init.body):'';"
            + "  return origFetch.apply(this,arguments).then(function(resp){"
            + "    try{"
            + "      var clone=resp.clone();"
            + "      var resHdrs=hdrObj(clone.headers);"
            + "      var mime=clone.headers.get('content-type')||'application/octet-stream';"
            + "      if(mime.indexOf('json')!==-1||mime.indexOf('text')!==-1||mime.indexOf('xml')!==-1||mime.indexOf('javascript')!==-1){"
            + "        clone.text().then(function(txt){"
            + "          if(window.TraceWebBridge) window.TraceWebBridge.onNetwork(method,url,resp.status,resp.statusText||'',reqHdrs,reqBody,resHdrs,txt,mime,Date.now()-t0,'fetch');"
            + "        }).catch(function(){});"
            + "      }else{"
            + "        if(window.TraceWebBridge) window.TraceWebBridge.onNetwork(method,url,resp.status,resp.statusText||'',reqHdrs,reqBody,resHdrs,'[binary]',mime,Date.now()-t0,'fetch');"
            + "      }"
            + "    }catch(e){}"
            + "    return resp;"
            + "  });"
            + "};"
            + "var XHR=XMLHttpRequest.prototype;"
            + "var origOpen=XHR.open, origSend=XHR.send, origSetHdr=XHR.setRequestHeader;"
            + "XHR.open=function(m,u){this.__twM=m;this.__twU=u;this.__twH={};return origOpen.apply(this,arguments);};"
            + "XHR.setRequestHeader=function(k,v){if(!this.__twH)this.__twH={};this.__twH[k]=v;return origSetHdr.apply(this,arguments);};"
            + "XHR.send=function(body){"
            + "  var self=this, t0=Date.now();"
            + "  var reqBody=body?String(body):'';"
            + "  this.addEventListener('loadend',function(){"
            + "    try{"
            + "      var rawH=self.getAllResponseHeaders()||'';"
            + "      var rh={}; rawH.trim().split(/[\\r\\n]+/).forEach(function(l){var idx=l.indexOf(':');if(idx>0)rh[l.slice(0,idx).trim()]=l.slice(idx+1).trim();});"
            + "      var mime=self.getResponseHeader('content-type')||'text/plain';"
            + "      var resTxt=(typeof self.responseText==='string')?self.responseText:'';"
            + "      if(window.TraceWebBridge) window.TraceWebBridge.onNetwork(self.__twM||'GET',self.__twU||'',self.status,self.statusText||'',JSON.stringify(self.__twH||{}),reqBody,JSON.stringify(rh),resTxt,mime,Date.now()-t0,'xhr');"
            + "    }catch(e){}"
            + "  });"
            + "  return origSend.apply(this,arguments);"
            + "};"
            + "})();";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        app = new AppContainer(this);

        rebuildShell();
        createTab(app.settings.isRestoreLastUrl() ? app.settings.getLastUrl() : app.settings.getHomeUrl(), false, false);
        showDashboard();

        if (app.settings.isAutoCheckUpdates()) {
            checkForUpdates(true);
        }
    }

    private void rebuildShell() {
        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(app.theme.bg());

        // Custom Toolbar
        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(app.theme.toolbarBg());
        toolbar.setPadding(app.theme.dp(6), app.theme.dp(6), app.theme.dp(6), app.theme.dp(6));

        Button homeBtn = customToolbarBtn("⌂");
        homeBtn.setOnClickListener(v -> showDashboard());

        secBadge = new TextView(this);
        secBadge.setText("•");
        secBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        secBadge.setPadding(app.theme.dp(4), 0, app.theme.dp(2), 0);

        urlInput = UiComponents.styledInput(this, app.theme, "Search or enter URL...", "");
        urlInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(13));
        urlInput.setPadding(app.theme.dp(10), app.theme.dp(6), app.theme.dp(10), app.theme.dp(6));
        urlInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlInput.setOnEditorActionListener((v, act, ev) -> {
            navigateOrSearch(urlInput.getText().toString());
            return true;
        });

        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        urlLp.setMargins(app.theme.dp(3), 0, app.theme.dp(4), 0);

        recBadge = new TextView(this);
        recBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        recBadge.setTypeface(null, Typeface.BOLD);
        recBadge.setPadding(app.theme.dp(8), app.theme.dp(5), app.theme.dp(8), app.theme.dp(5));
        recBadge.setOnClickListener(v -> toggleRecordingWithPrompt());

        tabBadge = new TextView(this);
        tabBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tabBadge.setTypeface(null, Typeface.BOLD);
        tabBadge.setTextColor(app.theme.textPrimary());
        tabBadge.setBackground(UiComponents.pressable(app.theme, app.theme.bgSecondary(), app.theme.border(), 8));
        tabBadge.setPadding(app.theme.dp(8), app.theme.dp(4), app.theme.dp(8), app.theme.dp(4));
        tabBadge.setOnClickListener(v -> openTabsDialog());

        profileBadge = new TextView(this);
        profileBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        profileBadge.setTypeface(null, Typeface.BOLD);
        profileBadge.setTextColor(Color.WHITE);
        profileBadge.setGravity(Gravity.CENTER);
        profileBadge.setOnClickListener(v -> openAccounts());

        updBadge = new TextView(this);
        updBadge.setText("UPD");
        updBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        updBadge.setTypeface(null, Typeface.BOLD);
        updBadge.setTextColor(Color.parseColor("#090E19"));
        updBadge.setBackground(UiComponents.pressable(app.theme, app.theme.success(), Color.TRANSPARENT, 99));
        updBadge.setPadding(app.theme.dp(7), app.theme.dp(4), app.theme.dp(7), app.theme.dp(4));
        updBadge.setVisibility(View.GONE);
        updBadge.setOnClickListener(v -> checkForUpdates(false));

        Button menuBtn = customToolbarBtn("⋮");
        menuBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        menuBtn.setOnClickListener(v -> showCustomMenu());

        toolbar.addView(homeBtn);
        toolbar.addView(secBadge);
        toolbar.addView(urlInput, urlLp);
        toolbar.addView(recBadge);
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbLp.setMargins(app.theme.dp(4), 0, app.theme.dp(4), 0);
        toolbar.addView(tabBadge, tbLp);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(app.theme.dp(28), app.theme.dp(28));
        prLp.setMargins(0, 0, app.theme.dp(4), 0);
        toolbar.addView(profileBadge, prLp);
        toolbar.addView(updBadge);
        toolbar.addView(menuBtn);

        // Custom Live Tab Strip
        tabStripScroll = new HorizontalScrollView(this);
        tabStripScroll.setHorizontalScrollBarEnabled(false);
        tabStripScroll.setBackgroundColor(app.theme.bgSecondary());
        tabStripRow = new LinearLayout(this);
        tabStripRow.setOrientation(LinearLayout.HORIZONTAL);
        tabStripRow.setGravity(Gravity.CENTER_VERTICAL);
        tabStripRow.setPadding(app.theme.dp(6), app.theme.dp(4), app.theme.dp(6), app.theme.dp(4));
        tabStripScroll.addView(tabStripRow);

        statsBar = new LinearLayout(this);
        statsBar.setBackgroundColor(app.theme.bgSecondary());
        statsBar.setPadding(app.theme.dp(10), app.theme.dp(3), app.theme.dp(10), app.theme.dp(3));
        statsText = new TextView(this);
        statsText.setTextColor(app.theme.accent());
        statsText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        statsBar.addView(statsText);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);

        pullBanner = new TextView(this);
        pullBanner.setText("Pull down to refresh");
        pullBanner.setTextColor(app.theme.textPrimary());
        pullBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        pullBanner.setGravity(Gravity.CENTER);
        pullBanner.setBackgroundColor(app.theme.bgSecondary());
        pullBanner.setPadding(app.theme.dp(6), app.theme.dp(5), app.theme.dp(6), app.theme.dp(5));
        pullBanner.setVisibility(View.GONE);

        contentFrame = new FrameLayout(this);

        if (app.settings.isBottomToolbar()) {
            rootLayout.addView(pullBanner, matchWrap());
            rootLayout.addView(contentFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            rootLayout.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(3)));
            rootLayout.addView(statsBar, matchWrap());
            rootLayout.addView(tabStripScroll, matchWrap());
            rootLayout.addView(toolbar, matchWrap());
        } else {
            rootLayout.addView(toolbar, matchWrap());
            rootLayout.addView(tabStripScroll, matchWrap());
            rootLayout.addView(statsBar, matchWrap());
            rootLayout.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(3)));
            rootLayout.addView(pullBanner, matchWrap());
            rootLayout.addView(contentFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        setContentView(rootLayout);
        renderTabStrip();
        updateBadges();
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private Button customToolbarBtn(String txt) {
        Button b = new Button(this);
        b.setText(txt);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setTextColor(app.theme.textPrimary());
        b.setBackground(UiComponents.pressable(app.theme, app.theme.bgSecondary(), app.theme.border(), 8));
        b.setMinimumWidth(app.theme.dp(32));
        b.setMinWidth(app.theme.dp(32));
        b.setMinimumHeight(app.theme.dp(32));
        b.setMinHeight(app.theme.dp(32));
        b.setPadding(app.theme.dp(6), app.theme.dp(2), app.theme.dp(6), app.theme.dp(2));
        return b;
    }

    private void renderTabStrip() {
        if (tabStripRow == null) return;
        tabStripRow.removeAllViews();

        for (int i = 0; i < tabs.size(); i++) {
            final int idx = i;
            BrowserTab t = tabs.get(i);
            boolean active = (!showingDashboard && i == activeTabIdx);
            int color = t.getAccentColor();

            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.HORIZONTAL);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setBackground(UiComponents.pressable(app.theme,
                    active ? app.theme.cardBg() : app.theme.inputBg(),
                    active ? color : app.theme.border(),
                    99));
            chip.setPadding(app.theme.dp(9), app.theme.dp(4), app.theme.dp(9), app.theme.dp(4));

            View dot = new View(this);
            dot.setBackground(app.theme.pillDrawable(color));
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(app.theme.dp(7), app.theme.dp(7));
            dotLp.setMargins(0, 0, app.theme.dp(5), 0);
            chip.addView(dot, dotLp);

            String label = t.getDisplayName();
            if (label.length() > 14) label = label.substring(0, 13) + "…";
            TextView tv = new TextView(this);
            tv.setText((t.pinned ? "📌 " : "") + label);
            tv.setTextColor(active ? app.theme.textPrimary() : app.theme.textSecondary());
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tv.setTypeface(null, active ? Typeface.BOLD : Typeface.NORMAL);
            chip.addView(tv);

            chip.setOnClickListener(v -> {
                activeTabIdx = idx;
                showActiveTab();
            });
            chip.setOnLongClickListener(v -> {
                TabsDialog.showCustomizeTab(this, app, t, this::renderTabStrip);
                return true;
            });

            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cLp.setMargins(0, 0, app.theme.dp(6), 0);
            tabStripRow.addView(chip, cLp);
        }

        // Custom "+ Tab" button in strip
        Button addBtn = UiComponents.accentChip(this, app.theme, "+ Tab", false);
        addBtn.setOnClickListener(v -> createTab(app.settings.getHomeUrl(), false, true));
        tabStripRow.addView(addBtn);
    }

    private void showDashboard() {
        showingDashboard = true;
        dashboardView = DashboardView.build(this, app, new DashboardView.Actions() {
            @Override public void onSearchOrNavigate(String input) { navigateOrSearch(input); }
            @Override public void onNewTab(boolean isPrivate) { createTab(app.settings.getHomeUrl(), isPrivate, true); }
            @Override public void onOpenInspector() { InspectorScreen.show(MainActivity.this, app); }
            @Override public void onOpenRecordings() { openRecordings(); }
            @Override public void onOpenAnalyzer() { AnalyzerScreen.showFilePicker(MainActivity.this, app, MainActivity.this::shareFile); }
            @Override public void onOpenResources() { ResourcesScreen.show(MainActivity.this, app, currentWebView(), MainActivity.this::shareFile); }
            @Override public void onOpenDownloads() { DownloadsScreen.show(MainActivity.this, app, currentUa(), MainActivity.this::shareFile); }
            @Override public void onOpenBookmarks() { BookmarksHistoryScreen.showBookmarks(MainActivity.this, app, MainActivity.this::navigateOrSearch); }
            @Override public void onOpenHistory() { BookmarksHistoryScreen.showHistory(MainActivity.this, app, MainActivity.this::navigateOrSearch); }
            @Override public void onOpenAnalytics() { AnalyticsScreen.show(MainActivity.this, app); }
            @Override public void onOpenAccounts() { openAccounts(); }
            @Override public void onOpenSettings() { openSettings(); }
            @Override public void onToggleRecording() { toggleRecordingWithPrompt(); }
            @Override public void onClearData() { confirmClearAllData(); }
        });
        contentFrame.removeAllViews();
        contentFrame.addView(dashboardView);
        renderTabStrip();
        updateBadges();
    }

    private void showActiveTab() {
        BrowserTab t = currentTab();
        if (t == null) { showDashboard(); return; }
        showingDashboard = false;
        contentFrame.removeAllViews();
        contentFrame.addView(t.webView);
        urlInput.setText(t.url);
        updateSecurityBadge(t.url);
        renderTabStrip();
        updateBadges();
    }

    private BrowserTab currentTab() {
        if (tabs.isEmpty()) return null;
        if (activeTabIdx < 0 || activeTabIdx >= tabs.size()) activeTabIdx = 0;
        return tabs.get(activeTabIdx);
    }

    private WebView currentWebView() {
        BrowserTab t = currentTab();
        return t != null ? t.webView : null;
    }

    private String currentUa() {
        WebView wv = currentWebView();
        return wv != null ? wv.getSettings().getUserAgentString() : null;
    }

    private void createTab(String initialUrl, boolean isPrivate, boolean switchNow) {
        WebView wv = new WebView(this);
        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(app.settings.isJavaScriptEnabled());
        ws.setDomStorageEnabled(!isPrivate);
        ws.setDatabaseEnabled(!isPrivate);
        ws.setSaveFormData(!isPrivate);
        ws.setCacheMode(isPrivate ? WebSettings.LOAD_NO_CACHE : WebSettings.LOAD_DEFAULT);
        ws.setTextZoom(app.settings.getTextZoom());
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setUserAgentString(app.settings.isDesktopMode()
                ? "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                : null);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(app.settings.isCookiesEnabled() && !isPrivate);
        cm.setAcceptThirdPartyCookies(wv, app.settings.isThirdPartyCookiesEnabled() && !isPrivate);

        BrowserTab tab = new BrowserTab(wv, isPrivate, initialUrl);
        tab.desktopMode = app.settings.isDesktopMode();
        tabs.add(tab);

        wv.addJavascriptInterface(new TraceWebBridge(), "TraceWebBridge");
        wv.setDownloadListener((url, ua, contentDisposition, mime, len) -> {
            String name = URLUtil.guessFileName(url, contentDisposition, mime);
            app.downloads.startDownload(url, name, ua);
            Toast.makeText(this, "Downloading " + name, Toast.LENGTH_SHORT).show();
        });

        wv.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                touchStartY = ev.getY();
                pulling = (wv.getScrollY() == 0);
            } else if (ev.getAction() == MotionEvent.ACTION_MOVE && pulling) {
                float dy = ev.getY() - touchStartY;
                if (dy > app.theme.dpRaw(28) && wv.getScrollY() == 0) {
                    pullBanner.setVisibility(View.VISIBLE);
                    pullBanner.setText(dy > app.theme.dpRaw(90) ? "Release to refresh..." : "Pull down to refresh");
                } else if (dy < app.theme.dpRaw(10)) {
                    pullBanner.setVisibility(View.GONE);
                }
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                float dy = ev.getY() - touchStartY;
                if (pulling && dy > app.theme.dpRaw(90) && wv.getScrollY() == 0) {
                    pullBanner.setText("Refreshing...");
                    wv.reload();
                } else {
                    pullBanner.setVisibility(View.GONE);
                }
                pulling = false;
            }
            return false;
        });

        wv.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int p) {
                tab.progress = p;
                tab.isLoading = p < 100;
                if (currentTab() == tab && !showingDashboard) {
                    progressBar.setVisibility(p < 100 ? View.VISIBLE : View.GONE);
                    progressBar.setProgress(p);
                }
            }
            @Override public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.isEmpty()) {
                    tab.title = title;
                    renderTabStrip();
                }
            }
        });

        wv.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String u = request.getUrl().toString();
                if (SecurityUtils.isSafeExternalScheme(u)) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); } catch (Exception ignored) {}
                    return true;
                }
                return false;
            }
            @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
                tab.url = url;
                tab.isLoading = true;
                if (tab.autoRecord && !app.recorder.isRecording()) {
                    app.recorder.start();
                    updateBadges();
                }
                app.recorder.setCurrentWebsite(url);
                if (currentTab() == tab && !showingDashboard) {
                    urlInput.setText(url);
                    updateSecurityBadge(url);
                }
                view.evaluateJavascript(HAR_HOOK_JS, null);
            }
            @Override public void onPageFinished(WebView view, String url) {
                tab.url = url;
                tab.isLoading = false;
                tab.title = view.getTitle() != null ? view.getTitle() : url;
                pullBanner.setVisibility(View.GONE);
                view.evaluateJavascript(HAR_HOOK_JS, null);
                renderTabStrip();
                if (!tab.isPrivate) {
                    CookieManager.getInstance().flush();
                    if (url != null && url.startsWith("http")) {
                        app.settings.setLastUrl(url);
                        app.dataStore.addHistory(url, tab.title);
                    }
                }
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) {
                    app.storage.log("ERROR", "WebView", "Load error: " + req.getUrl() + " :: " + err.getDescription());
                }
            }
        });

        if (switchNow) {
            activeTabIdx = tabs.size() - 1;
            showActiveTab();
        } else {
            renderTabStrip();
        }
        if (initialUrl != null && !initialUrl.isEmpty()) wv.loadUrl(initialUrl);
        updateBadges();
    }

    private class TraceWebBridge {
        @JavascriptInterface
        public void onNetwork(String method, String url, int status, String statusText, String reqH, String reqB, String resH, String resB, String mime, long dur, String src) {
            if (!app.recorder.isRecording()) return;
            app.recorder.addEntry(method, url, status, statusText, reqH, reqB, resH, resB, mime, dur, src);
            app.runOnUi(() -> updateBadges());
        }
    }

    private void navigateOrSearch(String raw) {
        String q = raw != null ? raw.trim() : "";
        if (q.isEmpty()) return;
        hideKeyboard();

        String target;
        boolean looksUrl = q.startsWith("http://") || q.startsWith("https://")
                || (!q.contains(" ") && (q.contains(".") || q.startsWith("localhost")));
        if (looksUrl) {
            target = (q.startsWith("http://") || q.startsWith("https://")) ? q : "https://" + q;
        } else {
            app.dataStore.addRecentSearch(q);
            try { target = app.settings.getSearchUrlPrefix() + URLEncoder.encode(q, "UTF-8"); }
            catch (Exception e) { target = "https://www.google.com"; }
        }

        if (tabs.isEmpty()) createTab(target, false, true);
        else { showActiveTab(); currentTab().webView.loadUrl(target); }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(urlInput.getWindowToken(), 0);
            urlInput.clearFocus();
        } catch (Exception ignored) {}
    }

    private void updateSecurityBadge(String url) {
        if (SecurityUtils.isHttps(url)) {
            secBadge.setText("🔒");
            secBadge.setTextColor(app.theme.success());
        } else if (url != null && url.startsWith("http://")) {
            secBadge.setText("⚠");
            secBadge.setTextColor(app.theme.warning());
        } else {
            secBadge.setText("•");
            secBadge.setTextColor(app.theme.textSecondary());
        }
    }

    private void updateBadges() {
        int count = app.recorder.getEntryCount();
        if (app.recorder.isRecording()) {
            recBadge.setText("REC " + count);
            recBadge.setTextColor(Color.WHITE);
            recBadge.setBackground(UiComponents.pressable(app.theme, app.theme.error(), Color.TRANSPARENT, 99));
        } else if (app.recorder.isPaused()) {
            recBadge.setText("PAUSE " + count);
            recBadge.setTextColor(Color.BLACK);
            recBadge.setBackground(UiComponents.pressable(app.theme, app.theme.warning(), Color.TRANSPARENT, 99));
        } else {
            recBadge.setText("HAR " + count);
            recBadge.setTextColor(app.theme.textSecondary());
            recBadge.setBackground(UiComponents.pressable(app.theme, app.theme.bgSecondary(), app.theme.border(), 99));
        }
        tabBadge.setText(String.valueOf(tabs.size()));
        if (profileBadge != null) {
            AccountManager.GoogleAccount active = app.accounts.getActiveAccount();
            if (active != null) {
                profileBadge.setText(active.getInitial());
                profileBadge.setBackground(UiComponents.pressable(app.theme, active.getColor(), Color.TRANSPARENT, 99));
            } else {
                profileBadge.setText("G");
                profileBadge.setBackground(UiComponents.pressable(app.theme, app.theme.bgSecondary(), app.theme.border(), 99));
            }
        }
        statsText.setText("Reqs: " + count + "  •  Data: " + StorageManager.formatBytes(app.recorder.getTotalBytesCaptured())
                + "  •  OK: " + app.recorder.getSuccessCount() + "  •  Fail: " + app.recorder.getFailedCount());
    }

    private void toggleRecordingWithPrompt() {
        if (app.recorder.isRecording()) {
            UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(this, app.theme, "Stop HAR Recording?",
                    app.recorder.getEntryCount() + " requests • " + StorageManager.formatBytes(app.recorder.getTotalBytesCaptured()));
            dlg.setMessage(this, "Choose whether to pause, continue, or stop and save your HAR recording.");
            dlg.addSecondaryButton(this, "Pause", v -> { dlg.dismiss(); app.recorder.pause(); updateBadges(); });
            dlg.addSecondaryButton(this, "Continue", v -> dlg.dismiss());
            dlg.addPrimaryButton(this, "Stop & Save", v -> {
                dlg.dismiss();
                app.recorder.stop();
                updateBadges();
                RecordingsScreen.promptSave(this, app, new RecordingsScreen.Callbacks() {
                    @Override public void onStateChanged() { updateBadges(); }
                    @Override public void shareFile(File f, String mime) { MainActivity.this.shareFile(f, mime); }
                });
            });
            dlg.show();
        } else if (app.recorder.isPaused()) {
            app.recorder.resume();
            updateBadges();
            Toast.makeText(this, "Recording resumed", Toast.LENGTH_SHORT).show();
        } else {
            if (app.settings.isWarnBeforeSensitive()) {
                UiComponents.showConfirm(this, app.theme, "Start HAR Recording?",
                        "Sensitive headers/tokens/cookies are " + (app.settings.isRedactSensitive() ? "REDACTED automatically." : "NOT redacted (check Settings)."),
                        "Start", false, () -> {
                            app.recorder.start();
                            updateBadges();
                            Toast.makeText(this, "Recording started", Toast.LENGTH_SHORT).show();
                        });
            } else {
                app.recorder.start();
                updateBadges();
            }
        }
    }

    private void openRecordings() {
        RecordingsScreen.show(this, app, new RecordingsScreen.Callbacks() {
            @Override public void onStateChanged() { updateBadges(); }
            @Override public void shareFile(File f, String mime) { MainActivity.this.shareFile(f, mime); }
        });
    }

    private void openTabsDialog() {
        TabsDialog.show(this, app, tabs, activeTabIdx, new TabsDialog.Actions() {
            @Override public void onSelectTab(int idx) { activeTabIdx = idx; showActiveTab(); }
            @Override public void onNewTab(boolean isPrivate) { createTab(app.settings.getHomeUrl(), isPrivate, true); }
            @Override public void onDuplicateTab(int idx) {
                if (idx >= 0 && idx < tabs.size()) {
                    BrowserTab t = tabs.get(idx);
                    createTab(t.url, t.isPrivate, true);
                }
            }
            @Override public void onCloseTab(int idx) {
                if (idx >= 0 && idx < tabs.size()) {
                    tabs.get(idx).webView.destroy();
                    tabs.remove(idx);
                    if (activeTabIdx >= tabs.size()) activeTabIdx = Math.max(0, tabs.size() - 1);
                    if (tabs.isEmpty()) showDashboard();
                    else showActiveTab();
                }
            }
            @Override public void onTabCustomized(BrowserTab tab) {
                renderTabStrip();
            }
        });
    }

    private void openAccounts() {
        AccountsScreen.show(this, app, new AccountsScreen.Callbacks() {
            @Override public void onOpenUrl(String url) { navigateOrSearch(url); }
            @Override public void onAccountChanged() { updateBadges(); }
        });
    }

    private void openSettings() {
        SettingsScreen.show(this, app, new SettingsScreen.Callbacks() {
            @Override public void onThemeOrLayoutChanged() {
                rebuildShell();
                if (showingDashboard) showDashboard();
                else showActiveTab();
            }
            @Override public void onCheckUpdates() { checkForUpdates(false); }
            @Override public void onClearAllData() { confirmClearAllData(); }
        });
    }

    private void confirmClearAllData() {
        UiComponents.showConfirm(this, app.theme, "Clear ALL Browser Data?",
                "This deletes browsing history, cookies, analytics, and current HAR buffer.",
                "Clear All", true, () -> {
                    CookieManager.getInstance().removeAllCookies(null);
                    CookieManager.getInstance().flush();
                    app.dataStore.clearHistory();
                    app.analytics.clear();
                    app.recorder.clear();
                    updateBadges();
                    if (showingDashboard) showDashboard();
                    Toast.makeText(this, "Browser data cleared.", Toast.LENGTH_SHORT).show();
                });
    }

    private void showCustomMenu() {
        String[] items = {
                "Dashboard Home",
                "Google Accounts (Saved IDs)",
                "Customize Current Tab",
                "Network Inspector (" + app.recorder.getEntryCount() + ")",
                "HAR Recordings",
                "HAR File Analyzer",
                "Resource Manager (ZIP)",
                "Downloads",
                "Bookmarks",
                "History",
                "Analytics",
                "Page Actions (Reload / Copy / Share)",
                fullscreen ? "Exit Fullscreen" : "Fullscreen",
                "Settings Center",
                "Check for Updates (v" + app.updates.getCurrentVersion() + ")"
        };
        UiComponents.showMenuSheet(this, app.theme, "TraceWeb Pro Menu", "All actions & tools", items, idx -> {
            switch (idx) {
                case 0: showDashboard(); break;
                case 1: openAccounts(); break;
                case 2:
                    BrowserTab cur = currentTab();
                    if (cur != null) TabsDialog.showCustomizeTab(this, app, cur, this::renderTabStrip);
                    break;
                case 3: InspectorScreen.show(this, app); break;
                case 4: openRecordings(); break;
                case 5: AnalyzerScreen.showFilePicker(this, app, this::shareFile); break;
                case 6: ResourcesScreen.show(this, app, currentWebView(), this::shareFile); break;
                case 7: DownloadsScreen.show(this, app, currentUa(), this::shareFile); break;
                case 8: BookmarksHistoryScreen.showBookmarks(this, app, this::navigateOrSearch); break;
                case 9: BookmarksHistoryScreen.showHistory(this, app, this::navigateOrSearch); break;
                case 10: AnalyticsScreen.show(this, app); break;
                case 11:
                    BrowserTab t = currentTab();
                    if (t != null) {
                        UiComponents.showMenuSheet(this, app.theme, "Page Actions", t.getDisplayName(),
                                new String[]{"Reload Page", "Stop Loading", "Copy URL", "Share URL", "Bookmark This Page"}, w -> {
                                    if (w == 0) t.webView.reload();
                                    else if (w == 1) t.webView.stopLoading();
                                    else if (w == 2) {
                                        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                                        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("URL", t.url));
                                        Toast.makeText(this, "URL copied", Toast.LENGTH_SHORT).show();
                                    } else if (w == 3) {
                                        Intent s = new Intent(Intent.ACTION_SEND);
                                        s.setType("text/plain");
                                        s.putExtra(Intent.EXTRA_TEXT, t.url);
                                        startActivity(Intent.createChooser(s, "Share URL"));
                                    } else if (w == 4) {
                                        boolean added = app.dataStore.toggleBookmark(t.url, t.title, t.groupTag);
                                        Toast.makeText(this, added ? "Bookmarked!" : "Removed bookmark", Toast.LENGTH_SHORT).show();
                                    }
                                });
                    }
                    break;
                case 12:
                    fullscreen = !fullscreen;
                    if (fullscreen) {
                        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                        statsBar.setVisibility(View.GONE);
                        tabStripScroll.setVisibility(View.GONE);
                    } else {
                        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                        statsBar.setVisibility(View.VISIBLE);
                        tabStripScroll.setVisibility(View.VISIBLE);
                    }
                    break;
                case 13: openSettings(); break;
                case 14: checkForUpdates(false); break;
            }
        });
    }

    private void checkForUpdates(boolean silent) {
        if (!silent) Toast.makeText(this, "Checking for updates...", Toast.LENGTH_SHORT).show();
        app.runBg(() -> {
            try {
                UpdateManager.ReleaseInfo info = app.updates.checkLatest();
                app.runOnUi(() -> {
                    if (info != null && info.isNewer) {
                        updBadge.setVisibility(View.VISIBLE);
                        if (!silent) {
                            UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(this, app.theme, "Update Available", info.tagName);
                            dlg.setMessage(this, "Current: v" + info.currentVersion + "\nLatest: " + info.tagName + "\n\n" + info.notes);
                            dlg.addSecondaryButton(this, "Later", v -> dlg.dismiss());
                            dlg.addPrimaryButton(this, "Update Now", v -> { dlg.dismiss(); downloadAndInstall(info); });
                            dlg.show();
                        }
                    } else {
                        updBadge.setVisibility(View.GONE);
                        if (!silent) Toast.makeText(this, "Up to date (v" + app.updates.getCurrentVersion() + ")", Toast.LENGTH_SHORT).show();
                    }
                });
            } catch (Exception e) {
                if (!silent) app.runOnUi(() -> Toast.makeText(this, "Update check failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void downloadAndInstall(UpdateManager.ReleaseInfo info) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "Allow 'Install unknown apps' then tap Update again.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(this, app.theme, "Downloading " + info.tagName, "Please wait");
        dlg.setCancelableFlag(false);
        TextView tv = UiComponents.subtext(this, app.theme, "Downloading... 0%");
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        dlg.body.addView(tv);
        dlg.body.addView(pb);
        dlg.show();

        app.runBg(() -> app.updates.downloadApk(info, new UpdateManager.DownloadCallback() {
            @Override public void onProgress(int pct, long done, long total) {
                app.runOnUi(() -> {
                    pb.setProgress(pct);
                    tv.setText(total > 0 ? pct + "% (" + StorageManager.formatBytes(done) + " / " + StorageManager.formatBytes(total) + ")" : StorageManager.formatBytes(done));
                });
            }
            @Override public void onComplete(File apkFile, String sha256, boolean compatible) {
                app.runOnUi(() -> {
                    dlg.dismiss();
                    if (!compatible) {
                        Toast.makeText(MainActivity.this, "Incompatible APK package; aborted.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    UiComponents.CustomDialog rDlg = new UiComponents.CustomDialog(MainActivity.this, app.theme, "Ready to Install", apkFile.getName());
                    rDlg.setMessage(MainActivity.this, "SHA-256: " + sha256.substring(0, Math.min(16, sha256.length())) + "...");
                    rDlg.addSecondaryButton(MainActivity.this, "Cancel", v -> rDlg.dismiss());
                    rDlg.addPrimaryButton(MainActivity.this, "Install", v -> {
                        rDlg.dismiss();
                        Uri uri = Uri.parse("content://com.fs.harbrowser.fileprovider/updates/" + apkFile.getName());
                        Intent install = new Intent(Intent.ACTION_VIEW);
                        install.setDataAndType(uri, "application/vnd.android.package-archive");
                        install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(install);
                    });
                    rDlg.show();
                });
            }
            @Override public void onError(String message) {
                app.runOnUi(() -> {
                    dlg.dismiss();
                    Toast.makeText(MainActivity.this, "Download failed: " + message, Toast.LENGTH_LONG).show();
                });
            }
        }));
    }

    private void shareFile(File file, String mime) {
        if (file == null || !file.exists()) {
            Toast.makeText(this, "File not found.", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = Uri.parse("content://com.fs.harbrowser.fileprovider/" + file.getName());
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType(mime != null ? mime : "*/*");
        i.putExtra(Intent.EXTRA_STREAM, uri);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(i, "Share " + file.getName()));
    }

    @Override protected void onPause() { super.onPause(); CookieManager.getInstance().flush(); }
    @Override protected void onStop() { super.onStop(); CookieManager.getInstance().flush(); }

    @Override
    public void onBackPressed() {
        if (!showingDashboard) {
            BrowserTab t = currentTab();
            if (t != null && t.webView.canGoBack()) { t.webView.goBack(); return; }
            showDashboard();
            return;
        }
        super.onBackPressed();
    }
}
