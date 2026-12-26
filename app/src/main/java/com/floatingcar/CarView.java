package com.floatingcar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Top-down car, drawn pointing right and rotated to its heading. */
class CarView extends View {
    private static final int[] COLORS = {0xFFE8433F, 0xFFFFC233, 0xFF3D8BFD, 0xFF8B5CF6, 0xFFF472B6, 0xFFF4F6F8};
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int color;
    float heading = -90;

    CarView(Context c) { super(c); }

    void nextColor() {
        color = (color + 1) % COLORS.length;
        invalidate();
    }

    private void box(Canvas c, float x, float y, float w, float h, float r, int argb) {
        paint.setColor(argb);
        c.drawRoundRect(x, y, x + w, y + h, r, r, paint);
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = getWidth() / 64f;
        c.translate(getWidth() / 2f, getHeight() / 2f);
        c.rotate(heading);
        c.scale(s, s);
        for (int x = -21; x <= 7; x += 28) {
            box(c, x, -19, 14, 8, 3, 0xFF15161A);
            box(c, x, 11, 14, 8, 3, 0xFF15161A);
        }
        box(c, -25, -14, 50, 28, 9, COLORS[color]);
        box(c, -12, -11, 24, 22, 6, 0xFF1D2B3A);
        box(c, -9, -9, 14, 18, 4, COLORS[color]);
        box(c, 21, -11, 5, 6, 2, 0xFFFFF7C2);
        box(c, 21, 5, 5, 6, 2, 0xFFFFF7C2);
        box(c, -26, -11, 4, 6, 1, 0xFF9A1B1B);
        box(c, -26, 5, 4, 6, 1, 0xFF9A1B1B);
    }
}
