package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.har.HarEntryMeta;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.ui.components.UiComponents;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class InspectorScreen {
    private static final String[] CATEGORIES = {"All", "Fetch/XHR", "Document", "JS", "CSS", "Image", "Font", "Media", "WebSocket", "Other"};
    private static final String[] STATUS_FILTERS = {"All Status", "Success (2xx-3xx)", "Failed (4xx-5xx)", "Slow (>=1s)"};
    private static final String[] SORT_MODES = {"Newest", "Duration", "Size", "Status", "Domain"};

    public static void show(Activity activity, AppContainer app) {
        List<HarEntryMeta> all = app.recorder.getMetasSnapshot();
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(app.theme.bg());
        root.setPadding(app.theme.dp(12), app.theme.dp(10), app.theme.dp(12), app.theme.dp(10));

        TextView note = UiComponents.subtext(activity, app.theme,
                "Captured via Fetch/XHR instrumentation & WebView navigation. Some low-level browser/TLS frames are not exposed by Android WebView.");
        note.setPadding(0, 0, 0, app.theme.dp(8));
        root.addView(note);

        // Search
        EditText search = new EditText(activity);
        search.setHint("Filter URL, domain, method, MIME...");
        search.setSingleLine(true);
        search.setTextColor(app.theme.textPrimary());
        search.setHintTextColor(app.theme.textSecondary());
        search.setBackground(app.theme.inputDrawable());
        search.setPadding(app.theme.dp(10), app.theme.dp(8), app.theme.dp(10), app.theme.dp(8));
        root.addView(search);

        // Status + Sort row
        LinearLayout fsRow = new LinearLayout(activity);
        fsRow.setOrientation(LinearLayout.HORIZONTAL);
        fsRow.setPadding(0, app.theme.dp(6), 0, app.theme.dp(6));
        Spinner spStatus = new Spinner(activity);
        spStatus.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, STATUS_FILTERS));
        Spinner spSort = new Spinner(activity);
        spSort.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_spinner_dropdown_item, SORT_MODES));
        fsRow.addView(spStatus, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fsRow.addView(spSort, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(fsRow);

        // Category chips
        final String[] activeCat = {"All"};
        HorizontalScrollView catScroll = new HorizontalScrollView(activity);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout catRow = new LinearLayout(activity);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        List<Button> chipBtns = new ArrayList<>();
        Runnable[] refreshRef = new Runnable[1];

        for (String cat : CATEGORIES) {
            Button b = UiComponents.secondaryButton(activity, app.theme, cat);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, app.theme.dp(6), 0);
            b.setOnClickListener(v -> {
                activeCat[0] = cat;
                for (Button cb : chipBtns) {
                    boolean sel = cb.getText().toString().equals(cat);
                    cb.setBackground(sel ? app.theme.buttonDrawable(app.theme.accent()) : app.theme.rounded(app.theme.bgSecondary(), app.theme.border(), 10));
                    cb.setTextColor(sel ? Color.parseColor("#090E19") : app.theme.textPrimary());
                }
                if (refreshRef[0] != null) refreshRef[0].run();
            });
            chipBtns.add(b);
            catRow.addView(b, lp);
        }
        chipBtns.get(0).setBackground(app.theme.buttonDrawable(app.theme.accent()));
        chipBtns.get(0).setTextColor(Color.parseColor("#090E19"));
        catScroll.addView(catRow);
        root.addView(catScroll);

        TextView countTv = UiComponents.subtext(activity, app.theme, "");
        countTv.setPadding(0, app.theme.dp(6), 0, app.theme.dp(4));
        root.addView(countTv);

        ListView lv = new ListView(activity);
        List<HarEntryMeta> filtered = new ArrayList<>();
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public Object getItem(int i) { return filtered.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int pos, View convertView, ViewGroup parent) {
                LinearLayout row;
                TextView top, mid;
                if (convertView instanceof LinearLayout) {
                    row = (LinearLayout) convertView;
                    top = (TextView) row.getTag(0x7f010001);
                    mid = (TextView) row.getTag(0x7f010002);
                } else {
                    row = new LinearLayout(activity);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(app.theme.dp(8), app.theme.dp(8), app.theme.dp(8), app.theme.dp(8));
                    top = new TextView(activity);
                    top.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(12));
                    top.setTypeface(null, android.graphics.Typeface.BOLD);
                    mid = new TextView(activity);
                    mid.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(11));
                    mid.setTextColor(app.theme.textSecondary());
                    mid.setMaxLines(2);
                    row.addView(top);
                    row.addView(mid);
                    row.setTag(0x7f010001, top);
                    row.setTag(0x7f010002, mid);
                }
                HarEntryMeta m = filtered.get(pos);
                top.setTextColor(app.theme.statusColor(m.status));
                top.setText("[" + m.status + "] " + m.method + " • " + m.category + " • " + m.durationMs + "ms • " + StorageManager.formatBytes(m.resBytes));
                mid.setText(m.url);
                return row;
            }
        };
        lv.setAdapter(adapter);

        refreshRef[0] = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.US);
            int stIdx = spStatus.getSelectedItemPosition();
            int sortIdx = spSort.getSelectedItemPosition();

            filtered.clear();
            for (HarEntryMeta m : all) {
                if (!"All".equals(activeCat[0]) && !activeCat[0].equalsIgnoreCase(m.category)) continue;
                if (stIdx == 1 && !m.isSuccess()) continue;
                if (stIdx == 2 && !m.isFailed()) continue;
                if (stIdx == 3 && !m.isSlow()) continue;
                if (!q.isEmpty()) {
                    String hay = (m.url + " " + m.domain + " " + m.method + " " + m.mime).toLowerCase(Locale.US);
                    if (!hay.contains(q)) continue;
                }
                filtered.add(m);
            }

            if (sortIdx == 0) Collections.sort(filtered, (a, b) -> Long.compare(b.timestampMs, a.timestampMs));
            else if (sortIdx == 1) Collections.sort(filtered, (a, b) -> Long.compare(b.durationMs, a.durationMs));
            else if (sortIdx == 2) Collections.sort(filtered, (a, b) -> Long.compare(b.resBytes, a.resBytes));
            else if (sortIdx == 3) Collections.sort(filtered, (a, b) -> Integer.compare(b.status, a.status));
            else if (sortIdx == 4) Collections.sort(filtered, (a, b) -> a.domain.compareToIgnoreCase(b.domain));

            countTv.setText(filtered.size() + " of " + all.size() + " requests");
            adapter.notifyDataSetChanged();
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refreshRef[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        AdapterView.OnItemSelectedListener sel = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p1, View v, int pos, long id) { refreshRef[0].run(); }
            @Override public void onNothingSelected(AdapterView<?> p1) {}
        };
        spStatus.setOnItemSelectedListener(sel);
        spSort.setOnItemSelectedListener(sel);

        lv.setOnItemClickListener((parent, view, pos, id) -> showRequestDetail(activity, app, filtered.get(pos)));

        refreshRef[0].run();
        root.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(400)));

        new AlertDialog.Builder(activity)
                .setTitle("Network Inspector (" + all.size() + ")")
                .setView(root)
                .setPositiveButton("Close", null)
                .show();
    }

    private static void showRequestDetail(Activity activity, AppContainer app, HarEntryMeta meta) {
        JSONObject entry = app.recorder.readEntryJson(meta);
        JSONObject req = entry.optJSONObject("request");
        JSONObject res = entry.optJSONObject("response");
        JSONObject content = res != null ? res.optJSONObject("content") : null;
        JSONObject timings = entry.optJSONObject("timings");

        String[] tabs = {"Overview", "Headers", "Request", "Response", "Timing", "Cookies", "Security"};
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(app.theme.bg());
        root.setPadding(app.theme.dp(10), app.theme.dp(8), app.theme.dp(10), app.theme.dp(8));

        HorizontalScrollView hScroll = new HorizontalScrollView(activity);
        hScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabRow = new LinearLayout(activity);
        ScrollView bodyScroll = new ScrollView(activity);
        TextView bodyTv = new TextView(activity);
        bodyTv.setTextIsSelectable(true);
        bodyTv.setTextColor(app.theme.textPrimary());
        bodyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(12));
        bodyTv.setPadding(app.theme.dp(8), app.theme.dp(8), app.theme.dp(8), app.theme.dp(8));
        bodyScroll.addView(bodyTv);

        final String[] currentText = {""};
        Runnable[] showTab = new Runnable[tabs.length];
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            Button tb = UiComponents.secondaryButton(activity, app.theme, tabs[i]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, app.theme.dp(5), 0);
            tb.setOnClickListener(v -> {
                String txt = buildTabText(idx, meta, req, res, content, timings);
                currentText[0] = txt;
                bodyTv.setText(txt);
            });
            tabRow.addView(tb, lp);
        }
        hScroll.addView(tabRow);
        currentText[0] = buildTabText(0, meta, req, res, content, timings);
        bodyTv.setText(currentText[0]);

        root.addView(hScroll);
        root.addView(bodyScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(360)));

        new AlertDialog.Builder(activity)
                .setTitle(meta.method + " " + meta.status + " (" + meta.domain + ")")
                .setView(root)
                .setPositiveButton("Copy", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("TraceWeb Detail", currentText[0]));
                    Toast.makeText(activity, "Copied!", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private static String buildTabText(int idx, HarEntryMeta m, JSONObject req, JSONObject res, JSONObject content, JSONObject timings) {
        switch (idx) {
            case 0: // Overview
                return "URL: " + m.url
                        + "\nMethod: " + m.method
                        + "\nStatus: " + m.status + " " + m.statusText
                        + "\nDomain: " + m.domain
                        + "\nCategory: " + m.category
                        + "\nMIME Type: " + m.mime
                        + "\nDuration: " + m.durationMs + " ms"
                        + "\nResponse Size: " + StorageManager.formatBytes(m.resBytes)
                        + "\nCapture Source: " + m.captureSource
                        + "\nTime: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(m.timestampMs))
                        + "\nIP Address: Not exposed by Android WebView API";
            case 1: // Headers
                return "=== REQUEST HEADERS ===\n" + formatHeaders(req != null ? req.optJSONArray("headers") : null)
                        + "\n\n=== RESPONSE HEADERS ===\n" + formatHeaders(res != null ? res.optJSONArray("headers") : null);
            case 2: // Request
                JSONObject pd = req != null ? req.optJSONObject("postData") : null;
                return "=== QUERY PARAMS ===\n" + formatHeaders(req != null ? req.optJSONArray("queryString") : null)
                        + "\n\n=== REQUEST BODY ===\n" + (pd != null ? prettyIfJson(pd.optString("text", "")) : "(Empty)");
            case 3: // Response
                String raw = content != null ? content.optString("text", "") : "";
                if (raw.isEmpty()) return "(Empty response body)";
                if (raw.length() > 250_000) raw = raw.substring(0, 250_000) + "\n\n[Preview truncated at 250 KB]";
                return prettyIfJson(raw);
            case 4: // Timing
                int dns = timings != null ? timings.optInt("dns", -1) : -1;
                int conn = timings != null ? timings.optInt("connect", -1) : -1;
                int ssl = timings != null ? timings.optInt("ssl", -1) : -1;
                return "Total Measured Duration: " + m.durationMs + " ms"
                        + "\nDNS Lookup: " + (dns >= 0 ? dns + " ms" : "Unavailable via WebView")
                        + "\nTCP Connect: " + (conn >= 0 ? conn + " ms" : "Unavailable via WebView")
                        + "\nSSL/TLS: " + (ssl >= 0 ? ssl + " ms" : "Unavailable via WebView")
                        + "\nWait / Response: " + m.durationMs + " ms";
            case 5: // Cookies
                return "=== COOKIES ===\nSensitive cookie values may be redacted when Redact Sensitive Data is enabled in Settings.\n\n"
                        + formatCookieHeaders(req != null ? req.optJSONArray("headers") : null, res != null ? res.optJSONArray("headers") : null);
            case 6: // Security
                return "Protocol: " + (m.isSecure ? "HTTPS (Encrypted)" : "HTTP (Unencrypted)")
                        + "\nDomain: " + m.domain
                        + "\nSensitive Header Redaction: Managed in Settings -> Network Inspector";
            default:
                return "";
        }
    }

    private static String formatHeaders(JSONArray arr) {
        if (arr == null || arr.length() == 0) return "(None)";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject h = arr.optJSONObject(i);
            if (h != null) sb.append(h.optString("name")).append(": ").append(h.optString("value")).append('\n');
        }
        return sb.toString().trim();
    }

    private static String formatCookieHeaders(JSONArray reqH, JSONArray resH) {
        StringBuilder sb = new StringBuilder();
        appendMatching(reqH, "cookie", "Req ", sb);
        appendMatching(resH, "set-cookie", "Res ", sb);
        return sb.length() == 0 ? "(No cookie headers captured)" : sb.toString().trim();
    }

    private static void appendMatching(JSONArray arr, String target, String prefix, StringBuilder sb) {
        if (arr == null) return;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject h = arr.optJSONObject(i);
            if (h != null && target.equalsIgnoreCase(h.optString("name"))) {
                sb.append(prefix).append(h.optString("name")).append(": ").append(h.optString("value")).append('\n');
            }
        }
    }

    private static String prettyIfJson(String raw) {
        String t = raw.trim();
        try {
            if (t.startsWith("{")) return new JSONObject(t).toString(2);
            if (t.startsWith("[")) return new JSONArray(t).toString(2);
        } catch (Exception ignored) {}
        return raw;
    }
}
