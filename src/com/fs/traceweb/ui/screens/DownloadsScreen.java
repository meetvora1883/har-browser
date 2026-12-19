package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.downloads.DownloadManagerPro;
import com.fs.traceweb.storage.StorageManager;
import com.fs.traceweb.ui.components.UiComponents;

import java.io.File;
import java.util.List;

public class DownloadsScreen {
    public interface FileSharer {
        void shareFile(File f, String mime);
    }

    public static void show(Activity activity, AppContainer app, String userAgent, FileSharer sharer) {
        List<DownloadManagerPro.DownloadItem> items = app.downloads.getItems();
        if (items.isEmpty()) {
            Toast.makeText(activity, "No downloads yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        ScrollView sv = new ScrollView(activity);
        sv.setBackgroundColor(app.theme.bg());
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(app.theme.dp(12), app.theme.dp(12), app.theme.dp(12), app.theme.dp(12));

        for (DownloadManagerPro.DownloadItem it : items) {
            LinearLayout card = UiComponents.card(activity, app.theme);
            TextView title = UiComponents.heading(activity, app.theme, it.fileName);
            String info = it.status + " • " + it.progressPercent() + "% • "
                    + StorageManager.formatBytes(it.downloadedBytes)
                    + (it.totalBytes > 0 ? " / " + StorageManager.formatBytes(it.totalBytes) : "")
                    + (it.speedBps > 0 && "Active".equals(it.status) ? " • " + StorageManager.formatBytes(it.speedBps) + "/s" : "");
            card.addView(title);
            card.addView(UiComponents.subtext(activity, app.theme, it.domain + "\n" + info));
            card.setOnClickListener(v -> showActions(activity, app, it, userAgent, sharer));
            root.addView(card);
        }
        sv.addView(root);
        new AlertDialog.Builder(activity)
                .setTitle("Downloads (" + items.size() + ")")
                .setView(sv)
                .setNegativeButton("Close", null)
                .show();
    }

    private static void showActions(Activity activity, AppContainer app, DownloadManagerPro.DownloadItem it, String ua, FileSharer sharer) {
        String[] acts = {"Share / Open", "Retry", "Cancel", "Delete"};
        new AlertDialog.Builder(activity)
                .setTitle(it.fileName)
                .setItems(acts, (d, idx) -> {
                    if (idx == 0) {
                        if (it.file != null && it.file.exists()) sharer.shareFile(it.file, "*/*");
                        else Toast.makeText(activity, "File not available yet.", Toast.LENGTH_SHORT).show();
                    } else if (idx == 1) {
                        app.downloads.retryDownload(it, ua);
                        Toast.makeText(activity, "Retrying " + it.fileName, Toast.LENGTH_SHORT).show();
                    } else if (idx == 2) {
                        app.downloads.cancelDownload(it);
                        Toast.makeText(activity, "Cancelled", Toast.LENGTH_SHORT).show();
                    } else if (idx == 3) {
                        app.downloads.removeItem(it);
                        Toast.makeText(activity, "Deleted", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }
}
