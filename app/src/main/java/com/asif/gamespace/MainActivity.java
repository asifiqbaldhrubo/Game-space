package com.asif.gamespace;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Switch;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final String SHIZUKU = "moe.shizuku.privileged.api";
    private LinearLayout list;
    private Ui.Gauge ram, temp, battery, screen;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Shizuku.OnBinderReceivedListener arrived = () -> runOnUiThread(this::draw);
    private final Shizuku.OnBinderDeadListener died = () -> runOnUiThread(this::draw);
    private final Shizuku.OnRequestPermissionResultListener answered =
            (code, result) -> runOnUiThread(this::draw);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(36), dp(16), dp(32));
        ScrollView s = new ScrollView(this);
        s.setBackground(backdrop());
        s.addView(list);
        setContentView(s);
        Shizuku.addBinderReceivedListenerSticky(arrived);
        Shizuku.addBinderDeadListener(died);
        Shizuku.addRequestPermissionResultListener(answered);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
        }
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeBinderReceivedListener(arrived);
        Shizuku.removeBinderDeadListener(died);
        Shizuku.removeRequestPermissionResultListener(answered);
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        draw();
        tick.run();
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(tick);
        super.onPause();
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            ui.removeCallbacks(this);
            stats();
            ui.postDelayed(this, 2000);
        }
    };

    /** Soft colour blobs for the glass cards to sit on. */
    private Drawable backdrop() {
        int[][] blobs = {{94, 92, 230}, {10, 132, 255}, {191, 90, 242}};
        float[][] at = {{0.05f, 0.05f}, {1f, 0.4f}, {0.1f, 0.95f}};
        Drawable[] layers = new Drawable[blobs.length + 1];
        layers[0] = new ColorDrawable(Color.rgb(9, 10, 20));
        for (int i = 0; i < blobs.length; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
            g.setGradientRadius(dp(300));
            g.setGradientCenter(at[i][0], at[i][1]);
            g.setColors(new int[]{Color.argb(150, blobs[i][0], blobs[i][1], blobs[i][2]),
                    Color.TRANSPARENT});
            layers[i + 1] = g;
        }
        return new LayerDrawable(layers);
    }

    private void stats() {
        if (ram == null) return;
        float hz = getDisplay().getRefreshRate();
        screen.set(String.valueOf(Math.round(hz)), hz / 144f);
        ActivityManager.MemoryInfo mem = new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(mem);
        float used = 1 - (float) mem.availMem / mem.totalMem;
        ram.set(Math.round(used * 100) + "%", used);
        Intent bat = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bat == null) return;
        int level = bat.getIntExtra(BatteryManager.EXTRA_LEVEL, 0);
        float t = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        temp.set(Math.round(t) + "\u00b0C", t / 50);
        battery.set(level + "%", level / 100f);
    }

    private void draw() {
        list.removeAllViews();
        list.addView(Ui.text(this, "Game Space", 34, Color.WHITE, true));
        list.addView(Ui.text(this, "Play smoother. Stay focused.", 14, Ui.DIM, false));

        LinearLayout gauges = new LinearLayout(this);
        gauges.setBackground(Ui.glass(this, 28, false));
        gauges.setPadding(dp(8), dp(14), dp(8), dp(14));
        screen = new Ui.Gauge(this, "Hz", Ui.MINT);
        ram = new Ui.Gauge(this, "RAM", Ui.BLUE);
        temp = new Ui.Gauge(this, "TEMP", Ui.ORANGE);
        battery = new Ui.Gauge(this, "BATT", Color.rgb(191, 90, 242));
        for (Ui.Gauge g : new Ui.Gauge[]{screen, ram, temp, battery}) {
            gauges.addView(g, new LinearLayout.LayoutParams(0, dp(78), 1));
        }
        add(gauges, 16);
        stats();

        connectionCard();
        if (!Settings.canDrawOverlays(this)) {
            add(Ui.pill(this, "Allow floating panel", true,
                    v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())))), 12);
        }

        add(Ui.text(this, "Library", 22, Color.WHITE, true), 24);
        PackageManager pm = getPackageManager();
        for (String pkg : games()) {
            try {
                ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(14), dp(14), dp(14), dp(14));
                row.setBackground(Ui.glass(this, 28, false));
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(pm.getApplicationIcon(info));
                row.addView(icon, dp(56), dp(56));
                TextView name = Ui.text(this, pm.getApplicationLabel(info).toString(), 17,
                        Color.WHITE, true);
                name.setPadding(dp(12), 0, dp(8), 0);
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                row.addView(Ui.pill(this, "\u2699", false, v -> tune(pkg)));
                LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2);
                pp.leftMargin = dp(8);
                row.addView(Ui.pill(this, "Play", true, v -> launch(pkg)), pp);
                add(row, 10);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        add(Ui.pill(this, "+ Add game", false, v -> addGame()), 16);
        add(Ui.pill(this, "Test Shizuku and display", false, v -> report()), 8);
        add(Ui.pill(this, "Stop and restore settings", false, v -> {
            stopService(new Intent(this, OverlayService.class));
            Shell.BG.execute(() -> Boost.restore(getApplicationContext()));
            toast(Shell.ready() ? "Restoring settings" : "Connect Shizuku to restore settings");
        }), 8);
    }

    /** Shows what Shizuku really returns, plus this phone's refresh-rate settings. */
    private void report() {
        Shell.BG.execute(() -> {
            String out = "Shizuku running: " + Shizuku.pingBinder()
                    + "\nPermission: " + Shell.ready()
                    + "\nShell: " + Shell.run("id -un")
                    + "\nError: " + Shell.lastError
                    + "\nPhone: " + Build.MODEL + ", Android " + Build.VERSION.RELEASE
                    + "\nModes: " + Ui.rates(getDisplay()) + " Hz\n\n"
                    + Shell.run("for t in system global secure; do settings list $t"
                    + " | grep -i -e refresh -e fps | sed \"s/^/$t: /\"; done");
            runOnUiThread(() -> new AlertDialog.Builder(this).setTitle("Report")
                    .setMessage(out).setPositiveButton("OK", null).show());
        });
    }

    private void connectionCard() {
        boolean installed = getPackageManager().getLaunchIntentForPackage(SHIZUKU) != null;
        boolean running = Shizuku.pingBinder();
        boolean ok = Shell.ready();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(14), dp(18), dp(14));
        card.setBackground(Ui.glass(this, 28, false));
        card.addView(Ui.text(this, ok ? "\u25cf Shizuku connected" : "\u25cf Shizuku not connected",
                16, ok ? Ui.MINT : Ui.ORANGE, true));
        if (!ok) {
            String help = !installed ? "Step 1: install the Shizuku app."
                    : !running ? "Step 2: open Shizuku and start it with Wireless debugging, then come back."
                    : "Step 3: allow Game Space to use Shizuku.";
            card.addView(Ui.text(this, help, 14, Ui.DIM, false));
            String label = !installed ? "Get Shizuku" : !running ? "Open Shizuku" : "Connect";
            TextView go = Ui.pill(this, label, true, v -> connect());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(10);
            card.addView(go, lp);
        }
        add(card, 12);
    }

    private void add(View v, int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(top);
        list.addView(v, lp);
    }

    private Set<String> games() {
        SharedPreferences p = Boost.prefs(this);
        Set<String> out = new TreeSet<>(p.getStringSet("added", new HashSet<>()));
        for (ResolveInfo r : launchable()) {
            if (r.activityInfo.applicationInfo.category == ApplicationInfo.CATEGORY_GAME) {
                out.add(r.activityInfo.packageName);
            }
        }
        out.removeAll(p.getStringSet("removed", new HashSet<>()));
        return out;
    }

    private List<ResolveInfo> launchable() {
        return getPackageManager().queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
    }

    private void addGame() {
        TreeMap<String, String> apps = new TreeMap<>();
        for (ResolveInfo r : launchable()) {
            apps.put(r.loadLabel(getPackageManager()) + "\n" + r.activityInfo.packageName,
                    r.activityInfo.packageName);
        }
        List<String> labels = new ArrayList<>(apps.keySet());
        new AlertDialog.Builder(this).setTitle("Add a game")
                .setItems(labels.toArray(new String[0]), (d, i) -> {
                    edit("added", apps.get(labels.get(i)), true);
                    edit("removed", apps.get(labels.get(i)), false);
                    draw();
                }).show();
    }

    private void edit(String key, String value, boolean add) {
        Set<String> s = new HashSet<>(Boost.prefs(this).getStringSet(key, new HashSet<>()));
        if (add) s.add(value);
        else s.remove(value);
        Boost.prefs(this).edit().putStringSet(key, s).apply();
    }

    private void tune(String pkg) {
        SharedPreferences p = Boost.prefs(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(18), dp(20), dp(18));
        box.setBackground(Ui.glass(this, 32, true));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        Dialog sheet = new Dialog(this);
        sheet.requestWindowFeature(Window.FEATURE_NO_TITLE);
        sheet.setContentView(scroll);
        sheet.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        sheet.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels - dp(32), -2);

        box.addView(Ui.text(this, "Game profile", 22, Color.WHITE, true));
        box.addView(check("Do Not Disturb", pkg + ".dnd", true));
        box.addView(check("Close background apps", pkg + ".kill", true));
        box.addView(check("Lock brightness", pkg + ".bright", false));

        box.addView(Ui.text(this, "Performance", 14, Ui.DIM, true));
        box.addView(Ui.segments(this, new String[]{"Saver", "Balanced", "Boost"},
                p.getInt(pkg + ".mode", 2), n -> p.edit().putInt(pkg + ".mode", n).apply()));

        List<Integer> rates = Ui.rates(getDisplay());
        String[] hz = new String[rates.size() + 1];
        hz[0] = "Auto";
        for (int i = 0; i < rates.size(); i++) hz[i + 1] = rates.get(i) + " Hz";
        box.addView(Ui.text(this, "Refresh rate", 14, Ui.DIM, true));
        box.addView(Ui.segments(this, hz, rates.indexOf(p.getInt(pkg + ".hz", 0)) + 1,
                n -> p.edit().putInt(pkg + ".hz", n == 0 ? 0 : rates.get(n - 1)).apply()));

        int[] scales = {60, 70, 80, 90, 100};
        int at = Arrays.binarySearch(scales, p.getInt(pkg + ".scale", 100));
        box.addView(Ui.text(this, "Resolution", 14, Ui.DIM, true));
        box.addView(Ui.segments(this, new String[]{"60%", "70%", "80%", "90%", "100%"}, at,
                n -> p.edit().putInt(pkg + ".scale", scales[n]).apply()));

        box.addView(Ui.pill(this, "Done", true, v -> sheet.dismiss()));
        box.addView(Ui.pill(this, "Remove game", false, v -> {
            edit("removed", pkg, true);
            edit("added", pkg, false);
            sheet.dismiss();
            draw();
        }));
        for (int i = 1; i < box.getChildCount(); i++) {
            ((LinearLayout.LayoutParams) box.getChildAt(i).getLayoutParams()).topMargin = dp(10);
        }
        sheet.show();
    }

    private Switch check(String label, String key, boolean def) {
        Switch c = new Switch(this);
        c.setText(label);
        c.setTextColor(Color.WHITE);
        c.setTextSize(15);
        c.setChecked(Boost.prefs(this).getBoolean(key, def));
        c.setOnCheckedChangeListener((v, on) -> Boost.prefs(this).edit().putBoolean(key, on).apply());
        return c;
    }

    private void connect() {
        try {
            if (!Shizuku.pingBinder()) {
                Intent app = getPackageManager().getLaunchIntentForPackage(SHIZUKU);
                startActivity(app != null ? app : new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://shizuku.rikka.app/download/")));
            } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.requestPermission(1);
            } else {
                draw();
            }
        } catch (Exception e) {
            toast("Open Shizuku and allow Game Space there");
        }
    }

    private void launch(String pkg) {
        Intent game = getPackageManager().getLaunchIntentForPackage(pkg);
        if (game == null) return;
        if (!Shell.ready()) toast("Shizuku off: opening without boost");
        Shell.BG.execute(() -> {
            Boost.apply(getApplicationContext(), pkg);
            runOnUiThread(() -> {
                if (Settings.canDrawOverlays(this)) {
                    startForegroundService(new Intent(this, OverlayService.class).putExtra("pkg", pkg));
                }
                startActivity(game);
            });
        });
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
