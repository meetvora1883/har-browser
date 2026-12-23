package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.data.BrowserDataStore;
import com.fs.traceweb.har.HarRecorder;
import com.fs.traceweb.security.SecurityUtils;
import com.fs.traceweb.settings.SettingsManager;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.ui.components.UiComponents;

import java.util.List;

public class DashboardView {
    public interface Actions {
        void onSearchOrNavigate(String input);
        void onNewTab(boolean isPrivate);
        void onOpenInspector();
        void onOpenRecordings();
        void onOpenAnalyzer();
        void onOpenResources();
        void onOpenDownloads();
        void onOpenBookmarks();
        void onOpenHistory();
        void onOpenAnalytics();
        void onOpenAccounts();
        void onOpenSettings();
        void onToggleRecording();
        void onClearData();
    }

    public static View build(Activity activity, AppContainer app, Actions actions) {
        ScrollView sv = new ScrollView(activity);
        sv.setBackgroundColor(app.theme.bg());

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = app.theme.dp(14);
        root.setPadding(p, p, p, p);

        // Header
        TextView brand = new TextView(activity);
        brand.setText("TraceWeb Pro");
        brand.setTextColor(app.theme.textPrimary());
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(22));
        brand.setTypeface(null, android.graphics.Typeface.BOLD);
        TextView tagline = UiComponents.subtext(activity, app.theme, "Browser • Network Inspector • HAR Analysis Platform");
        tagline.setPadding(0, 0, 0, app.theme.dp(12));
        root.addView(brand);
        root.addView(tagline);

        // A. Browser Search Card
        LinearLayout searchCard = UiComponents.card(activity, app.theme);
        searchCard.addView(UiComponents.heading(activity, app.theme, "Search & Navigate"));

        EditText searchInput = new EditText(activity);
        searchInput.setHint("Search web or enter URL...");
        searchInput.setSingleLine(true);
        searchInput.setTextColor(app.theme.textPrimary());
        searchInput.setHintTextColor(app.theme.textSecondary());
        searchInput.setBackground(app.theme.inputDrawable());
        searchInput.setPadding(app.theme.dp(12), app.theme.dp(10), app.theme.dp(12), app.theme.dp(10));
        searchInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        searchInput.setOnEditorActionListener((v, act, ev) -> {
            actions.onSearchOrNavigate(searchInput.getText().toString());
            return true;
        });

        LinearLayout sRow = new LinearLayout(activity);
        sRow.setOrientation(LinearLayout.HORIZONTAL);
        sRow.setPadding(0, app.theme.dp(8), 0, 0);

        Button engineBtn = UiComponents.secondaryButton(activity, app.theme,
                "Engine: " + SettingsManager.SEARCH_ENGINE_NAMES[Math.max(0, Math.min(app.settings.getSearchEngineIndex(), SettingsManager.SEARCH_ENGINE_NAMES.length - 1))]);
        engineBtn.setOnClickListener(v -> UiComponents.showMenuSheet(activity, app.theme, "Search Engine", null, SettingsManager.SEARCH_ENGINE_NAMES, pos -> {
            app.settings.setSearchEngineIndex(pos);
            engineBtn.setText("Engine: " + SettingsManager.SEARCH_ENGINE_NAMES[pos]);
        }));

        Button clearBtn = UiComponents.secondaryButton(activity, app.theme, "Clear");
        clearBtn.setOnClickListener(v -> searchInput.setText(""));
        Button goBtn = UiComponents.primaryButton(activity, app.theme, "Go");
        goBtn.setOnClickListener(v -> actions.onSearchOrNavigate(searchInput.getText().toString()));

        LinearLayout.LayoutParams engLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f);
        engLp.setMargins(0, 0, app.theme.dp(6), 0);
        sRow.addView(engineBtn, engLp);
        sRow.addView(clearBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        goLp.setMargins(app.theme.dp(6), 0, 0, 0);
        sRow.addView(goBtn, goLp);

        searchCard.addView(searchInput);
        searchCard.addView(sRow);

        // Clipboard URL detection
        try {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip()) {
                ClipData cd = cm.getPrimaryClip();
                if (cd != null && cd.getItemCount() > 0 && cd.getItemAt(0).getText() != null) {
                    String clip = cd.getItemAt(0).getText().toString().trim();
                    if (SecurityUtils.isHttpUrl(clip)) {
                        String shortClip = clip.length() > 42 ? clip.substring(0, 41) + "…" : clip;
                        Button clipBtn = UiComponents.secondaryButton(activity, app.theme, "Open copied URL: " + shortClip);
                        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                        cLp.setMargins(0, app.theme.dp(8), 0, 0);
                        clipBtn.setOnClickListener(v -> actions.onSearchOrNavigate(clip));
                        searchCard.addView(clipBtn, cLp);
                    }
                }
            }
        } catch (Exception ignored) {}

        // Recent searches
        List<String> recentSearches = app.dataStore.getRecentSearches();
        if (!recentSearches.isEmpty()) {
            TextView rsLbl = UiComponents.subtext(activity, app.theme, "Recent searches: " + String.join(" • ", recentSearches.subList(0, Math.min(4, recentSearches.size()))));
            rsLbl.setPadding(0, app.theme.dp(8), 0, 0);
            searchCard.addView(rsLbl);
        }
        root.addView(searchCard);

        // B. Quick Access Grid
        LinearLayout qaCard = UiComponents.card(activity, app.theme);
        qaCard.addView(UiComponents.heading(activity, app.theme, "Quick Access"));
        qaCard.addView(makeShortcutRow(activity, app, "Bookmarks", v -> actions.onOpenBookmarks(), "History", v -> actions.onOpenHistory()));
        qaCard.addView(makeShortcutRow(activity, app, "Downloads", v -> actions.onOpenDownloads(), "HAR Recordings", v -> actions.onOpenRecordings()));
        qaCard.addView(makeShortcutRow(activity, app, "Network Inspector", v -> actions.onOpenInspector(), "HAR Analyzer", v -> actions.onOpenAnalyzer()));
        qaCard.addView(makeShortcutRow(activity, app, "Resource Manager", v -> actions.onOpenResources(), "Analytics", v -> actions.onOpenAnalytics()));
        qaCard.addView(makeShortcutRow(activity, app, "Google Accounts", v -> actions.onOpenAccounts(), "Settings", v -> actions.onOpenSettings()));
        qaCard.addView(makeShortcutRow(activity, app, "Private Tab", v -> actions.onNewTab(true), "New Tab", v -> actions.onNewTab(false)));
        root.addView(qaCard);

        // C. Browser Statistics (Real stored data)
        LinearLayout statsCard = UiComponents.card(activity, app.theme);
        statsCard.addView(UiComponents.heading(activity, app.theme, "Live Statistics"));
        String recStatus = app.recorder.getState() == HarRecorder.State.RECORDING ? "RECORDING"
                : app.recorder.getState() == HarRecorder.State.PAUSED ? "PAUSED" : "IDLE";
        int recColor = app.recorder.getState() == HarRecorder.State.RECORDING ? app.theme.error()
                : app.recorder.getState() == HarRecorder.State.PAUSED ? app.theme.warning() : app.theme.textSecondary();

        statsCard.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Websites Visited", String.valueOf(app.dataStore.getHistory().size()), app.theme.accent()),
                UiComponents.statTile(activity, app.theme, "Requests Captured", String.valueOf(app.recorder.getEntryCount()), app.theme.secondaryAccent())));
        statsCard.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Saved HAR Files", String.valueOf(app.recorder.listSavedFiles().size()), app.theme.success()),
                UiComponents.statTile(activity, app.theme, "Resource ZIPs", String.valueOf(app.resources.listSavedZips().size()), app.theme.accent())));
        statsCard.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Downloaded Data", StorageManager.formatBytes(app.downloads.getTotalDownloadedBytes()), app.theme.textPrimary()),
                UiComponents.statTile(activity, app.theme, "Recorder Status", recStatus, recColor)));
        root.addView(statsCard);

        // D. Quick Actions
        LinearLayout actCard = UiComponents.card(activity, app.theme);
        actCard.addView(UiComponents.heading(activity, app.theme, "Quick Actions"));
        actCard.addView(makeActionRow(activity, app,
                app.recorder.isRecording() ? "Stop Recording" : "Start Recording", v -> actions.onToggleRecording(),
                "Open Inspector", v -> actions.onOpenInspector()));
        actCard.addView(makeActionRow(activity, app,
                "New Tab", v -> actions.onNewTab(false),
                "Clear Data", v -> actions.onClearData()));
        root.addView(actCard);

        // E. Recent Activity
        LinearLayout recCard = UiComponents.card(activity, app.theme);
        recCard.addView(UiComponents.heading(activity, app.theme, "Recent Activity"));
        List<BrowserDataStore.HistoryItem> hist = app.dataStore.getHistory();
        if (hist.isEmpty()) {
            recCard.addView(UiComponents.subtext(activity, app.theme, "No visited websites yet. Search or open a URL above."));
        } else {
            for (int i = 0; i < Math.min(5, hist.size()); i++) {
                BrowserDataStore.HistoryItem h = hist.get(i);
                TextView tv = new TextView(activity);
                tv.setText("• " + h.title + " (" + h.timeLabel + ")");
                tv.setTextColor(app.theme.textPrimary());
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(12));
                tv.setPadding(0, app.theme.dp(5), 0, app.theme.dp(5));
                tv.setOnClickListener(v -> actions.onSearchOrNavigate(h.url));
                recCard.addView(tv);
            }
        }
        root.addView(recCard);

        sv.addView(root);
        return sv;
    }

    private static LinearLayout makeShortcutRow(Activity a, AppContainer app, String lText, View.OnClickListener lClick, String rText, View.OnClickListener rClick) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button lb = UiComponents.secondaryButton(a, app.theme, lText);
        Button rb = UiComponents.secondaryButton(a, app.theme, rText);
        lb.setOnClickListener(lClick);
        rb.setOnClickListener(rClick);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMargins(0, 0, app.theme.dp(6), app.theme.dp(8));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.setMargins(app.theme.dp(6), 0, 0, app.theme.dp(8));
        row.addView(lb, lp1);
        row.addView(rb, lp2);
        return row;
    }

    private static LinearLayout makeActionRow(Activity a, AppContainer app, String lText, View.OnClickListener lClick, String rText, View.OnClickListener rClick) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button lb = UiComponents.primaryButton(a, app.theme, lText);
        Button rb = UiComponents.secondaryButton(a, app.theme, rText);
        lb.setOnClickListener(lClick);
        rb.setOnClickListener(rClick);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMargins(0, 0, app.theme.dp(6), app.theme.dp(8));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.setMargins(app.theme.dp(6), 0, 0, app.theme.dp(8));
        row.addView(lb, lp1);
        row.addView(rb, lp2);
        return row;
    }
}
