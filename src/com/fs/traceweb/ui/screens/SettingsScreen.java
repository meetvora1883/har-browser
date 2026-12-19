package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.app.AlertDialog;
import android.webkit.CookieManager;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.settings.SettingsManager;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.theme.ThemeManager;
import com.fs.traceweb.ui.components.UiComponents;

public class SettingsScreen {
    public interface Callbacks {
        void onThemeOrLayoutChanged();
        void onCheckUpdates();
        void onClearAllData();
    }

    public static void show(Activity activity, AppContainer app, Callbacks cb) {
        String[] cats = {
                "A. Appearance & Theme",
                "B. Browser Settings",
                "C. Network Inspector & Redaction",
                "D. HAR Recording Limits",
                "E. Privacy & Cookies",
                "F. Storage & Cleanup",
                "G. Updates (v" + app.updates.getCurrentVersion() + ")",
                "H. About TraceWeb Pro"
        };
        new AlertDialog.Builder(activity)
                .setTitle("Settings Center")
                .setItems(cats, (d, idx) -> {
                    switch (idx) {
                        case 0: showAppearance(activity, app, cb); break;
                        case 1: showBrowser(activity, app, cb); break;
                        case 2: showInspector(activity, app); break;
                        case 3: showHar(activity, app); break;
                        case 4: showPrivacy(activity, app, cb); break;
                        case 5: showStorage(activity, app); break;
                        case 6: showUpdates(activity, app, cb); break;
                        case 7: showAbout(activity, app); break;
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private static void showAppearance(Activity a, AppContainer app, Callbacks cb) {
        LinearLayout box = makeBox(a, app);
        String[] themes = {SettingsManager.THEME_DARK, SettingsManager.THEME_LIGHT, SettingsManager.THEME_AMOLED, SettingsManager.THEME_SYSTEM};
        Spinner spTheme = addSpinner(a, box, "Theme:", themes, indexOf(themes, app.settings.getThemeMode()));
        Spinner spAccent = addSpinner(a, box, "Accent Color:", ThemeManager.ACCENT_NAMES, app.settings.getAccentIndex());
        Spinner spTb = addSpinner(a, box, "Toolbar Color (Dark):", ThemeManager.TOOLBAR_NAMES, app.settings.getToolbarColorIndex());
        CheckBox cbBottom = addCheck(a, box, "Toolbar at Bottom", app.settings.isBottomToolbar());
        CheckBox cbCompact = addCheck(a, box, "Compact Layout", app.settings.isCompactMode());

        new AlertDialog.Builder(a)
                .setTitle("Appearance & Theme")
                .setView(wrapScroll(box))
                .setPositiveButton("Apply", (d, w) -> {
                    app.settings.setThemeMode(themes[spTheme.getSelectedItemPosition()]);
                    app.settings.setAccentIndex(spAccent.getSelectedItemPosition());
                    app.settings.setToolbarColorIndex(spTb.getSelectedItemPosition());
                    app.settings.setBottomToolbar(cbBottom.isChecked());
                    app.settings.setCompactMode(cbCompact.isChecked());
                    cb.onThemeOrLayoutChanged();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void showBrowser(Activity a, AppContainer app, Callbacks cb) {
        LinearLayout box = makeBox(a, app);
        EditText etHome = addInput(a, box, "Homepage URL:", app.settings.getHomeUrl());
        Spinner spSearch = addSpinner(a, box, "Search Engine:", SettingsManager.SEARCH_ENGINE_NAMES, app.settings.getSearchEngineIndex());
        CheckBox cbDesktop = addCheck(a, box, "Desktop Mode (Default)", app.settings.isDesktopMode());
        CheckBox cbJs = addCheck(a, box, "Enable JavaScript", app.settings.isJavaScriptEnabled());
        CheckBox cbCookies = addCheck(a, box, "Enable Cookies", app.settings.isCookiesEnabled());
        CheckBox cb3p = addCheck(a, box, "Enable Third-Party Cookies", app.settings.isThirdPartyCookiesEnabled());
        CheckBox cbRestore = addCheck(a, box, "Restore Last URL on Launch", app.settings.isRestoreLastUrl());

        new AlertDialog.Builder(a)
                .setTitle("Browser Settings")
                .setView(wrapScroll(box))
                .setPositiveButton("Save", (d, w) -> {
                    app.settings.setHomeUrl(etHome.getText().toString().trim());
                    app.settings.setSearchEngineIndex(spSearch.getSelectedItemPosition());
                    app.settings.setDesktopMode(cbDesktop.isChecked());
                    app.settings.setJavaScriptEnabled(cbJs.isChecked());
                    app.settings.setCookiesEnabled(cbCookies.isChecked());
                    app.settings.setThirdPartyCookiesEnabled(cb3p.isChecked());
                    app.settings.setRestoreLastUrl(cbRestore.isChecked());
                    cb.onThemeOrLayoutChanged();
                    Toast.makeText(a, "Browser settings saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void showInspector(Activity a, AppContainer app) {
        LinearLayout box = makeBox(a, app);
        CheckBox cbReq = addCheck(a, box, "Capture Request Body", app.settings.isCaptureRequestBody());
        CheckBox cbRes = addCheck(a, box, "Capture Response Body", app.settings.isCaptureResponseBody());
        CheckBox cbRed = addCheck(a, box, "Redact Sensitive Headers/Tokens/Cookies", app.settings.isRedactSensitive());
        CheckBox cbWarn = addCheck(a, box, "Warn Before Recording Sensitive Data", app.settings.isWarnBeforeSensitive());

        new AlertDialog.Builder(a)
                .setTitle("Network Inspector")
                .setView(wrapScroll(box))
                .setPositiveButton("Save", (d, w) -> {
                    app.settings.setCaptureRequestBody(cbReq.isChecked());
                    app.settings.setCaptureResponseBody(cbRes.isChecked());
                    app.settings.setRedactSensitive(cbRed.isChecked());
                    app.settings.setWarnBeforeSensitive(cbWarn.isChecked());
                    Toast.makeText(a, "Inspector settings saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void showHar(Activity a, AppContainer app) {
        LinearLayout box = makeBox(a, app);
        EditText etPrefix = addInput(a, box, "Default Filename Prefix:", app.settings.getHarDefaultPrefix());
        EditText etMaxEnt = addInput(a, box, "Max Entries:", String.valueOf(app.settings.getMaxEntries()));
        EditText etMaxMb = addInput(a, box, "Max Recording Size (MB):", String.valueOf(app.settings.getMaxRecordingSizeMb()));
        EditText etMaxBody = addInput(a, box, "Max Body Size (KB):", String.valueOf(app.settings.getMaxBodySizeKb()));

        new AlertDialog.Builder(a)
                .setTitle("HAR Recording Limits")
                .setView(wrapScroll(box))
                .setPositiveButton("Save", (d, w) -> {
                    app.settings.setHarDefaultPrefix(etPrefix.getText().toString().trim());
                    try { app.settings.setMaxEntries(Integer.parseInt(etMaxEnt.getText().toString().trim())); } catch (Exception ignored) {}
                    try { app.settings.setMaxRecordingSizeMb(Integer.parseInt(etMaxMb.getText().toString().trim())); } catch (Exception ignored) {}
                    try { app.settings.setMaxBodySizeKb(Integer.parseInt(etMaxBody.getText().toString().trim())); } catch (Exception ignored) {}
                    Toast.makeText(a, "HAR limits saved", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void showPrivacy(Activity a, AppContainer app, Callbacks cb) {
        new AlertDialog.Builder(a)
                .setTitle("Privacy & Cookies")
                .setItems(new String[]{"Clear All Cookies", "Clear History", "Clear Analytics", "Clear ALL Browser Data"}, (d, idx) -> {
                    if (idx == 0) {
                        CookieManager.getInstance().removeAllCookies(null);
                        CookieManager.getInstance().flush();
                        Toast.makeText(a, "Cookies cleared", Toast.LENGTH_SHORT).show();
                    } else if (idx == 1) {
                        app.dataStore.clearHistory();
                        Toast.makeText(a, "History cleared", Toast.LENGTH_SHORT).show();
                    } else if (idx == 2) {
                        app.analytics.clear();
                        Toast.makeText(a, "Analytics cleared", Toast.LENGTH_SHORT).show();
                    } else if (idx == 3) {
                        cb.onClearAllData();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private static void showStorage(Activity a, AppContainer app) {
        String msg = "Total Used: " + StorageManager.formatBytes(app.storage.getTotalUsedBytes())
                + "\nHAR Recordings: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getRecordingsHarDir()) + app.storage.getFolderSize(app.storage.getLegacyHarsDir()))
                + "\nResource ZIPs: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getRecordingsExportsDir()) + app.storage.getFolderSize(app.storage.getLegacyResourcesDir()))
                + "\nDownloads: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getDownloadsDir()))
                + "\nReports: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getReportsDir()))
                + "\nLogs: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getLogsDir()));
        new AlertDialog.Builder(a)
                .setTitle("Storage Usage")
                .setMessage(msg)
                .setPositiveButton("Clear Logs", (d, w) -> {
                    app.storage.getDiagnosticLogFile().delete();
                    Toast.makeText(a, "Logs cleared", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private static void showUpdates(Activity a, AppContainer app, Callbacks cb) {
        String[] chs = {SettingsManager.CHANNEL_STABLE, SettingsManager.CHANNEL_BETA};
        LinearLayout box = makeBox(a, app);
        Spinner spCh = addSpinner(a, box, "Update Channel:", chs, indexOf(chs, app.settings.getUpdateChannel()));
        CheckBox cbAuto = addCheck(a, box, "Auto-Check Updates on Launch", app.settings.isAutoCheckUpdates());
        new AlertDialog.Builder(a)
                .setTitle("Updates (Current: v" + app.updates.getCurrentVersion() + ")")
                .setView(box)
                .setPositiveButton("Check Now", (d, w) -> {
                    app.settings.setUpdateChannel(chs[spCh.getSelectedItemPosition()]);
                    app.settings.setAutoCheckUpdates(cbAuto.isChecked());
                    cb.onCheckUpdates();
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private static void showAbout(Activity a, AppContainer app) {
        new AlertDialog.Builder(a)
                .setTitle("About TraceWeb Pro")
                .setMessage("Version: " + app.updates.getCurrentVersion()
                        + " (Build " + app.updates.getCurrentVersionCode() + ")\n"
                        + "Package: " + a.getPackageName() + "\n\n"
                        + "Browser, Network Inspector, HAR 1.2 Recorder, HAR Analyzer, Resource Manager & Download Manager.\n\n"
                        + "Capture Note: Android WebView does not expose raw DNS/TCP/TLS frames. HTTP Fetch/XHR and navigation events are captured transparently without modifying website responses.")
                .setPositiveButton("OK", null)
                .show();
    }

    private static LinearLayout makeBox(Activity a, AppContainer app) {
        LinearLayout b = new LinearLayout(a);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(app.theme.dp(16), app.theme.dp(10), app.theme.dp(16), app.theme.dp(6));
        return b;
    }

    private static ScrollView wrapScroll(LinearLayout b) {
        ScrollView sv = new ScrollView(b.getContext());
        sv.addView(b);
        return sv;
    }

    private static CheckBox addCheck(Activity a, LinearLayout box, String label, boolean checked) {
        CheckBox cb = new CheckBox(a);
        cb.setText(label);
        cb.setChecked(checked);
        box.addView(cb);
        return cb;
    }

    private static EditText addInput(Activity a, LinearLayout box, String label, String val) {
        TextView tv = new TextView(a);
        tv.setText(label);
        EditText et = new EditText(a);
        et.setText(val);
        et.setSingleLine(true);
        box.addView(tv);
        box.addView(et);
        return et;
    }

    private static Spinner addSpinner(Activity a, LinearLayout box, String label, String[] items, int sel) {
        TextView tv = new TextView(a);
        tv.setText(label);
        Spinner sp = new Spinner(a);
        sp.setAdapter(new ArrayAdapter<>(a, android.R.layout.simple_spinner_dropdown_item, items));
        sp.setSelection(Math.max(0, Math.min(sel, items.length - 1)));
        box.addView(tv);
        box.addView(sp);
        return sp;
    }

    private static int indexOf(String[] arr, String val) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(val)) return i;
        return 0;
    }
}
