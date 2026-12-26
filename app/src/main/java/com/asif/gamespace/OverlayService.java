package com.asif.gamespace;

import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

/** In-game side panel: performance page, tools page and app shortcuts. */
public class OverlayService extends Service {
    private static final String[] APPS = {"com.whatsapp", "com.facebook.orca",
            "org.telegram.messenger", "com.instagram.android"};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private WindowManager wm;
    private WindowManager.LayoutParams lp;
    private LinearLayout root, panel, page;
    private TextView handle, liveHz, info;
    private Ui.Gauge cpu, fps, ram;
    private View crosshair;
    private String pkg = "";
    private int tab;
    private volatile boolean sampling;
    private boolean recording, keepOn;
    private long start, lastTotal, lastIdle;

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
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        if (intent != null && intent.getStringExtra("pkg") != null) {
            pkg = intent.getStringExtra("pkg");
        }
        if (root == null) {
            build();
            tick.run();
        }
        requestRate(Boost.prefs(this).getInt(pkg + ".hz", 0));
        return START_NOT_STICKY;
    }

    private Display display() {
        return getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
    }

    private int dp(float v) {
        return Ui.dp(this, v);
    }

    private void build() {
        root = new LinearLayout(this);
        lp = new WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;

        handle = new TextView(this);
        handle.setBackground(Ui.solid(this, 6, Color.argb(90, 255, 255, 255)));
        handle.setOnClickListener(v -> open(true));
        root.addView(handle, new LinearLayout.LayoutParams(dp(5), dp(48)));

        panel = new LinearLayout(this);
        panel.setVisibility(View.GONE);
        root.addView(panel);
        root.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_OUTSIDE) open(false);
            return false;
        });
        wm.addView(root, lp);
    }

    private void open(boolean yes) {
        handle.setVisibility(yes ? View.GONE : View.VISIBLE);
        panel.setVisibility(yes ? View.VISIBLE : View.GONE);
        if (yes) render();
    }

    private void render() {
        panel.removeAllViews();
        cpu = null;
        liveHz = null;
        int height = Math.min(getResources().getDisplayMetrics().heightPixels - dp(20), dp(370));

        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setGravity(Gravity.CENTER_HORIZONTAL);
        rail.setPadding(0, dp(10), 0, dp(10));
        rail.addView(railItem("\u26a1\nBoost", 0));
        rail.addView(railItem("\u25a6\nTools", 1));
        PackageManager pm = getPackageManager();
        for (String app : APPS) {
            Intent open = pm.getLaunchIntentForPackage(app);
            if (open == null) continue;
            try {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(pm.getApplicationIcon(app));
                icon.setOnClickListener(v -> smallWindow(open));
                LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(dp(38), dp(38));
                ip.topMargin = dp(10);
                rail.addView(icon, ip);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        ScrollView railScroll = new ScrollView(this);
        railScroll.setBackground(Ui.glass(this, 30, true));
        railScroll.addView(rail);
        panel.addView(railScroll, dp(64), height);

        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(14), dp(14), dp(14), dp(14));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.glass(this, 30, true));
        scroll.addView(page);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(290), height);
        sp.leftMargin = dp(8);
        panel.addView(scroll, sp);

        if (tab == 0) performance();
        else tools();
    }

    private TextView railItem(String label, int n) {
        TextView t = Ui.text(this, label, 12, tab == n ? Ui.BLUE : Ui.DIM, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(8), 0, dp(8));
        t.setOnClickListener(v -> {
            tab = n;
            render();
        });
        return t;
    }

    private void section(View v, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(top);
        page.addView(v, p);
    }

    private void performance() {
        LinearLayout gauges = new LinearLayout(this);
        cpu = new Ui.Gauge(this, "CPU", Ui.ORANGE);
        fps = new Ui.Gauge(this, "FPS", Ui.MINT);
        ram = new Ui.Gauge(this, "RAM", Ui.BLUE);
        for (Ui.Gauge g : new Ui.Gauge[]{cpu, fps, ram}) {
            gauges.addView(g, new LinearLayout.LayoutParams(0, dp(84), 1));
        }
        section(gauges, 0);
        liveHz = Ui.text(this, "", 16, Ui.MINT, true);
        liveHz.setGravity(Gravity.CENTER);
        section(liveHz, 6);
        info = Ui.text(this, "", 12, Ui.DIM, false);
        info.setGravity(Gravity.CENTER);
        section(info, 2);
        showHz();

        section(Ui.text(this, "Performance", 14, Color.WHITE, true), 14);
        section(Ui.segments(this, new String[]{"Saver", "Balanced", "Boost"},
                Boost.prefs(this).getInt(pkg + ".mode", 2), n -> {
                    Boost.prefs(this).edit().putInt(pkg + ".mode", n).apply();
                    withShizuku(() -> Boost.setMode(pkg, n));
                }), 6);

        List<Integer> rates = Ui.rates(display());
        String[] labels = new String[rates.size() + 1];
        labels[0] = "Auto";
        for (int i = 0; i < rates.size(); i++) labels[i + 1] = rates.get(i) + " Hz";
        int saved = Boost.prefs(this).getInt(pkg + ".hz", 0);
        section(Ui.text(this, "Refresh rate", 14, Color.WHITE, true), 14);
        section(Ui.segments(this, labels, rates.indexOf(saved) + 1, n -> {
            int hz = n == 0 ? 0 : rates.get(n - 1);
            Boost.prefs(this).edit().putInt(pkg + ".hz", hz).apply();
            requestRate(hz);
            withShizuku(() -> {
                if (hz > 0) Boost.setRate(this, hz);
                else Boost.resetRate(this);
            });
        }), 6);

        section(Ui.text(this, "Brightness", 14, Color.WHITE, true), 14);
        SeekBar light = new SeekBar(this);
        light.setMax(100);
        light.setProgress(60);
        light.setOnSeekBarChangeListener(onRelease(n -> withShizuku(() -> {
            Shell.run("settings put system screen_brightness_mode 0");
            Shell.run("cmd display set-brightness " + Math.max(2, n) / 100f);
        })));
        section(light, 4);

        AudioManager audio = getSystemService(AudioManager.class);
        section(Ui.text(this, "Game volume", 14, Color.WHITE, true), 10);
        SeekBar volume = new SeekBar(this);
        volume.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        volume.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
        volume.setOnSeekBarChangeListener(onRelease(
                n -> audio.setStreamVolume(AudioManager.STREAM_MUSIC, n, 0)));
        section(volume, 4);
    }

    private SeekBar.OnSeekBarChangeListener onRelease(java.util.function.IntConsumer done) {
        return new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int n, boolean user) {
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                done.accept(s.getProgress());
            }
        };
    }

    private LinearLayout row;
    private int tiles;

    private void tools() {
        tiles = 0;
        boolean dnd = getSystemService(NotificationManager.class).getCurrentInterruptionFilter()
                > NotificationManager.INTERRUPTION_FILTER_ALL;
        tile("Do Not Disturb", dnd, () -> {
            withShizuku(() -> Shell.run("cmd notification set_dnd " + (dnd ? "off" : "priority")));
            ui.postDelayed(this::refresh, 800);
        });
        tile("Rotation lock", false, () -> withShizuku(() -> {
            String auto = Shell.run("settings get system accelerometer_rotation");
            Shell.run("settings put system accelerometer_rotation " + (auto.equals("1") ? 0 : 1));
            ui.post(() -> toast(auto.equals("1") ? "Rotation locked" : "Auto-rotate on"));
        }));
        tile("Keep screen on", keepOn, () -> {
            keepOn = !keepOn;
            if (keepOn) lp.flags |= WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
            else lp.flags &= ~WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
            wm.updateViewLayout(root, lp);
            refresh();
        });
        tile("Clean RAM", false, () -> withShizuku(() -> {
            Shell.run("am kill-all");
            ui.post(() -> toast("Background apps closed"));
        }));
        tile("Screenshot", false, () -> {
            open(false);
            ui.postDelayed(() -> withShizuku(() -> {
                Shell.run("screencap -p /sdcard/Pictures/GS_" + System.currentTimeMillis() + ".png");
                ui.post(() -> toast("Saved to Pictures"));
            }), 400);
        });
        tile(recording ? "Stop recording" : "Record", recording, this::record);
        tile("Crosshair", crosshair != null, () -> {
            toggleCrosshair();
            refresh();
        });
        tile("Exit game mode", false, this::stopSelf);
    }

    private void tile(String label, boolean on, Runnable action) {
        if (tiles++ % 2 == 0) {
            row = new LinearLayout(this);
            row.setBaselineAligned(false);
            section(row, 8);
        }
        TextView t = Ui.pill(this, label, on, v -> action.run());
        t.setMinHeight(dp(68));
        t.setBackground(on ? Ui.solid(this, 22, Ui.BLUE) : Ui.glass(this, 22, false));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMargins(dp(4), 0, dp(4), 0);
        row.addView(t, p);
    }

    private void refresh() {
        if (panel != null && panel.getVisibility() == View.VISIBLE) render();
    }

    private void record() {
        if (!Shell.ready()) {
            toast("Shizuku is off");
        } else if (!recording) {
            recording = true;
            open(false);
            Shell.BG.execute(() -> {
                Shell.run("screenrecord /sdcard/Movies/GS_" + System.currentTimeMillis() + ".mp4");
                ui.post(() -> {
                    recording = false;
                    toast("Recording saved to Movies");
                });
            });
        } else {
            Shell.BG.execute(() -> Shell.run("pkill -2 screenrecord"));
        }
    }

    private void smallWindow(Intent app) {
        open(false);
        ActivityOptions o = ActivityOptions.makeBasic();
        int w = getResources().getDisplayMetrics().widthPixels;
        int h = getResources().getDisplayMetrics().heightPixels;
        o.setLaunchBounds(new android.graphics.Rect(w / 2, h / 12, w - w / 20, h * 11 / 12));
        String target = app.getComponent().flattenToShortString();
        if (Shell.ready()) {
            Shell.BG.execute(() -> Shell.run("am start --windowingMode 5 -n '" + target + "'"));
        } else {
            startActivity(app.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), o.toBundle());
        }
    }

    /** Asks the display for this rate through the overlay window itself. */
    private void requestRate(int hz) {
        Display d = display();
        Display.Mode now = d.getMode();
        lp.preferredDisplayModeId = 0;
        for (Display.Mode m : d.getSupportedModes()) {
            if (hz > 0 && Math.round(m.getRefreshRate()) == hz
                    && m.getPhysicalWidth() == now.getPhysicalWidth()
                    && m.getPhysicalHeight() == now.getPhysicalHeight()) {
                lp.preferredDisplayModeId = m.getModeId();
            }
        }
        lp.preferredRefreshRate = hz;
        wm.updateViewLayout(root, lp);
    }

    private void showHz() {
        if (liveHz != null) {
            liveHz.setText("Screen now: " + Math.round(display().getRefreshRate()) + " Hz");
        }
    }

    private void withShizuku(Runnable job) {
        if (!Shell.ready()) {
            toast("Shizuku is off");
            return;
        }
        Shell.BG.execute(() -> {
            if (Boost.prefs(this).getString("active", null) == null) {
                Boost.apply(getApplicationContext(), pkg);
            }
            job.run();
        });
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            ui.postDelayed(this, 1000);
            if (panel.getVisibility() != View.VISIBLE || cpu == null) return;
            showHz();
            ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
            getSystemService(ActivityManager.class).getMemoryInfo(mem);
            float used = 1 - (float) mem.availMem / mem.totalMem;
            ram.set(Math.round(used * 100) + "%", used);
            Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bat != null) {
                info.setText("Battery " + bat.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) + "%  \u00b7  "
                        + bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f + "\u00b0C  \u00b7  "
                        + (SystemClock.elapsedRealtime() - start) / 60000 + " min");
            }
            if (Shell.ready() && !sampling) {
                sampling = true;
                Shell.BG.execute(OverlayService.this::sample);
            }
        }
    };

    /** CPU load and game FPS, read with shell permission. */
    private void sample() {
        try {
            String[] f = Shell.run("head -1 /proc/stat").split("\\s+");
            long total = 0;
            for (int i = 1; i < f.length && i <= 8; i++) total += Long.parseLong(f[i]);
            long idle = Long.parseLong(f[4]) + Long.parseLong(f[5]);
            float load = lastTotal == 0 || total == lastTotal ? -1
                    : 1 - (float) (idle - lastIdle) / (total - lastTotal);
            lastTotal = total;
            lastIdle = idle;

            String frames = Shell.run("L=$(dumpsys SurfaceFlinger --list | grep -F '" + pkg
                    + "' | grep -F SurfaceView | grep -F BLAST | head -1"
                    + " | sed 's/^RequestedLayerState{//; s/ parentId=.*//');"
                    + " dumpsys SurfaceFlinger --latency \"$L\"");
            int count = countLastSecond(frames);
            ui.post(() -> {
                if (cpu == null) return;
                if (load >= 0) cpu.set(Math.round(load * 100) + "%", load);
                if (count > 0) fps.set(String.valueOf(count), count / 120f);
                else fps.set("--", 0);
            });
        } catch (RuntimeException ignored) {
            // This phone reports the numbers differently; the gauges stay blank.
        } finally {
            sampling = false;
        }
    }

    private static int countLastSecond(String latency) {
        String[] lines = latency.split("\n");
        long[] times = new long[lines.length];
        long newest = 0;
        for (int i = 1; i < lines.length; i++) {
            String[] c = lines[i].trim().split("\\s+");
            if (c.length < 3 || !c[1].matches("[0-9]{1,18}")) continue;
            times[i] = Long.parseLong(c[1]);
            newest = Math.max(newest, times[i]);
        }
        int n = 0;
        for (long t : times) if (t > 0 && newest - t < 1_000_000_000L) n++;
        return n;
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
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(12, 12,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT);
        p.alpha = 0.8f;
        wm.addView(crosshair, p);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroy() {
        ui.removeCallbacksAndMessages(null);
        if (crosshair != null) wm.removeView(crosshair);
        if (root != null) wm.removeView(root);
        if (recording) Shell.BG.execute(() -> Shell.run("pkill -2 screenrecord"));
        Shell.BG.execute(() -> Boost.restore(getApplicationContext()));
        super.onDestroy();
    }
}
