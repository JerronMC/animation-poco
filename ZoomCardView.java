package com.animationpoco.app;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;

/**
 * Overlay: optional blurred background (home screen) plus a rounded card that shows a snapshot of the
 * app window and zooms with a spring curve.
 */
final class ZoomCardView extends FrameLayout {
    private final ImageView bgView;
    private final FrameLayout card;
    private final GradientDrawable shape;
    private final float radius;
    private final boolean hasContent;
    private ValueAnimator anim;
    private boolean done;

    ZoomCardView(Context c, Bitmap bg, Bitmap content, Drawable icon, boolean dark) {
        super(c);
        float d = c.getResources().getDisplayMetrics().density;
        radius = 36 * d;
        hasContent = content != null;

        if (bg != null) {
            bgView = new ImageView(c);
            bgView.setScaleType(ImageView.ScaleType.FIT_XY);
            bgView.setImageBitmap(bg);
            bgView.setRenderEffect(RenderEffect.createBlurEffect(24f, 24f, Shader.TileMode.CLAMP));
            addView(bgView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else {
            bgView = null;
        }

        card = new FrameLayout(c);
        shape = new GradientDrawable();
        shape.setColor(dark ? 0xFF141416 : 0xFFF4F4F7);
        shape.setCornerRadius(radius);
        card.setBackground(shape);
        card.setClipToOutline(true);
        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        if (content != null) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.FIT_XY);
            iv.setImageBitmap(content);
            card.addView(iv, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        } else if (icon != null) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(icon);
            int s = (int) (84 * d);
            card.addView(iv, new LayoutParams(s, s, Gravity.CENTER));
        }
        card.setAlpha(hasContent ? 1f : 0f);
    }

    /**
     * @param p  {duration ms, hx %, vy %, response s, damping, start %, finish %}
     * @param px pivot x in pixels
     * @param py pivot y in pixels
     */
    void play(final boolean open, float[] p, float px, float py, final Runnable end) {
        final float dur = p[0];
        final float s0 = p[5] / 100f, s1 = p[6] / 100f;
        card.setPivotX(px);
        card.setPivotY(py);
        card.setScaleX(s0);
        card.setScaleY(s0);

        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration((long) dur);
        anim.setInterpolator(new Spring(p[3], p[4], dur / 1000f));
        anim.addUpdateListener(a -> {
            float v = (Float) a.getAnimatedValue();
            float u = Math.min(1f, a.getCurrentPlayTime() / dur);
            float s = s0 + (s1 - s0) * v;
            card.setScaleX(s);
            card.setScaleY(s);
            shape.setCornerRadius(open ? radius * (1f - u) : radius * u);
            card.invalidateOutline();
            if (bgView != null) {
                bgView.setAlpha(Math.max(0f, 1f - u / 0.85f));
                bgView.setScaleX(1f + 0.08f * u);
                bgView.setScaleY(1f + 0.08f * u);
            }
            float alpha;
            if (hasContent) {
                alpha = open ? 1f : Math.min(1f, (1f - u) / 0.35f);
            } else {
                alpha = Math.min(Math.min(1f, u / 0.10f), Math.min(1f, (1f - u) / 0.40f));
            }
            card.setAlpha(Math.max(0f, Math.min(1f, alpha)));
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                finish(end);
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                finish(end);
            }
        });
        anim.start();
    }

    private void finish(Runnable end) {
        if (done) return;
        done = true;
        if (end != null) end.run();
    }

    void cancel() {
        if (anim != null) anim.cancel();
    }

    /** Damped spring step response. response = natural period in seconds, damping = damping ratio. */
    static final class Spring implements TimeInterpolator {
        private final double w, z, total;

        Spring(double response, double damping, double totalSeconds) {
            w = 2 * Math.PI / Math.max(0.05, response);
            z = Math.max(0.05, damping);
            total = totalSeconds;
        }

        @Override
        public float getInterpolation(float u) {
            if (u <= 0f) return 0f;
            if (u >= 1f) return 1f;
            double t = u * total;
            double v;
            if (z < 0.9999) {
                double wd = w * Math.sqrt(1 - z * z);
                v = 1 - Math.exp(-z * w * t) * (Math.cos(wd * t) + (z * w / wd) * Math.sin(wd * t));
            } else if (z <= 1.0001) {
                v = 1 - Math.exp(-w * t) * (1 + w * t);
            } else {
                double a = z * w;
                double r = w * Math.sqrt(z * z - 1);
                v = 1 - Math.exp(-a * t) * (Math.cosh(r * t) + (a / r) * Math.sinh(r * t));
            }
            return (float) v;
        }
    }
}
