package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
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
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Downloads (" + items.size() + ")", "Total: " + StorageManager.formatBytes(app.downloads.getTotalDownloadedBytes()));
        dlg.setMaxHeight(activity, 0.80f);

        for (DownloadManagerPro.DownloadItem it : items) {
            LinearLayout card = new LinearLayout(activity);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(UiComponents.pressable(app.theme, app.theme.inputBg(), app.theme.border(), 10));
            card.setPadding(app.theme.dp(12), app.theme.dp(10), app.theme.dp(12), app.theme.dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, app.theme.dp(8));

            String info = it.status + " • " + it.progressPercent() + "% • "
                    + StorageManager.formatBytes(it.downloadedBytes)
                    + (it.totalBytes > 0 ? " / " + StorageManager.formatBytes(it.totalBytes) : "")
                    + (it.speedBps > 0 && "Active".equals(it.status) ? " • " + StorageManager.formatBytes(it.speedBps) + "/s" : "");
            card.addView(UiComponents.heading(activity, app.theme, it.fileName));
            card.addView(UiComponents.subtext(activity, app.theme, it.domain + "\n" + info));
            card.setOnClickListener(v -> showActions(activity, app, it, userAgent, sharer));
            dlg.body.addView(card, lp);
        }
        dlg.show();
    }

    private static void showActions(Activity activity, AppContainer app, DownloadManagerPro.DownloadItem it, String ua, FileSharer sharer) {
        UiComponents.showMenuSheet(activity, app.theme, it.fileName, it.status, new String[]{"Share / Open", "Retry", "Cancel", "Delete"}, idx -> {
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
        });
    }
}
