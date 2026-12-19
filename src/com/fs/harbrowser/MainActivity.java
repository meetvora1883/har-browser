package com.fs.harbrowser;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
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
import java.util.List;
import java.util.Map;

public class MainActivity extends Activity {
    private WebView webView;
    private EditText urlInput;
    private ProgressBar progressBar;
    private TextView recBadge;
    private TextView updBadge;
    private HarRecorder recorder;

    private static final String DEFAULT_URL = "https://app.eclesiar.com";
    private static final String GITHUB_LATEST_API = "https://api.github.com/repos/meetvora1883/har-browser/releases/latest";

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
        recorder = new HarRecorder(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0B1120"));

        // Top Toolbar
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.parseColor("#151E32"));
        toolbar.setPadding(dp(6), dp(6), dp(6), dp(6));

        Button backBtn = makeIconBtn("<");
        backBtn.setOnClickListener(v -> { if (webView.canGoBack()) webView.goBack(); });

        Button fwdBtn = makeIconBtn(">");
        fwdBtn.setOnClickListener(v -> { if (webView.canGoForward()) webView.goForward(); });

        urlInput = new EditText(this);
        urlInput.setText(DEFAULT_URL);
        urlInput.setSingleLine(true);
        urlInput.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        urlInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlInput.setTextColor(Color.WHITE);
        urlInput.setHintTextColor(Color.GRAY);
        urlInput.setBackgroundColor(Color.parseColor("#0F172A"));
        urlInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        urlInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        urlInput.setOnEditorActionListener((v, actionId, event) -> {
            navigateTo(urlInput.getText().toString());
            return true;
        });
        LinearLayout.LayoutParams urlLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        urlLp.setMargins(dp(4), 0, dp(4), 0);

        Button goBtn = makeIconBtn("Go");
        goBtn.setOnClickListener(v -> navigateTo(urlInput.getText().toString()));

        recBadge = new TextView(this);
        recBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        recBadge.setPadding(dp(8), dp(4), dp(8), dp(4));
        recBadge.setOnClickListener(v -> toggleRecording());
        updateRecBadge();

        updBadge = new TextView(this);
        updBadge.setText("UPD");
        updBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        updBadge.setTextColor(Color.WHITE);
        updBadge.setBackgroundColor(Color.parseColor("#16A34A"));
        updBadge.setPadding(dp(7), dp(4), dp(7), dp(4));
        updBadge.setVisibility(View.GONE);
        updBadge.setOnClickListener(v -> checkForUpdates(false));

        Button menuBtn = makeIconBtn("\u22EE"); // 3-dots vertical ellipsis
        menuBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        menuBtn.setOnClickListener(this::showThreeDotsMenu);

        toolbar.addView(backBtn);
        toolbar.addView(fwdBtn);
        toolbar.addView(urlInput, urlLp);
        toolbar.addView(goBtn);
        toolbar.addView(recBadge);
        toolbar.addView(updBadge);
        toolbar.addView(menuBtn);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setVisibility(View.GONE);

        webView = new WebView(this);
        setupWebView();

        root.addView(toolbar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(progressBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));
        root.addView(webView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        navigateTo(DEFAULT_URL);
        checkForUpdates(true);
    }

    private Button makeIconBtn(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setMinimumWidth(dp(36));
        b.setMinWidth(dp(36));
        b.setPadding(dp(6), dp(4), dp(6), dp(4));
        return b;
    }

    private void setupWebView() {
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setSupportZoom(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);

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
                view.evaluateJavascript(HAR_HOOK_JS, null);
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

    private void navigateTo(String raw) {
        String u = raw != null ? raw.trim() : "";
        if (u.isEmpty()) return;
        if (!u.startsWith("http://") && !u.startsWith("https://")) {
            u = "https://" + u;
        }
        webView.loadUrl(u);
    }

    private void toggleRecording() {
        if (recorder.isRecording()) {
            File f = recorder.stopRecording();
            Toast.makeText(this, "Stopped. Saved: " + (f != null ? f.getName() : ""), Toast.LENGTH_LONG).show();
        } else {
            File f = recorder.startRecording();
            Toast.makeText(this, "Recording HAR -> " + f.getName(), Toast.LENGTH_SHORT).show();
        }
        updateRecBadge();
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
    }

    private void showThreeDotsMenu(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, recorder.isRecording() ? "Stop HAR Recording" : "Start HAR Recording");
        menu.getMenu().add(0, 2, 1, "View Live HAR Data (" + recorder.getEntryCount() + ")");
        menu.getMenu().add(0, 3, 2, "Save & Share HAR File");
        menu.getMenu().add(0, 4, 3, "Saved HAR Files");
        menu.getMenu().add(0, 5, 4, "Clear Capture");
        menu.getMenu().add(0, 6, 5, "Reload Page");
        menu.getMenu().add(0, 7, 6, "Check for Updates (v" + getCurrentVersionName() + ")");

        menu.setOnMenuItemClickListener((MenuItem item) -> {
            switch (item.getItemId()) {
                case 1:
                    toggleRecording();
                    return true;
                case 2:
                    showHarEntriesDialog("Live Captured HAR (" + recorder.getEntryCount() + ")", recorder.getEntriesSnapshot());
                    return true;
                case 3:
                    File saved = recorder.getActiveFile() != null ? recorder.getActiveFile() : recorder.saveAsNewFile();
                    if (recorder.isRecording()) recorder.stopRecording();
                    updateRecBadge();
                    shareHarFile(saved);
                    return true;
                case 4:
                    showSavedFilesDialog();
                    return true;
                case 5:
                    recorder.clear();
                    updateRecBadge();
                    Toast.makeText(this, "Captured entries cleared.", Toast.LENGTH_SHORT).show();
                    return true;
                case 6:
                    webView.reload();
                    return true;
                case 7:
                    checkForUpdates(false);
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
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
            labels[i] = f.getName() + " (" + (f.length() / 1024) + " KB)";
        }
        new AlertDialog.Builder(this)
                .setTitle("Saved HAR Files")
                .setItems(labels, (d, idx) -> showSavedFileActions(files.get(idx)))
                .setNegativeButton("Close", null)
                .show();
    }

    private void showSavedFileActions(File file) {
        String[] actions = {"View HAR Data", "Share / Export HAR", "Delete File"};
        new AlertDialog.Builder(this)
                .setTitle(file.getName())
                .setItems(actions, (d, which) -> {
                    if (which == 0) {
                        try {
                            String raw = HarRecorder.readFileText(file);
                            JSONObject root = new JSONObject(raw);
                            JSONArray arr = root.getJSONObject("log").getJSONArray("entries");
                            java.util.List<JSONObject> list = new java.util.ArrayList<>();
                            for (int i = 0; i < arr.length(); i++) list.add(arr.getJSONObject(i));
                            showHarEntriesDialog(file.getName() + " (" + list.size() + ")", list);
                        } catch (Exception e) {
                            Toast.makeText(this, "Failed to read HAR: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    } else if (which == 1) {
                        shareHarFile(file);
                    } else if (which == 2) {
                        file.delete();
                        Toast.makeText(this, "Deleted " + file.getName(), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void showHarEntriesDialog(String title, List<JSONObject> list) {
        if (list.isEmpty()) {
            Toast.makeText(this, "No HAR entries to display.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            JSONObject e = list.get(list.size() - 1 - i); // newest first
            JSONObject req = e.optJSONObject("request");
            JSONObject res = e.optJSONObject("response");
            String m = req != null ? req.optString("method", "GET") : "GET";
            String u = req != null ? req.optString("url", "") : "";
            int st = res != null ? res.optInt("status", 0) : 0;
            items[i] = "[" + st + "] " + m + " " + u;
        }
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setItems(items, (d, idx) -> showSingleEntryDetail(list.get(list.size() - 1 - idx)))
                .setNegativeButton("Close", null)
                .show();
    }

    private void showSingleEntryDetail(JSONObject entry) {
        ScrollView sv = new ScrollView(this);
        TextView tv = new TextView(this);
        tv.setTextIsSelectable(true);
        tv.setPadding(dp(14), dp(14), dp(14), dp(14));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        try {
            tv.setText(entry.toString(2));
        } catch (Exception e) {
            tv.setText(entry.toString());
        }
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle("HAR Entry Details")
                .setView(sv)
                .setNegativeButton("Close", null)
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

    @Override
    public void onBackPressed() {
        if (webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    private String getCurrentVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "1.0.0";
        } catch (Exception e) {
            return "1.0.0";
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
        if (!silent) {
            Toast.makeText(this, "Checking for updates...", Toast.LENGTH_SHORT).show();
        }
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
                            Toast.makeText(this, "You are on the latest version (v" + current + ")", Toast.LENGTH_SHORT).show();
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
        dlBar.setProgress(0);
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
                            final long dlKb = downloaded / 1024;
                            final long totKb = total > 0 ? total / 1024 : 0;
                            runOnUiThread(() -> {
                                dlBar.setProgress(pct);
                                statusTv.setText(total > 0
                                        ? "Downloading: " + pct + "% (" + dlKb + " / " + totKb + " KB)"
                                        : "Downloading: " + dlKb + " KB");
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

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
