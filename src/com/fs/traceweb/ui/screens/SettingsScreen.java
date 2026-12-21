package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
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
                "Appearance & Theme",
                "Browser Settings",
                "Network Inspector & Redaction",
                "HAR Recording Limits",
                "Privacy & Cookies",
                "Storage & Cleanup",
                "Updates (v" + app.updates.getCurrentVersion() + ")",
                "About TraceWeb Pro"
        };
        UiComponents.showMenuSheet(activity, app.theme, "Settings Center", "All controls are custom themed", cats, idx -> {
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
        });
    }

    private static void showAppearance(Activity a, AppContainer app, Callbacks cb) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(a, app.theme, "Appearance & Theme", "Applies across all screens");
        String[] themes = {SettingsManager.THEME_DARK, SettingsManager.THEME_LIGHT, SettingsManager.THEME_AMOLED, SettingsManager.THEME_SYSTEM};
        final int[] tIdx = {indexOf(themes, app.settings.getThemeMode())};
        final int[] aIdx = {app.settings.getAccentIndex()};
        final int[] tbIdx = {app.settings.getToolbarColorIndex()};

        Button bTheme = addPickerButton(a, app, dlg, "Theme: " + themes[tIdx[0]], themes, i -> tIdx[0] = i);
        Button bAccent = addPickerButton(a, app, dlg, "Accent: " + ThemeManager.ACCENT_NAMES[aIdx[0]], ThemeManager.ACCENT_NAMES, i -> aIdx[0] = i);
        Button bTb = addPickerButton(a, app, dlg, "Toolbar: " + ThemeManager.TOOLBAR_NAMES[tbIdx[0]], ThemeManager.TOOLBAR_NAMES, i -> tbIdx[0] = i);
        UiComponents.CustomToggleRow tBottom = new UiComponents.CustomToggleRow(a, app.theme, "Toolbar at Bottom", app.settings.isBottomToolbar());
        UiComponents.CustomToggleRow tCompact = new UiComponents.CustomToggleRow(a, app.theme, "Compact Layout", app.settings.isCompactMode());
        dlg.body.addView(tBottom.view);
        dlg.body.addView(tCompact.view);

        dlg.addSecondaryButton(a, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(a, "Apply", v -> {
            app.settings.setThemeMode(themes[tIdx[0]]);
            app.settings.setAccentIndex(aIdx[0]);
            app.settings.setToolbarColorIndex(tbIdx[0]);
            app.settings.setBottomToolbar(tBottom.isChecked());
            app.settings.setCompactMode(tCompact.isChecked());
            dlg.dismiss();
            cb.onThemeOrLayoutChanged();
        });
        dlg.show();
    }

    private static void showBrowser(Activity a, AppContainer app, Callbacks cb) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(a, app.theme, "Browser Settings", null);
        dlg.body.addView(UiComponents.subtext(a, app.theme, "Homepage URL:"));
        EditText etHome = UiComponents.styledInput(a, app.theme, "https://...", app.settings.getHomeUrl());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, app.theme.dp(4), 0, app.theme.dp(8));
        dlg.body.addView(etHome, lp);

        final int[] sIdx = {app.settings.getSearchEngineIndex()};
        addPickerButton(a, app, dlg, "Search: " + SettingsManager.SEARCH_ENGINE_NAMES[sIdx[0]], SettingsManager.SEARCH_ENGINE_NAMES, i -> sIdx[0] = i);

        UiComponents.CustomToggleRow tDesk = new UiComponents.CustomToggleRow(a, app.theme, "Desktop Mode (Default)", app.settings.isDesktopMode());
        UiComponents.CustomToggleRow tJs = new UiComponents.CustomToggleRow(a, app.theme, "Enable JavaScript", app.settings.isJavaScriptEnabled());
        UiComponents.CustomToggleRow tCook = new UiComponents.CustomToggleRow(a, app.theme, "Enable Cookies", app.settings.isCookiesEnabled());
        UiComponents.CustomToggleRow t3p = new UiComponents.CustomToggleRow(a, app.theme, "Third-Party Cookies", app.settings.isThirdPartyCookiesEnabled());
        UiComponents.CustomToggleRow tRest = new UiComponents.CustomToggleRow(a, app.theme, "Restore Last URL", app.settings.isRestoreLastUrl());
        dlg.body.addView(tDesk.view);
        dlg.body.addView(tJs.view);
        dlg.body.addView(tCook.view);
        dlg.body.addView(t3p.view);
        dlg.body.addView(tRest.view);

        dlg.addSecondaryButton(a, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(a, "Save", v -> {
            app.settings.setHomeUrl(etHome.getText().toString().trim());
            app.settings.setSearchEngineIndex(sIdx[0]);
            app.settings.setDesktopMode(tDesk.isChecked());
            app.settings.setJavaScriptEnabled(tJs.isChecked());
            app.settings.setCookiesEnabled(tCook.isChecked());
            app.settings.setThirdPartyCookiesEnabled(t3p.isChecked());
            app.settings.setRestoreLastUrl(tRest.isChecked());
            dlg.dismiss();
            cb.onThemeOrLayoutChanged();
            Toast.makeText(a, "Browser settings saved", Toast.LENGTH_SHORT).show();
        });
        dlg.show();
    }

    private static void showInspector(Activity a, AppContainer app) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(a, app.theme, "Network Inspector", "Capture & security redaction");
        UiComponents.CustomToggleRow tReq = new UiComponents.CustomToggleRow(a, app.theme, "Capture Request Body", app.settings.isCaptureRequestBody());
        UiComponents.CustomToggleRow tRes = new UiComponents.CustomToggleRow(a, app.theme, "Capture Response Body", app.settings.isCaptureResponseBody());
        UiComponents.CustomToggleRow tRed = new UiComponents.CustomToggleRow(a, app.theme, "Redact Sensitive Headers/Tokens", app.settings.isRedactSensitive());
        UiComponents.CustomToggleRow tWarn = new UiComponents.CustomToggleRow(a, app.theme, "Warn Before Recording", app.settings.isWarnBeforeSensitive());
        dlg.body.addView(tReq.view);
        dlg.body.addView(tRes.view);
        dlg.body.addView(tRed.view);
        dlg.body.addView(tWarn.view);

        dlg.addSecondaryButton(a, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(a, "Save", v -> {
            app.settings.setCaptureRequestBody(tReq.isChecked());
            app.settings.setCaptureResponseBody(tRes.isChecked());
            app.settings.setRedactSensitive(tRed.isChecked());
            app.settings.setWarnBeforeSensitive(tWarn.isChecked());
            dlg.dismiss();
            Toast.makeText(a, "Inspector settings saved", Toast.LENGTH_SHORT).show();
        });
        dlg.show();
    }

    private static void showHar(Activity a, AppContainer app) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(a, app.theme, "HAR Limits", "Memory & file size protection");
        EditText etPrefix = addLabeledInput(a, app, dlg, "Default Prefix:", app.settings.getHarDefaultPrefix());
        EditText etMaxEnt = addLabeledInput(a, app, dlg, "Max Entries:", String.valueOf(app.settings.getMaxEntries()));
        EditText etMaxMb = addLabeledInput(a, app, dlg, "Max Size (MB):", String.valueOf(app.settings.getMaxRecordingSizeMb()));
        EditText etMaxBody = addLabeledInput(a, app, dlg, "Max Body (KB):", String.valueOf(app.settings.getMaxBodySizeKb()));

        dlg.addSecondaryButton(a, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(a, "Save", v -> {
            app.settings.setHarDefaultPrefix(etPrefix.getText().toString().trim());
            try { app.settings.setMaxEntries(Integer.parseInt(etMaxEnt.getText().toString().trim())); } catch (Exception ignored) {}
            try { app.settings.setMaxRecordingSizeMb(Integer.parseInt(etMaxMb.getText().toString().trim())); } catch (Exception ignored) {}
            try { app.settings.setMaxBodySizeKb(Integer.parseInt(etMaxBody.getText().toString().trim())); } catch (Exception ignored) {}
            dlg.dismiss();
            Toast.makeText(a, "HAR limits saved", Toast.LENGTH_SHORT).show();
        });
        dlg.show();
    }

    private static void showPrivacy(Activity a, AppContainer app, Callbacks cb) {
        UiComponents.showMenuSheet(a, app.theme, "Privacy & Cookies", null,
                new String[]{"Clear All Cookies", "Clear History", "Clear Analytics", "Clear ALL Browser Data"}, idx -> {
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
                    } else {
                        cb.onClearAllData();
                    }
                });
    }

    private static void showStorage(Activity a, AppContainer app) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(a, app.theme, "Storage Usage", "TraceWeb/ structured folders");
        String msg = "Total Used: " + StorageManager.formatBytes(app.storage.getTotalUsedBytes())
                + "\nHAR Recordings: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getRecordingsHarDir()) + app.storage.getFolderSize(app.storage.getLegacyHarsDir()))
                + "\nResource ZIPs: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getRecordingsExportsDir()) + app.storage.getFolderSize(app.storage.getLegacyResourcesDir()))
                + "\nDownloads: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getDownloadsDir()))
                + "\nReports: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getReportsDir()))
                + "\nLogs: " + StorageManager.formatBytes(app.storage.getFolderSize(app.storage.getLogsDir()));
        dlg.setMessage(a, msg);
        dlg.addDangerButton(a, "Clear Logs", v -> { app.storage.getDiagnosticLogFile().delete(); Toast.makeText(a, "Logs cleared", Toast.LENGTH_SHORT).show(); dlg.dismiss(); });
        dlg.addPrimaryButton(a, "Done", v -> dlg.dismiss());
        dlg.show();
    }

    private static void showUpdates(Activity a, AppContainer app, Callbacks cb) {
        String[] chs = {SettingsManager.CHANNEL_STABLE, SettingsManager.CHANNEL_BETA};
        final int[] cIdx = {indexOf(chs, app.settings.getUpdateChannel())};
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(a, app.theme, "Updates", "Current: v" + app.updates.getCurrentVersion());
        addPickerButton(a, app, dlg, "Channel: " + chs[cIdx[0]], chs, i -> cIdx[0] = i);
        UiComponents.CustomToggleRow tAuto = new UiComponents.CustomToggleRow(a, app.theme, "Auto-Check on Launch", app.settings.isAutoCheckUpdates());
        dlg.body.addView(tAuto.view);
        dlg.addSecondaryButton(a, "Close", v -> dlg.dismiss());
        dlg.addPrimaryButton(a, "Check Now", v -> {
            app.settings.setUpdateChannel(chs[cIdx[0]]);
            app.settings.setAutoCheckUpdates(tAuto.isChecked());
            dlg.dismiss();
            cb.onCheckUpdates();
        });
        dlg.show();
    }

    private static void showAbout(Activity a, AppContainer app) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(a, app.theme, "TraceWeb Pro", "v" + app.updates.getCurrentVersion() + " (Build " + app.updates.getCurrentVersionCode() + ")");
        dlg.setMessage(a, "Package: " + a.getPackageName()
                + "\n\nModular Browser, Network Inspector, Streaming HAR 1.2 Recorder, HAR Analyzer, Resource Manager & Download Manager.\n\n100% custom themed UI & per-tab customization.");
        dlg.addPrimaryButton(a, "OK", v -> dlg.dismiss());
        dlg.show();
    }

    private static Button addPickerButton(Activity a, AppContainer app, UiComponents.CustomDialog dlg, String initial, String[] options, UiComponents.OnItemClick onPick) {
        Button b = UiComponents.secondaryButton(a, app.theme, initial);
        String prefix = initial.contains(":") ? initial.substring(0, initial.indexOf(':') + 1) + " " : "";
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, app.theme.dp(8));
        b.setOnClickListener(v -> UiComponents.showMenuSheet(a, app.theme, prefix.trim(), null, options, idx -> {
            b.setText(prefix + options[idx]);
            onPick.onClick(idx);
        }));
        dlg.body.addView(b, lp);
        return b;
    }

    private static EditText addLabeledInput(Activity a, AppContainer app, UiComponents.CustomDialog dlg, String label, String val) {
        TextView tv = UiComponents.subtext(a, app.theme, label);
        EditText et = UiComponents.styledInput(a, app.theme, "", val);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, app.theme.dp(3), 0, app.theme.dp(8));
        dlg.body.addView(tv);
        dlg.body.addView(et, lp);
        return et;
    }

    private static int indexOf(String[] arr, String val) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(val)) return i;
        return 0;
    }
}
