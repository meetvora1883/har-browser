package com.fs.traceweb.ui.screens;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.fs.traceweb.app.AppContainer;
import com.fs.traceweb.data.BrowserDataStore;
import com.fs.traceweb.ui.components.UiComponents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BookmarksHistoryScreen {
    public interface Navigator {
        void openUrl(String url);
    }

    public static void showBookmarks(Activity activity, AppContainer app, Navigator nav) {
        List<BrowserDataStore.BookmarkItem> all = app.dataStore.getBookmarks();
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(
                activity, app.theme, "Bookmarks (" + all.size() + ")", "Organized by folders");
        dlg.setMaxHeight(activity, 0.80f);

        if (all.isEmpty()) {
            dlg.setMessage(activity, "No bookmarks yet.");
        } else {
            for (BrowserDataStore.BookmarkItem b : all) {
                TextView row = new TextView(activity);
                row.setText("[" + b.folder + "] " + b.title + "\n" + b.url);
                row.setTextColor(app.theme.textPrimary());
                row.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(12));
                row.setBackground(UiComponents.pressable(app.theme, app.theme.inputBg(), app.theme.border(), 10));
                row.setPadding(app.theme.dp(12), app.theme.dp(10), app.theme.dp(12), app.theme.dp(10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.setMargins(0, 0, 0, app.theme.dp(7));
                row.setOnClickListener(v -> UiComponents.showMenuSheet(activity, app.theme, b.title, b.folder, new String[]{"Open", "Edit Title/Folder", "Delete"}, w -> {
                    if (w == 0) { dlg.dismiss(); nav.openUrl(b.url); }
                    else if (w == 1) promptEditBookmark(activity, app, b);
                    else { app.dataStore.removeBookmark(b); dlg.dismiss(); Toast.makeText(activity, "Deleted", Toast.LENGTH_SHORT).show(); }
                }));
                dlg.body.addView(row, lp);
            }
        }

        dlg.addSecondaryButton(activity, "Import", v -> promptImportBookmarks(activity, app));
        dlg.addPrimaryButton(activity, "Export JSON", v -> {
            try {
                String json = app.dataStore.exportBookmarksJson();
                ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Bookmarks", json));
                Toast.makeText(activity, "Exported to clipboard!", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(activity, "Export failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        dlg.show();
    }

    private static void promptEditBookmark(Activity activity, AppContainer app, BrowserDataStore.BookmarkItem b) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(activity, app.theme, "Edit Bookmark", null);
        EditText etT = UiComponents.styledInput(activity, app.theme, "Title", b.title);
        EditText etF = UiComponents.styledInput(activity, app.theme, "Folder", b.folder);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, app.theme.dp(8));
        dlg.body.addView(etT, lp);
        dlg.body.addView(etF);
        dlg.addSecondaryButton(activity, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(activity, "Save", v -> {
            app.dataStore.updateBookmark(b, etT.getText().toString(), etF.getText().toString());
            dlg.dismiss();
            Toast.makeText(activity, "Updated", Toast.LENGTH_SHORT).show();
        });
        dlg.show();
    }

    private static void promptImportBookmarks(Activity activity, AppContainer app) {
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(activity, app.theme, "Import Bookmarks", "Paste JSON array");
        EditText et = UiComponents.styledInput(activity, app.theme, "[{\"url\":\"...\"}]", "");
        et.setSingleLine(false);
        dlg.body.addView(et);
        dlg.addSecondaryButton(activity, "Cancel", v -> dlg.dismiss());
        dlg.addPrimaryButton(activity, "Import", v -> {
            try {
                int n = app.dataStore.importBookmarksJson(et.getText().toString());
                dlg.dismiss();
                Toast.makeText(activity, "Imported " + n + " bookmark(s)", Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(activity, "Invalid JSON: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        dlg.show();
    }

    public static void showHistory(Activity activity, AppContainer app, Navigator nav) {
        List<BrowserDataStore.HistoryItem> all = app.dataStore.getHistory();
        if (all.isEmpty()) {
            Toast.makeText(activity, "No browsing history yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        UiComponents.CustomDialog dlg = new UiComponents.CustomDialog(activity, app.theme, "History (" + all.size() + ")", "Long-press an item to remove");
        dlg.setMaxHeight(activity, 0.84f);

        EditText search = UiComponents.styledInput(activity, app.theme, "Search history...", "");
        dlg.body.addView(search);

        ListView lv = new ListView(activity);
        lv.setDivider(null);
        lv.setDividerHeight(app.theme.dp(6));
        List<BrowserDataStore.HistoryItem> filtered = new ArrayList<>();
        BaseAdapter adapter = new BaseAdapter() {
            @Override public int getCount() { return filtered.size(); }
            @Override public Object getItem(int i) { return filtered.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public android.view.View getView(int pos, android.view.View cv, ViewGroup parent) {
                TextView tv = cv instanceof TextView ? (TextView) cv : new TextView(activity);
                tv.setBackground(UiComponents.pressable(app.theme, app.theme.inputBg(), app.theme.border(), 10));
                tv.setPadding(app.theme.dp(10), app.theme.dp(8), app.theme.dp(10), app.theme.dp(8));
                tv.setTextColor(app.theme.textPrimary());
                tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, app.theme.sp(12));
                BrowserDataStore.HistoryItem h = filtered.get(pos);
                tv.setText("[" + h.dateLabel + " " + h.timeLabel + "] " + h.title + "\n" + h.url);
                return tv;
            }
        };
        lv.setAdapter(adapter);

        Runnable refresh = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.US);
            filtered.clear();
            for (BrowserDataStore.HistoryItem h : all) {
                String hay = (h.title + " " + h.url + " " + h.dateLabel).toLowerCase(Locale.US);
                if (q.isEmpty() || hay.contains(q)) filtered.add(h);
            }
            adapter.notifyDataSetChanged();
        };
        refresh.run();
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { refresh.run(); }
            @Override public void afterTextChanged(Editable s) {}
        });

        lv.setOnItemClickListener((p, v, pos, id) -> { dlg.dismiss(); nav.openUrl(filtered.get(pos).url); });
        lv.setOnItemLongClickListener((p, v, pos, id) -> {
            app.dataStore.removeHistoryItem(filtered.get(pos));
            all.remove(filtered.get(pos));
            refresh.run();
            Toast.makeText(activity, "Removed entry", Toast.LENGTH_SHORT).show();
            return true;
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, app.theme.dpRaw(360));
        lp.setMargins(0, app.theme.dp(8), 0, 0);
        dlg.body.addView(lv, lp);
        dlg.addDangerButton(activity, "Delete...", v -> UiComponents.showMenuSheet(activity, app.theme, "Delete History", null,
                new String[]{"Delete Today", "Delete Last 7 Days", "Delete All History"}, idx -> {
                    if (idx == 0) app.dataStore.deleteHistorySinceDays(1);
                    else if (idx == 1) app.dataStore.deleteHistorySinceDays(7);
                    else app.dataStore.clearHistory();
                    dlg.dismiss();
                    Toast.makeText(activity, "History updated.", Toast.LENGTH_SHORT).show();
                }));
        dlg.show();
    }
}
