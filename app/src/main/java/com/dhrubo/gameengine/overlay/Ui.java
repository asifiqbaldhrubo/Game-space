package com.dhrubo.gameengine.overlay;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;

/** "Liquid glass" look shared by the app and the in-game panel. */
final class Ui {
    static final int BLUE = Color.rgb(124, 108, 240);
    static final int MINT = Color.rgb(99, 230, 190);
    static final int ORANGE = Color.rgb(255, 176, 64);
    static final int DIM = Color.argb(170, 235, 235, 245);

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Translucent surface with a bright rim. */
    static GradientDrawable glass(Context c, float radius, boolean dark) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, dark
                ? new int[]{Color.argb(235, 52, 56, 74), Color.argb(225, 22, 24, 36)}
                : new int[]{Color.argb(58, 255, 255, 255), Color.argb(18, 255, 255, 255)});
        g.setCornerRadius(dp(c, radius));
        g.setStroke(dp(c, 1), Color.argb(70, 255, 255, 255));
        return g;
    }

    static GradientDrawable solid(Context c, float radius, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radius));
        return g;
    }

    static TextView text(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    static TextView pill(Context c, String label, boolean on, View.OnClickListener l) {
        TextView b = text(c, label, 14, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 14), dp(c, 11), dp(c, 14), dp(c, 11));
        b.setBackground(on ? solid(c, 40, BLUE) : glass(c, 40, false));
        b.setOnClickListener(l);
        return b;
    }

    /** iOS-style segmented control. */
    static LinearLayout segments(Context c, String[] labels, int selected, IntConsumer pick) {
        LinearLayout row = new LinearLayout(c);
        row.setBackground(solid(c, 40, Color.argb(45, 255, 255, 255)));
        row.setPadding(dp(c, 3), dp(c, 3), dp(c, 3), dp(c, 3));
        TextView[] items = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int n = i;
            items[i] = text(c, labels[i], 13, Color.WHITE, true);
            items[i].setGravity(Gravity.CENTER);
            items[i].setPadding(0, dp(c, 9), 0, dp(c, 9));
            items[i].setOnClickListener(v -> {
                for (int k = 0; k < items.length; k++) {
                    items[k].setBackground(k == n ? solid(c, 40, BLUE) : null);
                }
                pick.accept(n);
            });
            if (i == selected) items[i].setBackground(solid(c, 40, BLUE));
            row.addView(items[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        return row;
    }

    /** Refresh rates the screen supports, lowest first. */
    static List<Integer> rates(Display d) {
        List<Integer> out = new ArrayList<>();
        for (Display.Mode m : d.getSupportedModes()) {
            int hz = Math.round(m.getRefreshRate());
            if (!out.contains(hz)) out.add(hz);
        }
        Collections.sort(out);
        return out;
    }

    /** Ring gauge with a value in the middle. */
    static final class Gauge extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String label;
        private final int color;
        private String value = "--";
        private float part;

        Gauge(Context c, String label, int color) {
            super(c);
            this.label = label;
            this.color = color;
        }

        void set(String value, float part) {
            this.value = value;
            this.part = Math.max(0, Math.min(1, part));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float size = Math.min(getWidth(), getHeight());
            float stroke = size * 0.08f;
            float left = (getWidth() - size) / 2f;
            float top = (getHeight() - size) / 2f;
            RectF r = new RectF(left + stroke, top + stroke, left + size - stroke, top + size - stroke);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(stroke);
            p.setColor(Color.argb(45, 255, 255, 255));
            canvas.drawArc(r, 135, 270, false, p);
            p.setColor(color);
            p.setShader(new LinearGradient(r.left, r.bottom, r.right, r.top,
                    color, Color.WHITE, Shader.TileMode.CLAMP));
            canvas.drawArc(r, 135, 270 * part, false, p);
            p.setShader(null);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(Color.WHITE);
            p.setTextSize(size * 0.23f);
            canvas.drawText(value, getWidth() / 2f, top + size * 0.56f, p);
            p.setColor(DIM);
            p.setTextSize(size * 0.12f);
            canvas.drawText(label, getWidth() / 2f, top + size * 0.75f, p);
        }
    }
}
