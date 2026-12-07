package com.karanlik.protokol;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;
import java.util.Locale;

public class MainActivity extends Activity implements SensorEventListener {
    private WebView web;
    private SensorManager sm;
    private Sensor gyro, gravity, accel;
    private final float[] g = new float[]{0, 0, 9.81f};
    private boolean haveGravitySensor = false;
    private long lastNs = 0;
    private boolean pageReady = false;

    @SuppressLint({"SetJavaScriptEnabled", "ClickableViewAccessibility"})
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web = new WebView(this);
        setContentView(web);
        web.setBackgroundColor(0xFF000000);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setLongClickable(false);
        web.setOnLongClickListener(v -> true);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override public void onPageFinished(WebView v, String url) { pageReady = true; }
        });
        web.setWebChromeClient(new WebChromeClient());
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        gravity = sm.getDefaultSensor(Sensor.TYPE_GRAVITY);
        accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        haveGravitySensor = gravity != null;
        web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
        hideBars();
    }

    private void hideBars() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }

    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) hideBars(); }

    @Override protected void onResume() {
        super.onResume();
        web.onResume();
        lastNs = 0;
        if (gyro != null) sm.registerListener(this, gyro, SensorManager.SENSOR_DELAY_GAME);
        if (gravity != null) sm.registerListener(this, gravity, SensorManager.SENSOR_DELAY_GAME);
        else if (accel != null) sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override protected void onPause() {
        sm.unregisterListener(this);
        web.onPause();
        super.onPause();
    }

    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }

    @Override public void onBackPressed() { /* oyun içinde geri tuşu kapatmasın */ }

    @Override public void onAccuracyChanged(Sensor s, int a) {}

    @Override public void onSensorChanged(SensorEvent e) {
        int t = e.sensor.getType();
        if (t == Sensor.TYPE_GRAVITY) {
            g[0] = e.values[0]; g[1] = e.values[1]; g[2] = e.values[2];
        } else if (t == Sensor.TYPE_ACCELEROMETER && !haveGravitySensor) {
            float k = 0.12f;
            g[0] += (e.values[0] - g[0]) * k; g[1] += (e.values[1] - g[1]) * k; g[2] += (e.values[2] - g[2]) * k;
        } else if (t == Sensor.TYPE_GYROSCOPE) {
            long now = e.timestamp;
            float dt = lastNs == 0 ? 0.016f : (now - lastNs) / 1e9f;
            lastNs = now;
            if (dt <= 0 || dt > 0.2f) dt = 0.016f;
            if (!pageReady) return;
            String js = String.format(Locale.US,
                    "window.kpGyroNative39&&kpGyroNative39(%.5f,%.5f,%.5f,%.4f,%.4f,%.4f,%.5f)",
                    e.values[0], e.values[1], e.values[2], g[0], g[1], g[2], dt);
            web.evaluateJavascript(js, null);
        }
    }
}
