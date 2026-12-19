package com.fs.traceweb.har;

public class HarEntryMeta {
    public final int index;
    public final String method;
    public final String url;
    public final String domain;
    public final int status;
    public final String statusText;
    public final String mime;
    public final String category; // Fetch/XHR, Document, JS, CSS, Image, Font, Media, WebSocket, Other
    public final long resBytes;
    public final long durationMs;
    public final long timestampMs;
    public final long offset;
    public final int length;
    public final boolean isSecure;
    public final String captureSource; // "fetch", "xhr", "navigation", "performance"

    public HarEntryMeta(
            int index,
            String method,
            String url,
            String domain,
            int status,
            String statusText,
            String mime,
            String category,
            long resBytes,
            long durationMs,
            long timestampMs,
            long offset,
            int length,
            boolean isSecure,
            String captureSource
    ) {
        this.index = index;
        this.method = method;
        this.url = url;
        this.domain = domain;
        this.status = status;
        this.statusText = statusText;
        this.mime = mime;
        this.category = category;
        this.resBytes = resBytes;
        this.durationMs = durationMs;
        this.timestampMs = timestampMs;
        this.offset = offset;
        this.length = length;
        this.isSecure = isSecure;
        this.captureSource = captureSource;
    }

    public boolean isSuccess() {
        return status >= 200 && status < 400;
    }

    public boolean isFailed() {
        return status >= 400 || status <= 0;
    }

    public boolean isSlow() {
        return durationMs >= 1000;
    }
}
