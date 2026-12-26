package com.dhrubo.gameengine.engine;

import android.content.Context;
import android.content.SharedPreferences;

/** Per-game settings: apply before launch, restore afterwards. */
public final class Boost {
    private static final String[] SYSTEM_KEYS = {
            "peak_refresh_rate", "min_refresh_rate", "screen_brightness_mode",
            "screen_brightness", "accelerometer_rotation"};

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("gs", Context.MODE_PRIVATE);
    }

    /** Blocking. */
    public static synchronized void apply(Context c, String pkg) {
        SharedPreferences p = prefs(c);
        if (!Shell.ready()) return;
        if (p.getString("active", null) != null) restore(c);

        SharedPreferences.Editor e = p.edit().putString("active", pkg);
        for (String k : SYSTEM_KEYS) e.putString("old_" + k, Shell.run("settings get system " + k));
        e.putString("old_vivo", Shell.run("settings get global " + VIVO));
        e.putString("old_zen", Shell.run("settings get global zen_mode")).commit();

        setMode(pkg, p.getInt(pkg + ".mode", 2));
        int scale = p.getInt(pkg + ".scale", 100);
        if (scale < 100) Shell.run("cmd game set --downscale " + (scale / 100f) + " " + pkg);
        int hz = p.getInt(pkg + ".hz", 0);
        if (hz > 0) setRate(c, hz);
        if (p.getBoolean(pkg + ".dnd", true)) Shell.run("cmd notification set_dnd priority");
        if (p.getBoolean(pkg + ".bright", false)) Shell.run("settings put system screen_brightness_mode 0");
        if (p.getBoolean(pkg + ".kill", true)) Shell.run("am kill-all");
    }

    public static final String[] MODES = {"battery", "standard", "performance"};

    public static void setMode(String pkg, int mode) {
        Shell.run("cmd game mode " + MODES[mode] + " " + pkg);
    }

    private static final String VIVO = "vivo_screen_refresh_rate_mode";

    /** Standard Android keys, plus vivo's own key on phones that have it. */
    public static void setRate(Context c, int hz) {
        Shell.run("settings put system peak_refresh_rate " + hz + ".0");
        Shell.run("settings put system min_refresh_rate " + hz + ".0");
        if (prefs(c).getString("old_vivo", "").matches("[0-9]+")) {
            Shell.run("settings put global " + VIVO + " " + hz);
        }
    }

    /** Puts the refresh-rate settings back to what they were before the game. */
    public static void resetRate(Context c) {
        SharedPreferences p = prefs(c);
        for (String k : new String[]{"peak_refresh_rate", "min_refresh_rate"}) {
            String old = p.getString("old_" + k, "");
            if (old.matches("[0-9.]+")) Shell.run("settings put system " + k + " " + old);
            else if (old.equals("null")) Shell.run("settings delete system " + k);
        }
        String vivo = p.getString("old_vivo", "");
        if (vivo.matches("[0-9]+")) Shell.run("settings put global " + VIVO + " " + vivo);
    }

    /** Blocking. */
    public static synchronized void restore(Context c) {
        SharedPreferences p = prefs(c);
        String pkg = p.getString("active", null);
        if (pkg == null || !Shell.ready()) return;
        Shell.run("cmd game reset " + pkg);
        for (String k : SYSTEM_KEYS) {
            String old = p.getString("old_" + k, "");
            if (old.matches("[0-9.]+")) Shell.run("settings put system " + k + " " + old);
            else if (old.equals("null")) Shell.run("settings delete system " + k);
        }
        resetRate(c);
        String zen = p.getString("old_zen", "0");
        String mode = zen.equals("1") ? "priority" : zen.equals("2") ? "none"
                : zen.equals("3") ? "alarms" : "off";
        Shell.run("cmd notification set_dnd " + mode);
        p.edit().remove("active").commit();
    }
}
