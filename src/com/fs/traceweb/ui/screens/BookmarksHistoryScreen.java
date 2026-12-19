package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.data.BrowserDataStore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BookmarksHistoryScreen {
    public interface Navigator {
        void openUrl(String url);
    }

    public static void showBookmarks(Activity activity, AppContainer app, Navigator nav) {
        List<BrowserDataStore.BookmarkItem> all = app.dataStore.getBookmarks();
        String[] labels = new String[all.size()];
        for (int i = 0; i < all.size(); i++) {
            BrowserDataStore.BookmarkItem b = all.get(i);
            labels[i] = "[" + b.folder + "] " + b.title + "\n" + b.url;
        }
        AlertDialog.Builder dlg = new AlertDialog.Builder(activity)
                .setTitle("Bookmarks (" + all.size() + ")")
                .setPositiveButton("Export JSON", (d, w) -> {
                    try {
                        String json = app.dataStore.exportBookmarksJson();
                        ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Bookmarks", json));
                        Toast.makeText(activity, "Exported to clipboard!", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(activity, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Import JSON", (d, w) -> promptImportBookmarks(activity, app))
                .setNegativeButton("Close", null);

        if (all.isEmpty()) {
            dlg.setMessage("No bookmarks yet.");
        } else {
            dlg.setItems(labels, (d, idx) -> {
                BrowserDataStore.BookmarkItem b = all.get(idx);
                new AlertDialog.Builder(activity)
                        .setTitle(b.title)
                        .setItems(new String[]{"Open", "Edit Title/Folder", "Delete"}, (d2, w) -> {
                            if (w == 0) nav.openUrl(b.url);
                            else if (w == 1) promptEditBookmark(activity, app, b);
                            else {
                                app.dataStore.removeBookmark(b);
                                Toast.makeText(activity, "Bookmark deleted", Toast.LENGTH_SHORT).show();
                            }
                        }).show();
            });
        }
        dlg.show();
    }

    private static void promptEditBookmark(Activity activity, AppContainer app, BrowserDataStore.BookmarkItem b) {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(app.theme.dp(14), app.theme.dp(8), app.theme.dp(14), app.theme.dp(4));
        EditText etT = new EditText(activity);
        etT.setText(b.title);
        EditText etF = new EditText(activity);
        etF.setText(b.folder);
        box.addView(etT);
        box.addView(etF);
        new AlertDialog.Builder(activity)
                .setTitle("Edit Bookmark")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    app.dataStore.updateBookmark(b, etT.getText().toString(), etF.getText().toString());
                    Toast.makeText(activity, "Updated", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static void promptImportBookmarks(Activity activity, AppContainer app) {
        EditText et = new EditText(activity);
        et.setHint("Paste exported bookmarks JSON array...");
        new AlertDialog.Builder(activity)
                .setTitle("Import Bookmarks")
                .setView(et)
                .setPositiveButton("Import", (d, w) -> {
                    try {
                        int n = app.dataStore.importBookmarksJson(et.getText().toString());
                        Toast.makeText(activity, "Imported " + n + " bookmark(s)", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(activity, "Invalid JSON: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static void showHistory(Activity activity, AppContainer app, Navigator nav) {
        List<BrowserDataStore.HistoryItem> all = app.dataStore.getHistory();
        if (all.isEmpty()) {
            Toast.makeText(activity, "No browsing history yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(app.theme.dp(12), app.theme.dp(8), app.theme.dp(12), app.theme.dp(8));

        EditText search = new EditText(activity);
        search.setHint("Search history...");
        search.setSingleLine(true);

        ListView lv = new ListView(activity);
        List<BrowserDataStore.HistoryItem> filtered = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1, labels);
        lv.setAdapter(adapter);

        Runnable refresh = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.US);
            filtered.clear();
            labels.clear();
            String lastDate = "";
            for (BrowserDataStore.HistoryItem h : all) {
                String hay = (h.title + " " + h.url + " " + h.dateLabel).toLowerCase(Locale.US);
                if (!q.isEmpty() && !hay.contains(q)) continue;
                String prefix = !h.dateLabel.equals(lastDate) ? "[" + h.dateLabel + "] " : "";
                lastDate = h.dateLabel;
                filtered.add(h);
                labels.add(prefix + h.title + " (" + h.timeLabel + ")\n" + h.url);
            }
            adapter.notifyDataSetChanged();
        };
        refresh.run();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        lv.setOnItemClickListener((p, v, pos, id) -> nav.openUrl(filtered.get(pos).url));
        lv.setOnItemLongClickListener((p, v, pos, id) -> {
            app.dataStore.removeHistoryItem(filtered.get(pos));
            all.remove(filtered.get(pos));
            refresh.run();
            Toast.makeText(activity, "Removed entry", Toast.LENGTH_SHORT).show();
            return true;
        });

        box.addView(search);
        box.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(340)));

        new AlertDialog.Builder(activity)
                .setTitle("History (" + all.size() + ")")
                .setView(box)
                .setPositiveButton("Delete...", (d, w) -> showSelectiveDeleteHistory(activity, app))
                .setNegativeButton("Close", null)
                .show();
    }

    private static void showSelectiveDeleteHistory(Activity activity, AppContainer app) {
        new AlertDialog.Builder(activity)
                .setTitle("Delete History")
                .setItems(new String[]{"Delete Today", "Delete Last 7 Days", "Delete All History"}, (d, idx) -> {
                    if (idx == 0) app.dataStore.deleteHistorySinceDays(1);
                    else if (idx == 1) app.dataStore.deleteHistorySinceDays(7);
                    else app.dataStore.clearHistory();
                    Toast.makeText(activity, "History updated.", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
