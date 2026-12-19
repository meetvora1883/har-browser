package com.fs.traceweb.har;

import com.fs.traceweb.security.SecurityUtils;
import com.fs.traceweb.settings.SettingsManager;
import com.fs.traceweb.storage.StorageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class HarRecorder {
    public enum State { IDLE, RECORDING, PAUSED }

    public interface ProgressCallback {
        void onProgress(int pct, long doneBytes, long totalBytes);
    }

    public interface Listener {
        void onEntryAdded(HarEntryMeta meta);
    }

    private final StorageManager storage;
    private final SettingsManager settings;
    private final File streamFile;
    private final List<HarEntryMeta> metas = new ArrayList<>();
    private RandomAccessFile streamRaf = null;

    private State state = State.IDLE;
    private long recordingStartMs = 0;
    private long accumulatedMs = 0;
    private long totalBytesCaptured = 0;
    private long totalDurationMs = 0;
    private int countSuccess = 0;
    private int countFailed = 0;
    private String currentWebsite = "";
    private String lastKey = "";
    private long lastKeyTime = 0;
    private Listener listener;

    public HarRecorder(StorageManager storage, SettingsManager settings) {
        this.storage = storage;
        this.settings = settings;
        this.streamFile = new File(storage.getRecordingsHarDir(), ".active_stream.jsonl");
    }

    public void setListener(Listener l) {
        this.listener = l;
    }

    public synchronized State getState() { return state; }
    public synchronized boolean isRecording() { return state == State.RECORDING; }
    public synchronized boolean isPaused() { return state == State.PAUSED; }
    public synchronized int getEntryCount() { return metas.size(); }
    public synchronized int getSuccessCount() { return countSuccess; }
    public synchronized int getFailedCount() { return countFailed; }
    public synchronized long getTotalBytesCaptured() { return totalBytesCaptured; }
    public synchronized String getCurrentWebsite() { return currentWebsite; }
    public synchronized void setCurrentWebsite(String url) { this.currentWebsite = url != null ? url : ""; }

    public synchronized long getAverageDurationMs() {
        return metas.isEmpty() ? 0 : totalDurationMs / metas.size();
    }

    public synchronized long getRecordingDurationMs() {
        if (state == State.RECORDING && recordingStartMs > 0) {
            return accumulatedMs + (System.currentTimeMillis() - recordingStartMs);
        }
        return accumulatedMs;
    }

    public synchronized void start() {
        try {
            if (streamRaf == null) {
                streamRaf = new RandomAccessFile(streamFile, "rw");
                streamRaf.seek(streamRaf.length());
            }
            recordingStartMs = System.currentTimeMillis();
            state = State.RECORDING;
            storage.log("INFO", "HarRecorder", "Recording started");
        } catch (Exception e) {
            storage.log("ERROR", "HarRecorder", "Failed to start: " + e.getMessage());
        }
    }

    public synchronized void pause() {
        if (state == State.RECORDING) {
            accumulatedMs += System.currentTimeMillis() - recordingStartMs;
            recordingStartMs = 0;
            state = State.PAUSED;
            storage.log("INFO", "HarRecorder", "Recording paused");
        }
    }

    public synchronized void resume() {
        if (state == State.PAUSED) {
            recordingStartMs = System.currentTimeMillis();
            state = State.RECORDING;
            storage.log("INFO", "HarRecorder", "Recording resumed");
        }
    }

    public synchronized void stop() {
        if (state == State.RECORDING) {
            accumulatedMs += System.currentTimeMillis() - recordingStartMs;
            recordingStartMs = 0;
        }
        state = State.IDLE;
        storage.log("INFO", "HarRecorder", "Recording stopped (" + metas.size() + " entries)");
    }

    public synchronized void clear() {
        metas.clear();
        totalBytesCaptured = 0;
        totalDurationMs = 0;
        countSuccess = 0;
        countFailed = 0;
        accumulatedMs = 0;
        if (state == State.RECORDING) recordingStartMs = System.currentTimeMillis();
        try {
            if (streamRaf != null) {
                streamRaf.close();
                streamRaf = null;
            }
            if (streamFile.exists()) streamFile.delete();
            if (state == State.RECORDING || state == State.PAUSED) {
                streamRaf = new RandomAccessFile(streamFile, "rw");
            }
        } catch (Exception e) {
            storage.log("ERROR", "HarRecorder", "Clear error: " + e.getMessage());
        }
    }

    public static String classifyResource(String url, String mime, String source) {
        String s = source != null ? source.toLowerCase(Locale.US) : "";
        String m = mime != null ? mime.toLowerCase(Locale.US) : "";
        String u = url != null ? url.toLowerCase(Locale.US) : "";
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);

        if ("ws".equals(s) || "wss".equals(s) || u.startsWith("ws://") || u.startsWith("wss://")) return "WebSocket";
        if ("fetch".equals(s) || "xhr".equals(s) || m.contains("json")) return "Fetch/XHR";
        if ("navigation".equals(s) || m.contains("text/html") || u.endsWith(".html") || u.endsWith(".htm")) return "Document";
        if (m.contains("javascript") || u.endsWith(".js") || u.endsWith(".mjs")) return "JS";
        if (m.contains("css") || u.endsWith(".css")) return "CSS";
        if (m.contains("image/") || u.endsWith(".png") || u.endsWith(".jpg") || u.endsWith(".jpeg") || u.endsWith(".webp") || u.endsWith(".svg") || u.endsWith(".gif") || u.endsWith(".ico")) return "Image";
        if (m.contains("font") || u.endsWith(".woff") || u.endsWith(".woff2") || u.endsWith(".ttf") || u.endsWith(".otf")) return "Font";
        if (m.contains("video/") || m.contains("audio/") || u.endsWith(".mp4") || u.endsWith(".webm") || u.endsWith(".mp3") || u.endsWith(".wav")) return "Media";
        return "Other";
    }

    public synchronized HarEntryMeta addEntry(
            String method,
            String url,
            int status,
            String statusText,
            String reqHeadersJson,
            String reqBody,
            String resHeadersJson,
            String resBody,
            String mimeType,
            long durationMs,
            String captureSource
    ) {
        if (state != State.RECORDING) return null;

        // Enforce limits
        if (metas.size() >= settings.getMaxEntries()) return null;
        if (totalBytesCaptured >= settings.getMaxRecordingSizeMb() * 1024L * 1024L) {
            stop();
            return null;
        }
        if (getRecordingDurationMs() >= settings.getMaxDurationMinutes() * 60L * 1000L) {
            stop();
            return null;
        }

        // Deduplicate rapid identical events
        String safeMethod = method != null ? method.toUpperCase(Locale.US) : "GET";
        String safeUrl = url != null ? url : "";
        String dedupKey = safeMethod + "|" + safeUrl + "|" + status;
        long now = System.currentTimeMillis();
        if (dedupKey.equals(lastKey) && (now - lastKeyTime) < 120 && !"fetch".equals(captureSource) && !"xhr".equals(captureSource)) {
            return null;
        }
        lastKey = dedupKey;
        lastKeyTime = now;

        try {
            if (streamRaf == null) {
                streamRaf = new RandomAccessFile(streamFile, "rw");
                streamRaf.seek(streamRaf.length());
            }

            boolean redact = settings.isRedactSensitive();
            String finalUrl = redact ? SecurityUtils.redactUrl(safeUrl) : safeUrl;
            String mime = mimeType != null ? mimeType : "application/octet-stream";
            String category = classifyResource(safeUrl, mime, captureSource);
            String domain = SecurityUtils.extractDomain(safeUrl);

            int maxBodyBytes = settings.getMaxBodySizeKb() * 1024;
            String storedReqBody = settings.isCaptureRequestBody() && reqBody != null ? reqBody : "";
            if (storedReqBody.length() > maxBodyBytes) {
                storedReqBody = storedReqBody.substring(0, maxBodyBytes) + "\n[Truncated at " + settings.getMaxBodySizeKb() + " KB]";
            }

            String storedResBody = settings.isCaptureResponseBody() && resBody != null ? resBody : "";
            if (storedResBody.length() > maxBodyBytes) {
                storedResBody = storedResBody.substring(0, maxBodyBytes) + "\n[Truncated at " + settings.getMaxBodySizeKb() + " KB]";
            }

            JSONArray reqHdrs = parseHeaders(reqHeadersJson);
            JSONArray resHdrs = parseHeaders(resHeadersJson);
            if (redact) {
                reqHdrs = SecurityUtils.redactHeaders(reqHdrs);
                resHdrs = SecurityUtils.redactHeaders(resHdrs);
            }

            byte[] rawResBytes = storedResBody.getBytes(StandardCharsets.UTF_8);

            JSONObject entry = new JSONObject();
            entry.put("startedDateTime", isoNow());
            entry.put("time", Math.max(0, durationMs));
            entry.put("_resourceType", category);
            entry.put("_captureSource", captureSource != null ? captureSource : "unknown");

            JSONObject req = new JSONObject();
            req.put("method", safeMethod);
            req.put("url", finalUrl);
            req.put("httpVersion", "HTTP/1.1");
            req.put("headers", reqHdrs);
            req.put("queryString", parseQueryString(finalUrl));
            req.put("cookies", new JSONArray());
            req.put("headersSize", -1);
            req.put("bodySize", storedReqBody.length());
            if (!storedReqBody.isEmpty()) {
                JSONObject postData = new JSONObject();
                postData.put("mimeType", "text/plain");
                postData.put("text", storedReqBody);
                req.put("postData", postData);
            }

            JSONObject res = new JSONObject();
            res.put("status", status);
            res.put("statusText", statusText != null ? statusText : "");
            res.put("httpVersion", "HTTP/1.1");
            res.put("headers", resHdrs);
            res.put("cookies", new JSONArray());
            JSONObject content = new JSONObject();
            content.put("size", rawResBytes.length);
            content.put("mimeType", mime);
            content.put("text", storedResBody);
            res.put("content", content);
            res.put("redirectURL", "");
            res.put("headersSize", -1);
            res.put("bodySize", rawResBytes.length);

            entry.put("request", req);
            entry.put("response", res);
            entry.put("cache", new JSONObject());

            JSONObject timings = new JSONObject();
            timings.put("blocked", -1);
            timings.put("dns", -1);
            timings.put("connect", -1);
            timings.put("ssl", -1);
            timings.put("send", 0);
            timings.put("wait", Math.max(0, durationMs));
            timings.put("receive", 0);
            entry.put("timings", timings);

            byte[] lineBytes = entry.toString().getBytes(StandardCharsets.UTF_8);
            long offset = streamRaf.getFilePointer();
            streamRaf.write(lineBytes);
            streamRaf.write('\n');

            HarEntryMeta meta = new HarEntryMeta(
                    metas.size(),
                    safeMethod,
                    finalUrl,
                    domain,
                    status,
                    statusText != null ? statusText : "",
                    mime,
                    category,
                    rawResBytes.length,
                    Math.max(0, durationMs),
                    now,
                    offset,
                    lineBytes.length,
                    SecurityUtils.isHttps(safeUrl),
                    captureSource != null ? captureSource : "unknown"
            );

            metas.add(meta);
            totalBytesCaptured += lineBytes.length;
            totalDurationMs += meta.durationMs;
            if (meta.isSuccess()) countSuccess++;
            else if (meta.isFailed()) countFailed++;

            if (listener != null) listener.onEntryAdded(meta);
            return meta;
        } catch (Exception e) {
            storage.log("ERROR", "HarRecorder", "addEntry error: " + e.getMessage());
            return null;
        }
    }

    public synchronized List<HarEntryMeta> getMetasSnapshot() {
        return new ArrayList<>(metas);
    }

    public synchronized JSONObject readEntryJson(HarEntryMeta meta) {
        if (meta == null || !streamFile.exists()) return new JSONObject();
        try (RandomAccessFile raf = new RandomAccessFile(streamFile, "r")) {
            raf.seek(meta.offset);
            byte[] buf = new byte[meta.length];
            raf.readFully(buf);
            return new JSONObject(new String(buf, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public synchronized File saveToHarFile(String customName, ProgressCallback cb) throws Exception {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String fallback = settings.getHarDefaultPrefix() + "_" + ts + ".har";
        String clean = StorageManager.sanitizeFilename(customName, fallback);
        if (!clean.toLowerCase(Locale.US).endsWith(".har")) clean += ".har";

        File outFile = new File(storage.getRecordingsHarDir(), clean);
        long totalBytes = streamFile.exists() ? streamFile.length() : 0;
        long done = 0;

        try (BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(outFile), 65536)) {
            String header = "{\"log\":{\"version\":\"1.2\",\"creator\":{\"name\":\"TraceWeb Pro\",\"version\":\"2.0.0\"},\"pages\":[],\"entries\":[\n";
            out.write(header.getBytes(StandardCharsets.UTF_8));

            if (streamFile.exists() && !metas.isEmpty()) {
                try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(streamFile), 65536)) {
                    byte[] buf = new byte[65536];
                    boolean firstLine = true;
                    ByteArrayOutputStream lineBuf = new ByteArrayOutputStream();
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        for (int i = 0; i < n; i++) {
                            byte b = buf[i];
                            if (b == '\n') {
                                if (lineBuf.size() > 0) {
                                    if (!firstLine) out.write(",\n".getBytes(StandardCharsets.UTF_8));
                                    firstLine = false;
                                    out.write(lineBuf.toByteArray());
                                    lineBuf.reset();
                                }
                            } else {
                                lineBuf.write(b);
                            }
                        }
                        done += n;
                        if (cb != null && totalBytes > 0) {
                            cb.onProgress((int) Math.min(99, (done * 100L) / totalBytes), done, totalBytes);
                        }
                    }
                    if (lineBuf.size() > 0) {
                        if (!firstLine) out.write(",\n".getBytes(StandardCharsets.UTF_8));
                        out.write(lineBuf.toByteArray());
                    }
                }
            }

            out.write("\n]}}\n".getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
        if (cb != null) cb.onProgress(100, totalBytes, totalBytes);
        storage.log("INFO", "HarRecorder", "Saved HAR: " + outFile.getName() + " (" + outFile.length() + " B)");
        return outFile;
    }

    public List<File> listSavedFiles() {
        List<File> all = new ArrayList<>();
        addHarFiles(storage.getRecordingsHarDir(), all);
        addHarFiles(storage.getLegacyHarsDir(), all);
        File[] arr = all.toArray(new File[0]);
        Arrays.sort(arr, Comparator.comparingLong(File::lastModified).reversed());
        return Arrays.asList(arr);
    }

    private void addHarFiles(File dir, List<File> out) {
        if (dir == null || !dir.exists()) return;
        File[] files = dir.listFiles((d, name) -> name.toLowerCase(Locale.US).endsWith(".har"));
        if (files != null) out.addAll(Arrays.asList(files));
    }

    public File renameFile(File file, String newName) {
        if (file == null || !file.exists()) return null;
        String clean = StorageManager.sanitizeFilename(newName, file.getName());
        if (!clean.toLowerCase(Locale.US).endsWith(".har")) clean += ".har";
        File target = new File(file.getParentFile(), clean);
        return file.renameTo(target) ? target : null;
    }

    public File duplicateFile(File file) throws Exception {
        if (file == null || !file.exists()) return null;
        String base = file.getName().replaceFirst("(?i)\\.har$", "");
        File target = new File(file.getParentFile(), base + "_copy.har");
        try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(file), 65536);
             BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(target), 65536)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        }
        return target;
    }

    private static JSONArray parseHeaders(String headersJson) {
        JSONArray out = new JSONArray();
        if (headersJson == null || headersJson.isEmpty()) return out;
        try {
            JSONObject obj = new JSONObject(headersJson);
            JSONArray names = obj.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String k = names.getString(i);
                    JSONObject h = new JSONObject();
                    h.put("name", k);
                    h.put("value", obj.optString(k, ""));
                    out.put(h);
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static JSONArray parseQueryString(String url) {
        JSONArray arr = new JSONArray();
        if (url == null) return arr;
        int q = url.indexOf('?');
        if (q < 0) return arr;
        int h = url.indexOf('#', q);
        String qs = h >= 0 ? url.substring(q + 1, h) : url.substring(q + 1);
        for (String pair : qs.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            try {
                JSONObject o = new JSONObject();
                o.put("name", eq >= 0 ? pair.substring(0, eq) : pair);
                o.put("value", eq >= 0 ? pair.substring(eq + 1) : "");
                arr.put(o);
            } catch (Exception ignored) {}
        }
        return arr;
    }

    private static String isoNow() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date());
    }
}
