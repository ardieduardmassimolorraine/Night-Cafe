package com.nightcafe.app;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;

public class PlayService extends Service {
  static final String CH = "nightcafe_play";
  PowerManager.WakeLock wl;

  @Override public IBinder onBind(Intent i) { return null; }

  PendingIntent act(String cmd, int code) {
    Intent i = new Intent(this, ControlReceiver.class).setAction("com.nightcafe.app.CMD").putExtra("cmd", cmd);
    return PendingIntent.getBroadcast(this, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }

  @Override public int onStartCommand(Intent in, int flags, int id) {
    String title = in != null && in.hasExtra("title") ? in.getStringExtra("title") : "Night Café";
    boolean playing = in == null || in.getBooleanExtra("playing", true);
    if (Build.VERSION.SDK_INT >= 26) {
      NotificationChannel c = new NotificationChannel(CH, "Reproducción", NotificationManager.IMPORTANCE_LOW);
      c.setShowBadge(false);
      ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(c);
    }
    Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CH) : new Notification.Builder(this);
    b.setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText("Night Café")
      .setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC);
    b.addAction(new Notification.Action.Builder(0, "«", act("prev", 1)).build());
    b.addAction(new Notification.Action.Builder(0, playing ? "Pausa" : "Play", act("toggle", 2)).build());
    b.addAction(new Notification.Action.Builder(0, "»", act("next", 3)).build());
    Notification n = b.build();
    if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
    else startForeground(1, n);
    if (wl == null) {
      PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
      wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nightcafe:play");
      wl.setReferenceCounted(false);
      wl.acquire();
    }
    return START_STICKY;
  }

  @Override public void onDestroy() {
    if (wl != null && wl.isHeld()) wl.release();
    super.onDestroy();
  }
}
