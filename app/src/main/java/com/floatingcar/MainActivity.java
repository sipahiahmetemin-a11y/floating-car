package com.floatingcar;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Home screen: the garage and settings page from game.html. */
public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.addJavascriptInterface(new Host(), "Host");
        web.setFitsSystemWindows(true);
        web.setBackgroundColor(0xFF14161B);
        web.loadUrl("file:///android_asset/game.html#home");
        setContentView(web);
        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.evaluateJavascript("if (window.refresh) refresh()", null);
    }

    private class Host {
        @JavascriptInterface
        public void start(String config) {
            runOnUiThread(() -> {
                if (!Settings.canDrawOverlays(MainActivity.this)) {
                    Toast.makeText(MainActivity.this, "Turn on Display over other apps, then tap Start again", Toast.LENGTH_LONG).show();
                    startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName())));
                    return;
                }
                stopService(new Intent(MainActivity.this, CarService.class));
                web.postDelayed(() -> {
                    startForegroundService(new Intent(MainActivity.this, CarService.class).putExtra("config", config));
                    moveTaskToBack(true);
                }, 200);
            });
        }

        @JavascriptInterface
        public void stop() {
            stopService(new Intent(MainActivity.this, CarService.class));
        }

        @JavascriptInterface
        public void honk(int type) {
            runOnUiThread(() -> {
                ToneGenerator t = new ToneGenerator(AudioManager.STREAM_MUSIC, 80);
                t.startTone(ToneGenerator.TONE_PROP_BEEP2, 250);
                web.postDelayed(t::release, 400);
            });
        }

        @JavascriptInterface
        public void chooseApps() {
            runOnUiThread(MainActivity.this::showApps);
        }
    }

    private void showApps() {
        Intent launcher = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = getPackageManager().queryIntentActivities(launcher, 0);
        found.sort((a, b) -> a.loadLabel(getPackageManager()).toString()
                .compareToIgnoreCase(b.loadLabel(getPackageManager()).toString()));
        List<String> names = new ArrayList<>();
        List<String> packages = new ArrayList<>();
        for (ResolveInfo r : found) {
            String p = r.activityInfo.packageName;
            if (p.equals(getPackageName()) || packages.contains(p)) continue;
            packages.add(p);
            names.add(r.loadLabel(getPackageManager()).toString());
        }
        Set<String> chosen = new HashSet<>(getSharedPreferences("car", MODE_PRIVATE)
                .getStringSet("apps", new HashSet<>()));
        boolean[] ticked = new boolean[packages.size()];
        for (int i = 0; i < ticked.length; i++) ticked[i] = chosen.contains(packages.get(i));
        new AlertDialog.Builder(this)
                .setTitle("Apps drivers may open")
                .setMultiChoiceItems(names.toArray(new String[0]), ticked, (d, i, on) -> {
                    if (on) chosen.add(packages.get(i));
                    else chosen.remove(packages.get(i));
                })
                .setPositiveButton("Save", (d, w) -> getSharedPreferences("car", MODE_PRIVATE)
                        .edit().putStringSet("apps", chosen).apply())
                .setNegativeButton("Cancel", null)
                .show();
    }
}
