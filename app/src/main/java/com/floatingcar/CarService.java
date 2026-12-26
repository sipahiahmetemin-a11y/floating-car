package com.floatingcar;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class CarService extends Service implements Choreographer.FrameCallback {
    private WindowManager wm;
    private CarView car;
    private View remote;
    private WindowManager.LayoutParams carParams, remoteParams;
    private ToneGenerator tone;
    private boolean up, down, left, right;
    private float x, y, speed, dp;
    private long last;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        goForeground();
        if (!Settings.canDrawOverlays(this)) {
            stopSelf();
        } else if (car == null) {
            addWindows();
        }
        return START_NOT_STICKY;
    }

    private void goForeground() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("car", "Floating Car", NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop = PendingIntent.getService(this, 0,
                new Intent(this, CarService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, "car")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle("Floating Car is running")
                .setContentText("Tap to stop")
                .setContentIntent(stop)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }
    }

    private WindowManager.LayoutParams params(int w, int h, int extraFlags) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | extraFlags,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.setFitInsetsTypes(0);
        return p;
    }

    private int px(float v) { return Math.round(v * dp); }

    private void addWindows() {
        wm = getSystemService(WindowManager.class);
        dp = getResources().getDisplayMetrics().density;
        tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 80);
        Rect screen = wm.getCurrentWindowMetrics().getBounds();
        x = screen.width() / 2f;
        y = screen.height() / 3f;

        car = new CarView(this);
        carParams = params(px(64), px(64), WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        carParams.alpha = 0.8f; // Android blocks touches under more opaque overlays
        carParams.x = Math.round(x) - px(32);
        carParams.y = Math.round(y) - px(32);
        wm.addView(car, carParams);

        remote = buildRemote();
        remoteParams = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, 0);
        remoteParams.x = px(16);
        remoteParams.y = screen.height() - px(260);
        wm.addView(remote, remoteParams);

        Choreographer.getInstance().postFrameCallback(this);
    }

    private TextView key(LinearLayout row, String label, String description, int width) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setContentDescription(description);
        t.setTextSize(label.length() > 2 ? 13 : 20);
        t.setTextColor(0xFF1A1C21);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFE9ECF1);
        bg.setCornerRadius(px(14));
        t.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(width), px(50));
        lp.setMargins(px(4), px(4), px(4), px(4));
        row.addView(t, lp);
        return t;
    }

    private interface Held { void set(boolean on); }

    private void hold(View v, Held held) {
        v.setOnTouchListener((view, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                held.set(true);
                view.setAlpha(0.6f);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                held.set(false);
                view.setAlpha(1f);
            }
            return true;
        });
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER);
        parent.addView(r);
        return r;
    }

    private View buildRemote() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(8), px(4), px(8), px(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE623262D);
        bg.setCornerRadius(px(24));
        box.setBackground(bg);

        TextView handle = new TextView(this);
        handle.setText("• • •  drag  • • •");
        handle.setTextColor(0xFFAAB0BC);
        handle.setGravity(Gravity.CENTER);
        handle.setPadding(0, px(6), 0, px(6));
        box.addView(handle);
        final float[] from = new float[4];
        handle.setOnTouchListener((v, e) -> {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                from[0] = e.getRawX();
                from[1] = e.getRawY();
                from[2] = remoteParams.x;
                from[3] = remoteParams.y;
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                remoteParams.x = Math.round(from[2] + e.getRawX() - from[0]);
                remoteParams.y = Math.round(from[3] + e.getRawY() - from[1]);
                wm.updateViewLayout(remote, remoteParams);
            }
            return true;
        });

        LinearLayout top = row(box);
        hold(key(top, "▲", "Forward", 58), on -> up = on);
        LinearLayout middle = row(box);
        hold(key(middle, "◀", "Steer left", 58), on -> left = on);
        hold(key(middle, "▼", "Reverse", 58), on -> down = on);
        hold(key(middle, "▶", "Steer right", 58), on -> right = on);
        LinearLayout bottom = row(box);
        key(bottom, "Honk", "Honk", 58).setOnClickListener(v -> tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 300));
        key(bottom, "Paint", "Change color", 58).setOnClickListener(v -> car.nextColor());
        key(bottom, "Close", "Close", 58).setOnClickListener(v -> stopSelf());
        return box;
    }

    @Override
    public void doFrame(long now) {
        if (car == null) return;
        float dt = last == 0 ? 0 : Math.min(0.033f, (now - last) / 1e9f);
        last = now;

        int gas = (up ? 1 : 0) - (down ? 1 : 0);
        int turn = (right ? 1 : 0) - (left ? 1 : 0);
        speed += gas * 520 * dt;
        speed *= (float) Math.pow(gas != 0 ? 0.35 : 0.08, dt);
        speed = Math.max(-150, Math.min(330, speed));
        if (gas == 0 && Math.abs(speed) < 2) speed = 0;
        car.heading += turn * 195 * dt * Math.max(-1, Math.min(1, speed / 110));

        double angle = Math.toRadians(car.heading);
        x += (float) Math.cos(angle) * speed * dp * dt;
        y += (float) Math.sin(angle) * speed * dp * dt;

        Rect screen = wm.getCurrentWindowMetrics().getBounds();
        float margin = 24 * dp;
        float cx = Math.max(margin, Math.min(screen.width() - margin, x));
        float cy = Math.max(margin, Math.min(screen.height() - margin, y));
        if (cx != x || cy != y) speed *= -0.4f;
        x = cx;
        y = cy;

        int nx = Math.round(x) - px(32), ny = Math.round(y) - px(32);
        if (nx != carParams.x || ny != carParams.y) {
            carParams.x = nx;
            carParams.y = ny;
            wm.updateViewLayout(car, carParams);
        }
        car.invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void onDestroy() {
        Choreographer.getInstance().removeFrameCallback(this);
        if (car != null) {
            wm.removeView(car);
            wm.removeView(remote);
            tone.release();
            car = null;
        }
    }
}
