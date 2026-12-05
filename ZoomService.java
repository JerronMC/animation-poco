package com.animationpoco.app;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Event driven and idle otherwise: only listens to window-state changes and creates an overlay
 * for the short moment an animation runs.
 */
public class ZoomService extends AccessibilityService {
    private WindowManager wm;
    private Cfg cfg;
    private final Set<String> launchers = new HashSet<>();
    private String lastPkg = "";
    private ZoomCardView active;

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
        // popups, dialogs and menus are not app launches
        return cls == null || cls.toString().startsWith("android.");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (e.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return;
        CharSequence p = e.getPackageName();
        if (p == null) return;
        String pkg = p.toString();
        if (ignored(pkg, e.getClassName()) || pkg.equals(lastPkg)) return;

        String prev = lastPkg;
        lastPkg = pkg;
        if (prev.isEmpty()) return;

        boolean toLauncher = launchers.contains(pkg);
        boolean fromLauncher = launchers.contains(prev);
        if (toLauncher && !fromLauncher) play(false, prev);
        else if (!toLauncher && fromLauncher) play(true, pkg);
    }

    private void play(boolean open, String pkg) {
        try {
            if (active != null) active.cancel();
            Drawable icon = null;
            try {
                icon = getPackageManager().getApplicationIcon(pkg);
            } catch (Exception ignored) {
            }
            boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
            final ZoomCardView v = new ZoomCardView(this, icon, dark);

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

            android.graphics.Rect b = wm.getCurrentWindowMetrics().getBounds();
            float[] cur = cfg.all(open, cfg.mode(this));
            v.play(cur, b.width(), b.height(), () -> {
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
        if (active != null) active.cancel();
        super.onDestroy();
    }
}
