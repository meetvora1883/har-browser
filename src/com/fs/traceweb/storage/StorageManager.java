package com.fs.traceweb.storage;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class StorageManager {
    private final File root;
    private final File browserHistoryDir;
    private final File browserBookmarksDir;
    private final File browserSessionsDir;
    private final File recordingsHarDir;
    private final File recordingsExportsDir;
    private final File resourcesRootDir;
    private final File downloadsDir;
    private final File reportsDir;
    private final File backupsDir;
    private final File logsDir;
    private final File updatesDir;
    private final File legacyHarsDir;
    private final File legacyResourcesDir;
    private final File diagnosticLogFile;

    public StorageManager(Context context) {
        File ext = context.getExternalFilesDir(null);
        if (ext == null) ext = context.getFilesDir();

        this.root = new File(ext, "TraceWeb");
        this.browserHistoryDir = ensureDir(new File(root, "browser/history"));
        this.browserBookmarksDir = ensureDir(new File(root, "browser/bookmarks"));
        this.browserSessionsDir = ensureDir(new File(root, "browser/sessions"));
        this.recordingsHarDir = ensureDir(new File(root, "recordings/har"));
        this.recordingsExportsDir = ensureDir(new File(root, "recordings/exports"));
        this.resourcesRootDir = ensureDir(new File(root, "resources"));
        ensureDir(new File(resourcesRootDir, "html"));
        ensureDir(new File(resourcesRootDir, "javascript"));
        ensureDir(new File(resourcesRootDir, "css"));
        ensureDir(new File(resourcesRootDir, "images"));
        ensureDir(new File(resourcesRootDir, "fonts"));
        ensureDir(new File(resourcesRootDir, "media"));
        ensureDir(new File(resourcesRootDir, "other"));
        this.downloadsDir = ensureDir(new File(root, "downloads"));
        this.reportsDir = ensureDir(new File(root, "reports"));
        this.backupsDir = ensureDir(new File(root, "backups"));
        this.logsDir = ensureDir(new File(root, "logs"));
        this.updatesDir = ensureDir(new File(ext, "updates"));

        // Keep references to v1.x folders so existing user files remain visible
        this.legacyHarsDir = new File(ext, "hars");
        this.legacyResourcesDir = new File(ext, "resources");

        this.diagnosticLogFile = new File(logsDir, "traceweb.log");
    }

    private static File ensureDir(File d) {
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public File getRoot() { return root; }
    public File getBrowserHistoryDir() { return browserHistoryDir; }
    public File getBrowserBookmarksDir() { return browserBookmarksDir; }
    public File getBrowserSessionsDir() { return browserSessionsDir; }
    public File getRecordingsHarDir() { return recordingsHarDir; }
    public File getRecordingsExportsDir() { return recordingsExportsDir; }
    public File getResourcesRootDir() { return resourcesRootDir; }
    public File getDownloadsDir() { return downloadsDir; }
    public File getReportsDir() { return reportsDir; }
    public File getBackupsDir() { return backupsDir; }
    public File getLogsDir() { return logsDir; }
    public File getUpdatesDir() { return updatesDir; }
    public File getLegacyHarsDir() { return legacyHarsDir; }
    public File getLegacyResourcesDir() { return legacyResourcesDir; }
    public File getDiagnosticLogFile() { return diagnosticLogFile; }

    public synchronized void log(String level, String tag, String message) {
        try {
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());
            String line = "[" + ts + "] [" + level + "] [" + tag + "] " + message + "\n";
            try (FileWriter fw = new FileWriter(diagnosticLogFile, true)) {
                fw.write(line);
            }
            if (diagnosticLogFile.length() > 2 * 1024 * 1024) {
                File old = new File(logsDir, "traceweb.log.old");
                if (old.exists()) old.delete();
                diagnosticLogFile.renameTo(old);
            }
        } catch (Exception ignored) {
        }
    }

    public long getFolderSize(File dir) {
        if (dir == null || !dir.exists()) return 0;
        long total = 0;
        File[] files = dir.listFiles();
        if (files == null) return 0;
        for (File f : files) {
            if (f.isFile()) total += f.length();
            else if (f.isDirectory()) total += getFolderSize(f);
        }
        return total;
    }

    public long getTotalUsedBytes() {
        return getFolderSize(root) + getFolderSize(legacyHarsDir) + getFolderSize(legacyResourcesDir);
    }

    public static String readText(File file) {
        if (file == null || !file.exists()) return "";
        try (FileInputStream fis = new FileInputStream(file);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = fis.read(buf)) != -1) bos.write(buf, 0, n);
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    public static void writeText(File file, String text) throws Exception {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    public static String formatBytes(long b) {
        if (b < 1024) return b + " B";
        if (b < 1024 * 1024) return String.format(Locale.US, "%.1f KB", b / 1024.0);
        if (b < 1024L * 1024L * 1024L) return String.format(Locale.US, "%.2f MB", b / (1024.0 * 1024.0));
        return String.format(Locale.US, "%.2f GB", b / (1024.0 * 1024.0 * 1024.0));
    }

    public static String sanitizeFilename(String raw, String fallback) {
        String s = raw == null ? "" : raw.trim().replaceAll("[^A-Za-z0-9._-]", "_");
        return s.isEmpty() ? fallback : s;
    }
}
