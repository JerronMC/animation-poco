package com.animationpoco.app;

import android.app.Activity;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import rikka.shizuku.Shizuku;

public class MainActivity extends Activity {
    static final int YEL = 0xFFFFE11A, BG = 0xFF0B0B0D, CARD = 0xFF17171B, CARD2 = 0xFF24242A;
    static final int TXT = 0xFFF2F2F4, SUB = 0xFF9B9BA5, OK = 0xFF3DDC84, BAD = 0xFFFF5A5F;

    private Cfg cfg;
    private FrameLayout root;
    private Switch swEnable, swReplace;
    private TextView stRoot, stSvc, stNav, warn;
    private final TextView[] navBtn = new TextView[3];
    private final List<Row> rows = new ArrayList<>();
    private final PositionPad[] pads = new PositionPad[2]; // 0 open, 1 close
    private int rootState = -1; // Shizuku: -1 not running, 0 no permission, 1 ready
    private final Shizuku.OnRequestPermissionResultListener permL = (rc, gr) -> runOnUiThread(() -> {
        refreshStatus();
        if (gr == PackageManager.PERMISSION_GRANTED) toggle(true);
    });
    private boolean busy, binding;
    private float d;

    // ---------------------------------------------------------------- UI helpers
    private int dp(int v) {
        return (int) (v * d + 0.5f);
    }

    private TextView tv(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable bg(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(bg(CARD, 22));
        l.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        l.setLayoutParams(lp);
        return l;
    }

    private void style(Switch s) {
        int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{YEL, 0xFF8A8A93}));
        s.setTrackTintList(new ColorStateList(st, new int[]{0x66FFE11A, 0x44FFFFFF}));
    }

    private TextView chip(String s) {
        TextView t = tv(s, 13, TXT, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), dp(9), dp(14), dp(9));
        t.setBackground(bg(CARD2, 20));
        return t;
    }

    // ---------------------------------------------------------------- slider row
    private final class Row {
        final boolean open;
        final int k;
        final SeekBar sb;
        final TextView val;

        Row(final boolean open, final int k, LinearLayout parent) {
            this.open = open;
            this.k = k;
            LinearLayout head = new LinearLayout(MainActivity.this);
            head.setOrientation(LinearLayout.HORIZONTAL);
            TextView name = tv(Cfg.NAME[k], 14, TXT, false);
            val = tv("", 14, YEL, true);
            head.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
            head.addView(val);
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
            hp.topMargin = dp(10);
            parent.addView(head, hp);

            sb = new SeekBar(MainActivity.this);
            sb.setMax(Math.round((Cfg.MAX[k] - Cfg.MIN[k]) / Cfg.STEP[k]));
            sb.setProgressTintList(ColorStateList.valueOf(YEL));
            sb.setThumbTintList(ColorStateList.valueOf(YEL));
            sb.setProgressBackgroundTintList(ColorStateList.valueOf(0x33FFFFFF));
            sb.setPadding(dp(8), dp(6), dp(8), dp(6));
            parent.addView(sb, new LinearLayout.LayoutParams(-1, -2));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    float v = value(p);
                    val.setText(fmt(v));
                    if (!fromUser || binding) return;
                    cfg.set(open, cfg.mode(MainActivity.this), k, v);
                    if (k == 1 || k == 2) syncPad(open);
                }

                @Override
                public void onStartTrackingTouch(SeekBar s) {
                }

                @Override
                public void onStopTrackingTouch(SeekBar s) {
                }
            });
            rows.add(this);
        }

        float value(int p) {
            float v = Cfg.MIN[k] + p * Cfg.STEP[k];
            return Math.round(v * 100f) / 100f;
        }

        String fmt(float v) {
            switch (k) {
                case 0: return Math.round(v) + " ms";
                case 3: return String.format(Locale.US, "%.2f s", v);
                case 4: return String.format(Locale.US, "%.2f", v);
                default: return Math.round(v) + " %";
            }
        }

        void load() {
            float v = cfg.get(open, cfg.mode(MainActivity.this), k);
            sb.setProgress(Math.round((v - Cfg.MIN[k]) / Cfg.STEP[k]));
            val.setText(fmt(v));
        }
    }

    private void syncPad(boolean open) {
        int m = cfg.mode(this);
        pads[open ? 0 : 1].set(cfg.get(open, m, 1), cfg.get(open, m, 2));
    }

    private void loadAll() {
        binding = true;
        for (Row r : rows) r.load();
        syncPad(true);
        syncPad(false);
        binding = false;
    }

    private void buildDirCard(final boolean open, LinearLayout col) {
        LinearLayout c = card();
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = tv(open ? "Open" : "Close", 20, TXT, true);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView prev = chip("▶  Preview");
        prev.setTextColor(0xFF000000);
        prev.setBackground(bg(YEL, 20));
        prev.setOnClickListener(v -> preview(open));
        head.addView(prev);
        c.addView(head);

        new Row(open, 0, c);
        new Row(open, 1, c);
        new Row(open, 2, c);

        TextView padTitle = tv("Hori + Ver Position", 14, TXT, false);
        LinearLayout.LayoutParams pt = new LinearLayout.LayoutParams(-1, -2);
        pt.topMargin = dp(14);
        c.addView(padTitle, pt);
        final PositionPad pad = new PositionPad(this);
        pad.listener = (hx, vy) -> {
            int m = cfg.mode(MainActivity.this);
            cfg.set(open, m, 1, hx);
            cfg.set(open, m, 2, vy);
            binding = true;
            for (Row r : rows) if (r.open == open && (r.k == 1 || r.k == 2)) r.load();
            binding = false;
        };
        pads[open ? 0 : 1] = pad;
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(6);
        c.addView(pad, pp);

        new Row(open, 3, c);
        new Row(open, 4, c);
        new Row(open, 5, c);
        new Row(open, 6, c);
        col.addView(c);
    }

    // ---------------------------------------------------------------- activity
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        d = getResources().getDisplayMetrics().density;
        cfg = new Cfg(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(20), dp(16), dp(28));
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        root.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        // header
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setClipToOutline(true);
        logo.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(14));
            }
        });
        head.addView(logo, new LinearLayout.LayoutParams(dp(56), dp(56)));
        LinearLayout ht = new LinearLayout(this);
        ht.setOrientation(LinearLayout.VERTICAL);
        ht.setPadding(dp(14), 0, 0, 0);
        ht.addView(tv("Animation Poco", 24, TXT, true));
        ht.addView(tv("HyperOS style zoom animation", 13, SUB, false));
        head.addView(ht);
        LinearLayout.LayoutParams hl = new LinearLayout.LayoutParams(-1, -2);
        hl.bottomMargin = dp(16);
        col.addView(head, hl);

        // status
        LinearLayout status = card();
        LinearLayout sr = new LinearLayout(this);
        stRoot = tv("", 13, SUB, true);
        stSvc = tv("", 13, SUB, true);
        stNav = tv("", 13, SUB, true);
        sr.addView(stRoot, new LinearLayout.LayoutParams(0, -2, 1f));
        sr.addView(stSvc, new LinearLayout.LayoutParams(0, -2, 1f));
        sr.addView(stNav, new LinearLayout.LayoutParams(0, -2, 1f));
        status.addView(sr);
        warn = tv("", 12, BAD, false);
        warn.setVisibility(View.GONE);
        warn.setPadding(0, dp(10), 0, 0);
        status.addView(warn);
        col.addView(status);

        // master switch
        LinearLayout master = card();
        LinearLayout mr = new LinearLayout(this);
        mr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout mt = new LinearLayout(this);
        mt.setOrientation(LinearLayout.VERTICAL);
        mt.addView(tv("Enable Zoom Animation", 17, TXT, true));
        mt.addView(tv("Needs Shizuku (no root). Turns itself on.", 12, SUB, false));
        mr.addView(mt, new LinearLayout.LayoutParams(0, -2, 1f));
        swEnable = new Switch(this);
        style(swEnable);
        mr.addView(swEnable);
        master.addView(mr);

        LinearLayout rr = new LinearLayout(this);
        rr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rrl = new LinearLayout.LayoutParams(-1, -2);
        rrl.topMargin = dp(14);
        LinearLayout rt = new LinearLayout(this);
        rt.setOrientation(LinearLayout.VERTICAL);
        rt.addView(tv("Parallel Animation", 15, TXT, false));
        rt.addView(tv("On: zoom plays together with the stock animation. Off: zoom only.", 12, SUB, false));
        rr.addView(rt, new LinearLayout.LayoutParams(0, -2, 1f));
        swReplace = new Switch(this);
        style(swReplace);
        swReplace.setChecked(cfg.sp.getBoolean("parallel", false));
        rr.addView(swReplace);
        master.addView(rr, rrl);
        LinearLayout sm = new LinearLayout(this);
        sm.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout smt = new LinearLayout(this);
        smt.setOrientation(LinearLayout.VERTICAL);
        smt.addView(tv("Smart origin", 15, TXT, false));
        smt.addView(tv("On: zoom from the icon you tap. Off: use Horizontal/Vertical.", 12, SUB, false));
        sm.addView(smt, new LinearLayout.LayoutParams(0, -2, 1f));
        Switch swSmart = new Switch(this);
        style(swSmart);
        swSmart.setChecked(cfg.smart());
        swSmart.setOnCheckedChangeListener((v, on) -> cfg.sp.edit().putBoolean("smart", on).apply());
        sm.addView(swSmart);
        LinearLayout.LayoutParams sml = new LinearLayout.LayoutParams(-1, -2);
        sml.topMargin = dp(14);
        master.addView(sm, sml);

        TextView acc = chip("Open Accessibility settings");
        acc.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        LinearLayout.LayoutParams accl = new LinearLayout.LayoutParams(-1, -2);
        accl.topMargin = dp(14);
        master.addView(acc, accl);
        master.addView(tv("Without Shizuku you can turn the service on here by hand.", 12, SUB, false));
        col.addView(master);

        // navigation mode + presets
        LinearLayout nav = card();
        nav.addView(tv("Navigation Mode", 17, TXT, true));
        LinearLayout seg = new LinearLayout(this);
        String[] names = {"Auto", "Gesture", "3-Button"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            TextView t = chip(names[i]);
            t.setOnClickListener(v -> {
                cfg.setNavPref(idx);
                refreshNav();
                loadAll();
                refreshStatus();
            });
            navBtn[i] = t;
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(0, -2, 1f);
            sl.rightMargin = i < 2 ? dp(8) : 0;
            seg.addView(t, sl);
        }
        LinearLayout.LayoutParams segp = new LinearLayout.LayoutParams(-1, -2);
        segp.topMargin = dp(10);
        nav.addView(seg, segp);
        nav.addView(tv("Each mode keeps its own Open and Close values.", 12, SUB, false));

        TextView pt = tv("Presets", 15, TXT, false);
        LinearLayout.LayoutParams ptl = new LinearLayout.LayoutParams(-1, -2);
        ptl.topMargin = dp(16);
        nav.addView(pt, ptl);
        LinearLayout pr = new LinearLayout(this);
        String[] pn = {"Smooth", "Snappy", "Bouncy", "Reset"};
        final float[][] pv = {{500, 0.45f, 1.00f}, {350, 0.30f, 0.85f}, {650, 0.50f, 0.55f}};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView t = chip(pn[i]);
            t.setPadding(dp(4), dp(9), dp(4), dp(9));
            t.setOnClickListener(v -> {
                int m = cfg.mode(MainActivity.this);
                if (idx == 3) {
                    cfg.reset(m);
                } else {
                    for (int o = 0; o < 2; o++) {
                        boolean open = o == 0;
                        cfg.set(open, m, 0, pv[idx][0]);
                        cfg.set(open, m, 3, pv[idx][1]);
                        cfg.set(open, m, 4, pv[idx][2]);
                    }
                }
                loadAll();
            });
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(0, -2, 1f);
            pl.rightMargin = i < 3 ? dp(8) : 0;
            pr.addView(t, pl);
        }
        LinearLayout.LayoutParams prp = new LinearLayout.LayoutParams(-1, -2);
        prp.topMargin = dp(8);
        nav.addView(pr, prp);
        col.addView(nav);

        buildDirCard(true, col);
        buildDirCard(false, col);

        TextView foot = tv("No root and no system files are changed, so there is no bootloop risk. "
                + "Turn the switch off to restore everything.", 12, SUB, false);
        foot.setGravity(Gravity.CENTER);
        col.addView(foot);

        // listeners
        swEnable.setOnCheckedChangeListener((v, on) -> {
            if (!binding) toggle(on);
        });
        swReplace.setOnCheckedChangeListener((v, on) -> {
            cfg.sp.edit().putBoolean("parallel", on).apply();
            if (!binding && swEnable.isChecked()) toggle(true);
        });

        Shizuku.addRequestPermissionResultListener(permL);
        refreshNav();
        loadAll();
    }

    @Override
    protected void onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permL);
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private boolean isPoco() {
        String m = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toLowerCase(Locale.ROOT);
        String br = Build.BRAND == null ? "" : Build.BRAND.toLowerCase(Locale.ROOT);
        return m.contains("xiaomi") || br.contains("poco") || br.contains("xiaomi");
    }

    private ComponentName comp() {
        return new ComponentName(this, ZoomService.class);
    }

    private boolean serviceOn() {
        String cur = Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services");
        if (cur == null) return false;
        for (String s : cur.split(":")) {
            ComponentName c = ComponentName.unflattenFromString(s);
            if (c != null && c.equals(comp())) return true;
        }
        return false;
    }

    private void setStatus(TextView t, String label, int state) {
        t.setText("● " + label);
        t.setTextColor(state > 0 ? OK : state < 0 ? BAD : SUB);
    }

    private void refreshStatus() {
        rootState = ShizukuShell.state();
        setStatus(stRoot, rootState > 0 ? "Shizuku OK" : rootState == 0 ? "Shizuku: allow" : "Shizuku off", rootState);
        boolean on = serviceOn();
        setStatus(stSvc, on ? "Active" : "Off", on ? 1 : 0);
        setStatus(stNav, cfg.mode(this) == 1 ? "Gesture" : "3-Button", 1);
        stNav.setTextColor(SUB);
        binding = true;
        swEnable.setChecked(on);
        binding = false;
        boolean poco = isPoco();
        swEnable.setEnabled(poco);
        warn.setVisibility(poco ? View.GONE : View.VISIBLE);
        if (!poco) warn.setText("This device is not Xiaomi or Poco. Animation Poco is made for Poco only.");
        else if (rootState < 0 && !on) {
            warn.setVisibility(View.VISIBLE);
            warn.setText("Start Shizuku first (open the Shizuku app and tap Start), then turn this on.");
        }
    }

    private void refreshNav() {
        int sel = cfg.navPref();
        for (int i = 0; i < 3; i++) {
            navBtn[i].setBackground(bg(i == sel ? YEL : CARD2, 20));
            navBtn[i].setTextColor(i == sel ? 0xFF000000 : TXT);
        }
    }

    // ---------------------------------------------------------------- root actions
    private void toggle(final boolean on) {
        if (busy) return;
        int st = ShizukuShell.state();
        if (st < 0) {
            Toast.makeText(this, on ? "Start Shizuku first" : "Turn it off in Accessibility settings",
                    Toast.LENGTH_LONG).show();
            Intent li = getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            startActivity(li != null ? li : new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            refreshStatus();
            return;
        }
        if (st == 0) {
            Shizuku.requestPermission(1);
            refreshStatus();
            return;
        }
        busy = true;
        final boolean replace = !swReplace.isChecked();
        new Thread(() -> {
            boolean ok = true;
            String msg = null;
            {
                try {
                    apply(on, replace);
                } catch (Exception e) {
                    msg = "Failed: " + e.getMessage();
                }
            }
            final String m = msg;
            final boolean r = ok;
            runOnUiThread(() -> {
                busy = false;
                if (m != null) Toast.makeText(this, m, Toast.LENGTH_LONG).show();
                refreshStatus();
            });
        }).start();
    }

    private void apply(boolean on, boolean replace) {
        List<String> keep = new ArrayList<>();
        String cur = Settings.Secure.getString(getContentResolver(), "enabled_accessibility_services");
        if (cur != null) {
            for (String s : cur.split(":")) {
                if (s.isEmpty()) continue;
                ComponentName c = ComponentName.unflattenFromString(s);
                if (c != null && c.equals(comp())) continue;
                keep.add(s);
            }
        }
        if (on) keep.add(comp().flattenToString());

        StringBuilder cmd = new StringBuilder();
        if (keep.isEmpty()) {
            cmd.append("settings delete secure enabled_accessibility_services");
        } else {
            cmd.append("settings put secure enabled_accessibility_services '")
                    .append(TextUtils.join(":", keep)).append("'");
        }
        if (on) cmd.append(" ; settings put secure accessibility_enabled 1");
        cmd.append(" ; ").append(animCmd(on && replace));
        ShizukuShell.run(cmd.toString());
    }

    private String animCmd(boolean off) {
        String[] keys = {"window_animation_scale", "transition_animation_scale"};
        StringBuilder sb = new StringBuilder();
        if (off) {
            if (!cfg.sp.getBoolean("saved", false)) {
                android.content.SharedPreferences.Editor e = cfg.sp.edit();
                for (String k : keys) {
                    String v = Settings.Global.getString(getContentResolver(), k);
                    e.putString("orig_" + k, v == null ? "1.0" : v);
                }
                e.putBoolean("saved", true).apply();
            }
            for (String k : keys) sb.append("settings put global ").append(k).append(" 0 ; ");
        } else {
            for (String k : keys) {
                String v = cfg.sp.getString("orig_" + k, "1.0");
                if (!v.matches("[0-9.]+")) v = "1.0";
                sb.append("settings put global ").append(k).append(' ').append(v).append(" ; ");
            }
            cfg.sp.edit().putBoolean("saved", false).apply();
        }
        sb.append("true");
        return sb.toString();
    }

    // ---------------------------------------------------------------- preview
    private void preview(boolean open) {
        float[] v = cfg.all(open, cfg.mode(this));
        Bitmap shot = Bitmap.createBitmap(root.getWidth(), root.getHeight(), Bitmap.Config.ARGB_8888);
        root.draw(new Canvas(shot));
        final ZoomCardView z = new ZoomCardView(this, null, shot, null, true);
        root.addView(z, new FrameLayout.LayoutParams(-1, -1));
        z.play(open, v, root.getWidth() * v[1] / 100f, root.getHeight() * v[2] / 100f, () -> root.removeView(z));
    }
}
