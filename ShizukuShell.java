package com.animationpoco.app;

import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;

/** Runs shell commands through Shizuku (no root). */
final class ShizukuShell {
    private ShizukuShell() {}

    /** -1 = Shizuku not running, 0 = running but no permission, 1 = ready */
    static int state() {
        try {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) return -1;
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED ? 1 : 0;
        } catch (Throwable t) {
            return -1;
        }
    }

    /** Call from a background thread. Returns output, or null on failure. */
    static String run(String cmd) {
        try {
            Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
            m.setAccessible(true);
            Process p = (Process) m.invoke(null, new String[]{"sh", "-c", cmd}, null, null);
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
            }
            p.waitFor();
            return sb.toString();
        } catch (Throwable e) {
            return null;
        }
    }
}
