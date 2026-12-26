package com.dhrubo.gameengine.engine;

import android.content.pm.PackageManager;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import rikka.shizuku.Shizuku;

/** Runs shell commands with ADB permission through Shizuku. */
public final class Shell {
    public static final ExecutorService BG = Executors.newCachedThreadPool();

    public static volatile String lastError = "";

    public static boolean ready() {
        try {
            return Shizuku.pingBinder()
                    && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Exception e) {
            return false;
        }
    }

    /** Blocking. Call from a background thread. Returns "" on failure. */
    public static String run(String cmd) {
        if (!ready()) return "";
        try {
            Method m = Shizuku.class.getDeclaredMethod(
                    "newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process p = (Process) m.invoke(null,
                    new String[]{"sh", "-c", cmd + " 2>&1"}, null, null);
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) out.append(line).append('\n');
            }
            p.waitFor();
            return out.toString().trim();
        } catch (Exception e) {
            lastError = String.valueOf(e.getCause() != null ? e.getCause() : e);
            return "";
        }
    }
}
