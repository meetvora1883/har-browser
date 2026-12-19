package com.fs.harbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private LinearLayout rootLayout;
    private LinearLayout toolbar;
    private LinearLayout statsBar;
    private TextView statsText;
    private Button backBtn;
    private Button fwdBtn;
    private WebView webView;
    private EditText urlInput;
    private ProgressBar progressBar;
    private TextView recBadge;
    private TextView updBadge;
    private HarRecorder recorder;
    private ResourceSaver resourceSaver;
    private BrowserDataStore dataStore;
    private SharedPreferences prefs;
    private TextView pullBanner;
    private float touchStartY = 0f;
    private boolean pulling = false;

    private static final String PREFS_NAME = "har_browser_ui";
    private static final String GITHUB_LATEST_API = "https://api.github.com/repos/meetvora1883/har-browser/releases/latest";

    private static final String[] ACCENT_NAMES = {"Cyan", "Emerald", "Amber", "Purple", "Rose"};
    private static final String[] ACCENT_COLORS = {"#38BDF8", "#22C55E", "#F59E0B", "#A855F7", "#F43F5E"};

    private static final String HAR_HOOK_JS =
            "(function(){"
            + "if(window.__harHooked) return; window.__harHooked=true;"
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
            + "          if(window.HarBridge) window.HarBridge.onNetwork(method,url,resp.status,resp.statusText||'',reqHdrs,reqBody,resHdrs,txt,mime,Date.now()-t0);"
            + "        }).catch(function(){});"
            + "      }else{"
            + "        if(window.HarBridge) window.HarBridge.onNetwork(method,url,resp.status,resp.statusText||'',reqHdrs,reqBody,resHdrs,'[binary]',mime,Date.now()-t0);"
            + "      }"
            + "    }catch(e){}"
            + "    return resp;"
            + "  });"
            + "};"
            + "var XHR=XMLHttpRequest.prototype;"
            + "var origOpen=XHR.open, origSend=XHR.send, origSetHdr=XHR.setRequestHeader;"
            + "XHR.open=function(m,u){this.__harM=m;this.__harU=u;this.__harH={};return origOpen.apply(this,arguments);};"
            + "XHR.setRequestHeader=function(k,v){if(!this.__harH)this.__harH={};this.__harH[k]=v;return origSetHdr.apply(this,arguments);};"
            + "XHR.send=function(body){"
            + "  var self=this, t0=Date.now();"
            + "  var reqBody=body?String(body):'';"
            + "  this.addEventListener('loadend',function(){"
            + "    try{"
            + "      var rawH=self.getAllResponseHeaders()||'';"
            + "      var rh={}; rawH.trim().split(/[\\r\\n]+/).forEach(function(l){var idx=l.indexOf(':');if(idx>0)rh[l.slice(0,idx).trim()]=l.slice(idx+1).trim();});"
            + "      var mime=self.getResponseHeader('content-type')||'text/plain';"
            + "      var resTxt=(typeof self.responseText==='string')?self.responseText:'';"
            + "      if(window.HarBridge) window.HarBridge.onNetwork(self.__harM||'GET',self.__harU||'',self.status,self.statusText||'',JSON.stringify(self.__harH||{}),reqBody,JSON.stringify(rh),resTxt,mime,Date.now()-t0);"
            + "    }catch(e){}"
            + "  });"
            + "  return origSend.apply(this,arguments);"
            + "};"
            + "})();";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        recorder = new HarRecorder(this);
        resourceSaver = new ResourceSaver(this);
        dataStore = new BrowserDataStore(this);

        rootLayout = new LinearLayout(this);
        rootLayout.setOrientation(LinearLayout.VERTICAL);
        rootLayout.setBackgroundColor(Color.parseColor("#0B1120"));

        toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.parseColor("#151E32"));
        toolbar.setPadding(dp(6), dp(6), dp(6), dp(6));

        backBtn = makeIconBtn("<");
        backBtn.setOnClickListener(v -> { if (webView.canGoBack()) webView.goBack(); });

        fwdBtn = makeIconBtn(">");
        fwdBtn.setOnClickListener(v -> { if (webView.canGoForward()) webView.goForward(); });

        urlInput = new EditText(this);
        urlInput.setHint("Search Google or enter URL...");
        urlInput.setSingleLine(true);
        urlInput.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlInput.setTextColor(Color.WHITE);
        urlInput.setHintTextColor(Color.GRAY);
        urlInput.setBackgroundColor(Color.parseColor("#0F172A"));
        urlInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        urlInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        urlInput.setOnEditorActionListener((v, actionId, event) -> {
            navigateOrSearch(urlInput.getText().toString());
            return true;
        });
        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        urlLp.setMargins(dp(4), 0, dp(4), 0);

        Button goBtn = makeIconBtn("Go");
        goBtn.setOnClickListener(v -> navigateOrSearch(urlInput.getText().toString()));

        recBadge = new TextView(this);
        recBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        recBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        recBadge.setOnClickListener(v -> handleRecTap());

        updBadge = new TextView(this);
        updBadge.setText("UPD");
        updBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        updBadge.setTextColor(Color.WHITE);
        updBadge.setBackgroundColor(Color.parseColor("#16A34A"));
        updBadge.setPadding(dp(7), dp(4), dp(7), dp(4));
        updBadge.setVisibility(View.GONE);
        updBadge.setOnClickListener(v -> checkForUpdates(false));

        Button menuBtn = makeIconBtn("\u22EE");
        menuBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        menuBtn.setOnClickListener(this::showThreeDotsMenu);

        toolbar.addView(backBtn);
        toolbar.addView(fwdBtn);
        toolbar.addView(urlInput, urlLp);
        toolbar.addView(goBtn);
        toolbar.addView(recBadge);
        toolbar.addView(updBadge);
        toolbar.addView(menuBtn);

        statsBar = new LinearLayout(this);
        statsBar.setBackgroundColor(Color.parseColor("#0F172A"));
        statsBar.setPadding(dp(10), dp(4), dp(10), dp(4));
        statsText = new TextView(this);
        statsText.setTextColor(Color.parseColor("#94A3B8"));
        statsText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        statsBar.addView(statsText);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);

        pullBanner = new TextView(this);
        pullBanner.setText("Pull down to refresh");
        pullBanner.setTextColor(Color.WHITE);
        pullBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        pullBanner.setGravity(Gravity.CENTER);
        pullBanner.setBackgroundColor(Color.parseColor("#1E293B"));
        pullBanner.setPadding(dp(8), dp(6), dp(8), dp(6));
        pullBanner.setVisibility(View.GONE);

        webView = new WebView(this);
        setupWebView();

        applyCustomUiLayout();
        updateRecBadge();
        setContentView(rootLayout);

        boolean restoreLast = prefs.getBoolean("restore_last_url", true);
        String startUrl = restoreLast
                ? prefs.getString("last_url", prefs.getString("home_url", "https://www.google.com"))
                : prefs.getString("home_url", "https://www.google.com");
        navigateOrSearch(startUrl);
        checkForUpdates(true);
    }

    private void applyCustomUiLayout() {
        rootLayout.removeAllViews();
        boolean bottomBar = prefs.getBoolean("bottom_toolbar", false);
        boolean showNav = prefs.getBoolean("show_nav_btns", true);
        boolean showStats = prefs.getBoolean("show_stats_bar", true);
        int accentIdx = prefs.getInt("accent_idx", 0);
        String accent = ACCENT_COLORS[Math.max(0, Math.min(accentIdx, ACCENT_COLORS.length - 1))];

        backBtn.setVisibility(showNav ? View.VISIBLE : View.GONE);
        fwdBtn.setVisibility(showNav ? View.VISIBLE : View.GONE);
        statsBar.setVisibility(showStats ? View.VISIBLE : View.GONE);
        toolbar.setBackgroundColor(Color.parseColor("#151E32"));
        statsText.setTextColor(Color.parseColor(accent));

        if (bottomBar) {
            rootLayout.addView(pullBanner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            rootLayout.addView(webView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            rootLayout.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));
            rootLayout.addView(statsBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            rootLayout.addView(toolbar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } else {
            rootLayout.addView(toolbar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            rootLayout.addView(statsBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            rootLayout.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));
            rootLayout.addView(pullBanner, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            rootLayout.addView(webView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        }

        boolean desktopUa = prefs.getBoolean("desktop_ua", false);
        WebSettings ws = webView.getSettings();
        ws.setUserAgentString(desktopUa
                ? "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
                : null);
    }

    private Button makeIconBtn(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setMinimumWidth(dp(34));
        b.setMinWidth(dp(34));
        b.setPadding(dp(5), dp(4), dp(5), dp(4));
        return b;
    }

    private void setupWebView() {
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setSaveFormData(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

        // Pull-to-refresh gesture when WebView is scrolled to top
        webView.setOnTouchListener((v, ev) -> {
            if (ev.getAction() == MotionEvent.ACTION_DOWN) {
                touchStartY = ev.getY();
                pulling = (webView.getScrollY() == 0);
            } else if (ev.getAction() == MotionEvent.ACTION_MOVE && pulling) {
                float dy = ev.getY() - touchStartY;
                if (dy > dp(28) && webView.getScrollY() == 0) {
                    pullBanner.setVisibility(View.VISIBLE);
                    pullBanner.setText(dy > dp(90) ? "Release to refresh..." : "Pull down to refresh");
                } else if (dy < dp(10)) {
                    pullBanner.setVisibility(View.GONE);
                }
            } else if (ev.getAction() == MotionEvent.ACTION_UP || ev.getAction() == MotionEvent.ACTION_CANCEL) {
                float dy = ev.getY() - touchStartY;
                if (pulling && dy > dp(90) && webView.getScrollY() == 0) {
                    pullBanner.setText("Refreshing...");
                    webView.reload();
                } else {
                    pullBanner.setVisibility(View.GONE);
                }
                pulling = false;
            }
            return false;
        });

        webView.addJavascriptInterface(new HarJsBridge(), "HarBridge");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                } else {
                    progressBar.setVisibility(View.GONE);
                }
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                urlInput.setText(url);
                view.evaluateJavascript(HAR_HOOK_JS, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                urlInput.setText(url);
                pullBanner.setVisibility(View.GONE);
                view.evaluateJavascript(HAR_HOOK_JS, null);
                // Persist cookies, logins, last URL, and history
                CookieManager.getInstance().flush();
                if (url != null && url.startsWith("http")) {
                    prefs.edit().putString("last_url", url).apply();
                    dataStore.addHistory(url, view.getTitle());
                }
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (recorder.isRecording() && request != null && request.isForMainFrame()) {
                    try {
                        Map<String, String> hdrs = request.getRequestHeaders();
                        JSONObject hObj = hdrs != null ? new JSONObject(hdrs) : new JSONObject();
                        recorder.addEntry(
                                request.getMethod(),
                                request.getUrl().toString(),
                                200,
                                "OK",
                                hObj.toString(),
                                "",
                                "{}",
                                "[Document navigation]",
                                "text/html",
                                0
                        );
                        runOnUiThread(() -> updateRecBadge());
                    } catch (Exception ignored) {
                    }
                }
                return super.shouldInterceptRequest(view, request);
            }
        });
    }

    private class HarJsBridge {
        @JavascriptInterface
        public void onNetwork(
                String method,
                String url,
                int status,
                String statusText,
                String reqHeadersJson,
                String reqBody,
                String resHeadersJson,
                String resBody,
                String mimeType,
                long durationMs
        ) {
            if (!recorder.isRecording()) return;
            recorder.addEntry(method, url, status, statusText, reqHeadersJson, reqBody, resHeadersJson, resBody, mimeType, durationMs);
            runOnUiThread(() -> updateRecBadge());
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(urlInput.getWindowToken(), 0);
            }
            urlInput.clearFocus();
        } catch (Exception ignored) {
        }
    }

    private void navigateOrSearch(String raw) {
        String q = raw != null ? raw.trim() : "";
        if (q.isEmpty()) return;
        hideKeyboard();
        boolean looksLikeUrl = q.startsWith("http://") || q.startsWith("https://")
                || (!q.contains(" ") && (q.contains(".") || q.startsWith("localhost")));
        if (looksLikeUrl) {
            String u = (q.startsWith("http://") || q.startsWith("https://")) ? q : "https://" + q;
            webView.loadUrl(u);
        } else {
            try {
                webView.loadUrl("https://www.google.com/search?q=" + URLEncoder.encode(q, "UTF-8"));
            } catch (Exception e) {
                webView.loadUrl("https://www.google.com");
            }
        }
    }

    private void handleRecTap() {
        if (recorder.isRecording()) {
            confirmStopRecording();
        } else {
            recorder.startRecording();
            Toast.makeText(this, "HAR Recording Started", Toast.LENGTH_SHORT).show();
            updateRecBadge();
        }
    }

    private void confirmStopRecording() {
        new AlertDialog.Builder(this)
                .setTitle("Stop HAR Recording?")
                .setMessage("Captured " + recorder.getEntryCount() + " requests (" + formatBytes(recorder.getTotalBytesCaptured()) + ").\nDo you want to stop and save?")
                .setPositiveButton("Stop & Save", (d, w) -> {
                    recorder.stopRecordingOnly();
                    updateRecBadge();
                    promptSaveHarFilename();
                })
                .setNegativeButton("Continue Recording", null)
                .show();
    }

    private void promptSaveHarFilename() {
        String defName = "capture_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".har";
        EditText input = new EditText(this);
        input.setText(defName);
        input.setSingleLine(true);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(10), dp(18), dp(4));
        box.addView(input);

        new AlertDialog.Builder(this)
                .setTitle("Save HAR File Name")
                .setMessage("Enter filename to save (" + formatBytes(recorder.getTotalBytesCaptured()) + "):")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> exportHarWithProgress(input.getText().toString()))
                .setNegativeButton("Keep in Buffer", null)
                .show();
    }

    private void exportHarWithProgress(String fileName) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(16), dp(20), dp(16));
        TextView tv = new TextView(this);
        tv.setText("Saving HAR... 0%");
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        box.addView(tv);
        box.addView(pb);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Saving HAR File")
                .setView(box)
                .setCancelable(false)
                .show();

        new Thread(() -> {
            try {
                File out = recorder.saveToHarFile(fileName, (pct, done, tot) ->
                        runOnUiThread(() -> {
                            pb.setProgress(pct);
                            tv.setText("Saving: " + pct + "% (" + formatBytes(done) + " / " + formatBytes(tot) + ")");
                        }));
                runOnUiThread(() -> {
                    dlg.dismiss();
                    new AlertDialog.Builder(this)
                            .setTitle("HAR Saved")
                            .setMessage("File: " + out.getName() + "\nSize: " + formatBytes(out.length()))
                            .setPositiveButton("Share / Export", (d, w) -> shareHarFile(out))
                            .setNegativeButton("Done", null)
                            .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(this, "Save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void updateRecBadge() {
        if (recorder.isRecording()) {
            recBadge.setText("REC " + recorder.getEntryCount());
            recBadge.setTextColor(Color.WHITE);
            recBadge.setBackgroundColor(Color.parseColor("#DC2626"));
        } else {
            recBadge.setText("IDLE " + recorder.getEntryCount());
            recBadge.setTextColor(Color.LTGRAY);
            recBadge.setBackgroundColor(Color.parseColor("#334155"));
        }
        statsText.setText(String.format(
                Locale.US,
                "Reqs: %d  |  Data: %s  |  2xx: %d  4xx: %d  5xx: %d",
                recorder.getEntryCount(),
                formatBytes(recorder.getTotalBytesCaptured()),
                recorder.getCount2xx(),
                recorder.getCount4xx(),
                recorder.getCount5xx()
        ));
    }

    private void showThreeDotsMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, recorder.isRecording() ? "Stop HAR Recording" : "Start HAR Recording");
        menu.getMenu().add(0, 2, 1, "View Live HAR Data (" + recorder.getEntryCount() + ")");
        menu.getMenu().add(0, 3, 2, "Save HAR File As...");
        menu.getMenu().add(0, 4, 3, "Saved HAR Files");
        menu.getMenu().add(0, 9, 4, "Save All Resources (ZIP)");
        menu.getMenu().add(0, 10, 5, "Saved Resource ZIPs");
        menu.getMenu().add(0, 11, 6, "Bookmark This Page");
        menu.getMenu().add(0, 12, 7, "Bookmarks (" + dataStore.getBookmarks().size() + ")");
        menu.getMenu().add(0, 13, 8, "History (" + dataStore.getHistory().size() + ")");
        menu.getMenu().add(0, 14, 9, "Cookies & Saved Data");
        menu.getMenu().add(0, 5, 10, "Clear Capture");
        menu.getMenu().add(0, 6, 11, "Custom UI View");
        menu.getMenu().add(0, 7, 12, "Reload Page");
        menu.getMenu().add(0, 8, 13, "Check for Updates (v" + getCurrentVersionName() + ")");

        menu.setOnMenuItemClickListener((MenuItem item) -> {
            switch (item.getItemId()) {
                case 1:
                    handleRecTap();
                    return true;
                case 2:
                    showLiveHarViewer();
                    return true;
                case 3:
                    promptSaveHarFilename();
                    return true;
                case 4:
                    showSavedFilesDialog();
                    return true;
                case 9:
                    startResourceSaverFlow();
                    return true;
                case 10:
                    showSavedResourceArchivesDialog();
                    return true;
                case 11:
                    boolean added = dataStore.toggleBookmark(webView.getUrl(), webView.getTitle());
                    Toast.makeText(this, added ? "Bookmarked!" : "Bookmark removed.", Toast.LENGTH_SHORT).show();
                    return true;
                case 12:
                    showBookmarksDialog();
                    return true;
                case 13:
                    showHistoryDialog();
                    return true;
                case 14:
                    showCookiesAndDataDialog();
                    return true;
                case 5:
                    recorder.clear();
                    updateRecBadge();
                    Toast.makeText(this, "Captured entries cleared.", Toast.LENGTH_SHORT).show();
                    return true;
                case 6:
                    showCustomUiDialog();
                    return true;
                case 7:
                    webView.reload();
                    return true;
                case 8:
                    checkForUpdates(false);
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
    }

    private void showCustomUiDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(12), dp(18), dp(8));

        CheckBox cbBottom = new CheckBox(this);
        cbBottom.setText("Toolbar at Bottom");
        cbBottom.setChecked(prefs.getBoolean("bottom_toolbar", false));

        CheckBox cbNav = new CheckBox(this);
        cbNav.setText("Show Back / Forward Buttons");
        cbNav.setChecked(prefs.getBoolean("show_nav_btns", true));

        CheckBox cbStats = new CheckBox(this);
        cbStats.setText("Show Live Network Stats Bar");
        cbStats.setChecked(prefs.getBoolean("show_stats_bar", true));

        CheckBox cbDesktop = new CheckBox(this);
        cbDesktop.setText("Desktop User-Agent");
        cbDesktop.setChecked(prefs.getBoolean("desktop_ua", false));

        CheckBox cbRestore = new CheckBox(this);
        cbRestore.setText("Restore Last Visited Page on Launch");
        cbRestore.setChecked(prefs.getBoolean("restore_last_url", true));

        TextView lblColor = new TextView(this);
        lblColor.setText("Accent Color:");
        lblColor.setPadding(0, dp(8), 0, dp(4));
        Spinner spAccent = new Spinner(this);
        spAccent.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, ACCENT_NAMES));
        spAccent.setSelection(prefs.getInt("accent_idx", 0));

        TextView lblHome = new TextView(this);
        lblHome.setText("Default Home URL:");
        lblHome.setPadding(0, dp(8), 0, dp(4));
        EditText etHome = new EditText(this);
        etHome.setText(prefs.getString("home_url", "https://www.google.com"));
        etHome.setSingleLine(true);

        box.addView(cbBottom);
        box.addView(cbNav);
        box.addView(cbStats);
        box.addView(cbDesktop);
        box.addView(cbRestore);
        box.addView(lblColor);
        box.addView(spAccent);
        box.addView(lblHome);
        box.addView(etHome);

        new AlertDialog.Builder(this)
                .setTitle("Custom UI View")
                .setView(box)
                .setPositiveButton("Apply", (d, w) -> {
                    prefs.edit()
                            .putBoolean("bottom_toolbar", cbBottom.isChecked())
                            .putBoolean("show_nav_btns", cbNav.isChecked())
                            .putBoolean("show_stats_bar", cbStats.isChecked())
                            .putBoolean("desktop_ua", cbDesktop.isChecked())
                            .putBoolean("restore_last_url", cbRestore.isChecked())
                            .putInt("accent_idx", spAccent.getSelectedItemPosition())
                            .putString("home_url", etHome.getText().toString().trim())
                            .apply();
                    applyCustomUiLayout();
                    Toast.makeText(this, "UI View Updated", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showLiveHarViewer() {
        List<HarRecorder.EntryMeta> all = recorder.getMetasSnapshot();
        if (all.isEmpty()) {
            Toast.makeText(this, "No HAR entries captured yet.", Toast.LENGTH_SHORT).show();
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));

        EditText search = new EditText(this);
        search.setHint("Filter by URL, method, or status...");
        search.setSingleLine(true);

        ListView lv = new ListView(this);
        List<HarRecorder.EntryMeta> filtered = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels);
        lv.setAdapter(adapter);

        Runnable refresh = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.US);
            filtered.clear();
            labels.clear();
            for (int i = all.size() - 1; i >= 0; i--) {
                HarRecorder.EntryMeta m = all.get(i);
                String line = "[" + m.status + "] " + m.method + " " + m.url + " (" + formatBytes(m.resBytes) + ")";
                if (q.isEmpty() || line.toLowerCase(Locale.US).contains(q)) {
                    filtered.add(m);
                    labels.add(line);
                }
            }
            adapter.notifyDataSetChanged();
        };
        refresh.run();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        lv.setOnItemClickListener((parent, view, pos, id) -> {
            HarRecorder.EntryMeta m = filtered.get(pos);
            showSingleEntryText("HAR Entry Details", recorder.readEntryPretty(m));
        });

        box.addView(search);
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(360)));

        new AlertDialog.Builder(this)
                .setTitle("Live HAR Data (" + all.size() + " | " + formatBytes(recorder.getTotalBytesCaptured()) + ")")
                .setView(box)
                .setNegativeButton("Close", null)
                .show();
    }

    private void showSingleEntryText(String title, String prettyJson) {
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setTextIsSelectable(true);
        tv.setPadding(dp(14), dp(14), dp(14), dp(14));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setText(prettyJson);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(sv)
                .setPositiveButton("Copy", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("HAR Entry", prettyJson));
                    Toast.makeText(this, "Copied to clipboard", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showSavedFilesDialog() {
        List<File> files = recorder.listSavedFiles();
        if (files.isEmpty()) {
            Toast.makeText(this, "No saved HAR files yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[files.size()];
        for (int i = 0; i < files.size(); i++) {
            File f = files.get(i);
            labels[i] = f.getName() + " (" + formatBytes(f.length()) + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("Saved HAR Files")
                .setItems(labels, (d, idx) -> showSavedFileActions(files.get(idx)))
                .setNegativeButton("Close", null)
                .show();
    }

    private void showSavedFileActions(File file) {
        String[] actions = {"View HAR Summary (Streamed)", "Share / Export HAR", "Delete File"};
        new AlertDialog.Builder(this)
                .setTitle(file.getName() + " (" + formatBytes(file.length()) + ")")
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        List<String> summary = HarRecorder.readSavedHarSummary(file, 300);
                        String text = summary.isEmpty() ? "No entries found." : String.join("\n\n", summary);
                        showSingleEntryText(file.getName() + " (First " + summary.size() + " reqs)", text);
                    } else if (which == 1) {
                        shareHarFile(file);
                    } else if (which == 2) {
                        file.delete();
                        Toast.makeText(this, "Deleted " + file.getName(), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void shareHarFile(File file) {
        if (file == null || !file.exists()) {
            Toast.makeText(this, "HAR file not found.", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = Uri.parse("content://com.fs.harbrowser.fileprovider/" + file.getName());
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("application/json");
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(share, "Export HAR File"));
    }

    private void shareResourceZip(File zipFile) {
        if (zipFile == null || !zipFile.exists()) {
            Toast.makeText(this, "ZIP archive not found.", Toast.LENGTH_SHORT).show();
            return;
        }
        Uri uri = Uri.parse("content://com.fs.harbrowser.fileprovider/resources/" + zipFile.getName());
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("application/zip");
        share.putExtra(Intent.EXTRA_STREAM, uri);
        share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(share, "Export Resources ZIP"));
    }

    private void startResourceSaverFlow() {
        String currentUrl = webView.getUrl() != null ? webView.getUrl() : "";
        String collectJs =
                "(function(){"
                + "var set={};"
                + "try{performance.getEntriesByType('resource').forEach(function(e){if(e.name)set[e.name]=1;});}catch(e){}"
                + "try{document.querySelectorAll('img[src],script[src],link[href],source[src],video[src],audio[src],iframe[src]').forEach(function(el){"
                + "  var u=el.src||el.href; if(u) set[u]=1;"
                + "});}catch(e){}"
                + "return JSON.stringify({url:location.href,html:document.documentElement.outerHTML,resources:Object.keys(set)});"
                + "})();";

        Toast.makeText(this, "Scanning loaded page resources...", Toast.LENGTH_SHORT).show();
        webView.evaluateJavascript(collectJs, value -> {
            try {
                String jsonStr = new org.json.JSONTokener(value).nextValue().toString();
                JSONObject obj = new JSONObject(jsonStr);
                String pageUrl = obj.optString("url", currentUrl);
                String pageHtml = obj.optString("html", "");
                JSONArray arr = obj.optJSONArray("resources");

                LinkedHashSet<String> urlSet = new LinkedHashSet<>();
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        String u = arr.optString(i, "").trim();
                        if (u.startsWith("http://") || u.startsWith("https://")) urlSet.add(u);
                    }
                }
                // Include URLs from live HAR capture as well
                for (HarRecorder.EntryMeta m : recorder.getMetasSnapshot()) {
                    if (m.url != null && (m.url.startsWith("http://") || m.url.startsWith("https://"))) {
                        urlSet.add(m.url);
                    }
                }

                showResourceOptionsDialog(pageUrl, pageHtml, new ArrayList<>(urlSet));
            } catch (Exception e) {
                Toast.makeText(this, "Failed to scan resources: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showResourceOptionsDialog(String pageUrl, String pageHtml, List<String> allUrls) {
        Map<String, Integer> counts = ResourceSaver.countByCategory(allUrls);
        String host = "site";
        try {
            String h = Uri.parse(pageUrl).getHost();
            if (h != null && !h.isEmpty()) host = h.replaceAll("[^A-Za-z0-9._-]", "_");
        } catch (Exception ignored) {}
        String defaultZip = "resources_" + host + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".zip";

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(12), dp(18), dp(8));

        TextView lbl = new TextView(this);
        lbl.setText("Found " + allUrls.size() + " loaded resource URL(s) + current HTML.\nArchive Name:");
        EditText etName = new EditText(this);
        etName.setText(defaultZip);
        etName.setSingleLine(true);

        CheckBox cbHtml = new CheckBox(this);
        cbHtml.setText("Main HTML Document (index.html)");
        cbHtml.setChecked(true);

        CheckBox cbJs = new CheckBox(this);
        cbJs.setText("Scripts / JS (" + counts.get(ResourceSaver.CAT_JS) + ")");
        cbJs.setChecked(true);

        CheckBox cbCss = new CheckBox(this);
        cbCss.setText("Stylesheets / CSS (" + counts.get(ResourceSaver.CAT_CSS) + ")");
        cbCss.setChecked(true);

        CheckBox cbImg = new CheckBox(this);
        cbImg.setText("Images (" + counts.get(ResourceSaver.CAT_IMG) + ")");
        cbImg.setChecked(true);

        CheckBox cbFont = new CheckBox(this);
        cbFont.setText("Fonts (" + counts.get(ResourceSaver.CAT_FONT) + ")");
        cbFont.setChecked(true);

        CheckBox cbMedia = new CheckBox(this);
        cbMedia.setText("Media / Video / Audio (" + counts.get(ResourceSaver.CAT_MEDIA) + ")");
        cbMedia.setChecked(true);

        CheckBox cbOther = new CheckBox(this);
        cbOther.setText("JSON / API / Other (" + counts.get(ResourceSaver.CAT_OTHER) + ")");
        cbOther.setChecked(true);

        box.addView(lbl);
        box.addView(etName);
        box.addView(cbHtml);
        box.addView(cbJs);
        box.addView(cbCss);
        box.addView(cbImg);
        box.addView(cbFont);
        box.addView(cbMedia);
        box.addView(cbOther);

        ScrollView sv = new ScrollView(this);
        sv.addView(box);

        new AlertDialog.Builder(this)
                .setTitle("Save All Resources (ZIP)")
                .setView(sv)
                .setPositiveButton("Download & Zip", (d, w) -> {
                    Set<String> cats = new HashSet<>();
                    if (cbHtml.isChecked()) cats.add(ResourceSaver.CAT_HTML);
                    if (cbJs.isChecked()) cats.add(ResourceSaver.CAT_JS);
                    if (cbCss.isChecked()) cats.add(ResourceSaver.CAT_CSS);
                    if (cbImg.isChecked()) cats.add(ResourceSaver.CAT_IMG);
                    if (cbFont.isChecked()) cats.add(ResourceSaver.CAT_FONT);
                    if (cbMedia.isChecked()) cats.add(ResourceSaver.CAT_MEDIA);
                    if (cbOther.isChecked()) cats.add(ResourceSaver.CAT_OTHER);
                    runResourceDownload(etName.getText().toString(), pageUrl, pageHtml, cbHtml.isChecked(), allUrls, cats);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void runResourceDownload(
            String archiveName,
            String pageUrl,
            String pageHtml,
            boolean includeHtml,
            List<String> allUrls,
            Set<String> cats
    ) {
        String ua = webView.getSettings().getUserAgentString();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(16), dp(20), dp(16));
        TextView tv = new TextView(this);
        tv.setText("Preparing resource download... 0%");
        ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(100);
        TextView fileTv = new TextView(this);
        fileTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        fileTv.setTextColor(Color.GRAY);
        box.addView(tv);
        box.addView(pb);
        box.addView(fileTv);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Saving All Resources")
                .setView(box)
                .setCancelable(false)
                .show();

        new Thread(() -> {
            try {
                ResourceSaver.SaveResult res = resourceSaver.saveAllToZip(
                        archiveName, pageUrl, pageHtml, includeHtml, allUrls, cats, ua,
                        (pct, done, total, bytesSaved, currentFile) -> runOnUiThread(() -> {
                            pb.setProgress(pct);
                            tv.setText(pct + "%  (" + done + "/" + total + " files  •  " + formatBytes(bytesSaved) + ")");
                            fileTv.setText(currentFile);
                        })
                );
                runOnUiThread(() -> {
                    dlg.dismiss();
                    new AlertDialog.Builder(this)
                            .setTitle("Resources Saved")
                            .setMessage("Archive: " + res.zipFile.getName()
                                    + "\nSaved: " + res.savedCount + " files"
                                    + "\nFailed/Skipped: " + res.failedCount
                                    + "\nZIP Size: " + formatBytes(res.zipFile.length()))
                            .setPositiveButton("Share / Export ZIP", (d, w) -> shareResourceZip(res.zipFile))
                            .setNegativeButton("Done", null)
                            .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(this, "Resource save failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void showSavedResourceArchivesDialog() {
        List<File> zips = resourceSaver.listSavedArchives();
        if (zips.isEmpty()) {
            Toast.makeText(this, "No saved resource ZIPs yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[zips.size()];
        for (int i = 0; i < zips.size(); i++) {
            File f = zips.get(i);
            labels[i] = f.getName() + " (" + formatBytes(f.length()) + ")";
        }
        new AlertDialog.Builder(this)
                .setTitle("Saved Resource ZIPs")
                .setItems(labels, (d, idx) -> {
                    File z = zips.get(idx);
                    String[] acts = {"Share / Export ZIP", "Delete Archive"};
                    new AlertDialog.Builder(this)
                            .setTitle(z.getName())
                            .setItems(acts, (d2, w) -> {
                                if (w == 0) shareResourceZip(z);
                                else {
                                    z.delete();
                                    Toast.makeText(this, "Deleted " + z.getName(), Toast.LENGTH_SHORT).show();
                                }
                            })
                            .show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private String getCurrentVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.1.0";
        } catch (Exception e) {
            return "1.1.0";
        }
    }

    private int compareVersions(String v1, String v2) {
        String[] a = v1.replaceFirst("^v", "").split("\\.");
        String[] b = v2.replaceFirst("^v", "").split("\\.");
        int len = Math.max(a.length, b.length);
        for (int i = 0; i < len; i++) {
            int ai = i < a.length ? parseIntSafe(a[i]) : 0;
            int bi = i < b.length ? parseIntSafe(b[i]) : 0;
            if (ai != bi) return Integer.compare(ai, bi);
        }
        return 0;
    }

    private int parseIntSafe(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); } catch (Exception e) { return 0; }
    }

    private void checkForUpdates(boolean silent) {
        if (!silent) Toast.makeText(this, "Checking for updates...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(GITHUB_LATEST_API).openConnection();
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "HARBrowser-Android");
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(10000);

                if (conn.getResponseCode() != 200) {
                    if (!silent) runOnUiThread(() -> Toast.makeText(this, "No releases found yet.", Toast.LENGTH_SHORT).show());
                    return;
                }
                BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONObject rel = new JSONObject(sb.toString());
                String latestTag = rel.optString("tag_name", "");
                String notes = rel.optString("body", "");
                JSONArray assets = rel.optJSONArray("assets");
                String apkUrl = "";
                String apkName = "har-browser.apk";
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.getJSONObject(i);
                        String name = a.optString("name", "");
                        if (name.endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url", "");
                            apkName = name;
                            break;
                        }
                    }
                }

                String current = getCurrentVersionName();
                boolean newer = !latestTag.isEmpty() && !apkUrl.isEmpty() && compareVersions(latestTag, current) > 0;
                final String fUrl = apkUrl;
                final String fName = apkName;

                runOnUiThread(() -> {
                    if (newer) {
                        updBadge.setVisibility(View.VISIBLE);
                        if (!silent) {
                            new AlertDialog.Builder(this)
                                    .setTitle("Update Available: " + latestTag)
                                    .setMessage("Current: v" + current + "\nLatest: " + latestTag + "\n\n" + notes)
                                    .setPositiveButton("Update Now", (d, w) -> downloadAndInstallApk(fUrl, fName))
                                    .setNegativeButton("Later", null)
                                    .show();
                        }
                    } else {
                        updBadge.setVisibility(View.GONE);
                        if (!silent) {
                            Toast.makeText(this, "Latest version installed (v" + current + ")", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            } catch (Exception e) {
                if (!silent) runOnUiThread(() -> Toast.makeText(this, "Update check failed: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void downloadAndInstallApk(String apkUrl, String apkName) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(this, "Allow 'Install unknown apps' then tap Update again.", Toast.LENGTH_LONG).show();
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(16), dp(20), dp(16));
        TextView statusTv = new TextView(this);
        statusTv.setText("Starting download... 0%");
        ProgressBar dlBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        dlBar.setMax(100);
        box.addView(statusTv);
        box.addView(dlBar);

        AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Downloading Update")
                .setView(box)
                .setCancelable(false)
                .show();

        new Thread(() -> {
            try {
                File updDir = new File(getExternalFilesDir(null), "updates");
                if (!updDir.exists()) updDir.mkdirs();
                File outFile = new File(updDir, apkName);

                HttpURLConnection conn = (HttpURLConnection) new URL(apkUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                int total = conn.getContentLength();

                try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(outFile)) {
                    byte[] buf = new byte[8192];
                    long downloaded = 0;
                    int n;
                    int lastPct = -1;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                        downloaded += n;
                        int pct = total > 0 ? (int) ((downloaded * 100L) / total) : 0;
                        if (pct != lastPct) {
                            lastPct = pct;
                            final long dl = downloaded;
                            runOnUiThread(() -> {
                                dlBar.setProgress(pct);
                                statusTv.setText(total > 0
                                        ? "Downloading: " + pct + "% (" + formatBytes(dl) + " / " + formatBytes(total) + ")"
                                        : "Downloading: " + formatBytes(dl));
                            });
                        }
                    }
                }

                runOnUiThread(() -> {
                    dlg.dismiss();
                    Uri uri = Uri.parse("content://com.fs.harbrowser.fileprovider/updates/" + outFile.getName());
                    Intent install = new Intent(Intent.ACTION_VIEW);
                    install.setDataAndType(uri, "application/vnd.android.package-archive");
                    install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(install);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(this, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private static String formatBytes(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(Locale.US, "%.1f KB", b / 1024.0);
        return String.format(Locale.US, "%.2f MB", b / (1024.0 * 1024.0));
    }

    private void showBookmarksDialog() {
        List<BrowserDataStore.BookmarkItem> list = dataStore.getBookmarks();
        if (list.isEmpty()) {
            Toast.makeText(this, "No bookmarks saved yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            BrowserDataStore.BookmarkItem b = list.get(i);
            labels[i] = b.title + "\n" + b.url;
        }
        new AlertDialog.Builder(this)
                .setTitle("Bookmarks (" + list.size() + ")")
                .setItems(labels, (d, idx) -> {
                    BrowserDataStore.BookmarkItem b = list.get(idx);
                    new AlertDialog.Builder(this)
                            .setTitle(b.title)
                            .setItems(new String[]{"Open Page", "Delete Bookmark"}, (d2, w) -> {
                                if (w == 0) navigateOrSearch(b.url);
                                else {
                                    dataStore.removeBookmarkAt(idx);
                                    Toast.makeText(this, "Bookmark deleted.", Toast.LENGTH_SHORT).show();
                                }
                            }).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showHistoryDialog() {
        List<BrowserDataStore.HistoryItem> all = dataStore.getHistory();
        if (all.isEmpty()) {
            Toast.makeText(this, "No browsing history yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));

        EditText search = new EditText(this);
        search.setHint("Search history...");
        search.setSingleLine(true);

        ListView lv = new ListView(this);
        List<BrowserDataStore.HistoryItem> filtered = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels);
        lv.setAdapter(adapter);

        Runnable refresh = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.US);
            filtered.clear();
            labels.clear();
            for (BrowserDataStore.HistoryItem h : all) {
                String line = h.title + " (" + h.visitedAt + ")\n" + h.url;
                if (q.isEmpty() || line.toLowerCase(Locale.US).contains(q)) {
                    filtered.add(h);
                    labels.add(line);
                }
            }
            adapter.notifyDataSetChanged();
        };
        refresh.run();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        lv.setOnItemClickListener((parent, view, pos, id) -> navigateOrSearch(filtered.get(pos).url));
        box.addView(search);
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(340)));

        new AlertDialog.Builder(this)
                .setTitle("History (" + all.size() + ")")
                .setView(box)
                .setPositiveButton("Clear All", (d, w) -> {
                    dataStore.clearHistory();
                    Toast.makeText(this, "History cleared.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showCookiesAndDataDialog() {
        String url = webView.getUrl() != null ? webView.getUrl() : "";
        String cookies = CookieManager.getInstance().getCookie(url);
        String display = (cookies != null && !cookies.isEmpty()) ? cookies : "(No cookies saved for this URL)";
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setTextIsSelectable(true);
        tv.setPadding(dp(14), dp(14), dp(14), dp(14));
        tv.setText("URL: " + url + "\n\nCookies:\n" + display + "\n\nAll cookies, logins, bookmarks, and history are saved automatically on disk.");
        sv.addView(tv);

        new AlertDialog.Builder(this)
                .setTitle("Cookies & Saved Data")
                .setView(sv)
                .setPositiveButton("Copy Cookies", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Cookies", display));
                    Toast.makeText(this, "Cookies copied!", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Clear All Cookies", (d, w) -> {
                    CookieManager.getInstance().removeAllCookies(null);
                    CookieManager.getInstance().flush();
                    Toast.makeText(this, "All cookies cleared.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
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
        if (webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
