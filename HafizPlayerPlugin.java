package com.yusuf.kuranikerim;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.util.Locale;

@CapacitorPlugin(name = "HafizPlayer")
public class HafizPlayerPlugin extends Plugin {

    public static HafizPlayerPlugin instance;
    public static volatile boolean playing = false;

    @Override
    public void load() {
        instance = this;
    }

    @PluginMethod
    public void requestNotif(PluginCall call) {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && ContextCompat.checkSelfPermission(getContext(), Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(getActivity(),
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7001);
            }
        } catch (Exception e) {
            // yoksay
        }
        call.resolve();
    }

    @PluginMethod
    public void battery(PluginCall call) {
        try {
            if (Build.VERSION.SDK_INT >= 23) {
                PowerManager pm = (PowerManager) getContext().getSystemService(Context.POWER_SERVICE);
                String pkg = getContext().getPackageName();
                if (pm != null && !pm.isIgnoringBatteryOptimizations(pkg)) {
                    Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                    i.setData(Uri.parse("package:" + pkg));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(i);
                }
            }
        } catch (Exception e) {
            // yoksay
        }
        call.resolve();
    }

    @PluginMethod
    public void update(PluginCall call) {
        String title = call.getString("title", "Hafız Yusuf");
        String text = call.getString("text", "");
        Boolean pl = call.getBoolean("playing", false);
        playing = pl != null && pl;
        Intent i = new Intent(getContext(), HafizPlayerService.class);
        i.setAction(HafizPlayerService.ACTION_UPDATE);
        i.putExtra("title", title);
        i.putExtra("text", text);
        i.putExtra("playing", playing);
        Double pos = call.getDouble("pos", 0.0);
        Double dur = call.getDouble("dur", 0.0);
        Double rate = call.getDouble("rate", 1.0);
        i.putExtra("pos", pos == null ? 0L : pos.longValue());
        i.putExtra("dur", dur == null ? 0L : dur.longValue());
        i.putExtra("rate", rate == null ? 1f : rate.floatValue());
        try {
            ContextCompat.startForegroundService(getContext(), i);
        } catch (Exception e) {
            // uygulama arka planda ve servis kapaliysa baslatilamaz
        }
        call.resolve();
    }

    @PluginMethod
    public void stop(PluginCall call) {
        playing = false;
        try {
            getContext().stopService(new Intent(getContext(), HafizPlayerService.class));
        } catch (Exception e) {
            // yoksay
        }
        call.resolve();
    }


    // ---- Turkce sesli okuma (tefsir / meal) ----
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private Runnable ttsPending;

    private void emitTts(String name, String id) {
        JSObject o = new JSObject();
        o.put("id", id);
        notifyListeners(name, o);
    }

    private void withTts(final Runnable r) {
        if (tts != null && ttsReady) {
            r.run();
            return;
        }
        ttsPending = r;
        if (tts != null) return;
        tts = new TextToSpeech(getContext().getApplicationContext(), new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                ttsReady = (status == TextToSpeech.SUCCESS);
                if (ttsReady) {
                    try {
                        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                            @Override
                            public void onStart(String utteranceId) {
                            }

                            @Override
                            public void onDone(String utteranceId) {
                                emitTts("ttsdone", utteranceId);
                            }

                            @Override
                            public void onError(String utteranceId) {
                                emitTts("ttserr", utteranceId);
                            }
                        });
                    } catch (Exception e) {
                        // yoksay
                    }
                }
                Runnable p = ttsPending;
                ttsPending = null;
                if (p != null) p.run();
            }
        });
    }

    @PluginMethod
    public void speak(PluginCall call) {
        final String text = call.getString("text", "");
        final String id = call.getString("id", "0");
        final String voice = call.getString("voice", "");
        final String lang = call.getString("lang", "tr-TR");
        Float pf = call.getFloat("pitch", 1f);
        final float pitch = pf == null ? 1f : pf;
        Float rf = call.getFloat("rate", 1f);
        final float rate = rf == null ? 1f : rf;
        call.resolve();
        getBridge().executeOnMainThread(new Runnable() {
            @Override
            public void run() {
                withTts(new Runnable() {
                    @Override
                    public void run() {
                        if (!ttsReady) {
                            emitTts("ttserr", id);
                            return;
                        }
                        try {
                            Locale loc = (lang == null || lang.isEmpty()) ? new Locale("tr", "TR") : Locale.forLanguageTag(lang);
                            int lr = tts.setLanguage(loc);
                            if (lr == TextToSpeech.LANG_MISSING_DATA || lr == TextToSpeech.LANG_NOT_SUPPORTED) {
                                emitTts("ttserr", id);
                                return;
                            }
                            if (voice != null && !voice.isEmpty()) {
                                try {
                                    java.util.Set<android.speech.tts.Voice> vs = tts.getVoices();
                                    if (vs != null) {
                                        for (android.speech.tts.Voice v : vs) {
                                            if (v.getName().equals(voice)) {
                                                tts.setVoice(v);
                                                break;
                                            }
                                        }
                                    }
                                } catch (Exception e) {
                                    // yoksay
                                }
                            }
                            tts.setSpeechRate(rate);
                            tts.setPitch(pitch);
                            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id);
                        } catch (Exception e) {
                            emitTts("ttserr", id);
                        }
                    }
                });
            }
        });
    }

    @PluginMethod
    public void voices(final PluginCall call) {
        getBridge().executeOnMainThread(new Runnable() {
            @Override
            public void run() {
                withTts(new Runnable() {
                    @Override
                    public void run() {
                        JSArray arr = new JSArray();
                        try {
                            if (ttsReady && tts != null && tts.getVoices() != null) {
                                for (android.speech.tts.Voice v : tts.getVoices()) {
                                    if (v.getLocale() != null && "tr".equals(v.getLocale().getLanguage())) {
                                        JSObject o = new JSObject();
                                        o.put("name", v.getName());
                                        o.put("quality", v.getQuality());
                                        o.put("network", v.isNetworkConnectionRequired());
                                        arr.put(o);
                                    }
                                }
                            }
                        } catch (Exception e) {
                            // yoksay
                        }
                        JSObject res = new JSObject();
                        res.put("voices", arr);
                        call.resolve(res);
                    }
                });
            }
        });
    }

    @PluginMethod
    public void ttsStop(PluginCall call) {
        try {
            if (tts != null) tts.stop();
        } catch (Exception e) {
            // yoksay
        }
        call.resolve();
    }

    @Override
    protected void handleOnDestroy() {
        try {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
        } catch (Exception e) {
            // yoksay
        }
    }

    public void emit(String action, long pos) {
        JSObject o = new JSObject();
        o.put("a", action);
        o.put("pos", pos);
        notifyListeners("action", o);
    }

    public void emit(String action) {
        JSObject o = new JSObject();
        o.put("a", action);
        notifyListeners("action", o);
    }
}
