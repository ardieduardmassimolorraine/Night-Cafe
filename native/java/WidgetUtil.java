package com.nightcafe.app;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.net.Uri;
import android.widget.RemoteViews;
import org.json.JSONArray;

public class WidgetUtil {
  static PendingIntent bc(Context c, String cmd, int code) {
    Intent i = new Intent(c, CmdActivity.class).putExtra("cmd", cmd).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
    return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }
  static PendingIntent open(Context c, String cmd, int code) {
    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("nightcafe://cmd?c=" + Uri.encode(cmd)));
    i.setClass(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }
  static void refresh(Context c) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    SharedPreferences p = c.getSharedPreferences("nc", Context.MODE_PRIVATE);
    String title = p.getString("title", "Night Café");
    boolean playing = p.getBoolean("playing", false);
    for (int id : m.getAppWidgetIds(new ComponentName(c, PlayerWidget.class))) {
      RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_player);
      v.setTextViewText(R.id.w_title, title);
      v.setTextViewText(R.id.w_sub, playing ? "Sonando" : "Toca ▶ para empezar");
      v.setTextViewText(R.id.w_play, playing ? "❚❚" : "▶");
      v.setOnClickPendingIntent(R.id.w_prev, bc(c, "prev", 11));
      v.setOnClickPendingIntent(R.id.w_play, bc(c, "toggle", 12));
      v.setOnClickPendingIntent(R.id.w_next, bc(c, "next", 13));
      v.setOnClickPendingIntent(R.id.w_root, open(c, "show", 14));
      m.updateAppWidget(id, v);
    }
    String[] favs = new String[4];
    try { JSONArray a = new JSONArray(p.getString("favs", "[]")); for (int i = 0; i < 4 && i < a.length(); i++) favs[i] = a.getString(i); } catch (Exception e) { }
    int[] ids = { R.id.b0, R.id.b1, R.id.b2, R.id.b3 };
    for (int id : m.getAppWidgetIds(new ComponentName(c, PresetWidget.class))) {
      RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_presets);
      v.setTextViewText(R.id.w_title, playing ? "Sonando · " + title : "Night Café");
      for (int i = 0; i < 4; i++) {
        String n = favs[i];
        v.setTextViewText(ids[i], n == null ? "—" : n);
        if (n != null) v.setOnClickPendingIntent(ids[i], open(c, "preset:" + n, 20 + i));
      }
      v.setOnClickPendingIntent(R.id.bmix, bc(c, "surprise", 31));
      v.setOnClickPendingIntent(R.id.bstop, bc(c, "stop", 32));
      v.setOnClickPendingIntent(R.id.w_title, open(c, "show", 33));
      m.updateAppWidget(id, v);
    }
    for (int id : m.getAppWidgetIds(new ComponentName(c, MiniWidget.class))) {
      RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_mini);
      v.setTextViewText(R.id.w_title, title);
      v.setTextViewText(R.id.w_sub, playing ? "Sonando" : "Toca para empezar");
      v.setTextViewText(R.id.w_play, playing ? "❚❚" : "▶");
      v.setOnClickPendingIntent(R.id.w_play, bc(c, "toggle", 41));
      v.setOnClickPendingIntent(R.id.w_root, open(c, "show", 42));
      m.updateAppWidget(id, v);
    }
    int[] sl = { R.id.s0, R.id.s1, R.id.s2, R.id.s3 }; int[] mins = { 15, 30, 60, 480 };
    for (int id : m.getAppWidgetIds(new ComponentName(c, SleepWidget.class))) {
      RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_sleep);
      for (int i = 0; i < 4; i++) v.setOnClickPendingIntent(sl[i], bc(c, "sleep:" + mins[i], 50 + i));
      m.updateAppWidget(id, v);
    }
  }
}
