package com.fs.traceweb.downloads;

import android.webkit.CookieManager;

import com.fs.traceweb.security.SecurityUtils;
import com.fs.traceweb.storage.StorageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

public class DownloadManagerPro {
    public static class DownloadItem {
        public final String id;
        public final String url;
        public final String fileName;
        public final String domain;
        public File file;
        public long downloadedBytes;
        public long totalBytes;
        public long speedBps;
        public String status; // "Active", "Completed", "Failed", "Cancelled"
        public String error;
        public final AtomicBoolean cancelled = new AtomicBoolean(false);

        public DownloadItem(String id, String url, String fileName, File file) {
            this.id = id;
            this.url = url;
            this.fileName = fileName;
            this.domain = SecurityUtils.extractDomain(url);
            this.file = file;
            this.status = "Active";
        }

        public int progressPercent() {
            return totalBytes > 0 ? (int) Math.min(100, (downloadedBytes * 100L) / totalBytes) : 0;
        }
    }

    public interface Listener {
        void onUpdated();
    }

    private final StorageManager storage;
    private final ExecutorService executor;
    private final File historyFile;
    private final List<DownloadItem> items = new ArrayList<>();
    private Listener listener;

    public DownloadManagerPro(StorageManager storage, ExecutorService executor) {
        this.storage = storage;
        this.executor = executor;
        this.historyFile = new File(storage.getDownloadsDir(), "downloads.json");
        loadHistory();
    }

    public void setListener(Listener l) { this.listener = l; }

    public synchronized List<DownloadItem> getItems() {
        return new ArrayList<>(items);
    }

    public synchronized long getTotalDownloadedBytes() {
        long tot = 0;
        for (DownloadItem it : items) tot += it.downloadedBytes;
        return tot;
    }

    public DownloadItem startDownload(String url, String suggestedName, String userAgent) {
        if (!SecurityUtils.isHttpUrl(url)) return null;
        String baseName = StorageManager.sanitizeFilename(suggestedName, "download_" + System.currentTimeMillis());
        File target = new File(storage.getDownloadsDir(), baseName);
        int i = 1;
        while (target.exists()) {
            int dot = baseName.lastIndexOf('.');
            String name = dot > 0
                    ? baseName.substring(0, dot) + "_" + i + baseName.substring(dot)
                    : baseName + "_" + i;
            target = new File(storage.getDownloadsDir(), name);
            i++;
        }

        DownloadItem item = new DownloadItem(String.valueOf(System.currentTimeMillis()), url, target.getName(), target);
        synchronized (this) {
            items.add(0, item);
        }
        notifyListener();
        runDownload(item, userAgent);
        return item;
    }

    public void retryDownload(DownloadItem item, String userAgent) {
        if (item == null) return;
        item.cancelled.set(false);
        item.status = "Active";
        item.error = null;
        item.downloadedBytes = 0;
        item.speedBps = 0;
        notifyListener();
        runDownload(item, userAgent);
    }

    public void cancelDownload(DownloadItem item) {
        if (item == null) return;
        item.cancelled.set(true);
        item.status = "Cancelled";
        notifyListener();
        saveHistory();
    }

    public synchronized void removeItem(DownloadItem item) {
        if (item == null) return;
        item.cancelled.set(true);
        if (item.file != null && item.file.exists()) item.file.delete();
        items.remove(item);
        saveHistory();
        notifyListener();
    }

    private void runDownload(DownloadItem item, String userAgent) {
        executor.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(item.url).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(12000);
                conn.setReadTimeout(30000);
                if (userAgent != null && !userAgent.isEmpty()) conn.setRequestProperty("User-Agent", userAgent);
                String cookie = CookieManager.getInstance().getCookie(item.url);
                if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);

                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    throw new Exception("HTTP " + code);
                }
                item.totalBytes = conn.getContentLengthLong();
                long tStart = System.currentTimeMillis();
                long lastNotify = 0;

                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(item.file)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        if (item.cancelled.get()) {
                            item.status = "Cancelled";
                            break;
                        }
                        out.write(buf, 0, n);
                        item.downloadedBytes += n;
                        long elapsed = Math.max(1, System.currentTimeMillis() - tStart);
                        item.speedBps = (item.downloadedBytes * 1000L) / elapsed;
                        if (System.currentTimeMillis() - lastNotify > 250) {
                            lastNotify = System.currentTimeMillis();
                            notifyListener();
                        }
                    }
                }
                if (!item.cancelled.get()) {
                    item.status = "Completed";
                    if (item.totalBytes <= 0) item.totalBytes = item.downloadedBytes;
                }
                storage.log("INFO", "Downloads", item.status + ": " + item.fileName);
            } catch (Exception e) {
                item.status = "Failed";
                item.error = e.getMessage();
                storage.log("ERROR", "Downloads", "Failed " + item.fileName + ": " + e.getMessage());
            } finally {
                if (conn != null) conn.disconnect();
                saveHistory();
                notifyListener();
            }
        });
    }

    private void notifyListener() {
        if (listener != null) listener.onUpdated();
    }

    private void loadHistory() {
        try {
            String raw = StorageManager.readText(historyFile);
            if (raw.isEmpty()) return;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                File f = new File(storage.getDownloadsDir(), o.optString("fileName", ""));
                DownloadItem it = new DownloadItem(
                        o.optString("id", ""),
                        o.optString("url", ""),
                        o.optString("fileName", ""),
                        f
                );
                it.downloadedBytes = o.optLong("downloadedBytes", 0);
                it.totalBytes = o.optLong("totalBytes", 0);
                it.status = o.optString("status", "Completed");
                it.error = o.optString("error", null);
                items.add(it);
            }
        } catch (Exception ignored) {}
    }

    private synchronized void saveHistory() {
        try {
            JSONArray arr = new JSONArray();
            for (DownloadItem it : items) {
                JSONObject o = new JSONObject();
                o.put("id", it.id);
                o.put("url", it.url);
                o.put("fileName", it.fileName);
                o.put("downloadedBytes", it.downloadedBytes);
                o.put("totalBytes", it.totalBytes);
                o.put("status", it.status);
                if (it.error != null) o.put("error", it.error);
                arr.put(o);
            }
            StorageManager.writeText(historyFile, arr.toString());
        } catch (Exception ignored) {}
    }
}
