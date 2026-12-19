package com.fs.traceweb.data;

import com.fs.traceweb.storage.StorageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BrowserDataStore {
    public static class HistoryItem {
        public final String url;
        public final String title;
        public final long timestampMs;
        public final String dateLabel;
        public final String timeLabel;

        public HistoryItem(String url, String title, long timestampMs) {
            this.url = url;
            this.title = title;
            this.timestampMs = timestampMs;
            Date d = new Date(timestampMs);
            this.dateLabel = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d);
            this.timeLabel = new SimpleDateFormat("HH:mm", Locale.US).format(d);
        }
    }

    public static class BookmarkItem {
        public String url;
        public String title;
        public String folder;
        public final String savedAt;

        public BookmarkItem(String url, String title, String folder, String savedAt) {
            this.url = url;
            this.title = title;
            this.folder = (folder == null || folder.trim().isEmpty()) ? "General" : folder.trim();
            this.savedAt = savedAt;
        }
    }

    private final File historyFile;
    private final File bookmarksFile;
    private final File searchesFile;
    private final List<HistoryItem> history = new ArrayList<>();
    private final List<BookmarkItem> bookmarks = new ArrayList<>();
    private final List<String> recentSearches = new ArrayList<>();

    public BrowserDataStore(StorageManager storage) {
        this.historyFile = new File(storage.getBrowserHistoryDir(), "history.json");
        this.bookmarksFile = new File(storage.getBrowserBookmarksDir(), "bookmarks.json");
        this.searchesFile = new File(storage.getBrowserHistoryDir(), "searches.json");
        loadAll();
    }

    private void loadAll() {
        history.clear();
        try {
            String raw = StorageManager.readText(historyFile);
            if (!raw.isEmpty()) {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    history.add(new HistoryItem(
                            o.optString("url", ""),
                            o.optString("title", ""),
                            o.optLong("timestampMs", System.currentTimeMillis())
                    ));
                }
            }
        } catch (Exception ignored) {}

        bookmarks.clear();
        try {
            String raw = StorageManager.readText(bookmarksFile);
            if (!raw.isEmpty()) {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    bookmarks.add(new BookmarkItem(
                            o.optString("url", ""),
                            o.optString("title", ""),
                            o.optString("folder", "General"),
                            o.optString("savedAt", "")
                    ));
                }
            }
        } catch (Exception ignored) {}

        recentSearches.clear();
        try {
            String raw = StorageManager.readText(searchesFile);
            if (!raw.isEmpty()) {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    String s = arr.optString(i, "").trim();
                    if (!s.isEmpty()) recentSearches.add(s);
                }
            }
        } catch (Exception ignored) {}
    }

    public synchronized void addHistory(String url, String title) {
        if (url == null || !url.startsWith("http")) return;
        String t = (title != null && !title.trim().isEmpty()) ? title.trim() : url;
        long now = System.currentTimeMillis();
        if (!history.isEmpty() && url.equals(history.get(0).url)) {
            history.set(0, new HistoryItem(url, t, now));
        } else {
            history.add(0, new HistoryItem(url, t, now));
        }
        if (history.size() > 2000) history.subList(2000, history.size()).clear();
        saveHistory();
    }

    public synchronized List<HistoryItem> getHistory() { return new ArrayList<>(history); }

    public synchronized void removeHistoryItem(HistoryItem target) {
        history.remove(target);
        saveHistory();
    }

    public synchronized void deleteHistorySinceDays(int days) {
        long cutoff = System.currentTimeMillis() - (days * 86400_000L);
        history.removeIf(h -> h.timestampMs >= cutoff);
        saveHistory();
    }

    public synchronized void clearHistory() {
        history.clear();
        saveHistory();
    }

    private void saveHistory() {
        try {
            JSONArray arr = new JSONArray();
            for (HistoryItem h : history) {
                JSONObject o = new JSONObject();
                o.put("url", h.url);
                o.put("title", h.title);
                o.put("timestampMs", h.timestampMs);
                arr.put(o);
            }
            StorageManager.writeText(historyFile, arr.toString());
        } catch (Exception ignored) {}
    }

    public synchronized void addRecentSearch(String q) {
        if (q == null) return;
        String s = q.trim();
        if (s.isEmpty()) return;
        recentSearches.remove(s);
        recentSearches.add(0, s);
        if (recentSearches.size() > 30) recentSearches.subList(30, recentSearches.size()).clear();
        try {
            JSONArray arr = new JSONArray();
            for (String item : recentSearches) arr.put(item);
            StorageManager.writeText(searchesFile, arr.toString());
        } catch (Exception ignored) {}
    }

    public synchronized List<String> getRecentSearches() { return new ArrayList<>(recentSearches); }

    public synchronized boolean isBookmarked(String url) {
        if (url == null) return false;
        for (BookmarkItem b : bookmarks) if (url.equals(b.url)) return true;
        return false;
    }

    public synchronized boolean toggleBookmark(String url, String title, String folder) {
        if (url == null || url.trim().isEmpty()) return false;
        for (int i = 0; i < bookmarks.size(); i++) {
            if (url.equals(bookmarks.get(i).url)) {
                bookmarks.remove(i);
                saveBookmarks();
                return false;
            }
        }
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
        bookmarks.add(0, new BookmarkItem(url, title != null && !title.isEmpty() ? title : url, folder, now));
        saveBookmarks();
        return true;
    }

    public synchronized List<BookmarkItem> getBookmarks() { return new ArrayList<>(bookmarks); }

    public synchronized void updateBookmark(BookmarkItem b, String newTitle, String newFolder) {
        b.title = newTitle;
        b.folder = newFolder == null || newFolder.trim().isEmpty() ? "General" : newFolder.trim();
        saveBookmarks();
    }

    public synchronized void removeBookmark(BookmarkItem b) {
        bookmarks.remove(b);
        saveBookmarks();
    }

    public synchronized String exportBookmarksJson() throws Exception {
        JSONArray arr = new JSONArray();
        for (BookmarkItem b : bookmarks) {
            JSONObject o = new JSONObject();
            o.put("url", b.url);
            o.put("title", b.title);
            o.put("folder", b.folder);
            o.put("savedAt", b.savedAt);
            arr.put(o);
        }
        return arr.toString(2);
    }

    public synchronized int importBookmarksJson(String json) throws Exception {
        JSONArray arr = new JSONArray(json);
        int added = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String u = o.optString("url", "").trim();
            if (u.isEmpty() || isBookmarked(u)) continue;
            bookmarks.add(new BookmarkItem(u, o.optString("title", u), o.optString("folder", "General"), o.optString("savedAt", "")));
            added++;
        }
        if (added > 0) saveBookmarks();
        return added;
    }

    private void saveBookmarks() {
        try {
            StorageManager.writeText(bookmarksFile, exportBookmarksJson());
        } catch (Exception ignored) {}
    }
}
