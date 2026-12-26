package com.floatingcar;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(60, 60, 60, 60);

        TextView info = new TextView(this);
        info.setText("Tap Start. The first time, turn on \"Display over other apps\" for Floating Car, then come back and tap Start again.");
        info.setTextSize(18);
        info.setGravity(Gravity.CENTER);
        root.addView(info);

        Button start = new Button(this);
        start.setText("Start car");
        start.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName())));
                return;
            }
            startForegroundService(new Intent(this, CarService.class));
            moveTaskToBack(true);
        });
        root.addView(start);

        Button stop = new Button(this);
        stop.setText("Stop car");
        stop.setOnClickListener(v -> stopService(new Intent(this, CarService.class)));
        root.addView(stop);
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }
}
