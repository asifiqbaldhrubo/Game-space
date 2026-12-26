package com.asif.gamespace;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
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
    private static final int RED = Color.rgb(255, 30, 60);
    private LinearLayout list;
    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), dp(32), dp(16), dp(32));
        ScrollView s = new ScrollView(this);
        s.setBackgroundColor(Color.rgb(10, 10, 14));
        s.addView(list);
        setContentView(s);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        draw();
    }

    private void draw() {
        list.removeAllViews();
        TextView title = text("GAME SPACE", 30, RED);
        title.setLetterSpacing(0.2f);
        list.addView(title);
        status = text(Shell.ready() ? "Shizuku: connected" : "Shizuku: not connected (tap to connect)",
                14, Color.LTGRAY);
        status.setOnClickListener(v -> connect());
        list.addView(status);

        list.addView(button("Allow floating panel", v -> startActivity(new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())))));
        list.addView(button("Add a game", v -> addGame()));
        list.addView(button("Stop and restore settings", v -> {
            stopService(new Intent(this, OverlayService.class));
            Shell.BG.execute(() -> Boost.restore(getApplicationContext()));
        }));

        PackageManager pm = getPackageManager();
        for (String pkg : games()) {
            try {
                ApplicationInfo info = pm.getApplicationInfo(pkg, 0);
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(12), dp(12), dp(12));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(Color.rgb(24, 24, 32));
                bg.setStroke(dp(1), RED);
                bg.setCornerRadius(dp(14));
                row.setBackground(bg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
                lp.topMargin = dp(10);

                ImageView icon = new ImageView(this);
                icon.setImageDrawable(pm.getApplicationIcon(info));
                row.addView(icon, dp(48), dp(48));
                TextView name = text(pm.getApplicationLabel(info).toString(), 17, Color.WHITE);
                name.setPadding(dp(12), 0, 0, 0);
                row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
                Button tune = new Button(this);
                tune.setText("Tune");
                tune.setOnClickListener(v -> tune(pkg));
                row.addView(tune);
                row.setOnClickListener(v -> launch(pkg));
                list.addView(row, lp);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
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
                toast("Start the Shizuku app first");
            } else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                Shizuku.addRequestPermissionResultListener((code, result) -> runOnUiThread(this::draw));
                Shizuku.requestPermission(1);
            } else {
                draw();
            }
        } catch (Exception e) {
            toast("Shizuku not available");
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

    private Button button(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(l);
        return b;
    }

    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        return t;
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
