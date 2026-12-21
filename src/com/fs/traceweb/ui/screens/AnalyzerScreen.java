package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.har.HarAnalyzer;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.ui.components.UiComponents;

import java.io.File;
import java.util.List;

public class AnalyzerScreen {
    public interface FileSharer {
        void shareFile(File f, String mime);
    }

    public static void showFilePicker(Activity activity, AppContainer app, FileSharer sharer) {
        List<File> files = app.recorder.listSavedFiles();
        if (files.isEmpty()) {
            Toast.makeText(activity, "No saved HAR files yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[files.size()];
        for (int i = 0; i < files.size(); i++) {
            File f = files.get(i);
            labels[i] = f.getName() + " (" + StorageManager.formatBytes(f.length()) + ")";
        }
        UiComponents.showMenuSheet(activity, app.theme, "Analyze HAR File", "Select a HAR recording", labels,
                idx -> analyzeAndShow(activity, app, files.get(idx), sharer));
    }

    public static void analyzeAndShow(Activity activity, AppContainer app, File harFile, FileSharer sharer) {
        Toast.makeText(activity, "Analyzing " + harFile.getName() + "...", Toast.LENGTH_SHORT).show();
        app.runBg(() -> {
            try {
                HarAnalyzer.Report report = HarAnalyzer.analyzeFile(harFile);
                app.runOnUi(() -> showReportDialog(activity, app, report, sharer));
            } catch (Exception e) {
                app.runOnUi(() -> Toast.makeText(activity, "Analysis failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private static void showReportDialog(Activity activity, AppContainer app, HarAnalyzer.Report r, FileSharer sharer) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "HAR Analyzer", r.fileName);
        dlg.setMaxHeight(activity, 0.88f);

        dlg.body.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Total Requests", String.valueOf(r.totalRequests), app.theme.accent()),
                UiComponents.statTile(activity, app.theme, "Total Bytes", StorageManager.formatBytes(r.totalBytes), app.theme.secondaryAccent())));
        dlg.body.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "OK / Redirect", r.successCount + " / " + r.redirectCount, app.theme.success()),
                UiComponents.statTile(activity, app.theme, "Fail / Dupes", r.failedCount + " / " + r.duplicateCount, app.theme.error())));
        dlg.body.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Avg Duration", r.avgDurationMs + " ms", app.theme.warning()),
                UiComponents.statTile(activity, app.theme, "Max Duration", r.maxDurationMs + " ms", app.theme.error())));

        dlg.body.addView(UiComponents.heading(activity, app.theme, "HTTP Status Distribution"));
        dlg.body.addView(new UiComponents.BarChartView(activity, app.theme, r.statusDist, app.theme.accent()));

        dlg.body.addView(UiComponents.heading(activity, app.theme, "Resource Categories"));
        dlg.body.addView(new UiComponents.BarChartView(activity, app.theme, r.categoryDist, app.theme.secondaryAccent()));

        dlg.body.addView(UiComponents.heading(activity, app.theme, "Top Domains"));
        dlg.body.addView(new UiComponents.BarChartView(activity, app.theme, r.domainDist, app.theme.success()));

        dlg.body.addView(UiComponents.heading(activity, app.theme, "Waterfall Timeline (First 40)"));
        dlg.body.addView(new UiComponents.WaterfallView(activity, app.theme, r.entries));

        dlg.body.addView(UiComponents.heading(activity, app.theme, "Slowest Requests"));
        for (HarAnalyzer.AnalyzedEntry ae : r.slowest) {
            TextView tv = UiComponents.subtext(activity, app.theme, ae.durationMs + " ms • [" + ae.status + "] " + ae.url);
            tv.setPadding(0, app.theme.dp(3), 0, app.theme.dp(3));
            dlg.body.addView(tv);
        }

        dlg.body.addView(UiComponents.heading(activity, app.theme, "Largest Responses"));
        for (HarAnalyzer.AnalyzedEntry ae : r.largest) {
            TextView tv = UiComponents.subtext(activity, app.theme, StorageManager.formatBytes(ae.sizeBytes) + " • [" + ae.status + "] " + ae.url);
            tv.setPadding(0, app.theme.dp(3), 0, app.theme.dp(3));
            dlg.body.addView(tv);
        }

        dlg.addSecondaryButton(activity, "Export CSV", v -> app.runBg(() -> {
            try {
                File out = HarAnalyzer.exportCsvReport(app.storage, r);
                app.runOnUi(() -> {
                    Toast.makeText(activity, "Saved " + out.getName(), Toast.LENGTH_SHORT).show();
                    if (sharer != null) sharer.shareFile(out, "text/csv");
                });
            } catch (Exception e) {
                app.runOnUi(() -> Toast.makeText(activity, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }));
        dlg.addPrimaryButton(activity, "Export JSON", v -> app.runBg(() -> {
            try {
                File out = HarAnalyzer.exportJsonReport(app.storage, r);
                app.runOnUi(() -> {
                    Toast.makeText(activity, "Saved " + out.getName(), Toast.LENGTH_SHORT).show();
                    if (sharer != null) sharer.shareFile(out, "application/json");
                });
            } catch (Exception e) {
                app.runOnUi(() -> Toast.makeText(activity, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }));
        dlg.show();
    }
}
