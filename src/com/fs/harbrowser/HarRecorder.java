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
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class HarRecorder {
    private final File harDir;
    private final List<JSONObject> entries = new ArrayList<>();
    private boolean recording = false;
    private File activeFile = null;

    public HarRecorder(Context context) {
        this.harDir = new File(context.getExternalFilesDir(null), "hars");
        if (!harDir.exists()) {
            harDir.mkdirs();
        }
    }

    public synchronized boolean isRecording() {
        return recording;
    }

    public synchronized int getEntryCount() {
        return entries.size();
    }

    public synchronized File getActiveFile() {
        return activeFile;
    }

    public synchronized File startRecording() {
        recording = true;
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        activeFile = new File(harDir, "capture_" + ts + ".har");
        flushToFile(activeFile);
        return activeFile;
    }

    public synchronized File stopRecording() {
        recording = false;
        if (activeFile != null) {
            flushToFile(activeFile);
        }
        return activeFile;
    }

    public synchronized void clear() {
        entries.clear();
        if (activeFile != null && recording) {
            flushToFile(activeFile);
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
            JSONObject entry = new JSONObject();
            entry.put("startedDateTime", isoNow());
            entry.put("time", Math.max(0, durationMs));

            JSONObject req = new JSONObject();
            req.put("method", method != null ? method.toUpperCase(Locale.US) : "GET");
            req.put("url", url != null ? url : "");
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
            content.put("size", resBody != null ? resBody.length() : 0);
            content.put("mimeType", mimeType != null ? mimeType : "application/octet-stream");
            content.put("text", resBody != null ? resBody : "");
            res.put("content", content);
            res.put("redirectURL", "");
            res.put("headersSize", -1);
            res.put("bodySize", resBody != null ? resBody.length() : 0);

            entry.put("request", req);
            entry.put("response", res);
            entry.put("cache", new JSONObject());

            JSONObject timings = new JSONObject();
            timings.put("send", 0);
            timings.put("wait", Math.max(0, durationMs));
            timings.put("receive", 0);
            entry.put("timings", timings);

            entries.add(entry);
            if (activeFile != null) {
                flushToFile(activeFile);
            }
        } catch (Exception ignored) {
        }
    }

    public synchronized List<JSONObject> getEntriesSnapshot() {
        return new ArrayList<>(entries);
    }

    public synchronized File saveAsNewFile() {
        String ts = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File out = new File(harDir, "manual_" + ts + ".har");
        flushToFile(out);
        return out;
    }

    public synchronized List<File> listSavedFiles() {
        File[] files = harDir.listFiles((dir, name) -> name.endsWith(".har"));
        if (files == null) return new ArrayList<>();
        Arrays.sort(files, Comparator.comparingLong(File::lastModified).reversed());
        return Arrays.asList(files);
    }

    public static String readFileText(File f) {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) != -1) {
                bos.write(buf, 0, n);
            }
            return bos.toString("UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    private void flushToFile(File file) {
        try {
            JSONObject log = new JSONObject();
            log.put("version", "1.2");
            JSONObject creator = new JSONObject();
            creator.put("name", "HAR Browser APK");
            creator.put("version", "1.0");
            log.put("creator", creator);
            log.put("pages", new JSONArray());
            JSONArray arr = new JSONArray();
            for (JSONObject e : entries) arr.put(e);
            log.put("entries", arr);

            JSONObject root = new JSONObject();
            root.put("log", log);

            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
        }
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
