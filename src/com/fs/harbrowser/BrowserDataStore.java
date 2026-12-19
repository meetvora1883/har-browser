package com.fs.harbrowser;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class BrowserDataStore {
    public static class HistoryItem {
        public final String url;
        public final String title;
        public final String visitedAt;

        public HistoryItem(String url, String title, String visitedAt) {
            this.url = url;
            this.title = title;
            this.visitedAt = visitedAt;
        }
    }

    public static class BookmarkItem {
        public final String url;
        public final String title;
        public final String savedAt;

        public BookmarkItem(String url, String title, String savedAt) {
            this.url = url;
            this.title = title;
            this.savedAt = savedAt;
        }
    }

    private final File dbDir;
    private final File historyFile;
    private final File bookmarksFile;
    private final List<HistoryItem> history = new ArrayList<>();
    private final List<BookmarkItem> bookmarks = new ArrayList<>();

    public BrowserDataStore(Context context) {
        this.dbDir = new File(context.getFilesDir(), "database");
        if (!dbDir.exists()) dbDir.mkdirs();
        this.historyFile = new File(dbDir, "history.json");
        this.bookmarksFile = new File(dbDir, "bookmarks.json");
        loadHistory();
        loadBookmarks();
    }

    private void loadHistory() {
        history.clear();
        try {
            if (!historyFile.exists()) return;
            JSONArray arr = new JSONArray(readText(historyFile));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                history.add(new HistoryItem(
                        o.optString("url", ""),
                        o.optString("title", ""),
                        o.optString("visitedAt", "")
                ));
            }
        } catch (Exception ignored) {
        }
    }

    private void saveHistory() {
        try {
            JSONArray arr = new JSONArray();
            for (HistoryItem h : history) {
                JSONObject o = new JSONObject();
                o.put("url", h.url);
                o.put("title", h.title);
                o.put("visitedAt", h.visitedAt);
                arr.put(o);
            }
            writeText(historyFile, arr.toString());
        } catch (Exception ignored) {
        }
    }

    public synchronized void addHistory(String url, String title) {
        if (url == null || url.trim().isEmpty()) return;
        String cleanUrl = url.trim();
        if (cleanUrl.startsWith("about:")) return;
        String cleanTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : cleanUrl;
        if (!history.isEmpty() && cleanUrl.equals(history.get(0).url)) {
            history.set(0, new HistoryItem(cleanUrl, cleanTitle, nowStr()));
            saveHistory();
            return;
        }
        history.add(0, new HistoryItem(cleanUrl, cleanTitle, nowStr()));
        if (history.size() > 1000) {
            history.subList(1000, history.size()).clear();
        }
        saveHistory();
    }

    public synchronized List<HistoryItem> getHistory() {
        return new ArrayList<>(history);
    }

    public synchronized void removeHistoryAt(int index) {
        if (index >= 0 && index < history.size()) {
            history.remove(index);
            saveHistory();
        }
    }

    public synchronized void clearHistory() {
        history.clear();
        saveHistory();
    }

    private void loadBookmarks() {
        bookmarks.clear();
        try {
            if (!bookmarksFile.exists()) return;
            JSONArray arr = new JSONArray(readText(bookmarksFile));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                bookmarks.add(new BookmarkItem(
                        o.optString("url", ""),
                        o.optString("title", ""),
                        o.optString("savedAt", "")
                ));
            }
        } catch (Exception ignored) {
        }
    }

    private void saveBookmarks() {
        try {
            JSONArray arr = new JSONArray();
            for (BookmarkItem b : bookmarks) {
                JSONObject o = new JSONObject();
                o.put("url", b.url);
                o.put("title", b.title);
                o.put("savedAt", b.savedAt);
                arr.put(o);
            }
            writeText(bookmarksFile, arr.toString());
        } catch (Exception ignored) {
        }
    }

    public synchronized boolean toggleBookmark(String url, String title) {
        if (url == null || url.trim().isEmpty()) return false;
        String cleanUrl = url.trim();
        for (int i = 0; i < bookmarks.size(); i++) {
            if (cleanUrl.equals(bookmarks.get(i).url)) {
                bookmarks.remove(i);
                saveBookmarks();
                return false;
            }
        }
        String cleanTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : cleanUrl;
        bookmarks.add(0, new BookmarkItem(cleanUrl, cleanTitle, nowStr()));
        saveBookmarks();
        return true;
    }

    public synchronized List<BookmarkItem> getBookmarks() {
        return new ArrayList<>(bookmarks);
    }

    public synchronized void removeBookmarkAt(int index) {
        if (index >= 0 && index < bookmarks.size()) {
            bookmarks.remove(index);
            saveBookmarks();
        }
    }

    private static String nowStr() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
    }

    private static String readText(File f) throws Exception {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) != -1) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        }
    }

    private static void writeText(File f, String text) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
}
