package com.fs.traceweb.ui.components;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.fs.traceweb.har.HarAnalyzer;
import com.fs.traceweb.theme.ThemeManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class UiComponents {
    private UiComponents() {}

    public static LinearLayout card(Context ctx, ThemeManager theme) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setBackground(theme.cardDrawable());
        int p = theme.dp(14);
        ll.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, theme.dp(12));
        ll.setLayoutParams(lp);
        return ll;
    }

    public static TextView heading(Context ctx, ThemeManager theme, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(theme.textPrimary());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(15));
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, 0, 0, theme.dp(8));
        return tv;
    }

    public static TextView subtext(Context ctx, ThemeManager theme, String text) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(theme.textSecondary());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(12));
        return tv;
    }

    public static TextView badge(Context ctx, ThemeManager theme, String text, int bgColor, int fgColor) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(fgColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(11));
        tv.setTypeface(null, Typeface.BOLD);
        tv.setBackground(theme.pillDrawable(bgColor));
        tv.setPadding(theme.dp(9), theme.dp(4), theme.dp(9), theme.dp(4));
        return tv;
    }

    public static Button primaryButton(Context ctx, ThemeManager theme, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.parseColor("#090E19"));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(13));
        b.setTypeface(null, Typeface.BOLD);
        b.setBackground(theme.buttonDrawable(theme.accent()));
        b.setPadding(theme.dp(12), theme.dp(6), theme.dp(12), theme.dp(6));
        b.setMinimumHeight(theme.dp(38));
        return b;
    }

    public static Button secondaryButton(Context ctx, ThemeManager theme, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(theme.textPrimary());
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(12));
        b.setBackground(theme.rounded(theme.bgSecondary(), theme.border(), 10));
        b.setPadding(theme.dp(10), theme.dp(6), theme.dp(10), theme.dp(6));
        b.setMinimumHeight(theme.dp(36));
        return b;
    }

    public static Button dangerButton(Context ctx, ThemeManager theme, String text) {
        Button b = new Button(ctx);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(12));
        b.setTypeface(null, Typeface.BOLD);
        b.setBackground(theme.buttonDrawable(theme.error()));
        b.setPadding(theme.dp(10), theme.dp(6), theme.dp(10), theme.dp(6));
        b.setMinimumHeight(theme.dp(36));
        return b;
    }

    public static LinearLayout statTile(Context ctx, ThemeManager theme, String label, String value, int valueColor) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setBackground(theme.rounded(theme.inputBg(), theme.border(), 10));
        ll.setPadding(theme.dp(10), theme.dp(8), theme.dp(10), theme.dp(8));

        TextView k = new TextView(ctx);
        k.setText(label);
        k.setTextColor(theme.textSecondary());
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(10));

        TextView v = new TextView(ctx);
        v.setText(value);
        v.setTextColor(valueColor);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.sp(15));
        v.setTypeface(null, Typeface.BOLD);
        v.setPadding(0, theme.dp(2), 0, 0);

        ll.addView(k);
        ll.addView(v);
        return ll;
    }

    public static LinearLayout statRow(Context ctx, ThemeManager theme, LinearLayout left, LinearLayout right) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp1.setMargins(0, 0, theme.dp(6), theme.dp(8));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp2.setMargins(theme.dp(6), 0, 0, theme.dp(8));
        row.addView(left, lp1);
        row.addView(right, lp2);
        return row;
    }

    /**
     * Lightweight horizontal bar chart rendered with Canvas.
     */
    public static class BarChartView extends View {
        private final ThemeManager theme;
        private final List<Map.Entry<String, Integer>> items = new ArrayList<>();
        private final Paint paintBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintVal = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int maxVal = 1;

        public BarChartView(Context ctx, ThemeManager theme, Map<String, Integer> data, int barColor) {
            super(ctx);
            this.theme = theme;
            if (data != null) {
                items.addAll(data.entrySet());
                Collections.sort(items, (a, b) -> Integer.compare(b.getValue(), a.getValue()));
                if (items.size() > 8) items.subList(8, items.size()).clear();
                for (Map.Entry<String, Integer> e : items) {
                    if (e.getValue() > maxVal) maxVal = e.getValue();
                }
            }
            paintBar.setColor(barColor);
            paintBg.setColor(theme.inputBg());
            paintText.setColor(theme.textPrimary());
            paintText.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
            paintVal.setColor(theme.textSecondary());
            paintVal.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
            paintVal.setTextAlign(Paint.Align.RIGHT);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int rowH = theme.dpRaw(26);
            int h = Math.max(rowH, items.size() * rowH + theme.dpRaw(8));
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (items.isEmpty()) {
                canvas.drawText("No data yet", theme.dpRaw(4), theme.dpRaw(18), paintVal);
                return;
            }
            int w = getWidth();
            int rowH = theme.dpRaw(26);
            int barLeft = (int) (w * 0.34f);
            int barRight = w - theme.dpRaw(44);
            int barW = Math.max(20, barRight - barLeft);

            for (int i = 0; i < items.size(); i++) {
                Map.Entry<String, Integer> e = items.get(i);
                int y = i * rowH;
                String label = e.getKey().length() > 18 ? e.getKey().substring(0, 17) + "…" : e.getKey();
                canvas.drawText(label, 0, y + theme.dpRaw(16), paintText);
                RectF bgRect = new RectF(barLeft, y + theme.dpRaw(6), barRight, y + theme.dpRaw(18));
                canvas.drawRoundRect(bgRect, 6, 6, paintBg);
                float frac = Math.max(0.03f, e.getValue() / (float) maxVal);
                RectF fgRect = new RectF(barLeft, y + theme.dpRaw(6), barLeft + barW * frac, y + theme.dpRaw(18));
                canvas.drawRoundRect(fgRect, 6, 6, paintBar);
                canvas.drawText(String.valueOf(e.getValue()), w - theme.dpRaw(2), y + theme.dpRaw(16), paintVal);
            }
        }
    }

    /**
     * Compact waterfall timeline view for HAR Analyzer entries.
     */
    public static class WaterfallView extends View {
        private final ThemeManager theme;
        private final List<HarAnalyzer.AnalyzedEntry> entries;
        private final long maxEnd;
        private final Paint paintText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintBar = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint paintTrack = new Paint(Paint.ANTI_ALIAS_FLAG);

        public WaterfallView(Context ctx, ThemeManager theme, List<HarAnalyzer.AnalyzedEntry> list) {
            super(ctx);
            this.theme = theme;
            this.entries = list.size() > 40 ? list.subList(0, 40) : list;
            long end = 1;
            for (HarAnalyzer.AnalyzedEntry ae : this.entries) {
                long e = ae.startOffsetMs + Math.max(10, ae.durationMs);
                if (e > end) end = e;
            }
            this.maxEnd = end;
            paintText.setColor(theme.textPrimary());
            paintText.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10, getResources().getDisplayMetrics()));
            paintTrack.setColor(theme.inputBg());
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int rowH = theme.dpRaw(22);
            int h = Math.max(rowH, entries.size() * rowH + theme.dpRaw(8));
            setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int rowH = theme.dpRaw(22);
            int left = (int) (w * 0.35f);
            int trackW = Math.max(40, w - left - theme.dpRaw(8));

            for (int i = 0; i < entries.size(); i++) {
                HarAnalyzer.AnalyzedEntry ae = entries.get(i);
                int y = i * rowH;
                String name = ae.domain.isEmpty() ? ae.url : ae.domain;
                if (name.length() > 16) name = name.substring(0, 15) + "…";
                canvas.drawText(ae.status + " " + name, 0, y + theme.dpRaw(14), paintText);
                canvas.drawRoundRect(new RectF(left, y + theme.dpRaw(5), left + trackW, y + theme.dpRaw(15)), 4, 4, paintTrack);

                float x1 = left + (ae.startOffsetMs / (float) maxEnd) * trackW;
                float bw = Math.max(theme.dpRaw(4), (Math.max(10, ae.durationMs) / (float) maxEnd) * trackW);
                float x2 = Math.min(left + trackW, x1 + bw);
                paintBar.setColor(theme.statusColor(ae.status));
                canvas.drawRoundRect(new RectF(x1, y + theme.dpRaw(5), x2, y + theme.dpRaw(15)), 4, 4, paintBar);
            }
        }
    }
}
