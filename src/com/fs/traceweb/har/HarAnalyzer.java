package com.fs.traceweb.har;

import com.fs.traceweb.security.SecurityUtils;
import com.fs.traceweb.storage.StorageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HarAnalyzer {
    public static class AnalyzedEntry {
        public String method;
        public String url;
        public String domain;
        public int status;
        public String category;
        public String mime;
        public long durationMs;
        public long sizeBytes;
        public long startOffsetMs;
    }

    public static class Report {
        public String fileName;
        public int totalRequests;
        public long totalBytes;
        public long avgDurationMs;
        public int successCount;
        public int redirectCount;
        public int failedCount;
        public int duplicateCount;
        public long maxDurationMs;
        public List<AnalyzedEntry> entries = new ArrayList<>();
        public List<AnalyzedEntry> slowest = new ArrayList<>();
        public List<AnalyzedEntry> largest = new ArrayList<>();
        public Map<String, Integer> statusDist = new LinkedHashMap<>();
        public Map<String, Integer> categoryDist = new LinkedHashMap<>();
        public Map<String, Integer> domainDist = new LinkedHashMap<>();
        public Map<String, Integer> duplicates = new LinkedHashMap<>();
    }

    public static Report analyzeFile(File harFile) throws Exception {
        String raw = StorageManager.readText(harFile);
        if (raw.isEmpty()) throw new Exception("HAR file is empty or unreadable.");
        JSONObject root = new JSONObject(raw);
        return analyzeJson(harFile.getName(), root);
    }

    public static Report analyzeJson(String fileName, JSONObject root) throws Exception {
        JSONObject log = root.optJSONObject("log");
        if (log == null) throw new Exception("Invalid HAR file: missing 'log' object.");
        JSONArray arr = log.optJSONArray("entries");
        if (arr == null) throw new Exception("Invalid HAR file: missing 'log.entries' array.");

        Report r = new Report();
        r.fileName = fileName;
        long totalDur = 0;
        Map<String, Integer> seenUrls = new HashMap<>();
        long runningOffset = 0;

        for (int i = 0; i < arr.length(); i++) {
            JSONObject e = arr.optJSONObject(i);
            if (e == null) continue;
            JSONObject req = e.optJSONObject("request");
            JSONObject res = e.optJSONObject("response");
            JSONObject content = res != null ? res.optJSONObject("content") : null;

            AnalyzedEntry ae = new AnalyzedEntry();
            ae.method = req != null ? req.optString("method", "GET") : "GET";
            ae.url = req != null ? req.optString("url", "") : "";
            ae.domain = SecurityUtils.extractDomain(ae.url);
            ae.status = res != null ? res.optInt("status", 0) : 0;
            ae.mime = content != null ? content.optString("mimeType", "") : "";
            ae.category = e.optString("_resourceType", HarRecorder.classifyResource(ae.url, ae.mime, ""));
            ae.durationMs = Math.max(0, e.optLong("time", 0));
            ae.sizeBytes = content != null ? Math.max(0, content.optLong("size", 0)) : 0;
            ae.startOffsetMs = runningOffset;
            runningOffset += Math.max(10, Math.min(ae.durationMs, 1500));

            r.entries.add(ae);
            r.totalRequests++;
            r.totalBytes += ae.sizeBytes;
            totalDur += ae.durationMs;
            if (ae.durationMs > r.maxDurationMs) r.maxDurationMs = ae.durationMs;

            if (ae.status >= 200 && ae.status < 300) r.successCount++;
            else if (ae.status >= 300 && ae.status < 400) r.redirectCount++;
            else if (ae.status >= 400 || ae.status <= 0) r.failedCount++;

            String statusBucket = ae.status > 0 ? (ae.status / 100) + "xx" : "Err";
            inc(r.statusDist, statusBucket);
            inc(r.categoryDist, ae.category);
            if (!ae.domain.isEmpty()) inc(r.domainDist, ae.domain);

            String key = ae.method + " " + ae.url;
            int cnt = seenUrls.containsKey(key) ? seenUrls.get(key) + 1 : 1;
            seenUrls.put(key, cnt);
        }

        r.avgDurationMs = r.totalRequests > 0 ? totalDur / r.totalRequests : 0;

        for (Map.Entry<String, Integer> en : seenUrls.entrySet()) {
            if (en.getValue() > 1) {
                r.duplicates.put(en.getKey(), en.getValue());
                r.duplicateCount += (en.getValue() - 1);
            }
        }

        List<AnalyzedEntry> byDur = new ArrayList<>(r.entries);
        Collections.sort(byDur, (a, b) -> Long.compare(b.durationMs, a.durationMs));
        r.slowest = byDur.subList(0, Math.min(10, byDur.size()));

        List<AnalyzedEntry> bySize = new ArrayList<>(r.entries);
        Collections.sort(bySize, (a, b) -> Long.compare(b.sizeBytes, a.sizeBytes));
        r.largest = bySize.subList(0, Math.min(10, bySize.size()));

        return r;
    }

    public static File exportJsonReport(StorageManager storage, Report r) throws Exception {
        JSONObject obj = new JSONObject();
        obj.put("fileName", r.fileName);
        obj.put("totalRequests", r.totalRequests);
        obj.put("totalBytes", r.totalBytes);
        obj.put("avgDurationMs", r.avgDurationMs);
        obj.put("successCount", r.successCount);
        obj.put("redirectCount", r.redirectCount);
        obj.put("failedCount", r.failedCount);
        obj.put("duplicateCount", r.duplicateCount);
        obj.put("statusDistribution", new JSONObject(r.statusDist));
        obj.put("categoryDistribution", new JSONObject(r.categoryDist));
        obj.put("domainDistribution", new JSONObject(r.domainDist));
        File out = new File(storage.getReportsDir(), "report_" + StorageManager.sanitizeFilename(r.fileName, "har") + ".json");
        StorageManager.writeText(out, obj.toString(2));
        return out;
    }

    public static File exportCsvReport(StorageManager storage, Report r) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("Method,Status,Category,Domain,DurationMs,SizeBytes,URL\n");
        for (AnalyzedEntry ae : r.entries) {
            sb.append(csv(ae.method)).append(',')
              .append(ae.status).append(',')
              .append(csv(ae.category)).append(',')
              .append(csv(ae.domain)).append(',')
              .append(ae.durationMs).append(',')
              .append(ae.sizeBytes).append(',')
              .append(csv(ae.url)).append('\n');
        }
        File out = new File(storage.getReportsDir(), "report_" + StorageManager.sanitizeFilename(r.fileName, "har") + ".csv");
        StorageManager.writeText(out, sb.toString());
        return out;
    }

    private static String csv(String s) {
        if (s == null) return "";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static void inc(Map<String, Integer> map, String key) {
        map.put(key, map.containsKey(key) ? map.get(key) + 1 : 1);
    }
}
