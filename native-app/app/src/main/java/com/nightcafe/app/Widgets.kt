package com.nightcafe.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.json.JSONArray

class PlayerWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }
class PresetWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }
class MiniWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }
class SleepWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }

object WidgetUtil {
    private fun cmd(c: Context, cmd: String, code: Int): PendingIntent {
        val i = Intent(c, PlayService::class.java).setAction(PlayService.ACT_CMD).putExtra("cmd", cmd)
        return PendingIntent.getForegroundService(c, 100 + code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
    private fun open(c: Context, code: Int): PendingIntent {
        val i = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun refresh(c: Context) {
        try {
            val m = AppWidgetManager.getInstance(c)
            val p = c.getSharedPreferences("nc", Context.MODE_PRIVATE)
            val title = p.getString("title", "Night Café") ?: "Night Café"
            val playing = p.getBoolean("playing", false)
            for (id in m.getAppWidgetIds(ComponentName(c, PlayerWidget::class.java))) {
                val v = RemoteViews(c.packageName, R.layout.widget_player)
                v.setTextViewText(R.id.w_title, title)
                v.setTextViewText(R.id.w_sub, if (playing) "Playing" else "Tap ▶ to start")
                v.setTextViewText(R.id.w_play, if (playing) "❚❚" else "▶")
                v.setOnClickPendingIntent(R.id.w_prev, cmd(c, "prev", 11))
                v.setOnClickPendingIntent(R.id.w_play, cmd(c, "toggle", 12))
                v.setOnClickPendingIntent(R.id.w_next, cmd(c, "next", 13))
                v.setOnClickPendingIntent(R.id.w_root, open(c, 14))
                m.updateAppWidget(id, v)
            }
            val favs = arrayOfNulls<String>(4)
            try {
                val a = JSONArray(p.getString("favs", "[]"))
                for (i in 0 until minOf(4, a.length())) favs[i] = a.getString(i)
            } catch (e: Throwable) { }
            val ids = intArrayOf(R.id.b0, R.id.b1, R.id.b2, R.id.b3)
            for (id in m.getAppWidgetIds(ComponentName(c, PresetWidget::class.java))) {
                val v = RemoteViews(c.packageName, R.layout.widget_presets)
                v.setTextViewText(R.id.w_title, if (playing) "Playing · $title" else "Night Café")
                for (i in 0 until 4) {
                    val n = favs[i]
                    v.setTextViewText(ids[i], n ?: "—")
                    if (n != null) v.setOnClickPendingIntent(ids[i], cmd(c, "preset:$n", 20 + i))
                }
                v.setOnClickPendingIntent(R.id.bmix, cmd(c, "surprise", 31))
                v.setOnClickPendingIntent(R.id.bstop, cmd(c, "stop", 32))
                v.setOnClickPendingIntent(R.id.w_title, open(c, 33))
                m.updateAppWidget(id, v)
            }
            for (id in m.getAppWidgetIds(ComponentName(c, MiniWidget::class.java))) {
                val v = RemoteViews(c.packageName, R.layout.widget_mini)
                v.setTextViewText(R.id.w_title, title)
                v.setTextViewText(R.id.w_sub, if (playing) "Playing" else "Tap to start")
                v.setTextViewText(R.id.w_play, if (playing) "❚❚" else "▶")
                v.setOnClickPendingIntent(R.id.w_play, cmd(c, "toggle", 41))
                v.setOnClickPendingIntent(R.id.w_root, open(c, 42))
                m.updateAppWidget(id, v)
            }
            val sl = intArrayOf(R.id.s0, R.id.s1, R.id.s2, R.id.s3)
            val mins = intArrayOf(15, 30, 60, 480)
            for (id in m.getAppWidgetIds(ComponentName(c, SleepWidget::class.java))) {
                val v = RemoteViews(c.packageName, R.layout.widget_sleep)
                for (i in 0 until 4) v.setOnClickPendingIntent(sl[i], cmd(c, "sleep:" + mins[i], 50 + i))
                m.updateAppWidget(id, v)
            }
        } catch (e: Throwable) { }
    }
}
