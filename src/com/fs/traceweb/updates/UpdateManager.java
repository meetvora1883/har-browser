package com.fs.traceweb.updates;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import com.fs.traceweb.security.SecurityUtils;
import com.fs.traceweb.settings.SettingsManager;
import com.fs.traceweb.storage.StorageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

public class UpdateManager {
    private static final String RELEASES_API = "https://api.github.com/repos/meetvora1883/har-browser/releases";

    public static class ReleaseInfo {
        public final String tagName;
        public final String notes;
        public final String apkUrl;
        public final String apkName;
        public final boolean prerelease;
        public final boolean isNewer;
        public final String currentVersion;

        public ReleaseInfo(String tagName, String notes, String apkUrl, String apkName, boolean prerelease, boolean isNewer, String currentVersion) {
            this.tagName = tagName;
            this.notes = notes;
            this.apkUrl = apkUrl;
            this.apkName = apkName;
            this.prerelease = prerelease;
            this.isNewer = isNewer;
            this.currentVersion = currentVersion;
        }
    }

    public interface DownloadCallback {
        void onProgress(int pct, long doneBytes, long totalBytes);
        void onComplete(File apkFile, String sha256, boolean packageCompatible);
        void onError(String message);
    }

    private final Context context;
    private final StorageManager storage;
    private final SettingsManager settings;

    public UpdateManager(Context context, StorageManager storage, SettingsManager settings) {
        this.context = context;
        this.storage = storage;
        this.settings = settings;
    }

    public String getCurrentVersion() {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionName != null ? pi.versionName : "2.0.0";
        } catch (Exception e) {
            return "2.0.0";
        }
    }

    public int getCurrentVersionCode() {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionCode;
        } catch (Exception e) {
            return 1;
        }
    }

    public ReleaseInfo checkLatest() throws Exception {
        boolean includeBeta = SettingsManager.CHANNEL_BETA.equals(settings.getUpdateChannel());
        HttpURLConnection conn = (HttpURLConnection) new URL(RELEASES_API).openConnection();
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "TraceWebPro-Android");
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(10000);

        if (conn.getResponseCode() != 200) {
            throw new Exception("GitHub API returned HTTP " + conn.getResponseCode());
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        } finally {
            conn.disconnect();
        }

        JSONArray releases = new JSONArray(sb.toString());
        String current = getCurrentVersion();

        for (int i = 0; i < releases.length(); i++) {
            JSONObject rel = releases.optJSONObject(i);
            if (rel == null || rel.optBoolean("draft", false)) continue;
            boolean pre = rel.optBoolean("prerelease", false);
            if (pre && !includeBeta) continue;

            JSONArray assets = rel.optJSONArray("assets");
            String apkUrl = "";
            String apkName = "traceweb.apk";
            if (assets != null) {
                for (int j = 0; j < assets.length(); j++) {
                    JSONObject a = assets.getJSONObject(j);
                    String name = a.optString("name", "");
                    if (name.toLowerCase().endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url", "");
                        apkName = name;
                        break;
                    }
                }
            }
            if (apkUrl.isEmpty()) continue;

            String tag = rel.optString("tag_name", "");
            boolean newer = compareVersions(tag, current) > 0;
            return new ReleaseInfo(tag, rel.optString("body", ""), apkUrl, apkName, pre, newer, current);
        }
        return null;
    }

    public void downloadApk(ReleaseInfo info, DownloadCallback cb) {
        try {
            File outFile = new File(storage.getUpdatesDir(), StorageManager.sanitizeFilename(info.apkName, "traceweb-update.apk"));
            HttpURLConnection conn = (HttpURLConnection) new URL(info.apkUrl).openConnection();
            conn.setInstanceFollowRedirects(true);
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            long total = conn.getContentLengthLong();

            try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(outFile)) {
                byte[] buf = new byte[16384];
                long done = 0;
                int lastPct = -1;
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    done += n;
                    int pct = total > 0 ? (int) ((done * 100L) / total) : 0;
                    if (pct != lastPct) {
                        lastPct = pct;
                        cb.onProgress(pct, done, total);
                    }
                }
            } finally {
                conn.disconnect();
            }

            String sha256 = SecurityUtils.sha256File(outFile);
            boolean compatible = verifyPackageCompatibility(outFile);
            storage.log("INFO", "Updater", "Downloaded " + outFile.getName() + " SHA-256=" + sha256 + " compatible=" + compatible);
            cb.onComplete(outFile, sha256, compatible);
        } catch (Exception e) {
            storage.log("ERROR", "Updater", "Download error: " + e.getMessage());
            cb.onError(e.getMessage());
        }
    }

    private boolean verifyPackageCompatibility(File apkFile) {
        try {
            PackageManager pm = context.getPackageManager();
            PackageInfo archive = pm.getPackageArchiveInfo(apkFile.getAbsolutePath(), 0);
            if (archive == null) return false;
            return context.getPackageName().equals(archive.packageName);
        } catch (Exception e) {
            return false;
        }
    }

    public static int compareVersions(String v1, String v2) {
        String[] a = v1.replaceFirst("^[vV]", "").split("[.-]");
        String[] b = v2.replaceFirst("^[vV]", "").split("[.-]");
        int len = Math.max(a.length, b.length);
        for (int i = 0; i < len; i++) {
            int ai = i < a.length ? parseIntSafe(a[i]) : 0;
            int bi = i < b.length ? parseIntSafe(b[i]) : 0;
            if (ai != bi) return Integer.compare(ai, bi);
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); } catch (Exception e) { return 0; }
    }
}
