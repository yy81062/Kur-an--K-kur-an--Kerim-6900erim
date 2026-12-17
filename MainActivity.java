package com.yusuf.kuranikerim;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebView;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(HafizPlayerPlugin.class);
        super.onCreate(savedInstanceState);
        try {
            getBridge().getWebView().getSettings().setMediaPlaybackRequiresUserGesture(false);
        } catch (Exception e) {
            // yoksay
        }
    }

    @Override
    public void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        try {
            if (intent != null && intent.getBooleanExtra("hafiz_open", false)
                    && HafizPlayerPlugin.instance != null) {
                HafizPlayerPlugin.instance.emit("open");
            }
        } catch (Exception e) {
            // yoksay
        }
    }

    // Uygulama arka plana gecince WebView'in sesi durdurmamasi icin
    private void keepAlive() {
        if (!HafizPlayerPlugin.playing) return;
        try {
            final WebView w = getBridge().getWebView();
            w.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        w.onResume();
                        w.resumeTimers();
                        w.dispatchWindowVisibilityChanged(View.VISIBLE);
                    } catch (Exception e) {
                        // yoksay
                    }
                }
            }, 400);
        } catch (Exception e) {
            // yoksay
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        keepAlive();
    }

    @Override
    public void onStop() {
        super.onStop();
        keepAlive();
    }
}
