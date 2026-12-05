package com.animationpoco.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;

/** Settings store. Each navigation profile (gesture / 3-button) keeps its own Open and Close values. */
final class Cfg {
    // 0 dur, 1 hx, 2 vy, 3 resp, 4 damp, 5 start, 6 finish
    static final String[] K = {"dur", "hx", "vy", "resp", "damp", "start", "fin"};
    static final String[] NAME = {"Duration", "Horizontal Position", "Vertical Position",
            "Response", "Damping", "Start", "Finish"};
    static final float[] MIN = {100, 0, 0, 0.10f, 0.10f, 5, 5};
    static final float[] MAX = {1200, 100, 100, 1.50f, 1.50f, 150, 150};
    static final float[] STEP = {10, 1, 1, 0.01f, 0.01f, 1, 1};

    static final int NAV_AUTO = 0, NAV_GESTURE = 1, NAV_BUTTON = 2;

    final SharedPreferences sp;

    Cfg(Context c) {
        sp = c.getSharedPreferences("zoom", Context.MODE_PRIVATE);
    }

    /** mode: 1 = gesture, 0 = 3-button */
    static float def(boolean open, int mode, int k) {
        switch (k) {
            case 0: return open ? 450 : 380;
            case 1: return 50;
            case 2: return (mode == 1 && !open) ? 90 : 82;
            case 3: return open ? 0.40f : 0.35f;
            case 4: return open ? 0.80f : 0.90f;
            case 5: return open ? 25 : 100;
            default: return open ? 100 : 25;
        }
    }

    static String key(boolean open, int mode, int k) {
        return (mode == 1 ? "g" : "b") + (open ? "o" : "c") + K[k];
    }

    float get(boolean open, int mode, int k) {
        return sp.getFloat(key(open, mode, k), def(open, mode, k));
    }

    void set(boolean open, int mode, int k, float v) {
        sp.edit().putFloat(key(open, mode, k), v).apply();
    }

    float[] all(boolean open, int mode) {
        float[] r = new float[K.length];
        for (int i = 0; i < r.length; i++) r[i] = get(open, mode, i);
        return r;
    }

    void reset(int mode) {
        SharedPreferences.Editor e = sp.edit();
        for (int k = 0; k < K.length; k++) {
            e.remove(key(true, mode, k));
            e.remove(key(false, mode, k));
        }
        e.apply();
    }

    boolean smart() {
        return sp.getBoolean("smart", true);
    }

    int navPref() {
        return sp.getInt("nav", NAV_AUTO);
    }

    void setNavPref(int v) {
        sp.edit().putInt("nav", v).apply();
    }

    /** Resolved profile: 1 = gesture, 0 = 3-button */
    int mode(Context c) {
        int p = navPref();
        if (p == NAV_GESTURE) return 1;
        if (p == NAV_BUTTON) return 0;
        return detectGesture(c) ? 1 : 0;
    }

    static boolean detectGesture(Context c) {
        try {
            int m = Settings.Secure.getInt(c.getContentResolver(), "navigation_mode", -1);
            if (m == 2) return true;
            int fsg = Settings.Global.getInt(c.getContentResolver(), "force_fsg_nav_bar", 0);
            return fsg == 1;
        } catch (Exception e) {
            return false;
        }
    }
}
