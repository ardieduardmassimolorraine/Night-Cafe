package com.nightcafe.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager

class PlayService : Service() {
    private var wl: PowerManager.WakeLock? = null
    private var session: MediaSession? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Engine.init(applicationContext)
        if (Build.VERSION.SDK_INT >= 26) {
            val c = NotificationChannel(CH, "Playback", NotificationManager.IMPORTANCE_LOW)
            c.setShowBadge(false)
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(c)
        }
        try {
            session = MediaSession(this, "NightCafe").apply {
                setCallback(object : MediaSession.Callback() {
                    override fun onPlay() { Engine.playAll(true) }
                    override fun onPause() { Engine.playAll(false) }
                    override fun onSkipToNext() { Engine.skip(1) }
                    override fun onSkipToPrevious() { Engine.skip(-1) }
                    override fun onStop() { Engine.clearAll() }
                })
                isActive = true
            }
        } catch (e: Throwable) { }
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nightcafe:play").also { it.setReferenceCounted(false); it.acquire(12 * 3600 * 1000L) }
    }

    private fun act(cmd: String, code: Int): PendingIntent {
        val i = Intent(this, PlayService::class.java).setAction(ACT_CMD).putExtra("cmd", cmd)
        return PendingIntent.getForegroundService(this, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun build(): Notification {
        val playing = Engine.playing
        val open = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CH) else Notification.Builder(this)
        b.setSmallIcon(R.drawable.ic_stat).setContentTitle(Engine.title()).setContentText("Night Café")
            .setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC)
        fun ic(r: Int) = android.graphics.drawable.Icon.createWithResource(this, r)
        b.addAction(Notification.Action.Builder(ic(R.drawable.ic_n_prev), "Previous", act("prev", 1)).build())
        b.addAction(Notification.Action.Builder(ic(if (playing) R.drawable.ic_n_pause else R.drawable.ic_n_play), if (playing) "Pause" else "Play", act("toggle", 2)).build())
        b.addAction(Notification.Action.Builder(ic(R.drawable.ic_n_next), "Next", act("next", 3)).build())
        b.addAction(Notification.Action.Builder(ic(R.drawable.ic_n_stop), "Stop", act("stop", 4)).build())
        b.setColor(0xFF2A6BFF.toInt())
        val st = Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2)
        session?.let { st.setMediaSession(it.sessionToken) }
        b.setStyle(st)
        try {
            session?.setPlaybackState(PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP)
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, 0L, 1f).build())
            session?.setMetadata(android.media.MediaMetadata.Builder().putString(android.media.MediaMetadata.METADATA_KEY_TITLE, Engine.title()).putString(android.media.MediaMetadata.METADATA_KEY_ARTIST, "Night Café").build())
        } catch (e: Throwable) { }
        return b.build()
    }

    private fun fg() {
        val n = build()
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) else startForeground(1, n)
        } catch (e: Throwable) { }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Engine.init(applicationContext)
        fg()
        try {
            if (intent?.action == ACT_CMD) {
                val cmd = intent.getStringExtra("cmd") ?: ""
                when {
                    cmd == "timer" -> Engine.timerPoke()
                    cmd == "toggle" -> Engine.togglePlay()
                    cmd == "next" -> Engine.skip(1)
                    cmd == "prev" -> Engine.skip(-1)
                    cmd == "wtoggle" -> Engine.widgetPlay()
                    cmd == "wnext" -> Engine.widgetStep(1)
                    cmd == "wprev" -> Engine.widgetStep(-1)
                    cmd == "stop" -> Engine.clearAll()
                    cmd == "surprise" -> Engine.surprise()
                    cmd.startsWith("preset:") -> Lib.mixOf(cmd.substring(7))?.let { Engine.usePreset(it) }
                    cmd.startsWith("sleep:") -> { Engine.setTimer(cmd.substring(6).toIntOrNull() ?: 30, 0); if (!Engine.playing && Engine.active.isNotEmpty()) Engine.playAll(true) }
                }
            }
        } catch (e: Throwable) { }
        if (Engine.active.isEmpty() && !Engine.playing && !Engine.timerPending()) {
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
            return START_NOT_STICKY
        }
        fg()
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) { super.onTaskRemoved(rootIntent) }

    override fun onDestroy() {
        try { if (wl?.isHeld == true) wl?.release() } catch (e: Throwable) { }
        try { session?.release() } catch (e: Throwable) { }
        super.onDestroy()
    }

    companion object {
        const val CH = "nightcafe_play"
        const val ACT_CMD = "com.nightcafe.app.CMD"
        const val ACT_SYNC = "com.nightcafe.app.SYNC"
        fun sync(c: Context) {
            try {
                val i = Intent(c, PlayService::class.java).setAction(ACT_SYNC)
                if (Engine.active.isEmpty() && !Engine.playing) { c.stopService(i); return }
                if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
            } catch (e: Throwable) { }
        }
    }
}
