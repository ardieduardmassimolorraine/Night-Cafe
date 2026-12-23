package com.nightcafe.app

import android.content.Context
import android.content.Intent
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.app.AlarmManager
import android.app.PendingIntent
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.pow

data class Custom(val id: String, val name: String, val section: String, val sub: String, val uri: String, val song: Boolean, val dur: Int)

object Engine {
    lateinit var app: Context
    private var inited = false
    private val h = Handler(Looper.getMainLooper())
    val EQF = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    val active = mutableStateMapOf<String, Int>()
    var playing by mutableStateOf(false)
    var curPreset by mutableStateOf("")
    var master by mutableStateOf(80)
    var fxOn by mutableStateOf(true)
    val eq = mutableStateListOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
    var space by mutableStateOf("room")
    var mix by mutableStateOf(12)
    var spaceOn by mutableStateOf(true)
    var eqOn by mutableStateOf(true)
    var compOn by mutableStateOf(true)
    var dist by mutableStateOf(0)
    var sway by mutableStateOf(0)
    var comp by mutableStateOf("soft")
    var presetFx by mutableStateOf(true)
    var animLevel by mutableStateOf(2)
    val anim: Boolean get() = animLevel > 0
    val animHigh: Boolean get() = animLevel >= 2
    var curFx by mutableStateOf("")
    var songId by mutableStateOf<String?>(null)
    var endMode by mutableStateOf("next")
    var randStart by mutableStateOf(true)
    val customs = mutableStateListOf<Custom>()
    var timerStop by mutableStateOf(0L)
    var timerStart by mutableStateOf(0L)
    var fade = 60
    var message by mutableStateOf("")
    private var fadeMul = 1f

    private var queue: List<String> = emptyList()
    private var wake: PowerManager.WakeLock? = null
    private var resumeOnGain = false

    private val am: AudioManager by lazy { app.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val focusReq: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener { c ->
                when (c) {
                    AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (playing) { resumeOnGain = true; playAll(false) }
                    AudioManager.AUDIOFOCUS_GAIN -> if (resumeOnGain) { resumeOnGain = false; playAll(true) }
                }
            }.build()
    }

    fun init(c: Context) {
        if (inited) return
        app = c.applicationContext
        inited = true
        Catalog.load(app)
        loadPrefs()
        loadCustoms()
        Lib.load()
        Mixer.init(app)
        Mixer.onSongEnd = { id -> if (id == songId) songEnded() }
        Mixer.onError = { id -> message = "Cannot play " + nameOf(id); if (id == songId) { h.postDelayed({ skip(1) }, 400) } else { active.remove(id); changed() } }
        applyFxAll()
        refreshVolumes()
        h.postDelayed(tick, 1000)
    }

    // ---------- persistence ----------
    private fun loadPrefs() {
        val p = app.getSharedPreferences("nc", Context.MODE_PRIVATE)
        master = p.getInt("master", 80); fxOn = p.getBoolean("fxOn", true); space = p.getString("space", "room") ?: "room"
        mix = p.getInt("mix", 12); spaceOn = p.getBoolean("spaceOn", true); eqOn = p.getBoolean("eqOn", true); compOn = p.getBoolean("compOn", true); dist = p.getInt("dist", 0); sway = p.getInt("sway", 0); comp = p.getString("comp", "soft") ?: "soft"; presetFx = p.getBoolean("presetFx", true); animLevel = if (p.contains("animLevel")) p.getInt("animLevel", 2) else if (p.getBoolean("anim", true)) 2 else 0; endMode = p.getString("endMode", "next") ?: "next"; randStart = p.getBoolean("randStart", true)
        val e = (p.getString("eq", "") ?: "").split(",")
        if (e.size == 10) for (i in 0 until 10) eq[i] = e[i].toIntOrNull() ?: 0
    }
    private val saveRun = Runnable { writePrefs() }
    fun savePrefs() { applyFxAll(); h.removeCallbacks(saveRun); h.postDelayed(saveRun, 500) }
    private fun writePrefs() {
        app.getSharedPreferences("nc", Context.MODE_PRIVATE).edit().putInt("master", master).putBoolean("fxOn", fxOn).putString("space", space)
            .putInt("mix", mix).putBoolean("spaceOn", spaceOn).putBoolean("eqOn", eqOn).putBoolean("compOn", compOn).putInt("dist", dist).putInt("sway", sway).putString("comp", comp).putBoolean("presetFx", presetFx).putInt("animLevel", animLevel).putString("endMode", endMode).putBoolean("randStart", randStart).putString("eq", eq.joinToString(",")).apply()
    }
    private fun loadCustoms() {
        try {
            val f = java.io.File(app.filesDir, "customs.json")
            if (!f.exists()) return
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                customs.add(Custom(o.getString("id"), o.getString("name"), o.getString("section"), o.optString("sub"), o.getString("uri"), o.optBoolean("song"), o.optInt("dur")))
            }
        } catch (e: Throwable) { }
    }
    private fun saveCustoms() {
        try {
            val a = JSONArray()
            customs.forEach { a.put(JSONObject().put("id", it.id).put("name", it.name).put("section", it.section).put("sub", it.sub).put("uri", it.uri).put("song", it.song).put("dur", it.dur)) }
            java.io.File(app.filesDir, "customs.json").writeText(a.toString())
        } catch (e: Throwable) { }
    }
    fun addCustom(uri: Uri, section: String, subIn: String = "") {
        try { app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (e: Throwable) { }
        Thread {
            var name = "Sound"
            try {
                app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) name = it.getString(0) ?: name }
            } catch (e: Throwable) { }
            name = name.substringBeforeLast('.')
            var dur = 0
            try {
                val r = MediaMetadataRetriever(); r.setDataSource(app, uri)
                dur = ((r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000).toInt(); r.release()
            } catch (e: Throwable) { }
            val song = dur > 100
            val c = Custom("u" + System.currentTimeMillis() + (Math.random() * 1000).toInt(), name, if (song) "Music" else section, if (song) subIn.ifEmpty { "My Songs" } else "", uri.toString(), song, dur)
            h.post { customs.add(c); saveCustoms(); message = if (song) "\"$name\" added to My Sounds and Music › My Songs" else "\"$name\" added to $section" }
        }.start()
    }
    fun removeCustom(id: String) {
        stop(id); customs.removeAll { it.id == id }; saveCustoms()
    }

    // ---------- helpers ----------
    fun isSong(id: String) = Catalog.songMap.containsKey(id) || customs.any { it.id == id && it.song }
    fun nameOf(id: String): String = Catalog.defMap[id]?.name ?: Catalog.songMap[id]?.name ?: customs.firstOrNull { it.id == id }?.name ?: id
    private fun uriFor(id: String): String {
        Catalog.songMap[id]?.let { return "asset:///music/" + it.file }
        customs.firstOrNull { it.id == id }?.let { return it.uri }
        return "asset:///sounds/$id.ogg"
    }
    private fun levelFor(id: String): Float {
        val v = (active[id] ?: 0) / 100f
        val g = Catalog.songMap[id]?.g ?: 1f
        return v.pow(1.6f) * 1.4f * g
    }
    fun refreshVolumes() {
        active.keys.toList().forEach { Mixer.setLevel(it, levelFor(it)) }
        Mixer.master = (master / 100f).pow(1.6f) * 1.2f
        Mixer.timerGain = fadeMul
    }

    // ---------- sounds ----------
    fun toggle(id: String, vol: Int = 50) {
        if (active.containsKey(id)) stop(id) else start(id, vol)
    }
    fun start(id: String, vol: Int = 50, q: List<String>? = null) {
        if (isSong(id)) { playSong(id, q ?: queueFor(id), vol); return }
        if (active.containsKey(id)) { active[id] = vol; refreshVolumes(); changed(); return }
        active[id] = vol
        Mixer.startLoop(id, uriFor(id), levelFor(id), customs.any { it.id == id })
        refreshVolumes()
        if (!playing) playAll(true) else changed()
    }
    private fun queueFor(id: String): List<String> {
        Catalog.songMap[id]?.let { s -> return Catalog.songs.filter { it.sub == s.sub }.map { it.id } }
        val c = customs.firstOrNull { it.id == id }
        return if (c != null) customs.filter { it.song && it.sub == c.sub }.map { it.id } else listOf(id)
    }
    fun playSong(id: String, q: List<String>, vol: Int = 70, fromStart: Boolean = false) {
        val keepVol = songId?.let { active[it] }
        songId?.let { if (it != id) { active.remove(it); Mixer.stop(it) } else Mixer.stop(it) }
        queue = q
        songId = id
        active[id] = active[id] ?: keepVol ?: vol
        val s = Catalog.songMap[id]
        val loopIt = s?.loop == true
        val known = s?.dur ?: customs.firstOrNull { it.id == id }?.dur ?: 0
        if (loopIt) Mixer.startLoop(id, uriFor(id), levelFor(id), false, true)
        else {
            val st = if (randStart && !fromStart && known > 60) known * (0.05 + Math.random() * 0.55) else 0.0
            Mixer.startSong(id, uriFor(id), levelFor(id), st)
        }
        refreshVolumes()
        if (!playing) playAll(true) else changed()
    }
    private fun songEnded() {
        val id = songId ?: return
        when (endMode) {
            "repeat" -> playSong(id, queue, 70, true)
            "stop" -> stop(id)
            "shuffle" -> { val o = queue.filter { it != id }; if (o.isEmpty()) stop(id) else playSong(o.random(), queue, 70, true) }
            else -> skip(1)
        }
    }
    fun skip(dir: Int) {
        val id = songId ?: return
        if (queue.isEmpty()) return
        val i = queue.indexOf(id)
        val n = if (endMode == "shuffle") queue.random() else queue[((if (i < 0) 0 else i) + dir + queue.size) % queue.size]
        playSong(n, queue, 70, true)
    }
    fun setVol(id: String, v: Int) { if (active.containsKey(id)) { active[id] = v; Mixer.setLevel(id, levelFor(id)) } }
    fun stop(id: String) {
        active.remove(id)
        if (id == songId) songId = null
        Mixer.stop(id)
        changed()
    }
    fun clearAll() {
        active.keys.toList().forEach { stop(it) }
        curPreset = ""
        changed()
    }
    fun playAll(v: Boolean) {
        playing = v
        if (v) { try { am.requestAudioFocus(focusReq) } catch (e: Throwable) { } }
        Mixer.setPaused(!v)
        updateWake()
        changed()
    }
    fun togglePlay() {
        if (playing) playAll(false)
        else if (active.isEmpty()) surprise() else playAll(true)
    }
    fun surprise() { Catalog.presets.randomOrNull()?.let { applyPreset(it) } }

    fun applyPreset(p: Preset) {
        curPreset = p.name
        active.keys.toList().filter { !p.s.containsKey(it) }.forEach { stop(it) }
        if (presetFx) p.fx?.let { f ->
            for (i in 0 until 10) eq[i] = f.eq?.getOrElse(i) { 0 } ?: 0
            space = f.space ?: "room"; mix = f.mix ?: 12; dist = f.dist ?: 0; sway = f.sway ?: 0; comp = f.comp ?: "soft"; fxOn = true; curFx = ""
        }
        applyFxAll()
        playing = true
        for ((id, v) in p.s) { if (Catalog.defMap.containsKey(id) || Catalog.songMap.containsKey(id) || customs.any { c -> c.id == id }) { if (active.containsKey(id)) { active[id] = v } else start(id, v) } }
        refreshVolumes()
        playAll(true)
    }
    fun applyFxPreset(f: FxPreset) {
        f.fx.eq?.let { e -> for (i in 0 until 10) eq[i] = e.getOrElse(i) { 0 } }
        f.fx.space?.let { space = it }; f.fx.mix?.let { mix = it }; dist = f.fx.dist ?: 0; sway = f.fx.sway ?: 0; comp = f.fx.comp ?: "soft"
        if (space != "none" && mix < 5) mix = 20
        curFx = f.name; fxOn = true; applyFxAll(); savePrefs()
    }

    // ---------- effects ----------
    fun applyFxAll() {
        Mixer.fx = FxSnap(fxOn, eqOn, spaceOn, compOn, FloatArray(10) { eq[it].toFloat() }, space, mix / 100f, dist.toFloat(), sway.toFloat(), comp)
        if (fxOn && spaceOn && space != "none") Mixer.prepareSpace(space)
    }

    // ---------- timer ----------
    var timerMade by mutableStateOf(0L)
    var fadeIn = 0
    fun minutesToMs(hm: Int, after: Long): Long {
        val cal = java.util.Calendar.getInstance(); cal.timeInMillis = after
        cal.set(java.util.Calendar.HOUR_OF_DAY, hm / 60); cal.set(java.util.Calendar.MINUTE, hm % 60); cal.set(java.util.Calendar.SECOND, 0)
        if (cal.timeInMillis <= after) cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }
    fun setTimer(stopMin: Int, startMin: Int, fadeOutS: Int = 60, fadeInS: Int = 0, startAt: Int = -1, stopAt: Int = -1) {
        if (active.isEmpty()) { message = "Choose sounds first"; return }
        val now = System.currentTimeMillis()
        fade = fadeOutS; fadeIn = fadeInS
        var st = if (startAt >= 0) minutesToMs(startAt, now) else if (startMin > 0) now + startMin * 60000L else 0L
        val base = if (st > 0) st else now
        timerStop = if (stopAt >= 0) minutesToMs(stopAt, base) else if (stopMin > 0) base + stopMin * 60000L else 0L
        timerStart = st; timerMade = now
        if (st > 0) playAll(false) else if (!playing) playAll(true)
        fadeMul = if (fadeInS > 0 && st == 0L) 0.02f else 1f
        updateWake()
        scheduleAlarm()
        message = "Timer set"
        changed()
    }
    fun cancelTimer() { timerStop = 0; timerStart = 0; timerMade = 0; fadeMul = 1f; updateWake(); scheduleAlarm(); refreshVolumes(); changed() }
    private var startedAt = 0L
    private fun updateWake() {
        try {
            val on = playing || timerStop > 0 || timerStart > 0
            if (on) {
                if (wake == null) wake = (app.getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nightcafe:play")
                if (wake?.isHeld == false) wake?.acquire(12 * 3600 * 1000L)
            } else if (wake?.isHeld == true) wake?.release()
        } catch (e: Throwable) { }
    }
    private fun doTick() {
        try {
            val now = System.currentTimeMillis()
            if (timerStart > 0 && now >= timerStart) { timerStart = 0; startedAt = now; fadeMul = if (fadeIn > 0) 0.02f else 1f; playAll(true) }
            if (timerStart == 0L && startedAt == 0L && timerMade > 0) startedAt = timerMade
            var m = 1f
            if (timerStart == 0L && timerMade > 0 && fadeIn > 0 && playing) { val el = (now - startedAt) / 1000f; if (el < fadeIn) m = (el / fadeIn).coerceIn(0.02f, 1f) }
            if (timerStop > 0 && timerStart == 0L) {
                val rem = (timerStop - now) / 1000f
                if (rem <= 0) { timerStop = 0; timerMade = 0; fadeMul = 1f; refreshVolumes(); playAll(false); updateWake(); startedAt = 0L; scheduleAlarm(); return }
                else if (rem <= fade && fade > 0 && playing) m = minOf(m, rem / fade)
            }
            if (m != fadeMul) { fadeMul = m; refreshVolumes() }
        } catch (e: Throwable) { }
    }
    private val tick = object : Runnable {
        override fun run() { doTick(); h.postDelayed(this, 1000) }
    }
    /** Called by the alarm clock (works with the screen off and in Doze). */
    fun timerPoke() { doTick(); scheduleAlarm() }
    private fun alarmPi(): PendingIntent {
        val i = Intent(app, PlayService::class.java).setAction(PlayService.ACT_CMD).putExtra("cmd", "timer")
        return PendingIntent.getForegroundService(app, 77, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
    fun scheduleAlarm() {
        try {
            val am = app.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val pi = alarmPi()
            am.cancel(pi)
            val now = System.currentTimeMillis()
            var at = 0L
            if (timerStart > now) at = timerStart
            else if (timerStop > 0) {
                val fadeAt = timerStop - fade * 1000L
                at = if (fade > 0 && fadeAt > now + 1500) fadeAt else timerStop
            }
            if (fadeIn > 0 && timerStart == 0L && timerMade > 0 && at == 0L) return
            if (at <= now) return
            val show = PendingIntent.getActivity(app, 78, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        } catch (e: Throwable) { }
    }
    fun timerPending() = timerStop > 0 || timerStart > 0
    fun playGroup(ids: List<String>, shuffle: Boolean) {
        if (ids.isEmpty()) return
        val q = if (shuffle) ids.shuffled() else ids
        playSong(q[0], q, 70)
    }
    fun varyVolumes() { active.keys.toList().forEach { if (!isSong(it)) active[it] = (25 + Math.random() * 60).toInt() }; refreshVolumes() }

    // ---------- state sync ----------
    fun title(): String {
        songId?.let { return nameOf(it) }
        if (curPreset.isNotEmpty()) return curPreset
        val n = active.keys.map { nameOf(it) }
        return when { n.isEmpty() -> "Night Café"; n.size == 1 -> n[0]; else -> n[0] + " · " + n[1] }
    }
    private var changedPending = false
    /** Coalesces bursts (presets start many sounds at once) into a single widget/notification refresh. */
    fun changed() {
        if (changedPending) return
        changedPending = true
        h.postDelayed({ changedPending = false; doChanged() }, 300)
    }
    private fun doChanged() {
        try {
            val t = title()
            app.getSharedPreferences("nc", Context.MODE_PRIVATE).edit().putString("title", t).putString("wname", widgetName()).putBoolean("playing", playing).putString("favs", JSONArray(favs()).toString()).apply()
            WidgetUtil.refresh(app)
            PlayService.sync(app)
        } catch (e: Throwable) { }
    }
    fun noteRecent(name: String) {
        val p = app.getSharedPreferences("nc", Context.MODE_PRIVATE)
        val cur = JSONArray(p.getString("recent", "[]"))
        val l = ArrayList<String>(); l.add(name)
        for (i in 0 until cur.length()) { val s = cur.getString(i); if (s != name && l.size < 4) l.add(s) }
        p.edit().putString("recent", JSONArray(l).toString()).apply()
    }
    fun favs(): List<String> {
        val p = app.getSharedPreferences("nc", Context.MODE_PRIVATE)
        val cur = JSONArray(p.getString("recent", "[]"))
        val out = ArrayList<String>()
        for (i in 0 until cur.length()) out.add(cur.getString(i))
        for (n in listOf("Moonlit Lake", "Night Camp", "Snow Cabin", "Cathedral")) if (out.size < 4 && !out.contains(n) && Lib.mixOf(n) != null) out.add(n)
        for (pr in Catalog.presets) if (out.size < 4 && !out.contains(pr.name)) out.add(pr.name)
        return out.take(4)
    }
    fun usePreset(p: Preset) { noteRecent(p.name); applyPreset(p) }

    val WIDGET_MIXES = listOf("Inside a Dream", "Café at Night", "Rainy Window Romance", "Moonlit Lake", "Fireplace Evening", "Paris at Night", "Jazz Club", "Rain on the Roof", "Snow Cabin", "Moon Dream", "Neon Rain", "Cathedral")
    private fun wlist(): List<String> = WIDGET_MIXES.filter { Lib.mixOf(it) != null }
    fun widgetIdx(): Int {
        val n = wlist().size.coerceAtLeast(1)
        return app.getSharedPreferences("nc", Context.MODE_PRIVATE).getInt("widx", 0).mod(n)
    }
    fun widgetName(): String = wlist().let { if (it.isEmpty()) "Night Café" else it[widgetIdx()] }
    private fun widgetApply(i: Int) {
        val l = wlist(); if (l.isEmpty()) { surprise(); return }
        val k = i.mod(l.size)
        app.getSharedPreferences("nc", Context.MODE_PRIVATE).edit().putInt("widx", k).apply()
        Lib.mixOf(l[k])?.let { usePreset(it) }
    }
    fun widgetPlay() {
        if (playing) playAll(false)
        else if (active.isEmpty()) widgetApply(widgetIdx())
        else playAll(true)
    }
    fun widgetStep(d: Int) { widgetApply(widgetIdx() + d) }
}