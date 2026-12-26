package com.floatingcar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** A thumb stick: reports a direction with x and y between -1 and 1. */
class JoystickView extends View {
    interface Listener { void moved(float x, float y); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Listener listener;
    private final int color;
    private float x, y, sentX, sentY;

    JoystickView(Context c, int color, Listener listener) {
        super(c);
        this.color = color;
        this.listener = listener;
        setContentDescription("Joystick");
    }

    @Override
    protected void onDraw(Canvas c) {
        float mid = getWidth() / 2f, knob = mid * 0.4f, travel = mid - knob;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor((color & 0x00FFFFFF) | 0x77000000);
        c.drawCircle(mid, mid, mid - 3, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4);
        paint.setColor(0xBBFFFFFF);
        c.drawCircle(mid, mid, mid - 3, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xEEE9ECF1);
        c.drawCircle(mid + x * travel, mid + y * travel, knob, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            x = 0;
            y = 0;
        } else {
            float mid = getWidth() / 2f, travel = mid * 0.6f;
            x = (e.getX() - mid) / travel;
            y = (e.getY() - mid) / travel;
            float length = (float) Math.hypot(x, y);
            if (length > 1) {
                x /= length;
                y /= length;
            }
        }
        invalidate();
        if (Math.abs(x - sentX) > 0.04f || Math.abs(y - sentY) > 0.04f || (x == 0 && y == 0)) {
            sentX = x;
            sentY = y;
            listener.moved(x, y);
        }
        return true;
    }
}
