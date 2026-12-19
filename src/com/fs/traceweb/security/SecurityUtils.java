package com.fs.traceweb.security;

import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class SecurityUtils {
    private static final Set<String> SENSITIVE_HEADERS = new HashSet<>(Arrays.asList(
            "authorization", "proxy-authorization", "cookie", "set-cookie",
            "x-api-key", "x-auth-token", "x-csrf-token", "x-xsrf-token"
    ));

    private static final Set<String> SENSITIVE_PARAMS = new HashSet<>(Arrays.asList(
            "token", "access_token", "auth", "api_key", "apikey", "key",
            "password", "passwd", "secret", "session", "sessionid", "bearer"
    ));

    private static final String REDACTED = "[REDACTED]";

    private SecurityUtils() {}

    public static boolean isHttpUrl(String url) {
        if (url == null) return false;
        String lower = url.trim().toLowerCase(Locale.US);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    public static boolean isHttps(String url) {
        return url != null && url.trim().toLowerCase(Locale.US).startsWith("https://");
    }

    public static boolean isSafeExternalScheme(String url) {
        if (url == null) return false;
        String l = url.trim().toLowerCase(Locale.US);
        return l.startsWith("mailto:") || l.startsWith("tel:") || l.startsWith("geo:") || l.startsWith("sms:");
    }

    public static String extractDomain(String url) {
        try {
            if (url == null || url.isEmpty()) return "";
            String host = Uri.parse(url).getHost();
            return host != null ? host.toLowerCase(Locale.US) : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static String redactUrl(String rawUrl) {
        if (rawUrl == null || !rawUrl.contains("?")) return rawUrl != null ? rawUrl : "";
        try {
            int qIdx = rawUrl.indexOf('?');
            int hIdx = rawUrl.indexOf('#', qIdx);
            String base = rawUrl.substring(0, qIdx);
            String query = hIdx >= 0 ? rawUrl.substring(qIdx + 1, hIdx) : rawUrl.substring(qIdx + 1);
            String hash = hIdx >= 0 ? rawUrl.substring(hIdx) : "";
            String[] parts = query.split("&");
            StringBuilder sb = new StringBuilder(base).append('?');
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) sb.append('&');
                int eq = parts[i].indexOf('=');
                if (eq > 0) {
                    String k = parts[i].substring(0, eq);
                    if (SENSITIVE_PARAMS.contains(k.toLowerCase(Locale.US))) {
                        sb.append(k).append('=').append(REDACTED);
                    } else {
                        sb.append(parts[i]);
                    }
                } else {
                    sb.append(parts[i]);
                }
            }
            return sb.append(hash).toString();
        } catch (Exception e) {
            return rawUrl;
        }
    }

    public static JSONArray redactHeaders(JSONArray headers) {
        if (headers == null) return new JSONArray();
        JSONArray out = new JSONArray();
        for (int i = 0; i < headers.length(); i++) {
            JSONObject h = headers.optJSONObject(i);
            if (h == null) continue;
            String name = h.optString("name", "");
            String val = h.optString("value", "");
            JSONObject copy = new JSONObject();
            try {
                copy.put("name", name);
                copy.put("value", SENSITIVE_HEADERS.contains(name.toLowerCase(Locale.US)) ? REDACTED : val);
                out.put(copy);
            } catch (Exception ignored) {}
        }
        return out;
    }

    public static boolean isSensitiveHeader(String name) {
        return name != null && SENSITIVE_HEADERS.contains(name.toLowerCase(Locale.US));
    }

    public static String sha256File(File file) {
        try (FileInputStream fis = new FileInputStream(file)) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[16384];
            int n;
            while ((n = fis.read(buf)) != -1) {
                md.update(buf, 0, n);
            }
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format(Locale.US, "%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
