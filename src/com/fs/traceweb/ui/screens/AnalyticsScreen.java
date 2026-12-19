package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.data.AnalyticsStore;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.ui.components.UiComponents;

public class AnalyticsScreen {
    public static void show(Activity activity, AppContainer app) {
        String[] labels = {"Today", "Last 7 Days", "Last 30 Days", "All Time"};
        int[] days = {1, 7, 30, 0};

        new AlertDialog.Builder(activity)
                .setTitle("Analytics Range")
                .setItems(labels, (d, idx) -> showRange(activity, app, labels[idx], days[idx]))
                .setNegativeButton("Close", null)
                .show();
    }

    private static void showRange(Activity activity, AppContainer app, String label, int daysBack) {
        AnalyticsStore.Summary s = app.analytics.getSummary(daysBack);
        long avg = s.requests > 0 ? s.totalDurationMs / s.requests : 0;

        ScrollView sv = new ScrollView(activity);
        sv.setBackgroundColor(app.theme.bg());
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(app.theme.dp(12), app.theme.dp(12), app.theme.dp(12), app.theme.dp(12));

        LinearLayout kpi = UiComponents.card(activity, app.theme);
        kpi.addView(UiComponents.heading(activity, app.theme, "Analytics (" + label + ")"));
        kpi.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Requests", String.valueOf(s.requests), app.theme.accent()),
                UiComponents.statTile(activity, app.theme, "Data Captured", StorageManager.formatBytes(s.bytes), app.theme.secondaryAccent())));
        kpi.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Avg Response", avg + " ms", app.theme.warning()),
                UiComponents.statTile(activity, app.theme, "Failed", String.valueOf(s.failed), app.theme.error())));
        root.addView(kpi);

        LinearLayout c1 = UiComponents.card(activity, app.theme);
        c1.addView(UiComponents.heading(activity, app.theme, "Most Visited Domains"));
        c1.addView(new UiComponents.BarChartView(activity, app.theme, s.domains, app.theme.accent()));
        root.addView(c1);

        LinearLayout c2 = UiComponents.card(activity, app.theme);
        c2.addView(UiComponents.heading(activity, app.theme, "HTTP Statuses"));
        c2.addView(new UiComponents.BarChartView(activity, app.theme, s.statuses, app.theme.success()));
        root.addView(c2);

        LinearLayout c3 = UiComponents.card(activity, app.theme);
        c3.addView(UiComponents.heading(activity, app.theme, "Resource Categories"));
        c3.addView(new UiComponents.BarChartView(activity, app.theme, s.categories, app.theme.secondaryAccent()));
        root.addView(c3);

        sv.addView(root);
        new AlertDialog.Builder(activity)
                .setTitle("Analytics — " + label)
                .setView(sv)
                .setNegativeButton("Close", null)
                .show();
    }
}
