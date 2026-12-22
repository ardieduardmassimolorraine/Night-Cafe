package com.nightcafe.app

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Radix-2 complex FFT, in place. */
class FFT(val n: Int) {
    private val cosT = FloatArray(n / 2)
    private val sinT = FloatArray(n / 2)
    private val rev = IntArray(n)

    init {
        for (i in 0 until n / 2) {
            val a = -2.0 * PI * i / n
            cosT[i] = cos(a).toFloat(); sinT[i] = sin(a).toFloat()
        }
        val bits = Integer.numberOfTrailingZeros(n)
        for (i in 0 until n) rev[i] = Integer.reverse(i) ushr (32 - bits)
    }

    fun transform(re: FloatArray, im: FloatArray, inv: Boolean) {
        for (i in 0 until n) {
            val j = rev[i]
            if (j > i) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val half = len / 2
            val step = n / len
            var i = 0
            while (i < n) {
                var k = 0
                for (j in i until i + half) {
                    val wr = cosT[k]
                    val wi = if (inv) -sinT[k] else sinT[k]
                    val a = j + half
                    val xr = re[a] * wr - im[a] * wi
                    val xi = re[a] * wi + im[a] * wr
                    re[a] = re[j] - xr; im[a] = im[j] - xi
                    re[j] += xr; im[j] += xi
                    k += step
                }
                i += len
            }
            len = len shl 1
        }
        if (inv) {
            val s = 1f / n
            for (i in 0 until n) { re[i] *= s; im[i] *= s }
        }
    }
}

/** Stereo biquad (RBJ cookbook, WebAudio-compatible shapes). */
class Biquad {
    private var b0 = 1.0; private var b1 = 0.0; private var b2 = 0.0; private var a1 = 0.0; private var a2 = 0.0
    private var zl1 = 0.0; private var zl2 = 0.0; private var zr1 = 0.0; private var zr2 = 0.0

    private fun norm(nb0: Double, nb1: Double, nb2: Double, a0: Double, na1: Double, na2: Double) {
        b0 = nb0 / a0; b1 = nb1 / a0; b2 = nb2 / a0; a1 = na1 / a0; a2 = na2 / a0
    }

    fun peaking(f: Double, q: Double, db: Double, sr: Double) {
        val a = 10.0.pow(db / 40.0); val w = 2 * PI * f / sr; val c = cos(w); val al = sin(w) / (2 * q)
        norm(1 + al * a, -2 * c, 1 - al * a, 1 + al / a, -2 * c, 1 - al / a)
    }

    fun lowShelf(f: Double, db: Double, sr: Double) {
        val a = 10.0.pow(db / 40.0); val w = 2 * PI * f / sr; val c = cos(w)
        val al = sin(w) / 2 * sqrt(2.0); val t = 2 * sqrt(a) * al
        norm(a * ((a + 1) - (a - 1) * c + t), 2 * a * ((a - 1) - (a + 1) * c), a * ((a + 1) - (a - 1) * c - t),
            (a + 1) + (a - 1) * c + t, -2 * ((a - 1) + (a + 1) * c), (a + 1) + (a - 1) * c - t)
    }

    fun highShelf(f: Double, db: Double, sr: Double) {
        val a = 10.0.pow(db / 40.0); val w = 2 * PI * f / sr; val c = cos(w)
        val al = sin(w) / 2 * sqrt(2.0); val t = 2 * sqrt(a) * al
        norm(a * ((a + 1) + (a - 1) * c + t), -2 * a * ((a - 1) + (a + 1) * c), a * ((a + 1) + (a - 1) * c - t),
            (a + 1) - (a - 1) * c + t, 2 * ((a - 1) - (a + 1) * c), (a + 1) - (a - 1) * c - t)
    }

    /** qDb: WebAudio lowpass Q is expressed in dB. */
    fun lowPass(f: Double, qDb: Double, sr: Double) {
        val w = 2 * PI * f / sr; val c = cos(w); val al = sin(w) / (2 * 10.0.pow(qDb / 20.0))
        norm((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + al, -2 * c, 1 - al)
    }

    fun process(l: FloatArray, r: FloatArray, n: Int) {
        var l1 = zl1; var l2 = zl2; var r1 = zr1; var r2 = zr2
        for (i in 0 until n) {
            val x = l[i].toDouble()
            val y = b0 * x + l1
            l1 = b1 * x - a1 * y + l2
            l2 = b2 * x - a2 * y
            l[i] = y.toFloat()
            val xr = r[i].toDouble()
            val yr = b0 * xr + r1
            r1 = b1 * xr - a1 * yr + r2
            r2 = b2 * xr - a2 * yr
            r[i] = yr.toFloat()
        }
        zl1 = l1; zl2 = l2; zr1 = r1; zr2 = r2
        if (abs(zl1) < 1e-20) zl1 = 0.0; if (abs(zl2) < 1e-20) zl2 = 0.0
        if (abs(zr1) < 1e-20) zr1 = 0.0; if (abs(zr2) < 1e-20) zr2 = 0.0
    }
}

/**
 * Compressor modelled on the WebAudio DynamicsCompressor (static curve, automatic make-up, 6 ms look-ahead),
 * so the app breathes exactly like the original web version.
 */
class Comp(private val sr: Int) {
    private var thr = 0.0; private var knee = 30.0; private var ratio = 1.0
    private var linT = 1.0; private var kneeT = 1.0; private var kneeTDb = 0.0; private var yKneeTDb = 0.0
    private var slope = 1.0; private var k = 1.0
    var attack = 0.003; var release = 0.25
    private var makeup = 1.0
    private val LA = (0.006 * sr).toInt()
    private val dl = FloatArray(LA); private val dr = FloatArray(LA); private var dp = 0
    private var attDb = 0.0
    private var gPrev = 1f

    private fun db2lin(d: Double) = 10.0.pow(d / 20.0)
    private fun lin2db(x: Double) = 20.0 * log10(max(x, 1e-12))

    private fun kneeCurve(x: Double, kk: Double): Double =
        if (x < linT) x else linT + (1 - exp(-kk * (x - linT))) / kk

    private fun slopeAt(x: Double, kk: Double): Double {
        if (x < linT) return 1.0
        val x2 = x * 1.001
        val y = lin2db(kneeCurve(x, kk)); val y2 = lin2db(kneeCurve(x2, kk))
        return (y2 - y) / (lin2db(x2) - lin2db(x))
    }

    private fun kAtSlope(desired: Double): Double {
        val x = db2lin(thr + knee)
        var minK = 0.1; var maxK = 10000.0; var kk = 5.0
        for (i in 0 until 15) {
            if (slopeAt(x, kk) < desired) maxK = kk else minK = kk
            kk = sqrt(minK * maxK)
        }
        return kk
    }

    private fun saturate(x: Double): Double {
        return if (x < kneeT) kneeCurve(x, k)
        else db2lin(yKneeTDb + slope * (lin2db(x) - kneeTDb))
    }

    fun configure(threshold: Double, kneeDb: Double, ratioIn: Double) {
        thr = threshold; knee = kneeDb; ratio = max(1.0, ratioIn)
        linT = db2lin(thr); kneeT = db2lin(thr + knee); kneeTDb = thr + knee
        slope = 1.0 / ratio
        k = kAtSlope(slope)
        yKneeTDb = lin2db(kneeCurve(kneeT, k))
        val full = saturate(1.0)
        makeup = (1.0 / full).pow(0.6)
    }

    fun process(l: FloatArray, r: FloatArray, n: Int) {
        val sub = 16
        val ac = 1.0 - exp(-(sub.toDouble() / sr) / (attack * 0.5 + 1e-4))
        val rc = 1.0 - exp(-(sub.toDouble() / sr) / (release * 0.5 + 1e-4))
        var i = 0
        while (i < n) {
            val m = min(sub, n - i)
            var pk = 0f
            for (j in i until i + m) { val a = abs(l[j]); val b = abs(r[j]); pk = max(pk, max(a, b)) }
            var targetDb = 0.0
            if (pk > 1e-4f) {
                val sh = saturate(pk.toDouble())
                targetDb = -lin2db(sh / pk)
                if (targetDb < 0) targetDb = 0.0
            }
            attDb += (targetDb - attDb) * (if (targetDb > attDb) ac else rc)
            val g = (db2lin(-attDb) * makeup).toFloat()
            val step = (g - gPrev) / m
            var gg = gPrev
            for (j in i until i + m) {
                gg += step
                val il = l[j]; val ir = r[j]
                val ol = dl[dp]; val orr = dr[dp]
                dl[dp] = il; dr[dp] = ir
                dp++; if (dp >= LA) dp = 0
                l[j] = ol * gg; r[j] = orr * gg
            }
            gPrev = g
            i += m
        }
    }
}

/** Frequency-domain partition of an impulse response. */
class Part(val re: FloatArray, val im: FloatArray)

/** Uniform partitioned convolution (overlap-save), one channel. */
class Upc(private val B: Int, private val parts: List<Part>, private val fft: FFT) {
    private val N = 2 * B
    private val H = B + 1
    private val P = parts.size
    private val fdlRe = Array(P) { FloatArray(H) }
    private val fdlIm = Array(P) { FloatArray(H) }
    private val inBuf = FloatArray(N)
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val accRe = FloatArray(H)
    private val accIm = FloatArray(H)
    private var pos = 0

    fun process(x: FloatArray, xo: Int, out: FloatArray, oo: Int) {
        if (P == 0) { java.util.Arrays.fill(out, oo, oo + B, 0f); return }
        System.arraycopy(inBuf, B, inBuf, 0, B)
        System.arraycopy(x, xo, inBuf, B, B)
        System.arraycopy(inBuf, 0, re, 0, N)
        java.util.Arrays.fill(im, 0f)
        fft.transform(re, im, false)
        System.arraycopy(re, 0, fdlRe[pos], 0, H)
        System.arraycopy(im, 0, fdlIm[pos], 0, H)
        java.util.Arrays.fill(accRe, 0f); java.util.Arrays.fill(accIm, 0f)
        var idx = pos
        for (p in 0 until P) {
            val pr = parts[p].re; val pi = parts[p].im
            val fr = fdlRe[idx]; val fi = fdlIm[idx]
            for (k in 0 until H) {
                val a = fr[k]; val b = fi[k]; val c = pr[k]; val d = pi[k]
                accRe[k] += a * c - b * d
                accIm[k] += a * d + b * c
            }
            idx = if (idx == 0) P - 1 else idx - 1
        }
        System.arraycopy(accRe, 0, re, 0, H); System.arraycopy(accIm, 0, im, 0, H)
        for (k in 1 until B) { re[N - k] = accRe[k]; im[N - k] = -accIm[k] }
        fft.transform(re, im, true)
        System.arraycopy(re, B, out, oo, B)
        pos = (pos + 1) % P
    }
}

/** Partitioned convolution whose work is spread over several audio blocks: push (fwd FFT), accumulate in slices, finish (inverse FFT). */
class SlicedUpc(private val B: Int, private val parts: List<Part>, private val fft: FFT) {
    private val N = 2 * B
    private val H = B + 1
    private val P = parts.size
    private val fdlRe = Array(P) { FloatArray(H) }
    private val fdlIm = Array(P) { FloatArray(H) }
    private val inBuf = FloatArray(N)
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val accRe = FloatArray(H)
    private val accIm = FloatArray(H)
    private var pos = 0
    private var top = 0

    fun push(x: FloatArray) {
        if (P == 0) return
        System.arraycopy(inBuf, B, inBuf, 0, B)
        System.arraycopy(x, 0, inBuf, B, B)
        System.arraycopy(inBuf, 0, re, 0, N)
        java.util.Arrays.fill(im, 0f)
        fft.transform(re, im, false)
        System.arraycopy(re, 0, fdlRe[pos], 0, H)
        System.arraycopy(im, 0, fdlIm[pos], 0, H)
        top = pos
        pos = (pos + 1) % P
        java.util.Arrays.fill(accRe, 0f); java.util.Arrays.fill(accIm, 0f)
    }

    fun parts() = P

    /** Accumulate partitions [from, to) for the most recently pushed block. */
    fun accum(from: Int, to: Int) {
        var p = from
        var idx = top - from; if (idx < 0) idx += P
        while (p < to && p < P) {
            val pr = parts[p].re; val pi = parts[p].im
            val fr = fdlRe[idx]; val fi = fdlIm[idx]
            for (k in 0 until H) {
                val a = fr[k]; val b = fi[k]; val c = pr[k]; val d = pi[k]
                accRe[k] += a * c - b * d
                accIm[k] += a * d + b * c
            }
            idx = if (idx == 0) P - 1 else idx - 1
            p++
        }
    }

    fun finish(out: FloatArray) {
        if (P == 0) { java.util.Arrays.fill(out, 0, B, 0f); return }
        System.arraycopy(accRe, 0, re, 0, H); System.arraycopy(accIm, 0, im, 0, H)
        for (k in 1 until B) { re[N - k] = accRe[k]; im[N - k] = -accIm[k] }
        fft.transform(re, im, true)
        System.arraycopy(re, B, out, 0, B)
    }
}

class ChanSpec(val head: List<Part>, val tail: List<Part>)
class Ir(val ch: Array<ChanSpec>)

object Reverb {
    const val B1 = 512
    const val B2 = 4096
    const val HEADLEN = 8192
    val fft1 = FFT(2 * B1)
    val fft2 = FFT(2 * B2)

    // len s, pre s, decay k, damp, bloom, echo
    private class P(val len: Double, val pre: Double, val k: Double, val damp: Double, val bloom: Double, val echo: Boolean = false)
    private val SPACE = mapOf(
        "room" to P(.8, .004, 7.0, .5, 0.0),
        "forest" to P(1.4, .012, 4.0, .95, 0.0),
        "hall" to P(2.2, .02, 2.8, .35, 0.0),
        "church" to P(3.0, .035, 1.9, .3, .12),
        "cave" to P(2.6, .05, 2.3, .5, 0.0, true),
        "dream" to P(3.0, .04, 1.7, .22, .5),
        "abyss" to P(3.6, .06, 1.4, .15, 1.0),
        "tile" to P(.55, .002, 8.5, .08, 0.0)
    )

    private fun parts(d: FloatArray, from: Int, B: Int, fft: FFT): List<Part> {
        val out = ArrayList<Part>()
        var s = from
        val N = 2 * B
        while (s < d.size) {
            val re = FloatArray(N); val im = FloatArray(N)
            val m = min(B, d.size - s)
            System.arraycopy(d, s, re, 0, m)
            fft.transform(re, im, false)
            out.add(Part(re.copyOf(B + 1), im.copyOf(B + 1)))
            s += B
        }
        return out
    }

    fun build(name: String, sr: Int): Ir? {
        val p = SPACE[name] ?: return null
        val n = (sr * p.len).toInt()
        val rnd = java.util.Random(name.hashCode().toLong() * 7919L + 13)
        val ch = Array(2) { FloatArray(n) }
        for (c in 0 until 2) {
            val d = ch[c]
            var lp = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / sr - p.pre
                if (t < 0) continue
                val cf = max(.06, .9 * exp(-t * (.7 + p.damp * 3.2)))
                lp += ((rnd.nextDouble() * 2 - 1) - lp) * cf
                var env = exp(-t * p.k)
                if (p.bloom > 0) env *= 1 - exp(-t / p.bloom)
                d[i] = (lp * env * (1 + (1 - cf) * .2)).toFloat()
            }
            if (p.echo) for (e in doubleArrayOf(.19, .37, .61, .93, 1.4)) {
                val j = ((e + c * .013) * sr).toInt()
                if (j < n) d[j] += (.9 * exp(-e * 1.3)).toFloat()
            }
        }
        return fromArrays(ch, n, sr)
    }

    /** Normalises like Chrome's ConvolverNode and splits into head/tail partitions. */
    fun fromArrays(ch: Array<FloatArray>, n: Int, sr: Int): Ir {
        // WebAudio ConvolverNode normalisation (default normalize = true)
        var sum = 0.0
        for (c in 0 until 2) for (v in ch[c]) sum += v.toDouble() * v
        var power = sqrt(sum / (2.0 * n))
        if (power.isNaN() || power.isInfinite() || power < 0.000125) power = 0.000125
        val scale = (1.0 / power * 0.00125 * (44100.0 / sr)).toFloat()
        for (c in 0 until 2) for (i in 0 until n) ch[c][i] *= scale
        val head = Array(2) { c -> parts(ch[c].copyOfRange(0, min(HEADLEN, n)), 0, B1, fft1) }
        val tail = Array(2) { c ->
            if (n > HEADLEN) parts(ch[c].copyOfRange(HEADLEN, n), 0, B2, fft2) else emptyList()
        }
        return Ir(Array(2) { ChanSpec(head[it], tail[it]) })
    }
}

/**
 * Stereo convolver: 512-sample head partitions for the first 8192 samples, then a 4096-sample tail whose FFT work
 * is spread over the following blocks so no single audio block ever carries the whole cost.
 */
class StereoConv(ir: Ir) {
    private val B1 = Reverb.B1
    private val B2 = Reverb.B2
    private val hL = Upc(B1, ir.ch[0].head, Reverb.fft1)
    private val hR = Upc(B1, ir.ch[1].head, Reverb.fft1)
    private val tL = SlicedUpc(B2, ir.ch[0].tail, Reverb.fft2)
    private val tR = SlicedUpc(B2, ir.ch[1].tail, Reverb.fft2)
    private val tinL = FloatArray(B2); private val tinR = FloatArray(B2)
    private val toutL = FloatArray(B2); private val toutR = FloatArray(B2)
    private val nextL = FloatArray(B2); private val nextR = FloatArray(B2)
    private var fill = 0
    private var blk = 0          // block index within the current chunk (0..7)
    private var pending = false  // a pushed chunk is being accumulated
    private var ready = false    // nextL/nextR hold a finished chunk
    private var have = false     // toutL/toutR are valid for this chunk
    private val per = (tL.parts() + 5) / 6

    /** inL/inR/outL/outR hold exactly B1 samples. outL/outR are overwritten. */
    fun process(inL: FloatArray, inR: FloatArray, outL: FloatArray, outR: FloatArray) {
        hL.process(inL, 0, outL, 0)
        hR.process(inR, 0, outR, 0)
        if (have) {
            for (i in 0 until B1) { outL[i] += toutL[fill + i]; outR[i] += toutR[fill + i] }
        }
        System.arraycopy(inL, 0, tinL, fill, B1)
        System.arraycopy(inR, 0, tinR, fill, B1)
        // slice schedule for the chunk pushed at the end of the previous chunk: blocks 0..5 accumulate, 6 inverse FFT
        if (pending) {
            if (blk < 6) { tL.accum(blk * per, (blk + 1) * per); tR.accum(blk * per, (blk + 1) * per) }
            else if (blk == 6) { tL.finish(nextL); tR.finish(nextR); pending = false; ready = true }
        }
        fill += B1
        blk++
        if (fill >= B2) {
            // chunk boundary: deliver the finished tail chunk (it is the one two chunks old), then push the new input
            if (ready) {
                System.arraycopy(nextL, 0, toutL, 0, B2); System.arraycopy(nextR, 0, toutR, 0, B2)
                have = true; ready = false
            } else have = false
            tL.push(tinL); tR.push(tinR)
            pending = true
            fill = 0; blk = 0
        }
    }
}
