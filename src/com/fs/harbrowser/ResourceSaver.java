package com.fs.harbrowser;

import android.content.Context;
import android.webkit.CookieManager;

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
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ResourceSaver {
    public static final String CAT_HTML = "html";
    public static final String CAT_JS = "js";
    public static final String CAT_CSS = "css";
    public static final String CAT_IMG = "img";
    public static final String CAT_FONT = "font";
    public static final String CAT_MEDIA = "media";
    public static final String CAT_OTHER = "other";

    public interface ProgressListener {
        void onProgress(int pct, int done, int total, long bytesSaved, String currentFile);
    }

    public static class SaveResult {
        public final File zipFile;
        public final int savedCount;
        public final int failedCount;
        public final long totalBytes;

        public SaveResult(File zipFile, int savedCount, int failedCount, long totalBytes) {
            this.zipFile = zipFile;
            this.savedCount = savedCount;
            this.failedCount = failedCount;
            this.totalBytes = totalBytes;
        }
    }

    private final File resourcesDir;

    public ResourceSaver(Context context) {
        this.resourcesDir = new File(context.getExternalFilesDir(null), "resources");
        if (!resourcesDir.exists()) resourcesDir.mkdirs();
    }

    public File getResourcesDir() {
        return resourcesDir;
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
        if (clean.endsWith(".mp4") || clean.endsWith(".webm") || clean.endsWith(".mp3")
                || clean.endsWith(".wav") || clean.endsWith(".ogg") || clean.endsWith(".m3u8")) return CAT_MEDIA;
        if (clean.endsWith(".html") || clean.endsWith(".htm") || clean.endsWith("/")) return CAT_HTML;
        return CAT_OTHER;
    }

    public static Map<String, Integer> countByCategory(List<String> urls) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put(CAT_HTML, 0);
        counts.put(CAT_JS, 0);
        counts.put(CAT_CSS, 0);
        counts.put(CAT_IMG, 0);
        counts.put(CAT_FONT, 0);
        counts.put(CAT_MEDIA, 0);
        counts.put(CAT_OTHER, 0);
        for (String u : urls) {
            String cat = categorizeUrl(u);
            counts.put(cat, counts.get(cat) + 1);
        }
        return counts;
    }

    public SaveResult saveAllToZip(
            String archiveName,
            String pageUrl,
            String pageHtml,
            boolean includeHtml,
            List<String> resourceUrls,
            Set<String> allowedCategories,
            String userAgent,
            ProgressListener listener
    ) throws Exception {
        String cleanName = (archiveName == null ? "" : archiveName.trim()).replaceAll("[^A-Za-z0-9._-]", "_");
        if (cleanName.isEmpty()) {
            cleanName = "resources_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        }
        if (!cleanName.toLowerCase(Locale.US).endsWith(".zip")) {
            cleanName = cleanName + ".zip";
        }

        File outZip = new File(resourcesDir, cleanName);
        List<String> targets = new ArrayList<>();
        Set<String> seenUrls = new HashSet<>();
        for (String u : resourceUrls) {
            if (u == null) continue;
            String trimmed = u.trim();
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) continue;
            if (!seenUrls.add(trimmed)) continue;
            if (allowedCategories.contains(categorizeUrl(trimmed))) {
                targets.add(trimmed);
            }
        }

        int totalItems = targets.size() + (includeHtml && pageHtml != null && !pageHtml.isEmpty() ? 1 : 0);
        int done = 0;
        int saved = 0;
        int failed = 0;
        long totalBytes = 0;
        Set<String> usedZipPaths = new HashSet<>();
        CookieManager cm = CookieManager.getInstance();
        StringBuilder manifest = new StringBuilder();
        manifest.append("HAR Browser Resource Saver v1.2.0\n");
        manifest.append("Page: ").append(pageUrl != null ? pageUrl : "").append("\n");
        manifest.append("Saved At: ").append(new Date().toString()).append("\n\n");

        try (ZipOutputStream zos = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(outZip), 65536))) {
            zos.setLevel(5);

            // 1. Save main HTML document
            if (includeHtml && pageHtml != null && !pageHtml.isEmpty()) {
                String htmlPath = makeUniqueZipPath(urlToZipPath(pageUrl, "index.html"), usedZipPaths);
                byte[] htmlBytes = pageHtml.getBytes(StandardCharsets.UTF_8);
                zos.putNextEntry(new ZipEntry(htmlPath));
                zos.write(htmlBytes);
                zos.closeEntry();
                totalBytes += htmlBytes.length;
                saved++;
                done++;
                manifest.append("[OK] ").append(htmlPath).append(" <- ").append(pageUrl).append(" (").append(htmlBytes.length).append(" B)\n");
                if (listener != null && totalItems > 0) {
                    listener.onProgress((done * 100) / totalItems, done, totalItems, totalBytes, htmlPath);
                }
            }

            // 2. Download & stream each loaded resource into the ZIP
            byte[] buf = new byte[16384];
            for (String targetUrl : targets) {
                String entryPath = makeUniqueZipPath(urlToZipPath(targetUrl, "resource"), usedZipPaths);
                try {
                    HttpURLConnection conn = (HttpURLConnection) new URL(targetUrl).openConnection();
                    conn.setInstanceFollowRedirects(true);
                    conn.setConnectTimeout(10000);
                    conn.setReadTimeout(15000);
                    if (userAgent != null && !userAgent.isEmpty()) {
                        conn.setRequestProperty("User-Agent", userAgent);
                    }
                    String cookie = cm.getCookie(targetUrl);
                    if (cookie != null && !cookie.isEmpty()) {
                        conn.setRequestProperty("Cookie", cookie);
                    }
                    if (pageUrl != null && !pageUrl.isEmpty()) {
                        conn.setRequestProperty("Referer", pageUrl);
                    }

                    int code = conn.getResponseCode();
                    if (code >= 200 && code < 300) {
                        String ct = conn.getContentType();
                        if (!hasExtension(entryPath) && ct != null) {
                            String ext = guessExtFromMime(ct);
                            if (!ext.isEmpty()) {
                                usedZipPaths.remove(entryPath);
                                entryPath = makeUniqueZipPath(entryPath + ext, usedZipPaths);
                            }
                        }
                        long itemBytes = 0;
                        zos.putNextEntry(new ZipEntry(entryPath));
                        try (InputStream in = conn.getInputStream()) {
                            int n;
                            while ((n = in.read(buf)) != -1) {
                                zos.write(buf, 0, n);
                                itemBytes += n;
                            }
                        }
                        zos.closeEntry();
                        totalBytes += itemBytes;
                        saved++;
                        manifest.append("[OK ").append(code).append("] ").append(entryPath).append(" <- ").append(targetUrl).append(" (").append(itemBytes).append(" B)\n");
                    } else {
                        failed++;
                        manifest.append("[ERR ").append(code).append("] ").append(targetUrl).append("\n");
                    }
                    conn.disconnect();
                } catch (Exception e) {
                    failed++;
                    manifest.append("[FAIL] ").append(targetUrl).append(" :: ").append(e.getMessage()).append("\n");
                }
                done++;
                if (listener != null && totalItems > 0) {
                    listener.onProgress((done * 100) / totalItems, done, totalItems, totalBytes, entryPath);
                }
            }

            // 3. Add manifest log
            zos.putNextEntry(new ZipEntry("_resource_manifest.txt"));
            zos.write(manifest.toString().getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();
            zos.finish();
        }

        if (listener != null) listener.onProgress(100, totalItems, totalItems, totalBytes, "Done");
        return new SaveResult(outZip, saved, failed, totalBytes);
    }

    public List<File> listSavedArchives() {
        File[] files = resourcesDir.listFiles((dir, name) -> name.toLowerCase(Locale.US).endsWith(".zip"));
        if (files == null) return new ArrayList<>();
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return Arrays.asList(files);
    }

    private static String stripQueryAndHash(String url) {
        int q = url.indexOf('?');
        int h = url.indexOf('#');
        int cut = url.length();
        if (q != -1 && q < cut) cut = q;
        if (h != -1 && h < cut) cut = h;
        return url.substring(0, cut);
    }

    private static String urlToZipPath(String rawUrl, String fallbackName) {
        try {
            URI uri = URI.create(stripQueryAndHash(rawUrl));
            String host = uri.getHost() != null ? uri.getHost() : "unknown_host";
            String p = uri.getPath() != null ? uri.getPath() : "";
            if (p.isEmpty() || p.endsWith("/")) p = p + fallbackName;
            if (p.startsWith("/")) p = p.substring(1);
            String full = host + "/" + p;
            full = full.replace("..", "_").replace("\\", "/").replaceAll("[^A-Za-z0-9._/\\-]", "_");
            if (full.length() > 180) {
                int dot = full.lastIndexOf('.');
                String ext = dot > full.length() - 10 ? full.substring(dot) : "";
                full = full.substring(0, 165) + "_" + Math.abs(rawUrl.hashCode()) + ext;
            }
            return full;
        } catch (Exception e) {
            return "misc/" + fallbackName + "_" + Math.abs((rawUrl != null ? rawUrl : "").hashCode());
        }
    }

    private static String makeUniqueZipPath(String path, Set<String> used) {
        if (used.add(path)) return path;
        int dot = path.lastIndexOf('.');
        String base = dot != -1 && dot > path.lastIndexOf('/') ? path.substring(0, dot) : path;
        String ext = dot != -1 && dot > path.lastIndexOf('/') ? path.substring(dot) : "";
        int i = 1;
        while (true) {
            String cand = base + "_" + i + ext;
            if (used.add(cand)) return cand;
            i++;
        }
    }

    private static boolean hasExtension(String path) {
        int slash = path.lastIndexOf('/');
        int dot = path.lastIndexOf('.');
        return dot > slash && (path.length() - dot) <= 6;
    }

    private static String guessExtFromMime(String mime) {
        String m = mime.toLowerCase(Locale.US);
        if (m.contains("html")) return ".html";
        if (m.contains("javascript")) return ".js";
        if (m.contains("css")) return ".css";
        if (m.contains("json")) return ".json";
        if (m.contains("svg")) return ".svg";
        if (m.contains("png")) return ".png";
        if (m.contains("jpeg") || m.contains("jpg")) return ".jpg";
        if (m.contains("webp")) return ".webp";
        if (m.contains("gif")) return ".gif";
        if (m.contains("woff2")) return ".woff2";
        if (m.contains("woff")) return ".woff";
        if (m.contains("xml")) return ".xml";
        return "";
    }
}
