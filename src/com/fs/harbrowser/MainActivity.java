package com.fs.harbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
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
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.security.SecurityUtils;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.tabs.BrowserTab;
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
    private LinearLayout statsBar;
    private TextView statsText;
    private TextView secBadge;
    private TextView recBadge;
    private TextView tabBadge;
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

        // Toolbar
        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(app.theme.toolbarBg());
        toolbar.setPadding(app.theme.dp(6), app.theme.dp(6), app.theme.dp(6), app.theme.dp(6));

        Button homeBtn = iconBtn("⌂");
        homeBtn.setOnClickListener(v -> showDashboard());

        secBadge = new TextView(this);
        secBadge.setText("•");
        secBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        secBadge.setPadding(app.theme.dp(4), 0, app.theme.dp(2), 0);

        urlInput = new EditText(this);
        urlInput.setHint("Search or enter URL...");
        urlInput.setSingleLine(true);
        urlInput.setTextColor(app.theme.textPrimary());
        urlInput.setHintTextColor(app.theme.textSecondary());
        urlInput.setBackground(app.theme.inputDrawable());
        urlInput.setPadding(app.theme.dp(10), app.theme.dp(6), app.theme.dp(10), app.theme.dp(6));
        urlInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(13));
        urlInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlInput.setOnEditorActionListener((v, act, ev) -> {
            navigateOrSearch(urlInput.getText().toString());
            return true;
        });

        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        urlLp.setMargins(app.theme.dp(3), 0, app.theme.dp(4), 0);

        recBadge = new TextView(this);
        recBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        recBadge.setTypeface(null, android.graphics.Typeface.BOLD);
        recBadge.setPadding(app.theme.dp(7), app.theme.dp(4), app.theme.dp(7), app.theme.dp(4));
        recBadge.setOnClickListener(v -> toggleRecordingWithPrompt());

        tabBadge = new TextView(this);
        tabBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tabBadge.setTextColor(app.theme.textPrimary());
        tabBadge.setBackground(app.theme.rounded(app.theme.bgSecondary(), app.theme.border(), 6));
        tabBadge.setPadding(app.theme.dp(7), app.theme.dp(3), app.theme.dp(7), app.theme.dp(3));
        tabBadge.setOnClickListener(v -> openTabsDialog());

        updBadge = new TextView(this);
        updBadge.setText("UPD");
        updBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        updBadge.setTextColor(Color.WHITE);
        updBadge.setBackground(app.theme.pillDrawable(app.theme.success()));
        updBadge.setPadding(app.theme.dp(6), app.theme.dp(3), app.theme.dp(6), app.theme.dp(3));
        updBadge.setVisibility(View.GONE);
        updBadge.setOnClickListener(v -> checkForUpdates(false));

        Button menuBtn = iconBtn("⋮");
        menuBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        menuBtn.setOnClickListener(this::showMenu);

        toolbar.addView(homeBtn);
        toolbar.addView(secBadge);
        toolbar.addView(urlInput, urlLp);
        toolbar.addView(recBadge);
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbLp.setMargins(app.theme.dp(4), 0, app.theme.dp(2), 0);
        toolbar.addView(tabBadge, tbLp);
        toolbar.addView(updBadge);
        toolbar.addView(menuBtn);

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
            rootLayout.addView(toolbar, matchWrap());
        } else {
            rootLayout.addView(toolbar, matchWrap());
            rootLayout.addView(statsBar, matchWrap());
            rootLayout.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(3)));
            rootLayout.addView(pullBanner, matchWrap());
            rootLayout.addView(contentFrame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        setContentView(rootLayout);
        updateBadges();
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private Button iconBtn(String txt) {
        Button b = new Button(this);
        b.setText(txt);
        b.setTextColor(app.theme.textPrimary());
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setMinimumWidth(app.theme.dp(32));
        b.setMinWidth(app.theme.dp(32));
        b.setPadding(app.theme.dp(4), app.theme.dp(2), app.theme.dp(4), app.theme.dp(2));
        return b;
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
            @Override public void onOpenSettings() { openSettings(); }
            @Override public void onToggleRecording() { toggleRecordingWithPrompt(); }
            @Override public void onClearData() { confirmClearAllData(); }
        });
        contentFrame.removeAllViews();
        contentFrame.addView(dashboardView);
        updateBadges();
    }

    private void showActiveTab() {
        BrowserTab t = currentTab();
        if (t == null) {
            showDashboard();
            return;
        }
        showingDashboard = false;
        contentFrame.removeAllViews();
        contentFrame.addView(t.webView);
        urlInput.setText(t.url);
        updateSecurityBadge(t.url);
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
                if (title != null && !title.isEmpty()) tab.title = title;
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
        }
        if (initialUrl != null && !initialUrl.isEmpty()) {
            wv.loadUrl(initialUrl);
        }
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

        if (tabs.isEmpty()) {
            createTab(target, false, true);
        } else {
            showActiveTab();
            currentTab().webView.loadUrl(target);
        }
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
            recBadge.setBackground(app.theme.pillDrawable(app.theme.error()));
        } else if (app.recorder.isPaused()) {
            recBadge.setText("PAUSE " + count);
            recBadge.setTextColor(Color.BLACK);
            recBadge.setBackground(app.theme.pillDrawable(app.theme.warning()));
        } else {
            recBadge.setText("HAR " + count);
            recBadge.setTextColor(app.theme.textSecondary());
            recBadge.setBackground(app.theme.pillDrawable(app.theme.bgSecondary()));
        }
        tabBadge.setText(String.valueOf(tabs.size()));
        statsText.setText("Reqs: " + count + "  •  Data: " + StorageManager.formatBytes(app.recorder.getTotalBytesCaptured())
                + "  •  OK: " + app.recorder.getSuccessCount() + "  •  Fail: " + app.recorder.getFailedCount());
    }

    private void toggleRecordingWithPrompt() {
        if (app.recorder.isRecording()) {
            new AlertDialog.Builder(this)
                    .setTitle("Stop HAR Recording?")
                    .setMessage("Captured " + app.recorder.getEntryCount() + " requests (" + StorageManager.formatBytes(app.recorder.getTotalBytesCaptured()) + ").")
                    .setPositiveButton("Stop & Save", (d, w) -> {
                        app.recorder.stop();
                        updateBadges();
                        RecordingsScreen.promptSave(this, app, new RecordingsScreen.Callbacks() {
                            @Override public void onStateChanged() { updateBadges(); }
                            @Override public void shareFile(File f, String mime) { MainActivity.this.shareFile(f, mime); }
                        });
                    })
                    .setNeutralButton("Pause", (d, w) -> { app.recorder.pause(); updateBadges(); })
                    .setNegativeButton("Continue", null)
                    .show();
        } else if (app.recorder.isPaused()) {
            app.recorder.resume();
            updateBadges();
            Toast.makeText(this, "Recording resumed", Toast.LENGTH_SHORT).show();
        } else {
            if (app.settings.isWarnBeforeSensitive()) {
                new AlertDialog.Builder(this)
                        .setTitle("Start HAR Recording?")
                        .setMessage("Sensitive headers/tokens/cookies are "
                                + (app.settings.isRedactSensitive() ? "REDACTED automatically." : "NOT redacted (check Settings)."))
                        .setPositiveButton("Start", (d, w) -> {
                            app.recorder.start();
                            updateBadges();
                            Toast.makeText(this, "Recording started", Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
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
        TabsDialog.show(this, tabs, activeTabIdx, new TabsDialog.Actions() {
            @Override public void onSelectTab(int idx) { activeTabIdx = idx; showActiveTab(); }
            @Override public void onNewTab(boolean isPrivate) { createTab(app.settings.getHomeUrl(), isPrivate, true); }
            @Override public void onDuplicateCurrent() {
                BrowserTab t = currentTab();
                if (t != null) createTab(t.url, t.isPrivate, true);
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
        new AlertDialog.Builder(this)
                .setTitle("Clear ALL Browser Data?")
                .setMessage("This will delete browsing history, cookies, analytics, and current HAR buffer.")
                .setPositiveButton("Clear All", (d, w) -> {
                    CookieManager.getInstance().removeAllCookies(null);
                    CookieManager.getInstance().flush();
                    app.dataStore.clearHistory();
                    app.analytics.clear();
                    app.recorder.clear();
                    updateBadges();
                    if (showingDashboard) showDashboard();
                    Toast.makeText(this, "Browser data cleared.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showMenu(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor);
        m.getMenu().add(0, 1, 0, "Dashboard Home");
        m.getMenu().add(0, 2, 1, "Network Inspector (" + app.recorder.getEntryCount() + ")");
        m.getMenu().add(0, 3, 2, "HAR Recordings");
        m.getMenu().add(0, 4, 3, "HAR File Analyzer");
        m.getMenu().add(0, 5, 4, "Resource Manager (ZIP)");
        m.getMenu().add(0, 6, 5, "Downloads");
        m.getMenu().add(0, 7, 6, "Bookmarks");
        m.getMenu().add(0, 8, 7, "History");
        m.getMenu().add(0, 9, 8, "Analytics");
        m.getMenu().add(0, 10, 9, "Reload / Copy URL");
        m.getMenu().add(0, 11, 10, fullscreen ? "Exit Fullscreen" : "Fullscreen");
        m.getMenu().add(0, 12, 11, "Settings Center");
        m.getMenu().add(0, 13, 12, "Check for Updates (v" + app.updates.getCurrentVersion() + ")");

        m.setOnMenuItemClickListener((MenuItem item) -> {
            switch (item.getItemId()) {
                case 1: showDashboard(); return true;
                case 2: InspectorScreen.show(this, app); return true;
                case 3: openRecordings(); return true;
                case 4: AnalyzerScreen.showFilePicker(this, app, this::shareFile); return true;
                case 5: ResourcesScreen.show(this, app, currentWebView(), this::shareFile); return true;
                case 6: DownloadsScreen.show(this, app, currentUa(), this::shareFile); return true;
                case 7: BookmarksHistoryScreen.showBookmarks(this, app, this::navigateOrSearch); return true;
                case 8: BookmarksHistoryScreen.showHistory(this, app, this::navigateOrSearch); return true;
                case 9: AnalyticsScreen.show(this, app); return true;
                case 10:
                    BrowserTab t = currentTab();
                    if (t != null) {
                        new AlertDialog.Builder(this)
                                .setItems(new String[]{"Reload Page", "Stop Loading", "Copy URL", "Share URL", "Bookmark This Page"}, (d, w) -> {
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
                                        boolean added = app.dataStore.toggleBookmark(t.url, t.title, "General");
                                        Toast.makeText(this, added ? "Bookmarked!" : "Removed bookmark", Toast.LENGTH_SHORT).show();
                                    }
                                }).show();
                    }
                    return true;
                case 11:
                    fullscreen = !fullscreen;
                    if (fullscreen) {
                        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                        statsBar.setVisibility(View.GONE);
                    } else {
                        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
                        statsBar.setVisibility(View.VISIBLE);
                    }
                    return true;
                case 12: openSettings(); return true;
                case 13: checkForUpdates(false); return true;
                default: return false;
            }
        });
        m.show();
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
                            new AlertDialog.Builder(this)
                                    .setTitle("Update Available: " + info.tagName)
                                    .setMessage("Current: v" + info.currentVersion + "\nLatest: " + info.tagName + "\n\n" + info.notes)
                                    .setPositiveButton("Update Now", (d, w) -> downloadAndInstall(info))
                                    .setNegativeButton("Later", null)
                                    .show();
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
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(app.theme.dp(18), app.theme.dp(12), app.theme.dp(18), app.theme.dp(12));
        TextView tv = new TextView(this);
        tv.setText("Downloading... 0%");
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        box.addView(tv);
        box.addView(pb);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Downloading " + info.tagName)
                .setView(box)
                .setCancelable(false)
                .show();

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
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Ready to Install")
                            .setMessage("File: " + apkFile.getName() + "\nSHA-256: " + sha256.substring(0, Math.min(16, sha256.length())) + "...")
                            .setPositiveButton("Install", (d, w) -> {
                                Uri uri = Uri.parse("content://com.fs.harbrowser.fileprovider/updates/" + apkFile.getName());
                                Intent install = new Intent(Intent.ACTION_VIEW);
                                install.setDataAndType(uri, "application/vnd.android.package-archive");
                                install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(install);
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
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

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onStop() {
        super.onStop();
        CookieManager.getInstance().flush();
    }

    @Override
    public void onBackPressed() {
        if (!showingDashboard) {
            BrowserTab t = currentTab();
            if (t != null && t.webView.canGoBack()) {
                t.webView.goBack();
                return;
            }
            showDashboard();
            return;
        }
        super.onBackPressed();
    }
}
