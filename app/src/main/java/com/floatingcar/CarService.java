package com.floatingcar;

import android.app.KeyguardManager;
import android.os.PowerManager;
import android.webkit.JavascriptInterface;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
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
    private JSONObject config = new JSONObject();
    private float scale = 1;
    private boolean auto;
    private long lastPrank;
    private boolean menuOpen, reverse;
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
        if (intent != null && intent.getStringExtra("config") != null) {
            try {
                config = new JSONObject(intent.getStringExtra("config"));
            } catch (org.json.JSONException ignored) {
                config = new JSONObject();
            }
        }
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

    private int sp(float v) { return Math.round(v * dp * scale); }

    private void addWindows() {
        wm = getSystemService(WindowManager.class);
        dp = getResources().getDisplayMetrics().density;
        scene = new WebView(this);
        scene.setBackgroundColor(0);
        scene.getSettings().setJavaScriptEnabled(true);
        scene.getSettings().setDomStorageEnabled(true);
        scene.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void prank() {
                if (scene != null) scene.post(CarService.this::mischief);
            }
        }, "Host");
        scene.getSettings().setMediaPlaybackRequiresUserGesture(false);
        scene.loadUrl("file:///android_asset/game.html#app");
        WindowManager.LayoutParams sceneParams = params(WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
        sceneParams.alpha = 0.8f; // Android blocks touches under more opaque overlays
        wm.addView(scene, sceneParams);

        scale = config.optInt("size", 100) / 100f;
        remote = buildRemote();
        remoteParams = params(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, 0);
        remoteParams.gravity = Gravity.BOTTOM | Gravity.LEFT;
        remoteParams.x = px(16);
        remoteParams.y = px(60);
        wm.addView(remote, remoteParams);
    }

    /** Only when the player switched it on: go home or open one of the ticked apps. */
    private void mischief() {
        long now = System.currentTimeMillis();
        if (scene == null || !config.optBoolean("prank") || config.optInt("anger") <= 60 || now - lastPrank < 45000) return;
        if (!getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) return;
        lastPrank = now;
        List<String> apps = new ArrayList<>(getSharedPreferences("car", MODE_PRIVATE)
                .getStringSet("apps", new HashSet<>()));
        Intent open = null;
        if (!apps.isEmpty() && Math.random() < 0.7) {
            open = getPackageManager().getLaunchIntentForPackage(apps.get((int) (Math.random() * apps.size())));
        }
        if (open == null) open = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        try {
            startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) {
            // the app was removed or cannot be opened
        }
    }

    private void js(String code) {
        if (scene != null) scene.evaluateJavascript(code, null);
    }

    private TextView key(LinearLayout row, String label, String description, int width) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setContentDescription(description);
        t.setTextSize((label.length() > 2 ? 12 : 18) * scale);
        t.setTextColor(0xFF1A1C21);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFFE9ECF1);
        bg.setCornerRadius(config.optBoolean("round") ? sp(40) : sp(12));
        t.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(sp(width), sp(42));
        lp.setMargins(sp(3), sp(3), sp(3), sp(3));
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

    private int skin() {
        switch (config.optString("skin")) {
            case "Red": return 0xE67D2320;
            case "Blue": return 0xE61D3F6E;
            case "Green": return 0xE61F5238;
            case "Purple": return 0xE643296B;
            default: return 0xE623262D;
        }
    }

    private String style() {
        return config.optString("controls", "stick");
    }

    private String styleName() {
        return style().equals("wheel") ? "Wheel" : style().equals("arrows") ? "Arrows" : "Joystick";
    }

    /** The player's choice of joystick, steering wheel with gear lever, or arrows. */
    private View buildControls() {
        LinearLayout holder = new LinearLayout(this);
        holder.setGravity(Gravity.CENTER);
        if (style().equals("wheel")) {
            WheelView wheel = new WheelView(this, (steer, held) ->
                    js("steerWheel(" + steer + "," + (held ? (reverse ? -1 : 1) : 0) + ")"));
            holder.addView(wheel, new LinearLayout.LayoutParams(sp(140), sp(140)));
            TextView lever = key(holder, "", "Gear lever: D is drive, R is reverse", 46);
            lever.getLayoutParams().height = sp(96);
            lever.setTextSize(20 * scale);
            lever.setText(reverse ? "D\n│\n● R" : "● D\n│\nR");
            lever.setOnClickListener(v -> {
                reverse = !reverse;
                lever.setText(reverse ? "D\n│\n● R" : "● D\n│\nR");
            });
        } else if (style().equals("arrows")) {
            LinearLayout pad = new LinearLayout(this);
            pad.setOrientation(LinearLayout.VERTICAL);
            hold(key(row(pad), "▲", "Forward", 56), on -> js("key('up'," + on + ")"));
            LinearLayout low = row(pad);
            hold(key(low, "◀", "Steer left", 56), on -> js("key('left'," + on + ")"));
            hold(key(low, "▼", "Reverse", 56), on -> js("key('down'," + on + ")"));
            hold(key(low, "▶", "Steer right", 56), on -> js("key('right'," + on + ")"));
            holder.addView(pad);
        } else {
            JoystickView joystick = new JoystickView(this, skin(), (x, y) -> js("joy(" + x + "," + y + ")"));
            holder.addView(joystick, new LinearLayout.LayoutParams(sp(130), sp(130)));
        }
        return holder;
    }

    private void resize(float by) {
        scale = Math.max(0.6f, Math.min(1.5f, scale + by));
        wm.removeView(remote);
        menuOpen = true;
        remote = buildRemote();
        wm.addView(remote, remoteParams);
    }

    /** Just a joystick and a small menu button: no remote body. */
    private View buildRemote() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(sp(4), sp(4), sp(4), sp(4));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(skin());
        bg.setCornerRadius(sp(16));
        panel.setBackground(bg);
        panel.setVisibility(menuOpen ? View.VISIBLE : View.GONE);
        box.addView(panel, new LinearLayout.LayoutParams(sp(210), LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView menu = key(row(box), "⋯", "Buttons. Drag to move", 46);
        View stick = buildControls();
        box.addView(stick);
        stick.setVisibility(auto ? View.GONE : View.VISIBLE);

        String[][] all = {{"honk", "Honk"}, {"race", "Race"}, {"mission", "Mission"},
                {"vehicle", "Vehicle"}, {"weather", "Weather"}, {"paint", "Paint"}};
        JSONArray chosen = config.optJSONArray("btns");
        LinearLayout line = null;
        int count = 0;
        for (String[] b : all) {
            if (chosen != null && !chosen.toString().contains("\"" + b[0] + "\"")) continue;
            if (count++ % 3 == 0) line = row(panel);
            key(line, b[1], b[1], 62).setOnClickListener(v -> js("cmd('" + b[0] + "')"));
        }
        key(row(panel), "Controls: " + styleName(), "Change controls", 160).setOnClickListener(v -> {
            String next = style().equals("stick") ? "wheel" : style().equals("wheel") ? "arrows" : "stick";
            try {
                config.put("controls", next);
            } catch (org.json.JSONException ignored) {
            }
            js("release();update(s=>s.controls='" + next + "')");
            resize(0);
        });
        LinearLayout last = row(panel);
        key(last, "−", "Smaller joystick", 30).setOnClickListener(v -> resize(-0.1f));
        key(last, "+", "Bigger joystick", 30).setOnClickListener(v -> resize(0.1f));
        TextView autoKey = key(last, auto ? "Stop auto" : "Auto", "Autopilot", 80);
        autoKey.setOnClickListener(v -> {
            auto = !auto;
            autoKey.setText(auto ? "Stop auto" : "Auto");
            stick.setVisibility(auto ? View.GONE : View.VISIBLE);
            js("release();cmd('auto')");
            menuOpen = false;
            panel.setVisibility(View.GONE);
        });
        key(last, "✕", "Close", 30).setOnClickListener(v -> stopSelf());

        // tap the dots for buttons, drag them to move the joystick
        final float[] from = new float[4];
        final boolean[] dragged = new boolean[1];
        menu.setOnTouchListener((v, e) -> {
            float dx = e.getRawX() - from[0], dy = e.getRawY() - from[1];
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                from[0] = e.getRawX();
                from[1] = e.getRawY();
                from[2] = remoteParams.x;
                from[3] = remoteParams.y;
                dragged[0] = false;
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && (dragged[0] || Math.hypot(dx, dy) > px(10))) {
                dragged[0] = true;
                remoteParams.x = Math.round(from[2] + dx);
                remoteParams.y = Math.round(from[3] - dy);
                wm.updateViewLayout(remote, remoteParams);
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP && !dragged[0]) {
                menuOpen = !menuOpen;
                panel.setVisibility(menuOpen ? View.VISIBLE : View.GONE);
            }
            return true;
        });
        return box;
    }

    @Override
    public void onDestroy() {
        if (scene != null) {
            wm.removeView(scene);
            wm.removeView(remote);
            scene.destroy();
            scene = null;
            auto = false;
            menuOpen = false;
            reverse = false;
        }
    }
}
