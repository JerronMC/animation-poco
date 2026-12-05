package com.animationpoco.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Event driven. Screenshots are taken only a moment after the screen settles (debounced), kept in
 * memory only, and used as the zooming card. Nothing is saved to storage.
 */
public class ZoomService extends AccessibilityService {
    private interface Got {
        void got(Bitmap b);
    }

    private WindowManager wm;
    private Cfg cfg;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Set<String> launchers = new HashSet<>();
    private final Map<String, float[]> pivots = new HashMap<>();

    private String lastPkg = "";
    private ZoomCardView active;

    private Bitmap lastShot;
    private String lastShotPkg = "";
    private float clickX = -1, clickY = -1;
    private long clickT;

    private final Runnable snap = () -> {
        final String pkg = lastPkg;
        if (pkg.isEmpty() || active != null) return;
        shoot(b -> {
            if (b != null && pkg.equals(lastPkg)) {
                lastShot = b;
                lastShotPkg = pkg;
            }
        });
    };

    @Override
    protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        cfg = new Cfg(this);
        loadLaunchers();
    }

    private void loadLaunchers() {
        launchers.clear();
        launchers.add("com.miui.home");
        launchers.add("com.mi.android.globallauncher");
        try {
            Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            List<ResolveInfo> l = getPackageManager().queryIntentActivities(i, PackageManager.MATCH_ALL);
            for (ResolveInfo r : l) launchers.add(r.activityInfo.packageName);
        } catch (Exception ignored) {
        }
    }

    private boolean ignored(String pkg, CharSequence cls) {
        if (pkg.equals("com.android.systemui") || pkg.equals("android")) return true;
        String low = pkg.toLowerCase();
        if (low.contains("inputmethod") || low.contains("keyboard")) return true;
        return cls == null || cls.toString().startsWith("android.");
    }

    private void scheduleSnap(long delay) {
        h.removeCallbacks(snap);
        h.postDelayed(snap, delay);
    }

    private void shoot(final Got g) {
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                @Override
                public void onSuccess(ScreenshotResult r) {
                    Bitmap b = null;
                    try {
                        HardwareBuffer hb = r.getHardwareBuffer();
                        b = Bitmap.wrapHardwareBuffer(hb, r.getColorSpace());
                        hb.close();
                    } catch (Throwable ignored) {
                    }
                    g.got(b);
                }

                @Override
                public void onFailure(int code) {
                    g.got(null);
                }
            });
        } catch (Throwable t) {
            g.got(null);
        }
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        CharSequence p = e.getPackageName();
        if (p == null) return;
        String pkg = p.toString();
        int t = e.getEventType();

        if (t == AccessibilityEvent.TYPE_VIEW_CLICKED) {
            if (launchers.contains(pkg)) {
                AccessibilityNodeInfo n = e.getSource();
                if (n != null) {
                    Rect r = new Rect();
                    n.getBoundsInScreen(r);
                    clickX = r.exactCenterX();
                    clickY = r.exactCenterY();
                    clickT = SystemClock.uptimeMillis();
                }
            } else if (pkg.equals(lastPkg)) {
                scheduleSnap(450);
            }
            return;
        }
        if (t == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if (pkg.equals(lastPkg)) scheduleSnap(450);
            return;
        }
        if (t != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        if (ignored(pkg, e.getClassName()) || pkg.equals(lastPkg)) return;

        String prev = lastPkg;
        lastPkg = pkg;
        boolean toLauncher = launchers.contains(pkg);
        boolean fromLauncher = launchers.contains(prev);
        if (!prev.isEmpty()) {
            if (toLauncher && !fromLauncher) startClose(prev);
            else if (!toLauncher && fromLauncher) startOpen(pkg);
        }
        scheduleSnap(800);
    }

    private float[] pivotFor(String pkg, boolean open, float w, float h2, float[] cur) {
        if (cfg.smart()) {
            if (open && clickX >= 0 && SystemClock.uptimeMillis() - clickT < 3000) {
                float[] pv = {clickX, clickY};
                pivots.put(pkg, pv);
                clickX = -1;
                return pv;
            }
            float[] pv = pivots.get(pkg);
            if (pv != null) return pv;
        }
        return new float[]{w * cur[1] / 100f, h2 * cur[2] / 100f};
    }

    private void startClose(String pkg) {
        Bitmap content = pkg.equals(lastShotPkg) ? lastShot : null;
        show(false, pkg, null, content);
    }

    private void startOpen(final String pkg) {
        final Bitmap bg = launchers.contains(lastShotPkg) ? lastShot : null;
        shoot(content -> show(true, pkg, bg, content));
    }

    private void show(boolean open, String pkg, Bitmap bg, Bitmap content) {
        try {
            if (active != null) active.cancel();
            Drawable icon = null;
            try {
                icon = getPackageManager().getApplicationIcon(pkg);
            } catch (Exception ignored) {
            }
            boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
            final ZoomCardView v = new ZoomCardView(this, bg, content, icon, dark);

            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT);
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
            lp.setTitle("AnimationPocoOverlay");
            wm.addView(v, lp);
            active = v;

            Rect b = wm.getCurrentWindowMetrics().getBounds();
            float[] cur = cfg.all(open, cfg.mode(this));
            float[] pv = pivotFor(pkg, open, b.width(), b.height(), cur);
            v.play(open, cur, pv[0], pv[1], () -> {
                try {
                    wm.removeView(v);
                } catch (Exception ignored) {
                }
                if (active == v) active = null;
            });
        } catch (Exception ignored) {
            active = null;
        }
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        h.removeCallbacks(snap);
        if (active != null) active.cancel();
        super.onDestroy();
    }
}
