package com.nightcafe.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import org.json.JSONArray

class PlayerWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }
class PresetWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }
class CupSmallWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }
class CupBigWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }
class CupPlayerWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }
class MiniWidget : AppWidgetProvider() { override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { WidgetUtil.refresh(c) } }

object WidgetUtil {
    private fun cmd(c: Context, cmd: String, code: Int): PendingIntent {
        val i = Intent(c, PlayService::class.java).setAction(PlayService.ACT_CMD).putExtra("cmd", cmd)
        return PendingIntent.getForegroundService(c, 100 + code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
    private fun open(c: Context, code: Int): PendingIntent {
        val i = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun cupState(v: RemoteViews, playing: Boolean) {
        v.setViewVisibility(R.id.w_steam, if (playing) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.w_idle, if (playing) View.GONE else View.VISIBLE)
    }

    fun refresh(c: Context) {
        try {
            val m = AppWidgetManager.getInstance(c)
            val p = c.getSharedPreferences("nc", Context.MODE_PRIVATE)
            val title = p.getString("title", "Night Café") ?: "Night Café"
            val playing = p.getBoolean("playing", false)
            val wname = p.getString("wname", "Inside a Dream") ?: "Inside a Dream"
            val shown = if (playing) title else wname
            val ico = if (playing) R.drawable.ic_w_pause else R.drawable.ic_w_play
            // scene widget with controls
            for (id in m.getAppWidgetIds(ComponentName(c, PlayerWidget::class.java))) {
                val v = RemoteViews(c.packageName, R.layout.widget_player)
                v.setTextViewText(R.id.w_title, shown)
                v.setTextViewText(R.id.w_sub, if (playing) "Night Café · playing" else "Night Café · tap play")
                v.setImageViewResource(R.id.w_play, ico)
                v.setOnClickPendingIntent(R.id.w_prev, cmd(c, "wprev", 11))
                v.setOnClickPendingIntent(R.id.w_play, cmd(c, "wtoggle", 12))
                v.setOnClickPendingIntent(R.id.w_next, cmd(c, "wnext", 13))
                v.setOnClickPendingIntent(R.id.w_root, open(c, 14))
                m.updateAppWidget(id, v)
            }
            // animated cup with controls
            for (id in m.getAppWidgetIds(ComponentName(c, CupPlayerWidget::class.java))) {
                val v = RemoteViews(c.packageName, R.layout.widget_cupplayer)
                v.setTextViewText(R.id.w_title, shown)
                v.setTextViewText(R.id.w_sub, if (playing) "Night Café · playing" else "Night Café · tap play")
                v.setImageViewResource(R.id.w_play, ico)
                cupState(v, playing)
                v.setOnClickPendingIntent(R.id.w_idle, cmd(c, "wtoggle", 45))
                v.setOnClickPendingIntent(R.id.w_steam, cmd(c, "wtoggle", 46))
                v.setOnClickPendingIntent(R.id.w_prev, cmd(c, "wprev", 15))
                v.setOnClickPendingIntent(R.id.w_play, cmd(c, "wtoggle", 16))
                v.setOnClickPendingIntent(R.id.w_next, cmd(c, "wnext", 17))
                v.setOnClickPendingIntent(R.id.w_root, open(c, 18))
                m.updateAppWidget(id, v)
            }
            // big animated cup: play button sits over the cup and disappears while playing
            for (cls in listOf(CupSmallWidget::class.java, CupBigWidget::class.java)) for (id in m.getAppWidgetIds(ComponentName(c, cls))) {
                val v = RemoteViews(c.packageName, R.layout.widget_cup)
                cupState(v, playing)
                v.setViewVisibility(R.id.w_play, if (playing) View.GONE else View.VISIBLE)
                v.setOnClickPendingIntent(R.id.w_idle, cmd(c, "wtoggle", 47))
                v.setOnClickPendingIntent(R.id.w_steam, cmd(c, "wtoggle", 48))
                v.setOnClickPendingIntent(R.id.w_play, cmd(c, "wtoggle", 49))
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
                v.setTextViewText(R.id.w_title, if (playing) "♪ $title" else "Night Café")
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
                v.setImageViewResource(R.id.w_play, ico)
                v.setOnClickPendingIntent(R.id.w_play, cmd(c, "wtoggle", 41))
                v.setOnClickPendingIntent(R.id.w_root, open(c, 42))
                m.updateAppWidget(id, v)
            }
        } catch (e: Throwable) { }
    }
}
