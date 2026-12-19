package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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
            Toast.makeText(activity, "No saved HAR files yet. Record one first.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] labels = new String[files.size()];
        for (int i = 0; i < files.size(); i++) {
            File f = files.get(i);
            labels[i] = f.getName() + " (" + StorageManager.formatBytes(f.length()) + ")";
        }
        new AlertDialog.Builder(activity)
                .setTitle("Analyze HAR File")
                .setItems(labels, (d, idx) -> analyzeAndShow(activity, app, files.get(idx), sharer))
                .setNegativeButton("Close", null)
                .show();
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
        ScrollView sv = new ScrollView(activity);
        sv.setBackgroundColor(app.theme.bg());
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(app.theme.dp(12), app.theme.dp(12), app.theme.dp(12), app.theme.dp(12));

        // KPI Summary
        LinearLayout kpi = UiComponents.card(activity, app.theme);
        kpi.addView(UiComponents.heading(activity, app.theme, "Summary: " + r.fileName));
        kpi.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Total Requests", String.valueOf(r.totalRequests), app.theme.accent()),
                UiComponents.statTile(activity, app.theme, "Total Bytes", StorageManager.formatBytes(r.totalBytes), app.theme.secondaryAccent())));
        kpi.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Success / Redirect", r.successCount + " / " + r.redirectCount, app.theme.success()),
                UiComponents.statTile(activity, app.theme, "Failed / Duplicates", r.failedCount + " / " + r.duplicateCount, app.theme.error())));
        kpi.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Avg Duration", r.avgDurationMs + " ms", app.theme.warning()),
                UiComponents.statTile(activity, app.theme, "Max Duration", r.maxDurationMs + " ms", app.theme.error())));
        root.addView(kpi);

        // Charts
        LinearLayout ch1 = UiComponents.card(activity, app.theme);
        ch1.addView(UiComponents.heading(activity, app.theme, "HTTP Status Distribution"));
        ch1.addView(new UiComponents.BarChartView(activity, app.theme, r.statusDist, app.theme.accent()));
        root.addView(ch1);

        LinearLayout ch2 = UiComponents.card(activity, app.theme);
        ch2.addView(UiComponents.heading(activity, app.theme, "Resource Categories"));
        ch2.addView(new UiComponents.BarChartView(activity, app.theme, r.categoryDist, app.theme.secondaryAccent()));
        root.addView(ch2);

        LinearLayout ch3 = UiComponents.card(activity, app.theme);
        ch3.addView(UiComponents.heading(activity, app.theme, "Top Domains"));
        ch3.addView(new UiComponents.BarChartView(activity, app.theme, r.domainDist, app.theme.success()));
        root.addView(ch3);

        // Waterfall
        LinearLayout wf = UiComponents.card(activity, app.theme);
        wf.addView(UiComponents.heading(activity, app.theme, "Waterfall Timeline (First 40)"));
        wf.addView(new UiComponents.WaterfallView(activity, app.theme, r.entries));
        root.addView(wf);

        // Slowest & Largest
        LinearLayout sl = UiComponents.card(activity, app.theme);
        sl.addView(UiComponents.heading(activity, app.theme, "Slowest Requests"));
        for (HarAnalyzer.AnalyzedEntry ae : r.slowest) {
            TextView tv = UiComponents.subtext(activity, app.theme, ae.durationMs + " ms • [" + ae.status + "] " + ae.url);
            tv.setPadding(0, app.theme.dp(3), 0, app.theme.dp(3));
            sl.addView(tv);
        }
        root.addView(sl);

        LinearLayout lg = UiComponents.card(activity, app.theme);
        lg.addView(UiComponents.heading(activity, app.theme, "Largest Responses"));
        for (HarAnalyzer.AnalyzedEntry ae : r.largest) {
            TextView tv = UiComponents.subtext(activity, app.theme, StorageManager.formatBytes(ae.sizeBytes) + " • [" + ae.status + "] " + ae.url);
            tv.setPadding(0, app.theme.dp(3), 0, app.theme.dp(3));
            lg.addView(tv);
        }
        root.addView(lg);

        // Export buttons
        LinearLayout expRow = new LinearLayout(activity);
        expRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnJson = UiComponents.primaryButton(activity, app.theme, "Export JSON");
        Button btnCsv = UiComponents.secondaryButton(activity, app.theme, "Export CSV");
        btnJson.setOnClickListener(v -> app.runBg(() -> {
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
        btnCsv.setOnClickListener(v -> app.runBg(() -> {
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
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMargins(0, 0, app.theme.dp(6), 0);
        expRow.addView(btnJson, lp1);
        expRow.addView(btnCsv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(expRow);

        sv.addView(root);
        new AlertDialog.Builder(activity)
                .setTitle("HAR Analyzer Report")
                .setView(sv)
                .setNegativeButton("Close", null)
                .show();
    }
}
