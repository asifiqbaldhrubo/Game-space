package com.asif.gamespace;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

/** Shared look: angled cards, neon buttons, ring gauges. */
final class Ui {
    static final int RED = Color.rgb(255, 34, 68);
    static final int CYAN = Color.rgb(0, 224, 255);
    static final int BG = Color.rgb(7, 7, 12);
    static final int CARD = Color.rgb(22, 22, 32);
    static final int DIM = Color.rgb(140, 140, 160);

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static TextView text(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC));
        return t;
    }

    static TextView button(Context c, String label, int from, int to, View.OnClickListener l) {
        TextView b = text(c, label, 15, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setLetterSpacing(0.08f);
        b.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        b.setBackground(new Cut(c, from, to, 0));
        b.setOnClickListener(l);
        return b;
    }

    /** Rectangle with two cut corners, a gradient fill and an optional outline. */
    static final class Cut extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int from, to, stroke;
        private final float cut;

        Cut(Context c, int from, int to, int stroke) {
            this.from = from;
            this.to = to;
            this.stroke = stroke;
            cut = dp(c, 14);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(dp(c, 1.5f));
            line.setColor(stroke);
        }

        @Override
        public void draw(Canvas canvas) {
            RectF r = new RectF(getBounds());
            r.inset(line.getStrokeWidth(), line.getStrokeWidth());
            Path p = new Path();
            p.moveTo(r.left + cut, r.top);
            p.lineTo(r.right, r.top);
            p.lineTo(r.right, r.bottom - cut);
            p.lineTo(r.right - cut, r.bottom);
            p.lineTo(r.left, r.bottom);
            p.lineTo(r.left, r.top + cut);
            p.close();
            fill.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom,
                    from, to, Shader.TileMode.CLAMP));
            canvas.drawPath(p, fill);
            if (stroke != 0) canvas.drawPath(p, line);
        }

        @Override
        public void setAlpha(int a) {
            fill.setAlpha(a);
        }

        @Override
        public void setColorFilter(ColorFilter f) {
            fill.setColorFilter(f);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** Circular gauge with a value in the middle and a label under it. */
    static final class Gauge extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String label;
        private final int color;
        private String value = "-";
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
            float size = Math.min(getWidth(), getHeight() - dp(getContext(), 18));
            float stroke = size * 0.08f;
            float left = (getWidth() - size) / 2f;
            RectF r = new RectF(left + stroke, stroke, left + size - stroke, size - stroke);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(stroke);
            p.setColor(Color.rgb(44, 44, 60));
            canvas.drawArc(r, 135, 270, false, p);
            p.setColor(color);
            canvas.drawArc(r, 135, 270 * part, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setColor(Color.WHITE);
            p.setTextSize(size * 0.2f);
            canvas.drawText(value, getWidth() / 2f, size / 2f + size * 0.07f, p);
            p.setColor(DIM);
            p.setTextSize(dp(getContext(), 11));
            canvas.drawText(label, getWidth() / 2f, size + dp(getContext(), 12), p);
        }
    }
}
