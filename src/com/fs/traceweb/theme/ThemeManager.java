package com.fs.traceweb.theme;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

import com.fs.traceweb.settings.SettingsManager;

public class ThemeManager {
    public static final String[] ACCENT_NAMES = {"Sky Cyan", "Violet", "Emerald", "Amber", "Rose", "Indigo"};
    public static final int[] ACCENT_COLORS = {
            Color.parseColor("#38BDF8"),
            Color.parseColor("#8B5CF6"),
            Color.parseColor("#22C55E"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#EF4444"),
            Color.parseColor("#6366F1")
    };

    public static final String[] TOOLBAR_NAMES = {"Default", "Deep Navy", "Slate", "Midnight", "Charcoal"};
    public static final String[] TOOLBAR_DARK_HEX = {"#111827", "#0B1220", "#1E293B", "#05070E", "#18181B"};

    private final Context context;
    private final SettingsManager settings;

    public ThemeManager(Context context, SettingsManager settings) {
        this.context = context;
        this.settings = settings;
    }

    public boolean isDark() {
        String mode = settings.getThemeMode();
        if (SettingsManager.THEME_LIGHT.equals(mode)) return false;
        if (SettingsManager.THEME_SYSTEM.equals(mode)) {
            int uiMode = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
            return uiMode == Configuration.UI_MODE_NIGHT_YES;
        }
        return true;
    }

    public boolean isAmoled() {
        return SettingsManager.THEME_AMOLED.equals(settings.getThemeMode());
    }

    public int bg() {
        if (isAmoled()) return Color.parseColor("#000000");
        return isDark() ? Color.parseColor("#090E19") : Color.parseColor("#F1F5F9");
    }

    public int bgSecondary() {
        if (isAmoled()) return Color.parseColor("#08080A");
        return isDark() ? Color.parseColor("#111827") : Color.parseColor("#E2E8F0");
    }

    public int toolbarBg() {
        if (!isDark()) return Color.parseColor("#FFFFFF");
        if (isAmoled()) return Color.parseColor("#050507");
        int idx = Math.max(0, Math.min(settings.getToolbarColorIndex(), TOOLBAR_DARK_HEX.length - 1));
        return Color.parseColor(TOOLBAR_DARK_HEX[idx]);
    }

    public int cardBg() {
        if (isAmoled()) return Color.parseColor("#0F1117");
        return isDark() ? Color.parseColor("#172033") : Color.parseColor("#FFFFFF");
    }

    public int inputBg() {
        if (isAmoled()) return Color.parseColor("#12141C");
        return isDark() ? Color.parseColor("#0F172A") : Color.parseColor("#F8FAFC");
    }

    public int border() {
        if (isAmoled()) return Color.parseColor("#1F2937");
        return isDark() ? Color.parseColor("#243044") : Color.parseColor("#CBD5E1");
    }

    public int textPrimary() {
        return isDark() ? Color.parseColor("#F8FAFC") : Color.parseColor("#0F172A");
    }

    public int textSecondary() {
        return isDark() ? Color.parseColor("#94A3B8") : Color.parseColor("#475569");
    }

    public int accent() {
        int idx = Math.max(0, Math.min(settings.getAccentIndex(), ACCENT_COLORS.length - 1));
        return ACCENT_COLORS[idx];
    }

    public int secondaryAccent() { return Color.parseColor("#8B5CF6"); }
    public int success() { return Color.parseColor("#22C55E"); }
    public int warning() { return Color.parseColor("#F59E0B"); }
    public int error() { return Color.parseColor("#EF4444"); }

    public int statusColor(int code) {
        if (code >= 200 && code < 300) return success();
        if (code >= 300 && code < 400) return accent();
        if (code >= 400 && code < 500) return warning();
        if (code >= 500 || code <= 0) return error();
        return textSecondary();
    }

    public int dp(int v) {
        float scale = settings.isCompactMode() ? 0.85f : 1.0f;
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v * scale, context.getResources().getDisplayMetrics()));
    }

    public int dpRaw(int v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.getResources().getDisplayMetrics()));
    }

    public float sp(float baseSp) {
        return baseSp * settings.getFontScale();
    }

    public GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dpRaw(radiusDp));
        if (stroke != Color.TRANSPARENT) {
            d.setStroke(dpRaw(1), stroke);
        }
        return d;
    }

    public GradientDrawable cardDrawable() {
        return rounded(cardBg(), border(), 14);
    }

    public GradientDrawable inputDrawable() {
        return rounded(inputBg(), border(), 10);
    }

    public GradientDrawable pillDrawable(int fill) {
        return rounded(fill, Color.TRANSPARENT, 99);
    }

    public GradientDrawable buttonDrawable(int fill) {
        return rounded(fill, Color.TRANSPARENT, 10);
    }
}
