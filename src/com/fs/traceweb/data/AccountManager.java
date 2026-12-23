package com.fs.traceweb.data;

import android.graphics.Color;

import com.fs.traceweb.storage.StorageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class AccountManager {
    public static final int[] AVATAR_COLORS = {
            Color.parseColor("#38BDF8"),
            Color.parseColor("#8B5CF6"),
            Color.parseColor("#22C55E"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#EF4444"),
            Color.parseColor("#EC4899"),
            Color.parseColor("#14B8A6"),
            Color.parseColor("#6366F1")
    };

    public static class GoogleAccount {
        public final String id;
        public String email;
        public String displayName;
        public int colorIndex;
        public final String addedAt;
        public String lastUsedAt;
        public boolean active;

        public GoogleAccount(String id, String email, String displayName, int colorIndex, String addedAt, String lastUsedAt, boolean active) {
            this.id = id;
            this.email = email != null ? email.trim() : "";
            this.displayName = (displayName != null && !displayName.trim().isEmpty())
                    ? displayName.trim()
                    : deriveNameFromEmail(this.email);
            this.colorIndex = colorIndex;
            this.addedAt = addedAt;
            this.lastUsedAt = lastUsedAt;
            this.active = active;
        }

        public String getInitial() {
            String src = !displayName.isEmpty() ? displayName : email;
            return src.isEmpty() ? "G" : src.substring(0, 1).toUpperCase(Locale.US);
        }

        public int getColor() {
            int i = Math.max(0, Math.min(colorIndex, AVATAR_COLORS.length - 1));
            return AVATAR_COLORS[i];
        }

        private static String deriveNameFromEmail(String email) {
            if (email == null || email.isEmpty()) return "Google User";
            int at = email.indexOf('@');
            return at > 0 ? email.substring(0, at) : email;
        }
    }

    private final File accountsFile;
    private final List<GoogleAccount> accounts = new ArrayList<>();

    public AccountManager(StorageManager storage) {
        this.accountsFile = new File(storage.getBrowserSessionsDir(), "accounts.json");
        load();
    }

    private synchronized void load() {
        accounts.clear();
        try {
            String raw = StorageManager.readText(accountsFile);
            if (raw.isEmpty()) return;
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                accounts.add(new GoogleAccount(
                        o.optString("id", UUID.randomUUID().toString().substring(0, 8)),
                        o.optString("email", ""),
                        o.optString("displayName", ""),
                        o.optInt("colorIndex", i % AVATAR_COLORS.length),
                        o.optString("addedAt", ""),
                        o.optString("lastUsedAt", ""),
                        o.optBoolean("active", false)
                ));
            }
        } catch (Exception ignored) {
        }
    }

    private synchronized void save() {
        try {
            JSONArray arr = new JSONArray();
            for (GoogleAccount a : accounts) {
                JSONObject o = new JSONObject();
                o.put("id", a.id);
                o.put("email", a.email);
                o.put("displayName", a.displayName);
                o.put("colorIndex", a.colorIndex);
                o.put("addedAt", a.addedAt);
                o.put("lastUsedAt", a.lastUsedAt);
                o.put("active", a.active);
                arr.put(o);
            }
            StorageManager.writeText(accountsFile, arr.toString(2));
        } catch (Exception ignored) {
        }
    }

    public synchronized List<GoogleAccount> getAccounts() {
        return new ArrayList<>(accounts);
    }

    public synchronized GoogleAccount getActiveAccount() {
        for (GoogleAccount a : accounts) {
            if (a.active) return a;
        }
        return accounts.isEmpty() ? null : accounts.get(0);
    }

    public synchronized GoogleAccount addAccount(String email, String displayName, int colorIndex) {
        String cleanEmail = email != null ? email.trim().toLowerCase(Locale.US) : "";
        if (cleanEmail.isEmpty()) return null;

        // If already saved, update and activate it
        for (GoogleAccount existing : accounts) {
            if (cleanEmail.equalsIgnoreCase(existing.email)) {
                if (displayName != null && !displayName.trim().isEmpty()) {
                    existing.displayName = displayName.trim();
                }
                existing.colorIndex = colorIndex;
                setActiveInternal(existing);
                save();
                return existing;
            }
        }

        String now = nowStr();
        GoogleAccount acc = new GoogleAccount(
                UUID.randomUUID().toString().substring(0, 8),
                cleanEmail,
                displayName,
                colorIndex,
                now,
                now,
                true
        );
        for (GoogleAccount a : accounts) a.active = false;
        accounts.add(0, acc);
        save();
        return acc;
    }

    public synchronized void setActive(GoogleAccount target) {
        if (target == null) return;
        setActiveInternal(target);
        save();
    }

    private void setActiveInternal(GoogleAccount target) {
        String now = nowStr();
        for (GoogleAccount a : accounts) {
            a.active = a.id.equals(target.id);
            if (a.active) a.lastUsedAt = now;
        }
    }

    public synchronized void updateAccount(GoogleAccount target, String newName, int newColor) {
        if (target == null) return;
        if (newName != null && !newName.trim().isEmpty()) target.displayName = newName.trim();
        target.colorIndex = newColor;
        save();
    }

    public synchronized void removeAccount(GoogleAccount target) {
        if (target == null) return;
        boolean wasActive = target.active;
        accounts.remove(target);
        if (wasActive && !accounts.isEmpty()) {
            accounts.get(0).active = true;
        }
        save();
    }

    private static String nowStr() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());
    }
}
