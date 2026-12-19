package com.fs.traceweb.resources;

import android.webkit.CookieManager;

import com.fs.traceweb.storage.StorageManager;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ResourceManager {
    public static final String CAT_HTML = "HTML";
    public static final String CAT_JS = "JavaScript";
    public static final String CAT_CSS = "CSS";
    public static final String CAT_IMG = "Images";
    public static final String CAT_FONT = "Fonts";
    public static final String CAT_AUDIO = "Audio";
    public static final String CAT_VIDEO = "Video";
    public static final String CAT_OTHER = "Other";

    public static final String[] ALL_CATS = {CAT_HTML, CAT_JS, CAT_CSS, CAT_IMG, CAT_FONT, CAT_AUDIO, CAT_VIDEO, CAT_OTHER};

    public interface ProgressListener {
        void onProgress(int pct, int done, int total, long bytesSaved, String currentFile);
    }

    public static class SaveResult {
        public final File zipFile;
        public final int savedCount;
        public final int failedCount;
        public final long totalBytes;
        public final boolean cancelled;

        public SaveResult(File zipFile, int savedCount, int failedCount, long totalBytes, boolean cancelled) {
            this.zipFile = zipFile;
            this.savedCount = savedCount;
            this.failedCount = failedCount;
            this.totalBytes = totalBytes;
            this.cancelled = cancelled;
        }
    }

    private final StorageManager storage;
    private final AtomicBoolean cancelFlag = new AtomicBoolean(false);

    public ResourceManager(StorageManager storage) {
        this.storage = storage;
    }

    public void cancelCurrent() {
        cancelFlag.set(true);
    }

    public static String categorizeUrl(String url) {
        if (url == null) return CAT_OTHER;
        String clean = stripQueryAndHash(url).toLowerCase(Locale.US);
        if (clean.endsWith(".js") || clean.endsWith(".mjs") || clean.endsWith(".cjs")) return CAT_JS;
        if (clean.endsWith(".css")) return CAT_CSS;
        if (clean.endsWith(".png") || clean.endsWith(".jpg") || clean.endsWith(".jpeg")
                || clean.endsWith(".gif") || clean.endsWith(".webp") || clean.endsWith(".svg")
                || clean.endsWith(".ico") || clean.endsWith(".avif") || clean.endsWith(".bmp")) return CAT_IMG;
        if (clean.endsWith(".woff") || clean.endsWith(".woff2") || clean.endsWith(".ttf")
                || clean.endsWith(".otf") || clean.endsWith(".eot")) return CAT_FONT;
        if (clean.endsWith(".mp3") || clean.endsWith(".wav") || clean.endsWith(".ogg") || clean.endsWith(".m4a")) return CAT_AUDIO;
        if (clean.endsWith(".mp4") || clean.endsWith(".webm") || clean.endsWith(".m3u8") || clean.endsWith(".mov")) return CAT_VIDEO;
        if (clean.endsWith(".html") || clean.endsWith(".htm") || clean.endsWith("/")) return CAT_HTML;
        return CAT_OTHER;
    }

    public static Map<String, Integer> countByCategory(List<String> urls) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String c : ALL_CATS) counts.put(c, 0);
        for (String u : urls) {
            String cat = categorizeUrl(u);
            counts.put(cat, counts.get(cat) + 1);
        }
        return counts;
    }

    public SaveResult saveToZip(
            String archiveName,
            String pageUrl,
            String pageHtml,
            boolean includeHtml,
            List<String> resourceUrls,
            Set<String> allowedCats,
            String userAgent,
            ProgressListener listener
    ) throws Exception {
        cancelFlag.set(false);
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String clean = StorageManager.sanitizeFilename(archiveName, "resources_" + ts + ".zip");
        if (!clean.toLowerCase(Locale.US).endsWith(".zip")) clean += ".zip";

        File outZip = new File(storage.getRecordingsExportsDir(), clean);
        List<String> targets = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String u : resourceUrls) {
            if (u == null) continue;
            String t = u.trim();
            if (!t.startsWith("http://") && !t.startsWith("https://")) continue;
            if (!seen.add(t)) continue;
            if (allowedCats.contains(categorizeUrl(t))) targets.add(t);
        }

        int totalItems = targets.size() + (includeHtml && pageHtml != null && !pageHtml.isEmpty() ? 1 : 0);
        int done = 0, saved = 0, failed = 0;
        long totalBytes = 0;
        Set<String> usedPaths = new HashSet<>();
        CookieManager cm = CookieManager.getInstance();
        StringBuilder manifest = new StringBuilder();
        manifest.append("TraceWeb Pro Resource Manager v2.0.0\n");
        manifest.append("Page: ").append(pageUrl != null ? pageUrl : "").append("\n");
        manifest.append("Saved At: ").append(new Date().toString()).append("\n");
        manifest.append("Note: Dynamic or auth-restricted resources that failed are listed below.\n\n");

        boolean cancelled = false;
        try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(outZip), 65536))) {
            zos.setLevel(5);

            if (includeHtml && pageHtml != null && !pageHtml.isEmpty()) {
                String p = makeUnique(urlToZipPath(pageUrl, "index.html"), usedPaths);
                byte[] bytes = pageHtml.getBytes(StandardCharsets.UTF_8);
                zos.putNextEntry(new ZipEntry(p));
                zos.write(bytes);
                zos.closeEntry();
                totalBytes += bytes.length;
                saved++;
                done++;
                manifest.append("[OK] ").append(p).append(" <- ").append(pageUrl).append(" (").append(bytes.length).append(" B)\n");
                if (listener != null && totalItems > 0) listener.onProgress((done * 100) / totalItems, done, totalItems, totalBytes, p);
            }

            byte[] buf = new byte[16384];
            for (String url : targets) {
                if (cancelFlag.get()) {
                    cancelled = true;
                    break;
                }
                String entryPath = makeUnique(urlToZipPath(url, "resource"), usedPaths);
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(url).openConnection();
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(15000);
                    if (userAgent != null && !userAgent.isEmpty()) conn.setRequestProperty("User-Agent", userAgent);
                    String cookie = cm.getCookie(url);
                    if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
                    if (pageUrl != null && !pageUrl.isEmpty()) conn.setRequestProperty("Referer", pageUrl);

                    int code = conn.getResponseCode();
                    if (code >= 200 && code < 300) {
                        long itemBytes = 0;
                        zos.putNextEntry(new ZipEntry(entryPath));
                        try (InputStream in = conn.getInputStream()) {
                            int n;
                            while ((n = in.read(buf)) != -1) {
                                if (cancelFlag.get()) { cancelled = true; break; }
                                zos.write(buf, 0, n);
                                itemBytes += n;
                            }
                        }
                        zos.closeEntry();
                        totalBytes += itemBytes;
                        saved++;
                        manifest.append("[OK ").append(code).append("] ").append(entryPath).append(" <- ").append(url).append(" (").append(itemBytes).append(" B)\n");
                    } else {
                        failed++;
                        manifest.append("[ERR ").append(code).append("] ").append(url).append("\n");
                    }
                } catch (Exception e) {
                    failed++;
                    manifest.append("[FAIL] ").append(url).append(" :: ").append(e.getMessage()).append("\n");
                } finally {
                    if (conn != null) conn.disconnect();
                }
                done++;
                if (listener != null && totalItems > 0) listener.onProgress((done * 100) / totalItems, done, totalItems, totalBytes, entryPath);
            }

            zos.putNextEntry(new ZipEntry("_resource_manifest.txt"));
            zos.write(manifest.toString().getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.finish();
        }

        storage.log("INFO", "ResourceManager", "ZIP saved: " + outZip.getName() + " (" + saved + " ok, " + failed + " failed, cancelled=" + cancelled + ")");
        if (listener != null) listener.onProgress(100, done, totalItems, totalBytes, cancelled ? "Cancelled" : "Done");
        return new SaveResult(outZip, saved, failed, totalBytes, cancelled);
    }

    public List<File> listSavedZips() {
        List<File> list = new ArrayList<>();
        addZips(storage.getRecordingsExportsDir(), list);
        addZips(storage.getLegacyResourcesDir(), list);
        File[] arr = list.toArray(new File[0]);
        Arrays.sort(arr, Comparator.comparingLong(File::lastModified).reversed());
        return Arrays.asList(arr);
    }

    private void addZips(File dir, List<File> out) {
        if (dir == null || !dir.exists()) return;
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.US).endsWith(".zip"));
        if (files != null) out.addAll(Arrays.asList(files));
    }

    private static String stripQueryAndHash(String url) {
        int q = url.indexOf('?'), h = url.indexOf('#');
        int cut = url.length();
        if (q != -1 && q < cut) cut = q;
        if (h != -1 && h < cut) cut = h;
        return url.substring(0, cut);
    }

    private static String urlToZipPath(String rawUrl, String fallback) {
        try {
            URI uri = URI.create(stripQueryAndHash(rawUrl));
            String host = uri.getHost() != null ? uri.getHost() : "unknown";
            String p = uri.getPath() != null ? uri.getPath() : "";
            if (p.isEmpty() || p.endsWith("/")) p += fallback;
            if (p.startsWith("/")) p = p.substring(1);
            String full = (host + "/" + p).replace("..", "_").replace("\\", "/").replaceAll("[^A-Za-z0-9._/\\-]", "_");
            if (full.length() > 180) {
                int dot = full.lastIndexOf('.');
                String ext = dot > full.length() - 10 ? full.substring(dot) : "";
                full = full.substring(0, 165) + "_" + Math.abs(rawUrl.hashCode()) + ext;
            }
            return full;
        } catch (Exception e) {
            return "misc/" + fallback + "_" + Math.abs((rawUrl != null ? rawUrl : "").hashCode());
        }
    }

    private static String makeUnique(String path, Set<String> used) {
        if (used.add(path)) return path;
        int dot = path.lastIndexOf('.');
        int slash = path.lastIndexOf('/');
        String base = dot > slash ? path.substring(0, dot) : path;
        String ext = dot > slash ? path.substring(dot) : "";
        int i = 1;
        while (true) {
            String cand = base + "_" + i + ext;
            if (used.add(cand)) return cand;
            i++;
        }
    }
}
