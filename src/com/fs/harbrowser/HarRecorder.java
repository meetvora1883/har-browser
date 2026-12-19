package com.fs.harbrowser;

import android.content.Context;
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
    public static class EntryMeta {
        public final String method;
        public final String url;
        public final int status;
        public final String mime;
        public final long resBytes;
        public final long durationMs;
        public final long offset;
        public final int length;

        public EntryMeta(String method, String url, int status, String mime, long resBytes, long durationMs, long offset, int length) {
            this.method = method;
            this.url = url;
            this.status = status;
            this.mime = mime;
            this.resBytes = resBytes;
            this.durationMs = durationMs;
            this.offset = offset;
            this.length = length;
        }
    }

    public interface ProgressCallback {
        void onProgress(int pct, long doneBytes, long totalBytes);
    }

    private final File harDir;
    private final File streamFile;
    private final List<EntryMeta> metas = new ArrayList<>();
    private RandomAccessFile streamRaf = null;
    private boolean recording = false;
    private long totalBytesCaptured = 0;
    private int count2xx = 0;
    private int count4xx = 0;
    private int count5xx = 0;

    public HarRecorder(Context context) {
        this.harDir = new File(context.getExternalFilesDir(null), "hars");
        if (!harDir.exists()) harDir.mkdirs();
        this.streamFile = new File(harDir, ".active_stream.jsonl");
    }

    public synchronized boolean isRecording() {
        return recording;
    }

    public synchronized int getEntryCount() {
        return metas.size();
    }

    public synchronized long getTotalBytesCaptured() {
        return totalBytesCaptured;
    }

    public synchronized int getCount2xx() { return count2xx; }
    public synchronized int getCount4xx() { return count4xx; }
    public synchronized int getCount5xx() { return count5xx; }

    public synchronized void startRecording() {
        try {
            if (streamRaf == null) {
                streamRaf = new RandomAccessFile(streamFile, "rw");
                streamRaf.seek(streamRaf.length());
            }
            recording = true;
        } catch (Exception ignored) {
        }
    }

    public synchronized void stopRecordingOnly() {
        recording = false;
    }

    public synchronized void clear() {
        metas.clear();
        totalBytesCaptured = 0;
        count2xx = 0;
        count4xx = 0;
        count5xx = 0;
        try {
            if (streamRaf != null) {
                streamRaf.close();
                streamRaf = null;
            }
            if (streamFile.exists()) streamFile.delete();
            if (recording) {
                streamRaf = new RandomAccessFile(streamFile, "rw");
            }
        } catch (Exception ignored) {
        }
    }

    public synchronized void addEntry(
            String method,
            String url,
            int status,
            String statusText,
            String reqHeadersJson,
            String reqBody,
            String resHeadersJson,
            String resBody,
            String mimeType,
            long durationMs
    ) {
        if (!recording) return;
        try {
            if (streamRaf == null) {
                streamRaf = new RandomAccessFile(streamFile, "rw");
                streamRaf.seek(streamRaf.length());
            }

            String m = method != null ? method.toUpperCase(Locale.US) : "GET";
            String u = url != null ? url : "";
            String mime = mimeType != null ? mimeType : "application/octet-stream";
            byte[] resBytesArr = resBody != null ? resBody.getBytes(StandardCharsets.UTF_8) : new byte[0];

            JSONObject entry = new JSONObject();
            entry.put("startedDateTime", isoNow());
            entry.put("time", Math.max(0, durationMs));

            JSONObject req = new JSONObject();
            req.put("method", m);
            req.put("url", u);
            req.put("httpVersion", "HTTP/1.1");
            req.put("headers", parseHeaders(reqHeadersJson));
            req.put("queryString", new JSONArray());
            req.put("cookies", new JSONArray());
            req.put("headersSize", -1);
            req.put("bodySize", reqBody != null ? reqBody.length() : 0);
            if (reqBody != null && !reqBody.isEmpty()) {
                JSONObject postData = new JSONObject();
                postData.put("mimeType", "text/plain");
                postData.put("text", reqBody);
                req.put("postData", postData);
            }

            JSONObject res = new JSONObject();
            res.put("status", status);
            res.put("statusText", statusText != null ? statusText : "");
            res.put("httpVersion", "HTTP/1.1");
            res.put("headers", parseHeaders(resHeadersJson));
            res.put("cookies", new JSONArray());
            JSONObject content = new JSONObject();
            content.put("size", resBytesArr.length);
            content.put("mimeType", mime);
            content.put("text", resBody != null ? resBody : "");
            res.put("content", content);
            res.put("redirectURL", "");
            res.put("headersSize", -1);
            res.put("bodySize", resBytesArr.length);

            entry.put("request", req);
            entry.put("response", res);
            entry.put("cache", new JSONObject());

            JSONObject timings = new JSONObject();
            timings.put("send", 0);
            timings.put("wait", Math.max(0, durationMs));
            timings.put("receive", 0);
            entry.put("timings", timings);

            byte[] jsonBytes = entry.toString().getBytes(StandardCharsets.UTF_8);
            long offset = streamRaf.getFilePointer();
            streamRaf.write(jsonBytes);
            streamRaf.write('\n');

            metas.add(new EntryMeta(m, u, status, mime, resBytesArr.length, durationMs, offset, jsonBytes.length));
            totalBytesCaptured += jsonBytes.length;
            if (status >= 200 && status < 300) count2xx++;
            else if (status >= 400 && status < 500) count4xx++;
            else if (status >= 500) count5xx++;
        } catch (Exception ignored) {
        }
    }

    public synchronized List<EntryMeta> getMetasSnapshot() {
        return new ArrayList<>(metas);
    }

    public synchronized String readEntryPretty(EntryMeta meta) {
        if (meta == null || !streamFile.exists()) return "{}";
        try (RandomAccessFile raf = new RandomAccessFile(streamFile, "r")) {
            raf.seek(meta.offset);
            byte[] buf = new byte[meta.length];
            raf.readFully(buf);
            String raw = new String(buf, StandardCharsets.UTF_8);
            if (raw.length() > 512 * 1024) {
                return raw.substring(0, 512 * 1024) + "\n\n... [Truncated preview at 512 KB; full payload saved in HAR]";
            }
            return new JSONObject(raw).toString(2);
        } catch (Exception e) {
            return "Failed to read entry: " + e.getMessage();
        }
    }

    public synchronized File saveToHarFile(String customName, ProgressCallback cb) throws Exception {
        String clean = (customName == null ? "" : customName.trim()).replaceAll("[^A-Za-z0-9._-]", "_");
        if (clean.isEmpty()) {
            clean = "capture_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        }
        if (!clean.toLowerCase(Locale.US).endsWith(".har")) {
            clean = clean + ".har";
        }
        File outFile = new File(harDir, clean);

        long totalBytes = streamFile.exists() ? streamFile.length() : 0;
        long done = 0;

        try (BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(outFile), 65536)) {
            String header = "{\"log\":{\"version\":\"1.2\",\"creator\":{\"name\":\"HAR Browser APK\",\"version\":\"1.1.0\"},\"pages\":[],\"entries\":[\n";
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
        return outFile;
    }

    public synchronized List<File> listSavedFiles() {
        File[] files = harDir.listFiles((dir, name) -> name.endsWith(".har"));
        if (files == null) return new ArrayList<>();
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return Arrays.asList(files);
    }

    /**
     * Streaming summary reader for large saved .har files (up to 300MB) without OOM.
     */
    public static List<String> readSavedHarSummary(File f, int maxItems) {
        List<String> out = new ArrayList<>();
        try (BufferedInputStream in = new BufferedInputStream(new FileInputStream(f), 65536)) {
            byte[] buf = new byte[65536];
            StringBuilder sb = new StringBuilder();
            int n;
            while ((n = in.read(buf)) != -1 && out.size() < maxItems) {
                sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                // Extract "method":"..." and "url":"..." pairs
                int idx;
                while ((idx = sb.indexOf("\"method\":\"")) != -1 && out.size() < maxItems) {
                    int mEnd = sb.indexOf("\"", idx + 10);
                    int uStart = sb.indexOf("\"url\":\"", mEnd);
                    if (mEnd == -1 || uStart == -1) break;
                    int uEnd = sb.indexOf("\"", uStart + 7);
                    if (uEnd == -1) break;
                    String m = sb.substring(idx + 10, mEnd);
                    String u = sb.substring(uStart + 7, uEnd);
                    out.add(m + " " + u);
                    sb.delete(0, uEnd + 1);
                }
                if (sb.length() > 131072) {
                    sb.delete(0, sb.length() - 4096);
                }
            }
        } catch (Exception ignored) {
        }
        return out;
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
        } catch (Exception ignored) {
        }
        return out;
    }

    private static String isoNow() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date());
    }
}
