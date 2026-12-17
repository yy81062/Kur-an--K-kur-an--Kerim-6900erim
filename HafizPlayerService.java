package com.yusuf.kuranikerim;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

public class HafizPlayerService extends Service {

    public static final String ACTION_UPDATE = "com.yusuf.kuranikerim.UPDATE";
    public static final String ACTION_TOGGLE = "com.yusuf.kuranikerim.TOGGLE";
    public static final String ACTION_PREV = "com.yusuf.kuranikerim.PREV";
    public static final String ACTION_NEXT = "com.yusuf.kuranikerim.NEXT";
    public static final String ACTION_STOP = "com.yusuf.kuranikerim.STOP";
    public static final String ACTION_REVIVE = "com.yusuf.kuranikerim.REVIVE";

    private static final String CHANNEL = "hafiz_player";
    private static final int NOTIF_ID = 4711;

    private MediaSession session;
    private PowerManager.WakeLock wakeLock;
    private WifiManager.WifiLock wifiLock;
    private String title = "Kur’an-ı Kerim";
    private String text = "";
    private boolean playing = false;
    private boolean foreground = false;
    private boolean startedFg = false;
    private long pos = 0;
    private long dur = 0;
    private float rate = 1f;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();
        try {
            session = new MediaSession(this, "HafizSession");
            session.setCallback(new MediaSession.Callback() {
                @Override
                public void onPlay() {
                    emit("play");
                }

                @Override
                public void onPause() {
                    emit("pause");
                }

                @Override
                public void onSkipToNext() {
                    emit("next");
                }

                @Override
                public void onSkipToPrevious() {
                    emit("prev");
                }

                @Override
                public void onStop() {
                    emit("stop");
                }

                @Override
                public void onSeekTo(long p) {
                    emitPos("seek", p);
                }
            });
            session.setActive(true);
        } catch (Exception e) {
            session = null;
        }
        try {
            PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "hafiz:player");
            wakeLock.setReferenceCounted(false);
            wakeLock.acquire();
        } catch (Exception e) {
            wakeLock = null;
        }
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "hafiz:wifi");
            wifiLock.setReferenceCounted(false);
            wifiLock.acquire();
        } catch (Exception e) {
            wifiLock = null;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String act = intent != null ? intent.getAction() : null;

        if (ACTION_STOP.equals(act)) {
            emit("stop");
            shutDown();
            return START_NOT_STICKY;
        }
        if (ACTION_TOGGLE.equals(act)) {
            emit("toggle");
        } else if (ACTION_PREV.equals(act)) {
            emit("prev");
        } else if (ACTION_NEXT.equals(act)) {
            emit("next");
        } else if (ACTION_UPDATE.equals(act) && intent != null) {
            String t = intent.getStringExtra("title");
            String x = intent.getStringExtra("text");
            if (t != null) title = t;
            if (x != null) text = x;
            playing = intent.getBooleanExtra("playing", false);
            pos = intent.getLongExtra("pos", 0L);
            dur = intent.getLongExtra("dur", 0L);
            rate = intent.getFloatExtra("rate", 1f);
            updateSession();
        }
        showNotification();
        return START_STICKY;
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        // uygulama son uygulamalardan kapatildiginda sesi de bitir
        shutDown();
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        releaseAll();
        super.onDestroy();
    }

    private void emit(String a) {
        try {
            if (HafizPlayerPlugin.instance != null) {
                HafizPlayerPlugin.instance.emit(a);
            }
        } catch (Exception e) {
            // yoksay
        }
    }

    private void emitPos(String a, long p) {
        try {
            if (HafizPlayerPlugin.instance != null) {
                HafizPlayerPlugin.instance.emit(a, p);
            }
        } catch (Exception e) {
            // yoksay
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Kur’an-ı Kerim oynatıcı",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    private void updateSession() {
        if (session == null) return;
        try {
            long actions = PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                    | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT
                    | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_STOP
                    | PlaybackState.ACTION_SEEK_TO;
            PlaybackState st = new PlaybackState.Builder()
                    .setActions(actions)
                    .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED,
                            pos, playing ? rate : 0f)
                    .build();
            session.setPlaybackState(st);
            MediaMetadata.Builder mb = new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, text);
            if (dur > 0) {
                mb.putLong(MediaMetadata.METADATA_KEY_DURATION, dur);
            }
            MediaMetadata md = mb.build();
            session.setMetadata(md);
        } catch (Exception e) {
            // yoksay
        }
    }

    private PendingIntent actionIntent(String action, int code) {
        Intent i = new Intent(this, HafizPlayerService.class);
        i.setAction(action);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getService(this, code, i, fl);
    }

    private Notification buildNotification() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(this, CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        Intent launch = new Intent(this, MainActivity.class);
        launch.setAction(Intent.ACTION_MAIN);
        launch.addCategory(Intent.CATEGORY_LAUNCHER);
        launch.putExtra("hafiz_open", true);
        launch.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent open = PendingIntent.getActivity(this, 0, launch,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        b.setSmallIcon(playing ? android.R.drawable.ic_media_play : android.R.drawable.ic_media_pause)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setOngoing(playing)
                .setDeleteIntent(playing ? actionIntent(ACTION_REVIVE, 5) : null)
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(android.R.drawable.ic_media_previous, "Önceki", actionIntent(ACTION_PREV, 1))
                .addAction(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        playing ? "Duraklat" : "Oynat", actionIntent(ACTION_TOGGLE, 2))
                .addAction(android.R.drawable.ic_media_next, "Sonraki", actionIntent(ACTION_NEXT, 3))
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Kapat", actionIntent(ACTION_STOP, 4));

        Notification.MediaStyle style = new Notification.MediaStyle();
        if (session != null) {
            style.setMediaSession(session.getSessionToken());
        }
        style.setShowActionsInCompactView(0, 1, 2);
        b.setStyle(style);
        Notification n = b.build();
        if (playing) {
            n.flags |= Notification.FLAG_NO_CLEAR | Notification.FLAG_ONGOING_EVENT;
        }
        return n;
    }

    private void showNotification() {
        Notification n = buildNotification();
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (!startedFg || (playing && !foreground)) {
                if (Build.VERSION.SDK_INT >= 29) {
                    startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                } else {
                    startForeground(NOTIF_ID, n);
                }
                startedFg = true;
                foreground = true;
            } else {
                nm.notify(NOTIF_ID, n);
            }
            if (!playing && foreground) {
                // duraklatilinca bildirim kaydirilarak silinebilsin
                stopForeground(false);
                foreground = false;
                nm.notify(NOTIF_ID, n);
            }
        } catch (Exception e) {
            // bildirim olusturulamazsa uygulama cokmesin: en basit bildirimle on plana gec
            try {
                if (!startedFg) {
                    startForeground(NOTIF_ID, fallbackNotification());
                    startedFg = true;
                    foreground = true;
                }
            } catch (Exception e2) {
                // yoksay
            }
        }
    }

    private Notification fallbackNotification() {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            b = new Notification.Builder(this, CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        b.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title).setContentText(text);
        return b.build();
    }

    private void shutDown() {
        try {
            stopForeground(true);
        } catch (Exception e) {
            // yoksay
        }
        foreground = false;
        startedFg = false;
        stopSelf();
    }

    private void releaseAll() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        } catch (Exception e) {
            // yoksay
        }
        try {
            if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        } catch (Exception e) {
            // yoksay
        }
        try {
            if (session != null) {
                session.setActive(false);
                session.release();
            }
        } catch (Exception e) {
            // yoksay
        }
    }
}
