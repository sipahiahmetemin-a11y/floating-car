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
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.webkit.WebView;

public class CarService extends Service {
    private WindowManager wm;
    private WebView scene;
    private View remote;
    private LinearLayout picker;
    private WindowManager.LayoutParams remoteParams;
    private float dp;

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
        } else if (scene == null) {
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
        Rect screen = wm.getCurrentWindowMetrics().getBounds();

        scene = new WebView(this);
        scene.setBackgroundColor(0);
        scene.getSettings().setJavaScriptEnabled(true);
        scene.getSettings().setMediaPlaybackRequiresUserGesture(false);
        scene.loadUrl("file:///android_asset/game.html#app");
        WindowManager.LayoutParams sceneParams = params(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        sceneParams.alpha = 0.8f; // Android blocks touches under more opaque overlays
        wm.addView(scene, sceneParams);

        remote = buildRemote();
        remoteParams = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, 0);
        remoteParams.x = px(16);
        remoteParams.y = screen.height() - px(320);
        remote.addOnLayoutChangeListener((v, l, t, rr, b, ol, ot, or, ob) -> {
            int lowest = wm.getCurrentWindowMetrics().getBounds().height() - (b - t) - px(40);
            if (remoteParams.y > lowest) {
                remoteParams.y = Math.max(0, lowest);
                v.post(() -> { if (scene != null) wm.updateViewLayout(remote, remoteParams); });
            }
        });
        wm.addView(remote, remoteParams);
    }

    private void js(String code) {
        if (scene != null) scene.evaluateJavascript(code, null);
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

        picker = new LinearLayout(this);
        picker.setOrientation(LinearLayout.VERTICAL);
        picker.setVisibility(View.GONE);
        box.addView(picker);
        // same order as the vehicles list in game.html; bar length shows top speed
        String[] names = {"🚗 Sedan", "🏎️ Sports car", "🚙 Jeep", "🚓 Police car", "🚚 Truck", "🚌 Bus", "🏍️ Motorbike"};
        int[] speeds = {320, 420, 280, 380, 240, 200, 400};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            LinearLayout line = row(picker);
            String bar = "■■■■■■■■■■".substring(0, Math.round(speeds[i] / 42f));
            TextView choice = key(line, names[i] + "  " + bar, names[i], 200);
            choice.getLayoutParams().height = px(30);
            choice.setOnClickListener(v -> {
                js("cmd('v:" + index + "')");
                picker.setVisibility(View.GONE);
            });
        }

        LinearLayout top = row(box);
        hold(key(top, "▲", "Forward", 58), on -> js("key('up',"+on+")"));
        LinearLayout middle = row(box);
        hold(key(middle, "◀", "Steer left", 58), on -> js("key('left',"+on+")"));
        hold(key(middle, "▼", "Reverse", 58), on -> js("key('down',"+on+")"));
        hold(key(middle, "▶", "Steer right", 58), on -> js("key('right',"+on+")"));
        LinearLayout modes = row(box);
        command(modes, "Auto", "auto");
        key(modes, "Vehicle", "Choose vehicle", 58).setOnClickListener(v ->
                picker.setVisibility(picker.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
        command(modes, "Weather", "weather");
        LinearLayout bottom = row(box);
        command(bottom, "Honk", "honk");
        command(bottom, "Paint", "paint");
        key(bottom, "Close", "Close", 58).setOnClickListener(v -> stopSelf());
        return box;
    }

    private void command(LinearLayout row, String label, String name) {
        key(row, label, label, 58).setOnClickListener(v -> js("cmd('" + name + "')"));
    }

    @Override
    public void onDestroy() {
        if (scene != null) {
            wm.removeView(scene);
            wm.removeView(remote);
            scene.destroy();
            scene = null;
        }
    }
}
