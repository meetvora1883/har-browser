package com.fs.traceweb.data;

import com.fs.traceweb.har.HarEntryMeta;
import com.fs.traceweb.storage.StorageManager;

import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class AnalyticsStore {
    private final File file;
    private JSONObject root = new JSONObject();

    public static class Summary {
        public long requests;
        public long bytes;
        public long totalDurationMs;
        public long failed;
        public Map<String, Integer> domains = new LinkedHashMap<>();
        public Map<String, Integer> statuses = new LinkedHashMap<>();
        public Map<String, Integer> categories = new LinkedHashMap<>();
    }

    public AnalyticsStore(StorageManager storage) {
        this.file = new File(storage.getReportsDir(), "analytics.json");
        load();
    }

    private void load() {
        try {
            String raw = StorageManager.readText(file);
            if (!raw.isEmpty()) root = new JSONObject(raw);
        } catch (Exception e) {
            root = new JSONObject();
        }
    }

    public synchronized void record(HarEntryMeta meta) {
        if (meta == null) return;
        try {
            String dayKey = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(meta.timestampMs));
            JSONObject day = root.optJSONObject(dayKey);
            if (day == null) {
                day = new JSONObject();
                root.put(dayKey, day);
            }
            day.put("requests", day.optLong("requests", 0) + 1);
            day.put("bytes", day.optLong("bytes", 0) + meta.resBytes);
            day.put("durationMs", day.optLong("durationMs", 0) + meta.durationMs);
            if (meta.isFailed()) day.put("failed", day.optLong("failed", 0) + 1);

            incJson(day, "domains", meta.domain.isEmpty() ? "unknown" : meta.domain);
            incJson(day, "statuses", meta.status > 0 ? (meta.status / 100) + "xx" : "Err");
            incJson(day, "categories", meta.category);
            save();
        } catch (Exception ignored) {}
    }

    public synchronized Summary getSummary(int daysBack) {
        Summary s = new Summary();
        long cutoff = daysBack <= 0 ? 0 : System.currentTimeMillis() - (daysBack * 86400_000L);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        Iterator<String> keys = root.keys();
        while (keys.hasNext()) {
            String dk = keys.next();
            try {
                if (cutoff > 0 && sdf.parse(dk).getTime() < cutoff - 86400_000L) continue;
            } catch (Exception ignored) {}
            JSONObject day = root.optJSONObject(dk);
            if (day == null) continue;
            s.requests += day.optLong("requests", 0);
            s.bytes += day.optLong("bytes", 0);
            s.totalDurationMs += day.optLong("durationMs", 0);
            s.failed += day.optLong("failed", 0);
            mergeJson(day.optJSONObject("domains"), s.domains);
            mergeJson(day.optJSONObject("statuses"), s.statuses);
            mergeJson(day.optJSONObject("categories"), s.categories);
        }
        return s;
    }

    public synchronized void clear() {
        root = new JSONObject();
        save();
    }

    private void save() {
        try {
            StorageManager.writeText(file, root.toString());
        } catch (Exception ignored) {}
    }

    private static void incJson(JSONObject parent, String bucket, String key) throws Exception {
        JSONObject map = parent.optJSONObject(bucket);
        if (map == null) {
            map = new JSONObject();
            parent.put(bucket, map);
        }
        map.put(key, map.optInt(key, 0) + 1);
    }

    private static void mergeJson(JSONObject src, Map<String, Integer> dst) {
        if (src == null) return;
        Iterator<String> it = src.keys();
        while (it.hasNext()) {
            String k = it.next();
            dst.put(k, (dst.containsKey(k) ? dst.get(k) : 0) + src.optInt(k, 0));
        }
    }
}
