package com.nightcafe.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import android.os.Process
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

class FxSnap(
    val fxOn: Boolean, val eqOn: Boolean, val spOn: Boolean, val cpOn: Boolean,
    val eq: FloatArray, val space: String, val mix: Float, val dist: Float, val sway: Float, val comp: String
)

abstract class Src(val id: String, var target: Float) {
    var g = 0f
    var tau = 0.35f
    var age = 0
    var dying = false
    var ended = false
    var failed = false
    abstract fun mix(l: FloatArray, r: FloatArray, n: Int)
    open fun release() {}
    protected fun coef(): Float = 1f - exp(-1f / (tau * Mixer.SR))
}

class LoopBuf(@Volatile var pcm: ShortArray) {
    @Volatile var filled = 0
    @Volatile var done = false
}

class LoopSrc(id: String, private val buf: LoopBuf, level: Float, randomStart: Boolean) : Src(id, level) {
    private var pos = if (randomStart && buf.done && buf.filled > 0) (Math.random() * buf.filled).toInt() else 0
    override fun mix(l: FloatArray, r: FloatArray, n: Int) {
        val done = buf.done
        val avail = buf.filled
        val arr = buf.pcm
        if (done && avail < Mixer.SR / 2) { failed = true; ended = true; return }
        if (avail == 0) return
        val a = coef(); var gg = g; val t = target; var p = pos
        if (p >= avail) p = if (done) 0 else avail
        val k = 1f / 32768f
        for (i in 0 until n) {
            if (p >= avail) { if (done) p = 0 else break }
            gg += (t - gg) * a
            val j = p shl 1
            l[i] += arr[j] * k * gg
            r[i] += arr[j + 1] * k * gg
            p++
        }
        g = gg; pos = p
    }
}

class StreamSrc(id: String, level: Float, private val ctx: Context, private val uri: String, private val startSec: Double) : Src(id, level) {
    private val capMask = (1 shl 18) - 1
    private val ring = ShortArray((capMask + 1) * 2)
    @Volatile private var wr = 0L
    @Volatile private var rd = 0L
    @Volatile private var eof = false
    @Volatile private var stopFlag = false
    private val th = Thread {
        Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
        val ok = Decoder.stream(ctx, uri, startSec, { }) { buf, frames ->
            var off = 0
            while (off < frames && !stopFlag) {
                val free = (capMask + 1) - (wr - rd).toInt()
                if (free <= 0) { try { Thread.sleep(12) } catch (e: InterruptedException) { return@stream false }; continue }
                val m = min(free, frames - off)
                var w = wr
                for (i in 0 until m) {
                    val ix = (w and capMask.toLong()).toInt() shl 1
                    ring[ix] = buf[(off + i) * 2]; ring[ix + 1] = buf[(off + i) * 2 + 1]
                    w++
                }
                wr = w
                off += m
            }
            !stopFlag
        }
        if (!ok && wr == 0L) failed = true
        eof = true
    }.also { it.isDaemon = true; it.name = "nc-song"; it.start() }

    override fun mix(l: FloatArray, r: FloatArray, n: Int) {
        if (failed) { ended = true; return }
        val avail = (wr - rd).toInt()
        val m = min(n, avail)
        val a = coef(); var gg = g; val t = target
        var p = rd
        val k = 1f / 32768f
        for (i in 0 until m) {
            gg += (t - gg) * a
            val ix = (p and capMask.toLong()).toInt() shl 1
            l[i] += ring[ix] * k * gg
            r[i] += ring[ix + 1] * k * gg
            p++
        }
        g = gg; rd = p
        if (eof && wr == rd) ended = true
    }

    override fun release() { stopFlag = true; th.interrupt() }
}

object Mixer {
    const val SR = 48000
    const val BLK = 512

    lateinit var app: Context
    private val main = Handler(Looper.getMainLooper())
    @Volatile var fx: FxSnap = FxSnap(true, true, true, true, FloatArray(10), "room", .12f, 0f, 0f, "soft")
    @Volatile var master = 1f
    @Volatile var timerGain = 1f
    @Volatile private var paused = true
    var onSongEnd: ((String) -> Unit)? = null
    var onError: ((String) -> Unit)? = null

    private val cmds = ConcurrentLinkedQueue<Runnable>()
    private val levels = ConcurrentHashMap<String, Float>()
    private val wanted = ConcurrentHashMap<String, Int>()
    private val tokens = AtomicInteger(0)
    private val lock = Object()
    private var thread: Thread? = null
    private val exec = Executors.newFixedThreadPool(3) { r -> Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT + 2); r.run() }, "nc-decode").also { it.isDaemon = true } }
    private val songIds = ConcurrentHashMap.newKeySet<String>()

    // ---- caches ----
    private val cache = object : LinkedHashMap<String, LoopBuf>(16, .75f, true) {}
    private fun cacheGet(id: String): LoopBuf? = synchronized(cache) { cache[id] }
    private fun cachePut(id: String, a: LoopBuf) = synchronized(cache) {
        cache[id] = a
        var tot = 0L
        for (v in cache.values) tot += v.pcm.size * 2L
        val it = cache.entries.iterator()
        while (tot > 140_000_000L && cache.size > 1 && it.hasNext()) {
            val e = it.next()
            if (e.key == id) continue
            tot -= e.value.pcm.size * 2L
            it.remove()
        }
    }
    private val irs = ConcurrentHashMap<String, Ir>()
    private val irBusy = ConcurrentHashMap.newKeySet<String>()
    fun prepareSpace(name: String) {
        if (name == "none" || irs.containsKey(name) || !irBusy.add(name)) return
        exec.execute {
            try { Reverb.build(name, SR)?.let { irs[name] = it } } catch (e: Throwable) { }
            irBusy.remove(name)
        }
    }

    fun init(c: Context) {
        if (thread != null) return
        app = c.applicationContext
        thread = Thread({ run() }, "nc-mixer").also { it.isDaemon = true; it.start() }
        prepareSpace(fx.space)
    }

    private fun post(r: Runnable) {
        cmds.add(r)
        synchronized(lock) { lock.notifyAll() }
    }

    fun setPaused(p: Boolean) {
        paused = p
        synchronized(lock) { lock.notifyAll() }
    }

    fun setLevel(id: String, v: Float) { levels[id] = v }

    private val decodePool = Executors.newFixedThreadPool(2) { r -> Thread({ Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT + 2); r.run() }, "nc-loop").also { it.isDaemon = true } }
    private val pcmDir by lazy { java.io.File(app.cacheDir, "pcm").also { it.mkdirs() } }

    private fun diskGet(id: String): LoopBuf? {
        try {
            val f = java.io.File(pcmDir, "$id.pcm")
            if (!f.exists() || f.length() < SR * 4L) return null
            val bb = java.nio.ByteBuffer.allocate(f.length().toInt()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            java.io.FileInputStream(f).channel.use { ch -> while (bb.hasRemaining()) if (ch.read(bb) < 0) break }
            bb.flip()
            val sh = ShortArray(bb.remaining() / 2)
            bb.asShortBuffer().get(sh)
            f.setLastModified(System.currentTimeMillis())
            return LoopBuf(sh).also { it.filled = sh.size / 2; it.done = true }
        } catch (e: Throwable) { return null }
    }
    private fun diskPut(id: String, b: LoopBuf) {
        try {
            val n = b.filled
            val bb = java.nio.ByteBuffer.allocate(n * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN)
            bb.asShortBuffer().put(b.pcm, 0, n * 2)
            val f = java.io.File(pcmDir, "$id.pcm.tmp")
            java.io.FileOutputStream(f).channel.use { ch -> ch.write(bb) }
            f.renameTo(java.io.File(pcmDir, "$id.pcm"))
            val all = pcmDir.listFiles { x -> x.name.endsWith(".pcm") }?.sortedBy { it.lastModified() } ?: return
            var tot = all.sumOf { it.length() }
            for (x in all) { if (tot <= 700_000_000L) break; tot -= x.length(); x.delete() }
        } catch (e: Throwable) { }
    }

    fun startLoop(id: String, uri: String, level: Float, seamless: Boolean, isSong: Boolean = false) {
        val tok = tokens.incrementAndGet()
        wanted[id] = tok
        levels[id] = level
        if (isSong) songIds.add(id)
        val builtin = !seamless && uri.startsWith("asset:///")
        fun add(b: LoopBuf, random: Boolean) {
            post(Runnable { if (wanted[id] == tok) { srcs.add(LoopSrc(id, b, levels[id] ?: level, random)); idleBlocks = 0 } })
        }
        decodePool.execute {
            var cached = cacheGet(id)
            if (cached == null && builtin) { cached = diskGet(id); if (cached != null) cachePut(id, cached) }
            if (cached != null) { add(cached, true); return@execute }
            if (!builtin) {
                val pcm = Decoder.loop(app, uri, seamless)
                if (pcm == null) { if (wanted[id] == tok) main.post { onError?.invoke(id) }; return@execute }
                val b = LoopBuf(pcm).also { it.filled = pcm.size / 2; it.done = true }
                cachePut(id, b); add(b, true)
                return@execute
            }
            val b = LoopBuf(ShortArray(0))
            var posted = false
            var complete = true
            val ok = Decoder.stream(app, uri, 0.0, { us ->
                val cap = if (us > 0) ((us / 1e6 + 3) * SR).toInt() else SR * 120
                b.pcm = ShortArray(cap * 2)
            }) { d, frames ->
                val cap = b.pcm.size / 2
                val n = b.filled
                val m = min(frames, cap - n)
                System.arraycopy(d, 0, b.pcm, n * 2, m * 2)
                b.filled = n + m
                if (!posted && b.filled >= SR / 4) { posted = true; add(b, false) }
                if (m < frames || wanted[id] != tok) { complete = false; false } else true
            }
            b.done = true
            if (!posted) {
                if (b.filled >= SR / 2 && wanted[id] == tok) add(b, false)
                else if (wanted[id] == tok) main.post { onError?.invoke(id) }
            }
            if (ok && complete && b.filled >= SR / 2) {
                b.pcm = b.pcm.copyOf(b.filled * 2)
                cachePut(id, b)
                diskPut(id, b)
            }
        }
    }

    fun startSong(id: String, uri: String, level: Float, startSec: Double) {
        val tok = tokens.incrementAndGet()
        wanted[id] = tok
        levels[id] = level
        songIds.add(id)
        val s = StreamSrc(id, level, app, uri, startSec)
        post(Runnable {
            if (wanted[id] == tok) { srcs.add(s); idleBlocks = 0 } else s.release()
        })
    }

    fun stop(id: String) {
        wanted.remove(id)
        post(Runnable {
            for (s in srcs) if (s.id == id && !s.dying) { s.dying = true; s.target = 0f; s.tau = .06f }
        })
    }

    // ---- mixer thread state ----
    private val srcs = ArrayList<Src>()
    private var idleBlocks = 0
    private var track: AudioTrack? = null
    private var trackOn = false
    private var drainBlocks = 20

    private val bufL = FloatArray(BLK); private val bufR = FloatArray(BLK)
    private val wetL = FloatArray(BLK); private val wetR = FloatArray(BLK)
    private val outBuf = FloatArray(BLK * 2)

    private val eqF = doubleArrayOf(31.0, 62.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
    private val eqB = Array(10) { Biquad() }
    private val eqCur = FloatArray(10)
    private val eqSet = FloatArray(10) { 99f }
    private val eqWas = BooleanArray(10)
    private val far = Biquad()
    private var farF = 20000f
    private var farD = 0f
    private var farPh = 0.0
    private val comp = Comp(SR)
    private val lim = Comp(SR)
    private var cThr = 0f; private var cRat = 1f; private var cKnee = 30f; private var cMake = 1f
    private var cCfg = floatArrayOf(99f, 99f, 99f)
    private var dryCur = 1f; private var wetCur = 0f
    private var masterCur = 1f; private var timerCur = 1f; private var pauseCur = 0f
    private var conv: StereoConv? = null
    private var convName = ""
    private var swapWait = -1
    private var killBlocks = 0

    private val COMP = mapOf(
        "off" to floatArrayOf(0f, 1f, 30f, .003f, .25f, 1f),
        "soft" to floatArrayOf(-28f, 3f, 30f, .01f, .3f, 1.15f),
        "night" to floatArrayOf(-40f, 8f, 24f, .008f, .4f, 1.7f)
    )

    private fun makeTrack(): AudioTrack {
        val min = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
        val bytes = maxOf(min * 2, 16384 * 8)
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
            .setBufferSizeInBytes(bytes)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        drainBlocks = t.bufferSizeInFrames / BLK + 2
        return t
    }

    private fun park() {
        try { track?.pause(); track?.flush() } catch (e: Throwable) { }
        trackOn = false
        conv = null; convName = ""; swapWait = -1
    }

    private fun run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        var drain = 0
        while (true) {
            try {
                while (true) { val c = cmds.poll() ?: break; try { c.run() } catch (e: Throwable) { } }
                val silent = paused && pauseCur <= 0.001f
                val empty = srcs.isEmpty() && idleBlocks > 6 * SR / BLK
                if (silent || empty) {
                    if (trackOn) {
                        if (drain < drainBlocks) { writeSilence(); drain++; continue }
                        park()
                    }
                    synchronized(lock) {
                        if (cmds.isEmpty() && ((paused && pauseCur <= 0.001f) || (srcs.isEmpty() && idleBlocks > 6 * SR / BLK))) lock.wait(400)
                    }
                    continue
                }
                drain = 0
                if (track == null) track = makeTrack()
                if (!trackOn) { track!!.play(); trackOn = true }
                render()
                val w = track!!.write(outBuf, 0, BLK * 2, AudioTrack.WRITE_BLOCKING)
                if (w < 0) { try { track?.release() } catch (e: Throwable) { }; track = null; trackOn = false }
            } catch (e: Throwable) {
                try { Thread.sleep(50) } catch (x: InterruptedException) { }
            }
        }
    }

    private fun writeSilence() {
        java.util.Arrays.fill(outBuf, 0f)
        val w = track?.write(outBuf, 0, BLK * 2, AudioTrack.WRITE_BLOCKING) ?: -1
        if (w < 0) { try { track?.release() } catch (e: Throwable) { }; track = null; trackOn = false }
    }

    private fun render() {
        val n = BLK
        val bs = n.toFloat() / SR
        java.util.Arrays.fill(bufL, 0f); java.util.Arrays.fill(bufR, 0f)

        // sources
        if (srcs.isEmpty()) idleBlocks++ else idleBlocks = 0
        var i = srcs.size - 1
        while (i >= 0) {
            val s = srcs[i]
            if (!s.dying) { val lv = levels[s.id]; if (lv != null) s.target = lv }
            s.age++
            if (s.age == 250 && s.tau > .1f) s.tau = .05f
            s.mix(bufL, bufR, n)
            if (s.dying && s.g < .0008f) s.ended = true
            if (s.ended) {
                srcs.removeAt(i); s.release()
                if (!s.dying) {
                    if (s.failed) main.post { onError?.invoke(s.id) }
                    else if (songIds.contains(s.id)) { val id = s.id; wanted.remove(id); main.post { onSongEnd?.invoke(id) } }
                }
            }
            i--
        }

        val f = fx
        val eqOn = f.fxOn && f.eqOn; val spOn = f.fxOn && f.spOn; val cpOn = f.fxOn && f.cpOn
        val c08 = 1f - exp(-bs / .08f)

        // EQ
        for (b in 0 until 10) {
            val t = if (eqOn) f.eq[b] else 0f
            eqCur[b] += (t - eqCur[b]) * c08
            if (abs(t - eqCur[b]) < .01f) eqCur[b] = t
            if (eqCur[b] != eqSet[b]) {
                val bq = eqB[b]
                when (b) { 0 -> bq.lowShelf(eqF[b], eqCur[b].toDouble(), SR.toDouble()); 9 -> bq.highShelf(eqF[b], eqCur[b].toDouble(), SR.toDouble()); else -> bq.peaking(eqF[b], 1.1, eqCur[b].toDouble(), SR.toDouble()) }
                eqSet[b] = eqCur[b]
            }
            if (eqCur[b] != 0f || eqWas[b]) eqB[b].process(bufL, bufR, n)
            eqWas[b] = eqCur[b] != 0f
        }

        // distance lowpass + sway
        val dist = if (spOn) f.dist else 0f
        val sway = if (spOn) f.sway else 0f
        val base = min(SR / 2.2f, 20000f * 0.045f.pow(dist / 100f))
        farF += (base - farF) * c08
        val dT = base * .45f * (sway / 100f) * (if (dist > 0) 1f else .4f)
        farD += (dT - farD) * c08
        farPh += 2 * PI * .11 * bs
        if (farPh > 2 * PI) farPh -= 2 * PI
        if (farF - farD < 19000f) {
            val fq = (farF + farD * sin(farPh).toFloat()).coerceIn(20f, SR / 2.2f)
            far.lowPass(fq.toDouble(), .5, SR.toDouble())
            far.process(bufL, bufR, n)
        }

        // reverb
        val want = spOn && f.space != "none"
        val wetT = if (want) f.mix * 1.1f * (1f + dist / 160f) else 0f
        val dryT = 1f - (if (want) .5f * f.mix else 0f) - dist * .002f
        val dryPrev = dryCur; val wetPrev = wetCur
        dryCur += (dryT - dryCur) * c08
        var wc = 1f - exp(-bs / .06f)
        if (!want) {
            swapWait = -1
            if (conv != null) { killBlocks++; if (killBlocks > 56) { conv = null; convName = "" } }
        } else {
            killBlocks = 0
            if (conv == null || convName != f.space) {
                wc = 1f - exp(-bs / .03f)
                if (swapWait < 0) swapWait = if (conv != null) 14 else 0
                if (swapWait > 0) swapWait--
                val ir = irs[f.space]
                if (ir == null) prepareSpace(f.space)
                else if (swapWait <= 0) { conv = StereoConv(ir); convName = f.space; swapWait = -1 }
            } else wc = 1f - exp(-bs / .2f)
        }
        val swapping = want && (conv == null || convName != f.space)
        wetCur += ((if (swapping) 0f else wetT) - wetCur) * wc
        val cv = conv
        if (cv != null) cv.process(bufL, bufR, wetL, wetR) else { java.util.Arrays.fill(wetL, 0f); java.util.Arrays.fill(wetR, 0f) }
        val dS = (dryCur - dryPrev) / n; val wS = (wetCur - wetPrev) / n
        var dg = dryPrev; var wg = wetPrev
        for (k in 0 until n) {
            dg += dS; wg += wS
            bufL[k] = bufL[k] * dg + wetL[k] * wg
            bufR[k] = bufR[k] * dg + wetR[k] * wg
        }

        // compressor (WebAudio-like) + make-up
        val cp = COMP[if (cpOn) f.comp else "off"] ?: COMP["soft"]!!
        cThr += (cp[0] - cThr) * c08; cRat += (cp[1] - cRat) * c08; cKnee += (cp[2] - cKnee) * c08; cMake += (cp[5] - cMake) * c08
        if (abs(cp[0] - cThr) < .01f) cThr = cp[0]
        if (abs(cp[1] - cRat) < .001f) cRat = cp[1]
        if (abs(cp[2] - cKnee) < .01f) cKnee = cp[2]
        if (cCfg[0] != cThr || cCfg[1] != cRat || cCfg[2] != cKnee) {
            comp.configure(cThr.toDouble(), cKnee.toDouble(), cRat.toDouble())
            cCfg[0] = cThr; cCfg[1] = cRat; cCfg[2] = cKnee
        }
        comp.attack = cp[3].toDouble(); comp.release = cp[4].toDouble()
        comp.process(bufL, bufR, n)

        // make-up * master, limiter, timer, pause
        val mkPrev = lastMk; val maPrev = masterCur
        masterCur += (master - masterCur) * c08
        lastMk = cMake
        val tPrev = timerCur; timerCur += (timerGain - timerCur) * (1f - exp(-bs / .5f))
        val pPrev = pauseCur
        val pt = if (paused) 0f else 1f
        pauseCur += (pt - pauseCur) * (1f - exp(-bs / (if (paused) .025f else .04f)))
        for (k in 0 until n) {
            val a = (k + 1).toFloat() / n
            val g = (mkPrev + (lastMk - mkPrev) * a) * (maPrev + (masterCur - maPrev) * a)
            bufL[k] *= g; bufR[k] *= g
        }
        lim.process(bufL, bufR, n)
        for (k in 0 until n) {
            val a = (k + 1).toFloat() / n
            val g = (tPrev + (timerCur - tPrev) * a) * (pPrev + (pauseCur - pPrev) * a)
            var l = bufL[k] * g; var r = bufR[k] * g
            if (l > 1f) l = 1f else if (l < -1f) l = -1f
            if (r > 1f) r = 1f else if (r < -1f) r = -1f
            outBuf[k * 2] = l; outBuf[k * 2 + 1] = r
        }
    }

    private var lastMk = 1f

    init {
        lim.configure(-5.0, 8.0, 10.0)
        lim.attack = .004; lim.release = .25
    }
}
