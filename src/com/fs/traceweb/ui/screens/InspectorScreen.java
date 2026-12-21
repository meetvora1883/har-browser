package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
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
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Network Inspector", all.size() + " captured requests");
        dlg.setMaxHeight(activity, 0.88f);

        TextView note = UiComponents.subtext(activity, app.theme,
                "Captured via Fetch/XHR instrumentation & navigation. Raw DNS/TLS sockets are not exposed by WebView.");
        note.setPadding(0, 0, 0, app.theme.dp(8));
        dlg.body.addView(note);

        EditText search = UiComponents.styledInput(activity, app.theme, "Filter URL, domain, method, MIME...", "");
        dlg.body.addView(search);

        final int[] stIdx = {0};
        final int[] sortIdx = {0};
        final String[] activeCat = {"All"};
        final Runnable[] refreshRef = new Runnable[1];

        LinearLayout fsRow = new LinearLayout(activity);
        fsRow.setOrientation(LinearLayout.HORIZONTAL);
        fsRow.setPadding(0, app.theme.dp(8), 0, app.theme.dp(6));

        Button stBtn = UiComponents.secondaryButton(activity, app.theme, "Status: " + STATUS_FILTERS[0]);
        Button sortBtn = UiComponents.secondaryButton(activity, app.theme, "Sort: " + SORT_MODES[0]);
        stBtn.setOnClickListener(v -> UiComponents.showMenuSheet(activity, app.theme, "Filter Status", null, STATUS_FILTERS, i -> {
            stIdx[0] = i;
            stBtn.setText("Status: " + STATUS_FILTERS[i]);
            if (refreshRef[0] != null) refreshRef[0].run();
        }));
        sortBtn.setOnClickListener(v -> UiComponents.showMenuSheet(activity, app.theme, "Sort Requests", null, SORT_MODES, i -> {
            sortIdx[0] = i;
            sortBtn.setText("Sort: " + SORT_MODES[i]);
            if (refreshRef[0] != null) refreshRef[0].run();
        }));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        fp.setMargins(0, 0, app.theme.dp(6), 0);
        fsRow.addView(stBtn, fp);
        fsRow.addView(sortBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dlg.body.addView(fsRow);

        HorizontalScrollView catScroll = new HorizontalScrollView(activity);
        catScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout catRow = new LinearLayout(activity);
        List<Button> chipBtns = new ArrayList<>();
        for (String cat : CATEGORIES) {
            Button b = UiComponents.accentChip(activity, app.theme, cat, "All".equals(cat));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, app.theme.dp(6), 0);
            b.setOnClickListener(v -> {
                activeCat[0] = cat;
                for (Button cb : chipBtns) {
                    boolean sel = cb.getText().toString().equals(cat);
                    cb.setTextColor(sel ? Color.parseColor("#090E19") : app.theme.textPrimary());
                    cb.setBackground(UiComponents.pressable(app.theme, sel ? app.theme.accent() : app.theme.inputBg(), sel ? app.theme.accent() : app.theme.border(), 99));
                }
                if (refreshRef[0] != null) refreshRef[0].run();
            });
            chipBtns.add(b);
            catRow.addView(b, lp);
        }
        catScroll.addView(catRow);
        dlg.body.addView(catScroll);

        TextView countTv = UiComponents.subtext(activity, app.theme, "");
        countTv.setPadding(0, app.theme.dp(6), 0, app.theme.dp(6));
        dlg.body.addView(countTv);

        ListView lv = new ListView(activity);
        lv.setDividerHeight(app.theme.dp(6));
        lv.setDivider(null);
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
                    row.setBackground(UiComponents.pressable(app.theme, app.theme.inputBg(), app.theme.border(), 10));
                    row.setPadding(app.theme.dp(10), app.theme.dp(8), app.theme.dp(10), app.theme.dp(8));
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
            filtered.clear();
            for (HarEntryMeta m : all) {
                if (!"All".equals(activeCat[0]) && !activeCat[0].equalsIgnoreCase(m.category)) continue;
                if (stIdx[0] == 1 && !m.isSuccess()) continue;
                if (stIdx[0] == 2 && !m.isFailed()) continue;
                if (stIdx[0] == 3 && !m.isSlow()) continue;
                if (!q.isEmpty()) {
                    String hay = (m.url + " " + m.domain + " " + m.method + " " + m.mime).toLowerCase(Locale.US);
                    if (!hay.contains(q)) continue;
                }
                filtered.add(m);
            }
            if (sortIdx[0] == 0) Collections.sort(filtered, (a, b) -> Long.compare(b.timestampMs, a.timestampMs));
            else if (sortIdx[0] == 1) Collections.sort(filtered, (a, b) -> Long.compare(b.durationMs, a.durationMs));
            else if (sortIdx[0] == 2) Collections.sort(filtered, (a, b) -> Long.compare(b.resBytes, a.resBytes));
            else if (sortIdx[0] == 3) Collections.sort(filtered, (a, b) -> Integer.compare(b.status, a.status));
            else if (sortIdx[0] == 4) Collections.sort(filtered, (a, b) -> a.domain.compareToIgnoreCase(b.domain));
            countTv.setText(filtered.size() + " of " + all.size() + " requests");
            adapter.notifyDataSetChanged();
        };

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refreshRef[0].run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        lv.setOnItemClickListener((p, v, pos, id) -> showRequestDetail(activity, app, filtered.get(pos)));
        refreshRef[0].run();
        dlg.body.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(410)));
        dlg.show();
    }

    private static void showRequestDetail(Activity activity, AppContainer app, HarEntryMeta meta) {
        JSONObject entry = app.recorder.readEntryJson(meta);
        JSONObject req = entry.optJSONObject("request");
        JSONObject res = entry.optJSONObject("response");
        JSONObject content = res != null ? res.optJSONObject("content") : null;
        JSONObject timings = entry.optJSONObject("timings");

        String[] tabs = {"Overview", "Headers", "Request", "Response", "Timing", "Cookies", "Security"};
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, meta.method + " " + meta.status, meta.domain);
        dlg.setMaxHeight(activity, 0.80f);

        HorizontalScrollView hScroll = new HorizontalScrollView(activity);
        hScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabRow = new LinearLayout(activity);
        List<Button> tBtns = new ArrayList<>();

        ScrollView bodyScroll = new ScrollView(activity);
        TextView bodyTv = new TextView(activity);
        bodyTv.setTextIsSelectable(true);
        bodyTv.setTextColor(app.theme.textPrimary());
        bodyTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(12));
        bodyTv.setBackground(app.theme.inputDrawable());
        bodyTv.setPadding(app.theme.dp(12), app.theme.dp(12), app.theme.dp(12), app.theme.dp(12));
        bodyScroll.addView(bodyTv);

        final String[] currentText = {""};
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            Button tb = UiComponents.accentChip(activity, app.theme, tabs[i], i == 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, app.theme.dp(5), 0);
            tb.setOnClickListener(v -> {
                for (int j = 0; j < tBtns.size(); j++) {
                    boolean sel = (j == idx);
                    tBtns.get(j).setTextColor(sel ? Color.parseColor("#090E19") : app.theme.textPrimary());
                    tBtns.get(j).setBackground(UiComponents.pressable(app.theme, sel ? app.theme.accent() : app.theme.inputBg(), sel ? app.theme.accent() : app.theme.border(), 99));
                }
                String txt = buildTabText(idx, meta, req, res, content, timings);
                currentText[0] = txt;
                bodyTv.setText(txt);
            });
            tBtns.add(tb);
            tabRow.addView(tb, lp);
        }
        hScroll.addView(tabRow);
        currentText[0] = buildTabText(0, meta, req, res, content, timings);
        bodyTv.setText(currentText[0]);

        dlg.body.addView(hScroll);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(350));
        bLp.setMargins(0, app.theme.dp(10), 0, 0);
        dlg.body.addView(bodyScroll, bLp);

        dlg.addSecondaryButton(activity, "Copy", v -> {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("TraceWeb Detail", currentText[0]));
            Toast.makeText(activity, "Copied!", Toast.LENGTH_SHORT).show();
        });
        dlg.addPrimaryButton(activity, "Done", v -> dlg.dismiss());
        dlg.show();
    }

    private static String buildTabText(int idx, HarEntryMeta m, JSONObject req, JSONObject res, JSONObject content, JSONObject timings) {
        switch (idx) {
            case 0:
                return "URL: " + m.url + "\nMethod: " + m.method + "\nStatus: " + m.status + " " + m.statusText
                        + "\nDomain: " + m.domain + "\nCategory: " + m.category + "\nMIME: " + m.mime
                        + "\nDuration: " + m.durationMs + " ms\nSize: " + StorageManager.formatBytes(m.resBytes)
                        + "\nSource: " + m.captureSource
                        + "\nTime: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(m.timestampMs))
                        + "\nIP Address: Not exposed by Android WebView";
            case 1:
                return "=== REQUEST HEADERS ===\n" + formatHeaders(req != null ? req.optJSONArray("headers") : null)
                        + "\n\n=== RESPONSE HEADERS ===\n" + formatHeaders(res != null ? res.optJSONArray("headers") : null);
            case 2:
                JSONObject pd = req != null ? req.optJSONObject("postData") : null;
                return "=== QUERY PARAMS ===\n" + formatHeaders(req != null ? req.optJSONArray("queryString") : null)
                        + "\n\n=== REQUEST BODY ===\n" + (pd != null ? prettyIfJson(pd.optString("text", "")) : "(Empty)");
            case 3:
                String raw = content != null ? content.optString("text", "") : "";
                if (raw.isEmpty()) return "(Empty response body)";
                if (raw.length() > 250_000) raw = raw.substring(0, 250_000) + "\n\n[Preview truncated at 250 KB]";
                return prettyIfJson(raw);
            case 4:
                int dns = timings != null ? timings.optInt("dns", -1) : -1;
                int conn = timings != null ? timings.optInt("connect", -1) : -1;
                int ssl = timings != null ? timings.optInt("ssl", -1) : -1;
                return "Total Duration: " + m.durationMs + " ms\nDNS: " + (dns >= 0 ? dns + " ms" : "Unavailable via WebView")
                        + "\nConnect: " + (conn >= 0 ? conn + " ms" : "Unavailable via WebView")
                        + "\nSSL/TLS: " + (ssl >= 0 ? ssl + " ms" : "Unavailable via WebView");
            case 5:
                return "=== COOKIES ===\n" + formatCookieHeaders(req != null ? req.optJSONArray("headers") : null, res != null ? res.optJSONArray("headers") : null);
            case 6:
                return "Protocol: " + (m.isSecure ? "HTTPS (Encrypted)" : "HTTP (Unencrypted)")
                        + "\nDomain: " + m.domain + "\nRedaction: Managed in Settings -> Network Inspector";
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
