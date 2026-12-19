package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.app.AlertDialog;

import com.fs.traceweb.tabs.BrowserTab;

import java.util.List;

public class TabsDialog {
    public interface Actions {
        void onSelectTab(int index);
        void onNewTab(boolean isPrivate);
        void onDuplicateCurrent();
        void onCloseTab(int index);
    }

    public static void show(Activity activity, List<BrowserTab> tabs, int activeIdx, Actions actions) {
        String[] labels = new String[tabs.size()];
        for (int i = 0; i < tabs.size(); i++) {
            BrowserTab t = tabs.get(i);
            String mark = (i == activeIdx ? "● " : "") + (t.isPrivate ? "[Private] " : "");
            labels[i] = mark + (t.title != null && !t.title.isEmpty() ? t.title : "New Tab") + (t.isLoading ? " (" + t.progress + "%)" : "");
        }
        new AlertDialog.Builder(activity)
                .setTitle("Tabs (" + tabs.size() + ")")
                .setItems(labels, (d, idx) -> {
                    new AlertDialog.Builder(activity)
                            .setTitle(tabs.get(idx).title)
                            .setItems(new String[]{"Switch to Tab", "Duplicate Tab", "Close Tab"}, (d2, w) -> {
                                if (w == 0) actions.onSelectTab(idx);
                                else if (w == 1) actions.onDuplicateCurrent();
                                else actions.onCloseTab(idx);
                            }).show();
                })
                .setPositiveButton("+ New Tab", (d, w) -> actions.onNewTab(false))
                .setNeutralButton("+ Private", (d, w) -> actions.onNewTab(true))
                .setNegativeButton("Close", null)
                .show();
    }
}
