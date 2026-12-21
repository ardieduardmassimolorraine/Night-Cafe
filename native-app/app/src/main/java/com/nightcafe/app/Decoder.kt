package com.nightcafe.app

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Linear resampler for interleaved stereo shorts. */
class Resampler(private val inRate: Int, private val outRate: Int) {
    private val step = inRate.toDouble() / outRate
    private var pos = 0.0
    private var lastL = 0f
    private var lastR = 0f

    /** Returns number of output frames written to dst (capacity must be >= n/step+4 frames). */
    fun process(src: ShortArray, n: Int, dst: ShortArray): Int {
        var o = 0
        var pl = lastL; var pr = lastR
        while (pos < n) {
            val i = pos.toInt()
            val f = (pos - i).toFloat()
            // v[0] = last, v[1..n] = src[0..n-1]
            val al: Float; val ar: Float; val bl: Float; val br: Float
            if (i == 0) { al = pl; ar = pr } else { al = src[(i - 1) * 2].toFloat(); ar = src[(i - 1) * 2 + 1].toFloat() }
            bl = src[i * 2].toFloat(); br = src[i * 2 + 1].toFloat()
            dst[o * 2] = (al + (bl - al) * f).toInt().toShort()
            dst[o * 2 + 1] = (ar + (br - ar) * f).toInt().toShort()
            o++
            pos += step
        }
        pos -= n
        if (n > 0) { lastL = src[(n - 1) * 2].toFloat(); lastR = src[(n - 1) * 2 + 1].toFloat() }
        return o
    }
}

object Decoder {
    private fun open(ctx: Context, uri: String, ex: MediaExtractor) {
        if (uri.startsWith("asset:///")) {
            val afd = ctx.assets.openFd(uri.removePrefix("asset:///"))
            try { ex.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length) } finally { try { afd.close() } catch (e: Throwable) { } }
        } else ex.setDataSource(ctx, Uri.parse(uri), null)
    }

    /**
     * Decodes to stereo interleaved shorts at Mixer.SR and hands chunks to [sink].
     * [sink] returns false to cancel. Returns true if the stream was fully decoded (or cancelled), false on failure.
     */
    fun stream(ctx: Context, uri: String, startSec: Double, onStart: (Long) -> Unit, sink: (ShortArray, Int) -> Boolean): Boolean {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            open(ctx, uri, ex)
            var ti = -1
            var fmt: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) { ti = i; fmt = f; break }
            }
            if (ti < 0 || fmt == null) return false
            ex.selectTrack(ti)
            onStart(if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else 0L)
            if (startSec > 0.5) ex.seekTo((startSec * 1e6).toLong(), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val mime = fmt.getString(MediaFormat.KEY_MIME)!!
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(fmt, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var chans = if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 2
            var rate = if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) else Mixer.SR
            var enc = AudioFormat.ENCODING_PCM_16BIT
            var rs: Resampler? = if (rate != Mixer.SR) Resampler(rate, Mixer.SR) else null
            var tmp = ShortArray(16384 * 2)
            var res = ShortArray(16384 * 2 + 16)
            var inEos = false
            var outEos = false
            var got = false
            var idle = 0
            while (!outEos) {
                if (!inEos) {
                    val ii = codec.dequeueInputBuffer(2000)
                    if (ii >= 0) {
                        val buf = codec.getInputBuffer(ii)!!
                        val sz = ex.readSampleData(buf, 0)
                        if (sz < 0) { codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inEos = true }
                        else { codec.queueInputBuffer(ii, 0, sz, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 2000)
                if (oi >= 0) {
                    idle = 0
                    if (info.size > 0) {
                        val ob = codec.getOutputBuffer(oi)!!
                        ob.position(info.offset); ob.limit(info.offset + info.size)
                        ob.order(ByteOrder.LITTLE_ENDIAN)
                        val frames: Int
                        if (enc == AudioFormat.ENCODING_PCM_FLOAT) {
                            val fb = ob.asFloatBuffer()
                            frames = fb.remaining() / chans
                            if (tmp.size < frames * 2) { tmp = ShortArray(frames * 2) }
                            for (i in 0 until frames) {
                                val l = fb.get(); var r = l
                                if (chans >= 2) r = fb.get()
                                for (c in 2 until chans) fb.get()
                                tmp[i * 2] = (l * 32767f).coerceIn(-32768f, 32767f).toInt().toShort()
                                tmp[i * 2 + 1] = (r * 32767f).coerceIn(-32768f, 32767f).toInt().toShort()
                            }
                        } else {
                            val sb = ob.asShortBuffer()
                            frames = sb.remaining() / chans
                            if (tmp.size < frames * 2) { tmp = ShortArray(frames * 2) }
                            for (i in 0 until frames) {
                                val l = sb.get(); var r = l
                                if (chans >= 2) r = sb.get()
                                for (c in 2 until chans) sb.get()
                                tmp[i * 2] = l; tmp[i * 2 + 1] = r
                            }
                        }
                        if (frames > 0) {
                            got = true
                            val r = rs
                            if (r == null) {
                                if (!sink(tmp, frames)) { codec.releaseOutputBuffer(oi, false); return true }
                            } else {
                                val need = (frames * (Mixer.SR.toDouble() / rate)).toInt() + 8
                                if (res.size < need * 2) res = ShortArray(need * 2)
                                val m = r.process(tmp, frames, res)
                                if (m > 0 && !sink(res, m)) { codec.releaseOutputBuffer(oi, false); return true }
                            }
                        }
                    }
                    codec.releaseOutputBuffer(oi, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outEos = true
                } else if (oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val nf = codec.outputFormat
                    if (nf.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) chans = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    if (nf.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        val r2 = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (r2 != rate) { rate = r2; rs = if (rate != Mixer.SR) Resampler(rate, Mixer.SR) else null }
                    }
                    enc = if (nf.containsKey(MediaFormat.KEY_PCM_ENCODING)) nf.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                } else if (oi == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    if (inEos && ++idle > 600) break
                }
                if (chans < 1) chans = 2
            }
            return got
        } catch (e: Throwable) {
            return false
        } finally {
            try { codec?.stop() } catch (e: Throwable) { }
            try { codec?.release() } catch (e: Throwable) { }
            try { ex.release() } catch (e: Throwable) { }
        }
    }

    /** Fully decodes a loop (max 4 minutes) to interleaved stereo shorts at Mixer.SR. */
    fun loop(ctx: Context, uri: String, seamlessFx: Boolean): ShortArray? {
        var buf = ShortArray(Mixer.SR * 2 * 80)
        var n = 0
        val maxFrames = Mixer.SR * 240
        val ok = stream(ctx, uri, 0.0, { }) { d, frames ->
            if ((n + frames) * 2 > buf.size) buf = buf.copyOf(min(maxFrames * 2, (buf.size * 3) / 2 + frames * 2))
            val m = min(frames, buf.size / 2 - n)
            System.arraycopy(d, 0, buf, n * 2, m * 2)
            n += m
            n < maxFrames
        }
        if (!ok || n < Mixer.SR / 2) return null
        val raw = buf.copyOf(n * 2)
        return if (seamlessFx) seamless(raw) else raw
    }

    /** Same trim + equal-power crossfade as the web version's seamless(). */
    private fun seamless(x: ShortArray): ShortArray {
        val len = x.size / 2
        var a = 0
        var b = len - 1
        val th = (.002f * 32768f).toInt()
        while (a < b && abs(x[a * 2].toInt()) < th) a++
        while (b > a && abs(x[b * 2].toInt()) < th) b--
        val n = b - a + 1
        if (n < Mixer.SR) return x
        val f = min((Mixer.SR * .8).toInt(), (n * .1).toInt())
        val out = ShortArray((n - f) * 2)
        System.arraycopy(x, a * 2, out, 0, (n - f) * 2)
        for (i in 0 until f) {
            val w = i.toDouble() / f * Math.PI / 2
            val s = sin(w); val c = cos(w)
            for (ch in 0 until 2) {
                val v = x[(a + i) * 2 + ch] * s + x[(a + n - f + i) * 2 + ch] * c
                out[i * 2 + ch] = v.toInt().coerceIn(-32768, 32767).toShort()
            }
        }
        return out
    }
}
