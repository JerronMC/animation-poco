package com.animationpoco.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Drag pad inside a phone outline: sets horizontal and vertical origin together. */
final class PositionPad extends View {
    interface Listener {
        void onPos(float hx, float vy);
    }

    float hx = 50, vy = 50;
    Listener listener;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float d;

    PositionPad(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
    }

    void set(float x, float y) {
        hx = x;
        vy = y;
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(MeasureSpec.getSize(w), (int) (200 * d));
    }

    private void rect() {
        float ph = getHeight() - 8 * d;
        float pw = ph * 0.47f;
        float cx = getWidth() / 2f;
        r.set(cx - pw / 2, 4 * d, cx + pw / 2, 4 * d + ph);
    }

    @Override
    protected void onDraw(Canvas c) {
        rect();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF0F0F12);
        c.drawRoundRect(r, 22 * d, 22 * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(0x99FFE11A);
        c.drawRoundRect(r, 22 * d, 22 * d, p);

        float x = r.left + r.width() * hx / 100f;
        float y = r.top + r.height() * vy / 100f;
        p.setStrokeWidth(1 * d);
        p.setColor(0x33FFFFFF);
        c.drawLine(x, r.top + 6 * d, x, r.bottom - 6 * d, p);
        c.drawLine(r.left + 6 * d, y, r.right - 6 * d, y, p);

        p.setStyle(Paint.Style.FILL);
        p.setColor(0x44FFE11A);
        c.drawCircle(x, y, 16 * d, p);
        p.setColor(0xFFFFE11A);
        c.drawCircle(x, y, 8 * d, p);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN && getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            rect();
            hx = Math.round(Math.max(0f, Math.min(1f, (e.getX() - r.left) / r.width())) * 100f);
            vy = Math.round(Math.max(0f, Math.min(1f, (e.getY() - r.top) / r.height())) * 100f);
            invalidate();
            if (listener != null) listener.onPos(hx, vy);
        }
        return true;
    }
}
