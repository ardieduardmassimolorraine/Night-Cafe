package com.nightcafe.app

import android.content.Context
import android.content.Intent
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.min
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
    var songId by mutableStateOf<String?>(null)
    var endMode by mutableStateOf("next")
    var randStart by mutableStateOf(true)
    val customs = mutableStateListOf<Custom>()
    var timerStop by mutableStateOf(0L)
    var timerStart by mutableStateOf(0L)
    var fade = 60
    var message by mutableStateOf("")
    private var fadeMul = 1f

    private val loops = HashMap<String, ExoPlayer>()
    private var songP: ExoPlayer? = null
    private var songEnh: LoudnessEnhancer? = null
    private var queue: List<String> = emptyList()
    private var reverb: PresetReverb? = null
    private val eqs = HashMap<ExoPlayer, Equalizer>()
    private var wake: PowerManager.WakeLock? = null
    private var resumeOnGain = false

    private val attrs: androidx.media3.common.AudioAttributes by lazy {
        androidx.media3.common.AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()
    }
    private val am: AudioManager by lazy { app.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    private val focusReq: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setOnAudioFocusChangeListener { c ->
                when (c) {
                    AudioManager.AUDIOFOCUS_LOSS, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> if (playing) { resumeOnGain = true; setPlaying(false) }
                    AudioManager.AUDIOFOCUS_GAIN -> if (resumeOnGain) { resumeOnGain = false; setPlaying(true) }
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
        try { reverb = PresetReverb(0, 0).also { it.enabled = true } } catch (e: Throwable) { reverb = null }
        h.postDelayed(tick, 1000)
    }

    // ---------- persistence ----------
    private fun loadPrefs() {
        val p = app.getSharedPreferences("nc", Context.MODE_PRIVATE)
        master = p.getInt("master", 80); fxOn = p.getBoolean("fxOn", true); space = p.getString("space", "room") ?: "room"
        mix = p.getInt("mix", 12); endMode = p.getString("endMode", "next") ?: "next"; randStart = p.getBoolean("randStart", true)
        val e = (p.getString("eq", "") ?: "").split(",")
        if (e.size == 10) for (i in 0 until 10) eq[i] = e[i].toIntOrNull() ?: 0
    }
    fun savePrefs() {
        app.getSharedPreferences("nc", Context.MODE_PRIVATE).edit().putInt("master", master).putBoolean("fxOn", fxOn).putString("space", space)
            .putInt("mix", mix).putString("endMode", endMode).putBoolean("randStart", randStart).putString("eq", eq.joinToString(",")).apply()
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
    fun addCustom(uri: Uri, section: String) {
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
            val c = Custom("u" + System.currentTimeMillis() + (Math.random() * 1000).toInt(), name, if (song) "Music" else section, if (song) "My Songs" else "", uri.toString(), song, dur)
            h.post { customs.add(c); saveCustoms(); message = "Added: $name" }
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
    private fun masterGain(): Float = min(1f, (master / 100f).pow(1.6f) * 1.2f)
    private fun levelFor(id: String): Float {
        val v = (active[id] ?: 0) / 100f
        val g = Catalog.songMap[id]?.g ?: 1f
        return (v * min(g, 1f) * masterGain() * fadeMul).coerceIn(0f, 1f)
    }
    fun refreshVolumes() {
        loops.forEach { (id, p) -> p.volume = levelFor(id) }
        songId?.let { songP?.volume = levelFor(it) }
    }
    private fun newPlayer(): ExoPlayer {
        val p = ExoPlayer.Builder(app).build()
        p.setAudioAttributes(attrs, false)
        p.setWakeMode(C.WAKE_MODE_LOCAL)
        return p
    }

    // ---------- sounds ----------
    fun toggle(id: String, vol: Int = 50) {
        if (active.containsKey(id)) stop(id) else start(id, vol)
    }
    fun start(id: String, vol: Int = 50, q: List<String>? = null) {
        if (isSong(id)) { playSong(id, q ?: queueFor(id), vol); return }
        if (loops.containsKey(id)) { active[id] = vol; refreshVolumes(); changed(); return }
        active[id] = vol
        val p = newPlayer()
        p.setMediaItem(MediaItem.fromUri(uriFor(id)))
        p.repeatMode = Player.REPEAT_MODE_ONE
        p.volume = levelFor(id)
        var first = true
        p.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY && first) {
                    first = false
                    val d = p.duration
                    if (d > 4000 && !Catalog.defMap.isEmpty() && Catalog.defMap.containsKey(id)) p.seekTo((Math.random() * d * 0.9).toLong())
                }
            }
            override fun onPlayerError(error: PlaybackException) { message = "Cannot play " + nameOf(id); loops.remove(id)?.release(); active.remove(id); changed() }
        })
        loops[id] = p
        attachFx(p)
        p.prepare()
        if (!playing) setPlaying(true) else { p.playWhenReady = true; changed() }
    }
    private fun queueFor(id: String): List<String> {
        Catalog.songMap[id]?.let { s -> return Catalog.songs.filter { it.sub == s.sub }.map { it.id } }
        val c = customs.firstOrNull { it.id == id }
        return if (c != null) customs.filter { it.song && it.sub == c.sub }.map { it.id } else listOf(id)
    }
    fun playSong(id: String, q: List<String>, vol: Int = 70) {
        songId?.let { if (it != id) active.remove(it) }
        queue = q
        songId = id
        active[id] = if (active[id] != null) active[id]!! else vol
        val s = Catalog.songMap[id]
        val p = songP ?: newPlayer().also { np ->
            songP = np
            np.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) songEnded() }
                override fun onPlayerError(error: PlaybackException) { message = "Cannot play " + nameOf(songId ?: ""); h.postDelayed({ skip(1) }, 400) }
            })
            attachFx(np)
        }
        try { songEnh?.release() } catch (e: Throwable) { }
        songEnh = null
        if (s != null && s.g > 1f) {
            try { songEnh = LoudnessEnhancer(p.audioSessionId).also { it.setTargetGain((2000 * log10(s.g)).toInt()); it.enabled = true } } catch (e: Throwable) { }
        }
        val loopIt = s?.loop == true
        p.repeatMode = if (loopIt) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        p.setMediaItem(MediaItem.fromUri(uriFor(id)))
        p.volume = levelFor(id)
        p.prepare()
        val known = s?.dur ?: customs.firstOrNull { it.id == id }?.dur ?: 0
        if (randStart && !loopIt && known > 60) p.seekTo((known * 1000L * (0.05 + Math.random() * 0.55)).toLong())
        if (!playing) setPlaying(true) else { p.playWhenReady = true; changed() }
    }
    private fun songEnded() {
        val id = songId ?: return
        when (endMode) {
            "repeat" -> { songP?.seekTo(0); songP?.playWhenReady = true }
            "stop" -> stop(id)
            "shuffle" -> { val o = queue.filter { it != id }; if (o.isEmpty()) stop(id) else playSong(o.random(), queue) }
            else -> skip(1)
        }
    }
    fun skip(dir: Int) {
        val id = songId ?: return
        if (queue.isEmpty()) return
        val i = queue.indexOf(id)
        val n = if (endMode == "shuffle") queue.random() else queue[((if (i < 0) 0 else i) + dir + queue.size) % queue.size]
        playSong(n, queue)
    }
    fun setVol(id: String, v: Int) { if (active.containsKey(id)) { active[id] = v; refreshVolumes() } }
    fun stop(id: String) {
        active.remove(id)
        if (id == songId) { songId = null; songP?.let { it.stop(); it.clearMediaItems() } }
        else loops.remove(id)?.let { eqs.remove(it)?.release(); it.release() }
        changed()
    }
    fun clearAll() {
        active.keys.toList().forEach { stop(it) }
        curPreset = ""
        changed()
    }
    fun setPlaying(v: Boolean) {
        playing = v
        if (v) { try { am.requestAudioFocus(focusReq) } catch (e: Throwable) { } }
        loops.values.forEach { it.playWhenReady = v }
        songP?.let { if (songId != null) it.playWhenReady = v }
        changed()
    }
    fun togglePlay() {
        if (playing) setPlaying(false)
        else if (active.isEmpty()) surprise() else setPlaying(true)
    }
    fun surprise() { Catalog.presets.randomOrNull()?.let { applyPreset(it) } }

    fun applyPreset(p: Preset) {
        curPreset = p.name
        active.keys.toList().filter { !p.s.containsKey(it) }.forEach { stop(it) }
        p.fx?.let { f -> f.eq?.let { e -> for (i in 0 until 10) eq[i] = e.getOrElse(i) { 0 } } ?: run { for (i in 0 until 10) eq[i] = 0 }; f.space?.let { space = it }; f.mix?.let { mix = it } }
        applyFxAll()
        playing = true
        for ((id, v) in p.s) { if (Catalog.defMap.containsKey(id) || Catalog.songMap.containsKey(id)) { if (active.containsKey(id)) { active[id] = v } else start(id, v) } }
        refreshVolumes()
        setPlaying(true)
    }
    fun applyFxPreset(f: FxPreset) {
        f.fx.eq?.let { e -> for (i in 0 until 10) eq[i] = e.getOrElse(i) { 0 } }
        f.fx.space?.let { space = it }; f.fx.mix?.let { mix = it }
        fxOn = true; applyFxAll(); savePrefs()
    }

    // ---------- effects ----------
    private fun attachFx(p: ExoPlayer) {
        try {
            val sid = p.audioSessionId
            if (sid != C.AUDIO_SESSION_ID_UNSET && !eqs.containsKey(p)) eqs[p] = Equalizer(0, sid)
        } catch (e: Throwable) { }
        applyFx(p)
    }
    private fun applyFx(p: ExoPlayer) {
        try {
            eqs[p]?.let { e ->
                e.enabled = fxOn
                val n = e.numberOfBands.toInt()
                val r = e.bandLevelRange
                for (b in 0 until n) {
                    val cf = e.getCenterFreq(b.toShort()) / 1000.0
                    var best = 0; var bd = 1e9
                    for (i in EQF.indices) { val d = abs(ln(EQF[i] / cf)); if (d < bd) { bd = d; best = i } }
                    e.setBandLevel(b.toShort(), (eq[best] * 100).coerceIn(r[0].toInt(), r[1].toInt()).toShort())
                }
            }
        } catch (e: Throwable) { }
        try {
            val rv = reverb
            if (rv != null && fxOn && space != "none") p.setAuxEffectInfo(AuxEffectInfo(rv.id, (mix / 100f * 0.9f).coerceIn(0f, 1f)))
            else p.setAuxEffectInfo(AuxEffectInfo(AuxEffectInfo.NO_AUX_EFFECT_ID, 0f))
        } catch (e: Throwable) { }
    }
    fun applyFxAll() {
        try {
            reverb?.preset = when (space) {
                "room", "tile" -> PresetReverb.PRESET_SMALLROOM
                "forest" -> PresetReverb.PRESET_MEDIUMROOM
                "hall", "abyss" -> PresetReverb.PRESET_LARGEHALL
                "church" -> PresetReverb.PRESET_LARGEHALL
                "cave" -> PresetReverb.PRESET_LARGEROOM
                "dream" -> PresetReverb.PRESET_PLATE
                else -> PresetReverb.PRESET_MEDIUMHALL
            }
        } catch (e: Throwable) { }
        loops.values.forEach { applyFx(it) }
        songP?.let { applyFx(it) }
    }

    // ---------- timer ----------
    fun setTimer(stopMin: Int, startMin: Int) {
        val now = System.currentTimeMillis()
        timerStop = if (stopMin > 0) now + startMin * 60000L + stopMin * 60000L else 0L
        if (startMin > 0) { timerStart = now + startMin * 60000L; setPlaying(false) } else { timerStart = 0L; if (!playing && active.isNotEmpty()) setPlaying(true) }
        fadeMul = 1f
        holdWake(timerStop > 0 || timerStart > 0)
        message = if (stopMin > 0) "Timer set" else "Timer cleared"
        changed()
    }
    fun cancelTimer() { timerStop = 0; timerStart = 0; fadeMul = 1f; holdWake(false); refreshVolumes(); changed() }
    private fun holdWake(on: Boolean) {
        try {
            if (on) {
                if (wake == null) wake = (app.getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nightcafe:timer")
                if (wake?.isHeld == false) wake?.acquire(24 * 3600 * 1000L)
            } else if (wake?.isHeld == true) wake?.release()
        } catch (e: Throwable) { }
    }
    private val tick = object : Runnable {
        override fun run() {
            try {
                val now = System.currentTimeMillis()
                if (timerStart > 0 && now >= timerStart) { timerStart = 0; fadeMul = 1f; setPlaying(true) }
                if (timerStop > 0 && timerStart == 0L) {
                    val rem = (timerStop - now) / 1000f
                    if (rem <= 0) { timerStop = 0; fadeMul = 1f; refreshVolumes(); setPlaying(false); holdWake(false) }
                    else if (rem <= fade && playing) { fadeMul = rem / fade; refreshVolumes() }
                } else if (fadeMul != 1f) { fadeMul = 1f; refreshVolumes() }
            } catch (e: Throwable) { }
            h.postDelayed(this, 1000)
        }
    }
    fun timerPending() = timerStop > 0 || timerStart > 0

    // ---------- state sync ----------
    fun title(): String {
        songId?.let { return nameOf(it) }
        if (curPreset.isNotEmpty()) return curPreset
        val n = active.keys.map { nameOf(it) }
        return when { n.isEmpty() -> "Night Café"; n.size == 1 -> n[0]; else -> n[0] + " · " + n[1] }
    }
    fun changed() {
        try {
            val t = title()
            app.getSharedPreferences("nc", Context.MODE_PRIVATE).edit().putString("title", t).putBoolean("playing", playing).apply()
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
        for (n in listOf("Moonlit Lake", "Night Camp", "Snow Cabin", "Cathedral")) if (out.size < 4 && !out.contains(n) && Catalog.presets.any { it.name == n }) out.add(n)
        for (pr in Catalog.presets) if (out.size < 4 && !out.contains(pr.name)) out.add(pr.name)
        return out.take(4)
    }
    fun usePreset(p: Preset) { noteRecent(p.name); applyPreset(p) }
}
