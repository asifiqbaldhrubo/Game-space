package com.asif.gamespace;

import android.app.ActivityManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Floating in-game panel. */
public class OverlayService extends Service {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private LinearLayout root, panel, row;
    private ScrollView scroll;
    private int tiles;
    private TextView stats;
    private View crosshair;
    private boolean recording;
    private long start;

    @Override
    public IBinder onBind(Intent i) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "gs", "Game panel", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, new Notification.Builder(this, "gs")
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("Game Space is on").build());
        start = SystemClock.elapsedRealtime();
        wm = getSystemService(WindowManager.class);
        build();
        tick.run();
    }

    private WindowManager.LayoutParams params(int w, int h, int extra) {
        return new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | extra,
                PixelFormat.TRANSLUCENT);
    }

    private void build() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        final WindowManager.LayoutParams lp = params(-2, -2, 0);

        TextView bubble = new TextView(this);
        bubble.setText(" GS ");
        bubble.setTextSize(16);
        bubble.setTextColor(Color.WHITE);
        bubble.setBackground(box(Color.argb(180, 255, 30, 60)));
        bubble.setPadding(20, 20, 20, 20);
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float x, y;
            int startX, startY;
            boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    x = e.getRawX();
                    y = e.getRawY();
                    startX = lp.x;
                    startY = lp.y;
                    moved = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - x, dy = e.getRawY() - y;
                    if (Math.abs(dx) + Math.abs(dy) > 20) moved = true;
                    lp.x = startX + (int) dx;
                    lp.y = startY + (int) dy;
                    wm.updateViewLayout(root, lp);
                } else if (e.getAction() == MotionEvent.ACTION_UP && !moved) {
                    scroll.setVisibility(scroll.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                }
                return true;
            }
        });

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(new Ui.Cut(this, Color.argb(240, 45, 8, 22), Color.argb(240, 10, 10, 16), Ui.RED));
        panel.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 14));
        panel.addView(Ui.text(this, "GAME SPACE", 18, Ui.RED, true));
        stats = new TextView(this);
        stats.setTextColor(Color.WHITE);
        panel.addView(stats);
        add("Clean RAM", v -> shell("am kill-all", "Background apps closed"));
        add("Screenshot", v -> {
            scroll.setVisibility(View.GONE);
            ui.postDelayed(() -> shell("screencap -p /sdcard/Pictures/GS_"
                    + System.currentTimeMillis() + ".png", "Saved to Pictures"), 300);
        });
        add("Record", v -> {
            TextView b = (TextView) v;
            if (!Shell.ready()) {
                toast("Shizuku is off");
            } else if (!recording) {
                recording = true;
                b.setText("Stop rec");
                Shell.BG.execute(() -> {
                    Shell.run("screenrecord /sdcard/Movies/GS_" + System.currentTimeMillis() + ".mp4");
                    ui.post(() -> {
                        recording = false;
                        b.setText("Record");
                        toast("Recording saved to Movies");
                    });
                });
            } else {
                Shell.BG.execute(() -> Shell.run("pkill -2 screenrecord"));
            }
        });
        add("Crosshair", v -> toggleCrosshair());
        add("Exit", v -> stopSelf());

        root.addView(bubble, new LinearLayout.LayoutParams(-2, -2));
        scroll = new ScrollView(this);
        scroll.addView(panel);
        scroll.setVisibility(View.GONE);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.dp(this, 270), -2));
        wm.addView(root, lp);
    }

    private void toggleCrosshair() {
        if (crosshair != null) {
            wm.removeView(crosshair);
            crosshair = null;
            return;
        }
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(Color.GREEN);
        crosshair = new View(this);
        crosshair.setBackground(dot);
        WindowManager.LayoutParams lp = params(12, 12, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        lp.alpha = 0.8f;
        wm.addView(crosshair, lp);
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
            getSystemService(ActivityManager.class).getMemoryInfo(mem);
            Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int level = bat == null ? 0 : bat.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
            int temp = bat == null ? 0 : bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            long sec = (SystemClock.elapsedRealtime() - start) / 1000;
            stats.setText("RAM free: " + mem.availMem / 1048576 + " MB\nBattery: " + level + "%  "
                    + temp / 10f + "\u00b0C\nPlaying: " + sec / 60 + " min");
            ui.postDelayed(this, 2000);
        }
    };

    private void add(String label, View.OnClickListener l) {
        if (tiles++ % 2 == 0) {
            row = new LinearLayout(this);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = Ui.dp(this, 8);
            panel.addView(row, rp);
        }
        TextView b = Ui.button(this, label, Color.rgb(48, 48, 66), Color.rgb(24, 24, 36), l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
        row.addView(b, lp);
    }

    private void shell(String cmd, String done) {
        if (!Shell.ready()) {
            toast("Shizuku is off");
            return;
        }
        Shell.BG.execute(() -> {
            Shell.run(cmd);
            ui.post(() -> toast(done));
        });
    }

    private GradientDrawable box(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(30);
        return g;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (crosshair != null) wm.removeView(crosshair);
        wm.removeView(root);
        if (recording) Shell.BG.execute(() -> Shell.run("pkill -2 screenrecord"));
        Shell.BG.execute(() -> Boost.restore(getApplicationContext()));
        super.onDestroy();
    }
}
