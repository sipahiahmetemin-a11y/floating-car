package com.floatingcar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Steering wheel: holding it presses the gas, turning it steers. */
class WheelView extends View {
    interface Listener { void changed(float steer, boolean held); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Listener listener;
    private float angle, lastTouch;

    WheelView(Context c, Listener listener) {
        super(c);
        this.listener = listener;
        setContentDescription("Steering wheel. Hold to drive, turn to steer");
    }

    @Override
    protected void onDraw(Canvas c) {
        float mid = getWidth() / 2f, rim = mid * 0.16f, r = mid - rim / 2 - 2;
        c.rotate(angle, mid, mid);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(rim);
        paint.setColor(0xEE1B1C20);
        c.drawCircle(mid, mid, r, paint);
        paint.setStrokeWidth(rim * 0.7f);
        paint.setColor(0xEE9AA0A8);
        c.drawLine(mid - r, mid, mid + r, mid, paint);
        c.drawLine(mid, mid, mid, mid + r, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF2B2E35);
        c.drawCircle(mid, mid, mid * 0.28f, paint);
        paint.setColor(0xFFFFC233);
        c.drawCircle(mid, mid - r, rim * 0.35f, paint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        float mid = getWidth() / 2f;
        float touch = (float) Math.toDegrees(Math.atan2(e.getY() - mid, e.getX() - mid));
        boolean held = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
        if (action == MotionEvent.ACTION_MOVE) {
            float turned = ((touch - lastTouch + 540) % 360) - 180;
            angle = Math.max(-120, Math.min(120, angle + turned));
        }
        if (!held) angle = 0;
        lastTouch = touch;
        invalidate();
        listener.changed(angle / 90f, held);
        return true;
    }
}
