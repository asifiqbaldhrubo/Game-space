package com.asif.gamespace;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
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
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    private static final String SHIZUKU = "moe.shizuku.privileged.api";
    private LinearLayout list;
    private Ui.Gauge ram, temp, battery;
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
        s.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.rgb(48, 6, 20), Ui.BG, Ui.BG}));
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

    private void stats() {
        if (ram == null) return;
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
        TextView title = Ui.text(this, "GAME SPACE", 34, Color.WHITE, true);
        title.setShadowLayer(24, 0, 0, Ui.RED);
        list.addView(title);
        TextView sub = Ui.text(this, "ARMOURY  //  BOOST  //  PLAY", 12, Ui.RED, true);
        sub.setLetterSpacing(0.25f);
        list.addView(sub);

        LinearLayout gauges = new LinearLayout(this);
        gauges.setBackground(new Ui.Cut(this, Ui.CARD, Ui.BG, Color.rgb(70, 30, 45)));
        gauges.setPadding(dp(6), dp(14), dp(6), dp(10));
        ram = new Ui.Gauge(this, "RAM USED", Ui.RED);
        temp = new Ui.Gauge(this, "BATTERY TEMP", Color.rgb(255, 160, 0));
        battery = new Ui.Gauge(this, "BATTERY", Ui.CYAN);
        for (Ui.Gauge g : new Ui.Gauge[]{ram, temp, battery}) {
            gauges.addView(g, new LinearLayout.LayoutParams(0, dp(104), 1));
        }
        add(gauges, 16);
        stats();

        connectionCard();
        if (!Settings.canDrawOverlays(this)) {
            add(Ui.button(this, "ALLOW FLOATING PANEL", Ui.RED, Color.rgb(140, 0, 40),
                    v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())))), 12);
        }

        TextView head = Ui.text(this, "MY GAMES", 18, Color.WHITE, true);
        add(head, 24);
        PackageManager pm = getPackageManager();
        for (String pkg : games()) {
            try {
                ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(14), dp(14), dp(14), dp(14));
                row.setBackground(new Ui.Cut(this, Color.rgb(52, 14, 30), Ui.CARD, Ui.RED));
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(pm.getApplicationIcon(info));
                row.addView(icon, dp(58), dp(58));
                TextView name = Ui.text(this, pm.getApplicationLabel(info).toString(), 18,
                        Color.WHITE, true);
                name.setPadding(dp(12), 0, dp(8), 0);
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                TextView tune = Ui.button(this, "\u2699", Ui.CARD, Ui.CARD, v -> tune(pkg));
                row.addView(tune);
                TextView play = Ui.button(this, "PLAY", Ui.RED, Color.rgb(150, 0, 45), v -> launch(pkg));
                LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2);
                pp.leftMargin = dp(8);
                row.addView(play, pp);
                add(row, 10);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        add(Ui.button(this, "+  ADD GAME", Ui.CARD, Ui.CARD, v -> addGame()), 16);
        add(Ui.button(this, "STOP AND RESTORE SETTINGS", Ui.CARD, Ui.CARD, v -> {
            stopService(new Intent(this, OverlayService.class));
            Shell.BG.execute(() -> Boost.restore(getApplicationContext()));
            toast(Shell.ready() ? "Restoring settings" : "Connect Shizuku to restore settings");
        }), 8);
    }

    private void connectionCard() {
        boolean installed = getPackageManager().getLaunchIntentForPackage(SHIZUKU) != null;
        boolean running = Shizuku.pingBinder();
        boolean ok = Shell.ready();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(new Ui.Cut(this, Ui.CARD, Ui.CARD, ok ? Ui.CYAN : Ui.RED));
        card.addView(Ui.text(this, ok ? "\u25cf SHIZUKU CONNECTED" : "\u25cf SHIZUKU NOT CONNECTED",
                16, ok ? Ui.CYAN : Ui.RED, true));
        if (!ok) {
            String help = !installed ? "Step 1: install the Shizuku app."
                    : !running ? "Step 2: open Shizuku and start it with Wireless debugging, then come back."
                    : "Step 3: allow Game Space to use Shizuku.";
            card.addView(Ui.text(this, help, 14, Ui.DIM, false));
            String label = !installed ? "GET SHIZUKU" : !running ? "OPEN SHIZUKU" : "CONNECT";
            TextView go = Ui.button(this, label, Ui.RED, Color.rgb(140, 0, 40), v -> connect());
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
        box.setPadding(dp(20), dp(10), dp(20), dp(10));
        box.addView(check("Performance mode", pkg + ".perf", true));
        box.addView(check("Do Not Disturb", pkg + ".dnd", true));
        box.addView(check("Close background apps", pkg + ".kill", true));
        box.addView(check("Lock brightness", pkg + ".bright", false));

        List<Integer> rates = new ArrayList<>();
        rates.add(0);
        for (Display.Mode m : getDisplay().getSupportedModes()) {
            int hz = Math.round(m.getRefreshRate());
            if (!rates.contains(hz)) rates.add(hz);
        }
        Button hz = new Button(this);
        hz.setText(hzLabel(p.getInt(pkg + ".hz", 0)));
        hz.setOnClickListener(v -> {
            int next = rates.get((rates.indexOf(p.getInt(pkg + ".hz", 0)) + 1) % rates.size());
            p.edit().putInt(pkg + ".hz", next).apply();
            hz.setText(hzLabel(next));
        });
        box.addView(hz);

        Button scale = new Button(this);
        scale.setText("Resolution: " + p.getInt(pkg + ".scale", 100) + "%");
        scale.setOnClickListener(v -> {
            int now = p.getInt(pkg + ".scale", 100);
            int next = now <= 60 ? 100 : now - 10;
            p.edit().putInt(pkg + ".scale", next).apply();
            scale.setText("Resolution: " + next + "%");
        });
        box.addView(scale);

        new AlertDialog.Builder(this).setTitle("Game profile").setView(box)
                .setPositiveButton("Done", null)
                .setNegativeButton("Remove game", (d, w) -> {
                    edit("removed", pkg, true);
                    edit("added", pkg, false);
                    draw();
                }).show();
    }

    private String hzLabel(int hz) {
        return "Refresh rate: " + (hz == 0 ? "default" : hz + " Hz");
    }

    private CheckBox check(String label, String key, boolean def) {
        CheckBox c = new CheckBox(this);
        c.setText(label);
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
                    startForegroundService(new Intent(this, OverlayService.class));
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
