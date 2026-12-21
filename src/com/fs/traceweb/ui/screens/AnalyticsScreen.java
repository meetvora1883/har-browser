package com.fs.traceweb.ui.screens;

import android.app.Activity;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.data.AnalyticsStore;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.ui.components.UiComponents;

public class AnalyticsScreen {
    public static void show(Activity activity, AppContainer app) {
        String[] labels = {"Today", "Last 7 Days", "Last 30 Days", "All Time"};
        int[] days = {1, 7, 30, 0};
        UiComponents.showMenuSheet(activity, app.theme, "Analytics Range", "Local real usage data", labels,
                idx -> showRange(activity, app, labels[idx], days[idx]));
    }

    private static void showRange(Activity activity, AppContainer app, String label, int daysBack) {
        AnalyticsStore.Summary s = app.analytics.getSummary(daysBack);
        long avg = s.requests > 0 ? s.totalDurationMs / s.requests : 0;

        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(activity, app.theme, "Analytics", label);
        dlg.setMaxHeight(activity, 0.85f);

        dlg.body.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Requests", String.valueOf(s.requests), app.theme.accent()),
                UiComponents.statTile(activity, app.theme, "Data Captured", StorageManager.formatBytes(s.bytes), app.theme.secondaryAccent())));
        dlg.body.addView(UiComponents.statRow(activity, app.theme,
                UiComponents.statTile(activity, app.theme, "Avg Response", avg + " ms", app.theme.warning()),
                UiComponents.statTile(activity, app.theme, "Failed", String.valueOf(s.failed), app.theme.error())));

        dlg.body.addView(UiComponents.heading(activity, app.theme, "Most Visited Domains"));
        dlg.body.addView(new UiComponents.BarChartView(activity, app.theme, s.domains, app.theme.accent()));

        dlg.body.addView(UiComponents.heading(activity, app.theme, "HTTP Statuses"));
        dlg.body.addView(new UiComponents.BarChartView(activity, app.theme, s.statuses, app.theme.success()));

        dlg.body.addView(UiComponents.heading(activity, app.theme, "Resource Categories"));
        dlg.body.addView(new UiComponents.BarChartView(activity, app.theme, s.categories, app.theme.secondaryAccent()));

        dlg.addPrimaryButton(activity, "Done", v -> dlg.dismiss());
        dlg.show();
    }
}
