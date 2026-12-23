package com.nightcafe.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private fun rgba(r: Int, g: Int, b: Int, a: Float) = Color(r / 255f, g / 255f, b / 255f, a.coerceIn(0f, 1f))
private val TAU = (2 * PI).toFloat()

class HS {
    val keys = listOf("rain", "storm", "sea", "forest", "city", "fire", "snow", "dream", "water", "leaves", "fog", "bats", "notes", "shoot", "steam", "lantern", "horror", "drops", "ripple", "wind")
    val v = HashMap<String, Float>().also { m -> keys.forEach { m[it] = 0f } }
    operator fun get(k: String) = v[k] ?: 0f
    var flash = 0f
    var boltAt = -10f
    var nextBolt = 0f
    var bolt: List<Offset>? = null
}

private val R_STORM = Regex("thunder|storm")
private val R_FIRE = Regex("fire|hearth|crackle")
private val R_SNOW = Regex("snow|winter|howling")
private val R_WATER = Regex("stream|river|lake|fountain|bath|drip|brook")
private val R_LEAF = Regex("wind|leaves|autumn")
private val R_FOG = Regex("fog|mist|ghost|ambience|haunted")
private val R_BATS = Regex("bats|^h-")
private val R_STEAM = Regex("cafe|coffee|kettle|tea")
private val R_LANT = Regex("temple|lantern|bowl")
private val R_DROPS = Regex("window|glass|umbrella|drip|cave|roof")
private val R_WIND = Regex("wind|gust|breeze|storm")

fun tagsNow(): Map<String, Float> {
    val t = HashMap<String, Float>()
    if (!Engine.playing) return t
    for (id in Engine.active.keys) {
        val d = Catalog.defMap[id]
        val music = Catalog.songMap.containsKey(id) || Engine.customs.any { it.id == id && it.song }
        val s = d?.section ?: if (music) "Music" else continue
        if (s == "Rain") t["rain"] = 1f
        if (R_STORM.containsMatchIn(id)) t["storm"] = 1f
        if (s == "Ocean") t["sea"] = 1f
        if (s == "Forest" || s == "Night" || s == "Animals") t["forest"] = 1f
        if (s == "City" || s == "Places" || s == "Transport" || s == "Luxury") t["city"] = 1f
        if (s == "Christmas") { t["snow"] = 1f; if (R_FIRE.containsMatchIn(id)) t["fire"] = 1f }
        if (s == "Music" || music) t["dream"] = 1f
        if (s == "Fire") t["fire"] = 1f
        if (R_SNOW.containsMatchIn(id)) t["snow"] = 1f
        if (s == "Tones" || s == "Sacred" || s == "Noise") t["dream"] = 1f
        if (s == "Water" || s == "Ocean" || R_WATER.containsMatchIn(id)) t["water"] = 1f
        if (s == "Forest" || s == "Weather" || R_LEAF.containsMatchIn(id)) t["leaves"] = 1f
        if (s == "Horror" || (s != "Water" && s != "Ocean" && R_FOG.containsMatchIn(id))) t["fog"] = 1f
        if (R_BATS.containsMatchIn(id)) t["bats"] = 1f
        if (music || s == "Luxury") t["notes"] = 1f
        if (s == "Night" || s == "Sacred" || s == "Tones" || music) t["shoot"] = 1f
        if (s == "Cozy" || s == "Places" || R_STEAM.containsMatchIn(id)) t["steam"] = 1f
        if (s == "Luxury" || s == "Sacred" || R_LANT.containsMatchIn(id)) t["lantern"] = 1f
        if (s == "Horror" || id.startsWith("h-")) t["horror"] = 1f
        if (s == "Water" || R_DROPS.containsMatchIn(id)) t["drops"] = 1f
        if (s == "Water" || s == "Rain") t["ripple"] = 1f
        if (s == "Weather" || R_WIND.containsMatchIn(id)) t["wind"] = 1f
        if (id == "vinyl-effect") t["fire"] = 0f
    }
    return t
}

/** Shared animation clock and smoothed weather levels. Hero and the full-screen overlay both read this. */
object Weather {
    val hs = HS()
    var t by mutableStateOf(0f)
    var rt by mutableFloatStateOf(0f)
    var active by mutableStateOf(false)
    private val c0 = System.nanoTime()
    fun nowS() = ((System.nanoTime() - c0) / 1e6).toFloat() / 1000f
    var bolts: List<List<Offset>> = emptyList()
    private val rnd = java.util.Random()
    fun step(tg: Map<String, Float>, dt: Float, now: Float) {
        val k = 1f - Math.pow(0.94, (dt * 24f).toDouble()).toFloat()
        for (key in hs.keys) hs.v[key] = hs[key] + ((tg[key] ?: 0f) - hs[key]) * k
        if (hs["storm"] > .3f && now > hs.nextBolt) {
            hs.flash = 1f; hs.boltAt = now; hs.nextBolt = now + 4 + rnd.nextFloat() * 8
            val trunk = ArrayList<Offset>(); trunk.add(Offset(.15f + rnd.nextFloat() * .7f, -.02f))
            while (trunk.last().y < 1.02f) { val p = trunk.last(); trunk.add(Offset((p.x + (rnd.nextFloat() - .5f) * .09f).coerceIn(.03f, .97f), p.y + .04f + rnd.nextFloat() * .05f)) }
            val all = ArrayList<List<Offset>>(); all.add(trunk)
            for (q in 0 until 3) {
                val st = trunk[2 + rnd.nextInt(trunk.size - 5)]
                val dir = if (rnd.nextBoolean()) 1f else -1f
                val br = ArrayList<Offset>(); br.add(st)
                for (z in 0 until 4 + rnd.nextInt(4)) { val p = br.last(); br.add(Offset(p.x + dir * (.015f + rnd.nextFloat() * .04f), p.y + .03f + rnd.nextFloat() * .04f)) }
                all.add(br)
            }
            bolts = all
        }
        if (hs.flash > .03f) hs.flash *= Math.pow(0.84, (dt * 60f).toDouble()).toFloat()
        val on = hs["rain"] > .015f || hs["storm"] > .02f
        if (on != active) active = on
        t = now
    }
}

private class Pt(val x: Float, val y: Float, val z: Float, val p: Float)
private class Geo(val w: Float, val h: Float) {
    var seed = 11L
    fun rnd(): Float { seed = (seed * 16807L) % 2147483647L; return seed / 2147483647f }
    val hills = ArrayList<Pair<Path, Color>>()
    val farTrees = Path(); val nearTrees = Path(); val pines = Path()
    val bldg = ArrayList<FloatArray>(); val wins = ArrayList<Triple<Float, Float, Color>>()
    val branch = ArrayList<Triple<Offset, Offset, Float>>()
    val owlBody = Path(); val owlEars = Path(); val owlBelly = ArrayList<Offset>(); val owlLines = Path(); val owlBeak = Path(); val owlTail = Path(); val owlFeet = Path(); val owlHead = Path()
    val leafSpots = ArrayList<Triple<Float, Float, Float>>()
    var owlX = 0f; var owlY = 0f; var owlR = 0f
    var mx = 0f; var my = 0f; var mr = 0f
    var u = 0f; var ox = 0f; var by = 0f

    private fun fir(p: Path, x: Float, y: Float, th: Float) {
        val tw = th * .34f
        for (k in 0 until 5) {
            val yy = y - th * (k / 5f) * .85f; val ww = tw * (1 - k / 5.6f)
            p.moveTo(x - ww, yy); p.lineTo(x, yy - th * .5f); p.lineTo(x + ww, yy); p.close()
        }
        p.addRect(androidx.compose.ui.geometry.Rect(x - th * .025f, y, x + th * .025f, y + th * .08f))
    }
    private fun round(p: Path, x: Float, y: Float, th: Float) {
        p.addRect(androidx.compose.ui.geometry.Rect(x - th * .03f, y - th * .35f, x + th * .03f, y + th * .05f))
        val cs = listOf(floatArrayOf(0f, -.55f, .26f), floatArrayOf(-.16f, -.42f, .19f), floatArrayOf(.16f, -.43f, .2f), floatArrayOf(.02f, -.7f, .18f))
        for (c in cs) p.addOval(androidx.compose.ui.geometry.Rect(Offset(x + c[0] * th, y + c[1] * th), c[2] * th))
    }

    init {
        mx = w * .88f; my = h * .4f; mr = h * .17f
        u = mr * .5f; ox = mx - mr * .32f; by = my + mr * .58f
        owlX = ox; owlY = by - u * 1.85f; owlR = u
        // branch pieces (start, end, width)
        branch.add(Triple(Offset(w + 8, by + u * .55f), Offset(ox - mr * 1.55f, by + u * .2f), u * .34f))
        branch.add(Triple(Offset(ox - mr * 1.55f, by + u * .2f), Offset(ox - mr * 2.1f, by - u * .05f), u * .16f))
        branch.add(Triple(Offset(mx + mr * .9f, by + u * .16f), Offset(mx + mr * 1.15f, by - u * .7f), u * .09f))
        branch.add(Triple(Offset(ox - mr * 1.1f, by + u * .17f), Offset(ox - mr * 1.3f, by + u * .8f), u * .09f))
        branch.add(Triple(Offset(ox - mr * 1.55f, by + u * .2f), Offset(ox - mr * 1.7f, by + u * .7f), u * .09f))
        leafSpots.add(Triple(mx + mr * 1.15f, by - u * .7f, 0f)); leafSpots.add(Triple(ox - mr * 1.3f, by + u * .8f, 1.3f)); leafSpots.add(Triple(ox - mr * 1.7f, by + u * .7f, 2.6f))
        leafSpots.add(Triple(ox - mr * 2.1f, by - u * .05f, 3.9f)); leafSpots.add(Triple(mx + mr * .9f, by + u * .16f, 5.2f))
        owlTail.moveTo(ox - u * .2f, by - u * .2f); owlTail.lineTo(ox - u * .14f, by + u * .5f); owlTail.lineTo(ox + u * .14f, by + u * .5f); owlTail.lineTo(ox + u * .2f, by - u * .2f); owlTail.close()
        owlBody.moveTo(ox, by - u * 2.1f)
        owlBody.cubicTo(ox + u * .78f, by - u * 1.9f, ox + u * .68f, by - u * .5f, ox + u * .4f, by - u * .1f)
        owlBody.quadraticBezierTo(ox, by + u * .1f, ox - u * .4f, by - u * .1f)
        owlBody.cubicTo(ox - u * .68f, by - u * .5f, ox - u * .78f, by - u * 1.9f, ox, by - u * 2.1f); owlBody.close()
        owlEars.moveTo(ox - u * .5f, by - u * 1.95f); owlEars.lineTo(ox - u * .46f, by - u * 2.62f); owlEars.lineTo(ox - u * .14f, by - u * 2.2f); owlEars.close()
        owlEars.moveTo(ox + u * .5f, by - u * 1.95f); owlEars.lineTo(ox + u * .46f, by - u * 2.62f); owlEars.lineTo(ox + u * .14f, by - u * 2.2f); owlEars.close()
        owlHead.addOval(androidx.compose.ui.geometry.Rect(ox - u * .62f, by - u * 1.75f - u * .5f, ox + u * .62f, by - u * 1.75f + u * .5f))
        for (s in listOf(-1f, 1f)) {
            owlLines.moveTo(ox + s * u * .45f, by - u * 1.2f); owlLines.quadraticBezierTo(ox + s * u * .6f, by - u * .7f, ox + s * u * .38f, by - u * .25f)
        }
        for (q in 0 until 3) { owlLines.moveTo(ox - u * .2f, by - u * (1.05f - q * .28f)); owlLines.quadraticBezierTo(ox, by - u * (.92f - q * .28f), ox + u * .2f, by - u * (1.05f - q * .28f)) }
        owlBeak.moveTo(ox - u * .07f, by - u * 1.62f); owlBeak.lineTo(ox + u * .07f, by - u * 1.62f); owlBeak.lineTo(ox, by - u * 1.44f); owlBeak.close()
        owlFeet.moveTo(ox - u * .16f, by - u * .1f); owlFeet.lineTo(ox - u * .16f, by + u * .18f); owlFeet.moveTo(ox + u * .16f, by - u * .1f); owlFeet.lineTo(ox + u * .16f, by + u * .18f)

        val cols = listOf(Triple(Color(0xFF16307C), .6f, 1.1f), Triple(Color(0xFF0D2260), .72f, 2f), Triple(Color(0xFF081748), .84f, 3.1f))
        cols.forEachIndexed { i, (col, base, f) ->
            val p = Path(); p.moveTo(0f, h)
            var x = 0f
            while (x <= w) { p.lineTo(x, h * base + sin(x / w * TAU * f + i * 1.7f) * h * .05f + sin(x / w * TAU * f * 2.9f + i) * h * .025f); x += 4f }
            p.lineTo(w, h); p.close(); hills.add(Pair(p, col))
        }
        var x = -6f
        while (x < w) {
            val isFir = rnd() < .8f; val yy = h * .9f + rnd() * h * .03f; val th = h * (.22f + rnd() * .2f)
            if (isFir) fir(farTrees, x, yy, th) else round(farTrees, x, yy, th)
            x += 9 + rnd() * 14
        }
        x = -8f
        while (x < w) {
            val isFir = rnd() < .85f; val yy = h * .95f + rnd() * h * .02f; val th = h * (.28f + rnd() * .26f)
            if (isFir) fir(nearTrees, x, yy, th) else round(nearTrees, x, yy, th)
            x += 12 + rnd() * 18
        }
        x = -10f
        while (x < w) {
            val th = h * (.12f + rnd() * .16f); val tw = th * .4f; val y0 = h * .95f
            for (k in 0 until 4) { val yy = y0 - th * (k / 4f); val ww = tw * (1 - k / 4.6f); pines.moveTo(x - ww, yy); pines.lineTo(x, yy - th * .5f); pines.lineTo(x + ww, yy); pines.close() }
            x += 10 + rnd() * 22
        }
        x = 0f
        while (x < w) {
            val bw = 14 + rnd() * 34; val bh = h * (.1f + rnd() * .3f)
            bldg.add(floatArrayOf(x, h * .95f - bh, bw, bh + h * .06f))
            var wy = h * .95f - bh + 5
            while (wy < h * .92f) {
                var wx = x + 3
                while (wx < x + bw - 3) {
                    if (rnd() < .32f) wins.add(Triple(wx, wy, if (rnd() < .7f) rgba(120, 200, 255, .8f) else rgba(255, 200, 120, .75f)))
                    wx += 7
                }
                wy += 8
            }
            x += bw + 2 + rnd() * 5
        }
    }
}

private val rr = java.util.Random(5)
private fun mk(n: Int, f: (Int) -> Pt) = List(n) { f(it) }
private val stars = mk(46) { Pt(rr.nextFloat(), rr.nextFloat() * .5f, rr.nextFloat() * 1.2f + .3f, rr.nextFloat() * 6.3f) }
private val drops = mk(90) { Pt(rr.nextFloat(), rr.nextFloat(), .5f + rr.nextFloat() * .5f, 0f) }
private val rips = mk(14) { Pt(rr.nextFloat(), .9f + rr.nextFloat() * .08f, 0f, rr.nextFloat()) }
private val flakes = mk(60) { Pt(rr.nextFloat(), rr.nextFloat(), .3f + rr.nextFloat() * .7f, rr.nextFloat() * 6f) }
private val embers = mk(26) { Pt(.3f + rr.nextFloat() * .4f, rr.nextFloat(), .3f + rr.nextFloat() * .7f, rr.nextFloat() * 6f) }
private val flies = mk(14) { Pt(rr.nextFloat(), .55f + rr.nextFloat() * .4f, 0f, rr.nextFloat() * 6f) }
private val leaves = mk(14) { Pt(rr.nextFloat(), rr.nextFloat(), .5f + rr.nextFloat() * .8f, rr.nextFloat() * 6f) }
private val bubs = mk(16) { Pt(rr.nextFloat(), rr.nextFloat(), rr.nextFloat(), rr.nextFloat() * 6f) }
private val notes = mk(7) { Pt(.1f + rr.nextFloat() * .8f, rr.nextFloat(), .7f + rr.nextFloat() * .7f, rr.nextFloat() * 6f) }
private val lants = mk(7) { Pt(rr.nextFloat(), rr.nextFloat(), .4f + rr.nextFloat() * .9f, rr.nextFloat() * 6f) }
private val gdrops = mk(9) { Pt(rr.nextFloat(), rr.nextFloat(), .6f + rr.nextFloat() * .9f, 0f) }
private val heyes = listOf(.06f to .74f, .22f to .8f, .41f to .77f, .6f to .82f, .77f to .76f, .93f to .8f).mapIndexed { k, (x, y) -> Pt(x, y, 0f, k * .17f) }

private class HeroCache {
    var key = ""
    var geo: Geo? = null
    var base: ImageBitmap? = null
    var forest: ImageBitmap? = null
    var city: ImageBitmap? = null
    var f = 1f
}

@Composable
fun Hero(modifier: Modifier = Modifier) {
    val cache = remember { HeroCache() }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) {
            val t = Weather.t
            val k = size.width.toInt().toString() + "x" + size.height.toInt()
            if (cache.key != k && size.width > 8f) {
                val f = if (density > 1.5f) density / 1.5f else 1f
                val w = size.width / f; val h = size.height / f
                val g = Geo(w, h)
                val sz = size
                fun bmp(block: DrawScope.() -> Unit): ImageBitmap {
                    val b = ImageBitmap(sz.width.toInt(), sz.height.toInt())
                    CanvasDrawScope().draw(this, layoutDirection, androidx.compose.ui.graphics.Canvas(b), sz) { scale(f, f, Offset.Zero) { block() } }
                    return b
                }
                cache.base = bmp { baseDraw(g, w, h) }
                cache.forest = bmp { drawPath(g.pines, Color(0xFF030819)); drawRect(Color(0xFF030819), Offset(0f, h * .93f), Size(w, h * .07f)) }
                cache.city = bmp {
                    for (b in g.bldg) drawRect(Color(0xFF050B25), Offset(b[0], b[1]), Size(b[2], b[3]))
                    for ((x, y, c) in g.wins) drawRect(c, Offset(x, y), Size(2.5f, 3.5f))
                }
                cache.geo = g; cache.f = f; cache.key = k
            }
            val g = cache.geo
            if (g != null) {
                val f = cache.f
                scale(f, f, Offset.Zero) { sceneDraw(g, Weather.hs, t, size.width / f, size.height / f, Engine.playing, cache) }
            }
        }
    }
}

/** Weather that lives behind the content: rain, snow and fire glow. Cards draw over it so it feels part of the screen. */
@Composable
fun WeatherBack() {
    val anim = Engine.anim
    val tags by remember { derivedStateOf { tagsNow() } }
    var wake by remember { mutableIntStateOf(0) }
    val lo = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lo) {
        val ob = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) wake++ }
        lo.lifecycle.addObserver(ob)
        onDispose { lo.lifecycle.removeObserver(ob) }
    }
    LaunchedEffect(anim, wake) {
        if (!anim) { Weather.t = 0f; return@LaunchedEffect }
        var last = Weather.nowS()
        var lastDraw = 0L
        while (true) {
            withFrameNanos { n ->
                // nothing heavy is drawn while a finger is down or a list is moving
                if (!UI.touching && !UI.scrolling() && n - lastDraw >= 55_000_000L) {
                    val now = Weather.nowS()
                    val dt = (now - last).coerceIn(0f, .25f)
                    last = now; lastDraw = n
                    Weather.step(tags, dt, now)
                }
            }
        }
    }
    val fastOn = (tags["rain"] ?: 0f) > 0f || (tags["storm"] ?: 0f) > 0f
    val fastNow by rememberUpdatedState(fastOn)
    LaunchedEffect(anim, wake, Engine.animHigh) {
        if (!anim || !Engine.animHigh) return@LaunchedEffect
        while (true) {
            if (fastNow || Weather.active) withFrameNanos { Weather.rt = Weather.nowS() }
            else { Weather.rt = Weather.nowS(); kotlinx.coroutines.delay(150) }
        }
    }
    if (!anim || !Engine.animHigh) return
    val d = LocalDensity.current.density
    val flake = remember { flakeBitmap() }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val t = Weather.t
        val S = Weather.hs
        val W = size.width; val H = size.height
        val sn = S["snow"]
        if (sn > .02f) {
            // soft glowing flakes (v10 look) with a very gentle twinkle
            for (i in 0 until 90) {
                val f = snowSeed[i % snowSeed.size]
                val layer = 1f + (i % 3)
                val sp = .018f * layer
                val x = (((f.x + sin(t * .25f * layer + f.p) * .02f + (i * .0137f)) % 1f) + 1f) % 1f * W + sin(t * .7f + f.p) * 16 * d
                val y = ((f.y * 1.3f + i * .011f + t * sp * 3f) % 1f) * (H + 20 * d) - 10 * d
                val r = (.8f + layer * .9f + f.z * .9f) * d
                val tw = .9f + .1f * sin(t * (1.5f + (i % 4) * .4f) + f.p * 3f)
                val a = (.55f + layer * .12f) * sn * tw
                val q = r * 5.2f
                drawImage(flake, dstOffset = androidx.compose.ui.unit.IntOffset((x - q / 2).toInt(), (y - q / 2).toInt()), dstSize = androidx.compose.ui.unit.IntSize(q.toInt().coerceAtLeast(2), q.toInt().coerceAtLeast(2)), alpha = a.coerceIn(0f, 1f))
            }
        }
        val fire = S["fire"]
        if (fire > .02f) {
            val fl = .85f + .15f * sin(t * 2f)
            drawRect(Brush.radialGradient(listOf(rgba(255, 140, 50, .38f * fire * fl), rgba(255, 90, 40, .12f * fire * fl), Color.Transparent), Offset(W / 2, H * 1.04f), H * .5f), Offset(0f, H * .58f), Size(W, H * .42f))
        }
    }
    RainLayer()
}

/** Lightning flash and bolt above everything. Never blocks touches. */
@Composable
fun WeatherFront() {
    if (!Engine.animHigh) return
    BoltLayer()
}

/** One soft white flake rendered once; every snowflake is this image scaled. */
private fun flakeBitmap(): ImageBitmap {
    val n = 64
    val bmp = ImageBitmap(n, n)
    val cv = androidx.compose.ui.graphics.Canvas(bmp)
    val p = Paint().apply {
        shader = androidx.compose.ui.graphics.RadialGradientShader(Offset(n / 2f, n / 2f), n / 2f, listOf(rgba(244, 249, 255, 1f), rgba(214, 232, 255, .35f), rgba(214, 232, 255, 0f)), listOf(0f, .385f, 1f))
        isAntiAlias = true
    }
    cv.drawCircle(Offset(n / 2f, n / 2f), n / 2f, p)
    return bmp
}

private fun tileBitmap(seg: FloatArray, tw: Float, th: Float, d: Float, c: Color, sw: Float, glow: Color? = null): ImageBitmap {
    val bmp = ImageBitmap(maxOf(1, (tw * d).toInt()), maxOf(1, (th * d).toInt()))
    val cv = androidx.compose.ui.graphics.Canvas(bmp)
    val paint = Paint().apply { color = c; style = PaintingStyle.Stroke; strokeWidth = sw * d; strokeCap = StrokeCap.Round; isAntiAlias = true }
    var k = 0
    if (glow != null) {
        val gp = Paint().apply { color = glow; style = PaintingStyle.Stroke; strokeWidth = sw * d * 3.2f; strokeCap = StrokeCap.Round; isAntiAlias = true }
        while (k < seg.size) { cv.drawLine(Offset(seg[k] * d, seg[k + 1] * d), Offset((seg[k] + seg[k + 2]) * d, (seg[k + 1] + seg[k + 3]) * d), gp); k += 4 }
        k = 0
    }
    while (k < seg.size) { cv.drawLine(Offset(seg[k] * d, seg[k + 1] * d), Offset((seg[k] + seg[k + 2]) * d, (seg[k + 1] + seg[k + 3]) * d), paint); k += 4 }
    return bmp
}

/** Same tiled rain as the web version (two SVG tile layers falling at different speeds), drawn by the GPU every frame. */
@Composable
private fun RainLayer() {
    val d = LocalDensity.current.density
    val t1 = remember(d) { tileBitmap(RAIN1, 180f, 240f, d, rgba(169, 208, 255, .78f), 1.35f) }
    val t2 = remember(d) { tileBitmap(RAIN2, 260f, 300f, d, rgba(144, 189, 245, .55f), 1.05f) }
    val b1 = remember(t1) { ShaderBrush(ImageShader(t1, TileMode.Repeated, TileMode.Repeated)) }
    val b2 = remember(t2) { ShaderBrush(ImageShader(t2, TileMode.Repeated, TileMode.Repeated)) }
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val r = Weather.hs["rain"]
        val t = Weather.rt
        if (r <= .02f) return@Canvas
        val W = size.width; val H = size.height
        fun layer(b: ShaderBrush, img: ImageBitmap, cycle: Float, dx: Float, a: Float) {
            val ph = cycle - Math.floor(cycle.toDouble()).toFloat()
            val bw = img.width.toFloat(); val bh = img.height.toFloat()
            translate(dx * d * ph, bh * ph) {
                drawRect(b, Offset(-bw, -bh), Size(W + bw * 2, H + bh * 2), alpha = a)
            }
        }
        // a touch of life: the two layers breathe slowly out of step, like gusts
        val g1 = 1f + .14f * sin(t * 1.3f)
        val g2 = 1f + .18f * sin(t * 0.9f + 1.7f)
        layer(b2, t2, t / 1.1f, -20f, .38f * r * g2)
        layer(b1, t1, t / .75f, -30f, .52f * r * g1)
    }
}

/** Full-screen flash (web keyframes) plus a thin jagged bolt that runs from the top of the screen. */
@Composable
private fun BoltLayer() {
    val d = LocalDensity.current.density
    Canvas(Modifier.fillMaxSize().graphicsLayer()) {
        val S = Weather.hs
        val t = Weather.rt
        val e = (t - S.boltAt) / .7f
        if (e !in 0f..1f) return@Canvas
        val W = size.width; val H = size.height
        val al = when {
            e < .08f -> e / .08f * .5f
            e < .18f -> .5f + (e - .08f) / .10f * (.08f - .5f)
            e < .30f -> .08f + (e - .18f) / .12f * (.4f - .08f)
            else -> .4f * (1f - (e - .30f) / .70f)
        }
        drawRect(rgba(198, 216, 255, al * 1.15f), size = Size(W, H))
        val ba = (if (e < .12f) 1f else if (e < .2f) .3f else if (e < .34f) .9f else (1f - (e - .34f) / .3f)).coerceIn(0f, 1f)
        if (ba <= 0f) return@Canvas
        for ((bi, seg) in Weather.bolts.withIndex()) {
            val p = Path(); seg.forEachIndexed { i, o -> if (i == 0) p.moveTo(o.x * W, o.y * H) else p.lineTo(o.x * W, o.y * H) }
            val w0 = if (bi == 0) 1f else .6f
            drawPath(p, rgba(190, 215, 255, .22f * ba), style = Stroke(7f * d * w0, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            drawPath(p, rgba(248, 252, 255, ba), style = Stroke(2.4f * d * w0, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        }
    }
}

private val RAIN1 = floatArrayOf(20f, 10f, -5f, 22f, 78f, 60f, -5f, 26f, 140f, 20f, -5f, 22f, 50f, 130f, -5f, 24f, 112f, 150f, -5f, 28f, 165f, 105f, -5f, 22f, 30f, 200f, -5f, 22f, 95f, 215f, -5f, 20f)
private val RAIN2 = floatArrayOf(40f, 20f, -4f, 16f, 150f, 70f, -4f, 18f, 220f, 30f, -4f, 16f, 90f, 150f, -4f, 18f, 200f, 190f, -4f, 16f, 30f, 250f, -4f, 16f, 130f, 260f, -4f, 18f)

private fun DrawScope.tiles(seg: FloatArray, tw: Float, th: Float, cycle: Float, dx: Float, dy: Float, d: Float, W: Float, H: Float, c: Color, sw: Float) {
    val ph = cycle - Math.floor(cycle.toDouble()).toFloat()
    val ox = dx * ph; val oy = dy * ph - th
    val p = Path()
    val cols = (W / (tw * d)).toInt() + 3
    val rows = (H / (th * d)).toInt() + 3
    for (i in -1 until cols) for (j in 0 until rows) {
        val bx = (i * tw + ox) * d; val by = (j * th + oy) * d
        var k = 0
        while (k < seg.size) { p.moveTo(bx + seg[k] * d, by + seg[k + 1] * d); p.lineTo(bx + (seg[k] + seg[k + 2]) * d, by + (seg[k + 1] + seg[k + 3]) * d); k += 4 }
    }
    drawPath(p, c, style = Stroke(sw * d, cap = StrokeCap.Round))
}

private val snowSeed = List(70) { Pt(rr.nextFloat(), rr.nextFloat(), rr.nextFloat(), rr.nextFloat() * 6f) }

private fun DrawScope.ell(cx: Float, cy: Float, rx: Float, ry: Float, c: Color) {
    if (rx <= 0f || ry <= 0f) return
    drawOval(c, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))
}

private fun DrawScope.baseDraw(G: Geo, W: Float, H: Float) {
    // background
    drawRect(Brush.verticalGradient(listOf(Color(0xFF050A26), Color(0xFF0B1A52), Color(0xFF14307A)), 0f, H), size = Size(W, H))
    drawCircle(Brush.radialGradient(listOf(rgba(150, 190, 255, .35f), rgba(150, 190, 255, 0f)), Offset(G.mx, G.my), G.mr * 5), G.mr * 5, Offset(G.mx, G.my))
    drawCircle(rgba(232, 242, 255, .95f), G.mr, Offset(G.mx, G.my))
    for (c in listOf(floatArrayOf(-.3f, -.2f, .22f), floatArrayOf(.25f, .15f, .16f), floatArrayOf(.05f, .45f, .12f))) drawCircle(rgba(170, 195, 235, .35f), c[2] * G.mr, Offset(G.mx + c[0] * G.mr, G.my + c[1] * G.mr))
    // owl branch and body
    val dark = Color(0xFF02061A)
    for ((a, b, wd) in G.branch) drawLine(dark, a, b, wd, StrokeCap.Round)
    for ((lx, ly, ang) in G.leafSpots) rotate(ang * 57.2958f, Offset(lx, ly)) { ell(lx + G.u * .18f, ly, G.u * .22f, G.u * .09f, dark) }
    drawPath(G.owlTail, dark); drawPath(G.owlBody, dark); drawPath(G.owlEars, dark); drawPath(G.owlHead, dark)
    for (s in listOf(-1f, 1f)) ell(G.ox + s * G.u * .27f, G.by - G.u * 1.8f, G.u * .3f, G.u * .32f, Color(0xE60B1C58))
    drawPath(G.owlLines, Color(0xFF0D2370), style = Stroke(max(.6f, G.u * .05f), cap = StrokeCap.Round))
    drawPath(G.owlBeak, Color(0xFFE9A44A))
    drawPath(G.owlFeet, dark, style = Stroke(G.u * .09f, cap = StrokeCap.Round))
    for ((p, c) in G.hills) drawPath(p, c)
    drawPath(G.farTrees, rgba(10, 29, 92, .55f)); drawPath(G.nearTrees, rgba(6, 17, 58, .8f))
}

private fun DrawScope.sceneDraw(G: Geo, S: HS, t: Float, W: Float, H: Float, playing: Boolean, C: HeroCache) {
    val inv = 1f / C.f
    C.base?.let { b -> scale(inv, inv, Offset.Zero) { drawImage(b) } }
    // owl eyes
    run {
        val bl = if ((t % 7.3f) > 7.1f) .12f else 1f; val look = sin(t * .3f) * G.owlR * .07f; val er = G.owlR * .2f
        for (s in listOf(-1f, 1f)) {
            val cx = G.owlX + s * G.owlR * .27f + look
            drawCircle(Brush.radialGradient(listOf(rgba(255, 179, 32, .55f), rgba(255, 179, 32, 0f)), Offset(cx, G.owlY), er * 2.6f), er * 2.6f, Offset(cx, G.owlY))
            ell(cx, G.owlY, er, er * bl, Color(0xFFFFC94D))
        }
        for (s in listOf(-1f, 1f)) ell(G.owlX + s * G.owlR * .27f + look * 2, G.owlY, er * .32f, er * .8f * bl, Color(0xFF04081A))
    }
    val dk = max(S["storm"] * .55f, S["rain"] * .3f)
    if (dk > .01f) drawRect(rgba(4, 8, 24, dk), size = Size(W, H))
    val sk = 1f - S["storm"] * .85f - S["rain"] * .55f
    if (sk > .05f) for (s in stars) drawRect(rgba(215, 232, 255, (.2f + .5f * (.5f + .5f * sin(t * s.z + s.p))) * sk), Offset(s.x * W, s.y * H), Size(s.z * 1.6f, s.z * 1.6f))
    if (S["dream"] > .02f) for (k in 0 until 2) {
        val p = Path(); p.moveTo(0f, H * .6f)
        var x = 0f
        while (x <= W) { p.lineTo(x, H * (.3f + k * .08f) + sin(x * .01f + t * (.3f + k * .12f) + k) * H * .07f); x += 40f }
        p.lineTo(W, H * .6f); p.close()
        val c = hsl(190f + k * 50f, .9f, .6f, ((.1f) * S["dream"]).coerceIn(0f, 1f))
        drawPath(p, Brush.verticalGradient(listOf(Color.Transparent, c, Color.Transparent), H * .1f, H * .6f), blendMode = BlendMode.Plus)
    }
    if (S["sea"] > .02f) {
        val top = H * .78f
        drawRect(Brush.verticalGradient(listOf(Color(0xFF1346A8), Color(0xFF06113A)).map { it.copy(alpha = S["sea"]) }, top, H), Offset(0f, top), Size(W, H - top))
        for (k in 0 until 3) {
            val p = Path(); var x = 0f; var first = true
            while (x <= W) { val y = top + (k + .5f) * (H - top) / 3 + sin(x * .02f + t * (.9f + k * .3f) + k) * (2 + k); if (first) { p.moveTo(x, y); first = false } else p.lineTo(x, y); x += 16f }
            drawPath(p, rgba(150, 205, 255, .5f * S["sea"]), style = Stroke(1.5f))
        }
    }
    if (S["forest"] > .02f) C.forest?.let { b -> scale(inv, inv, Offset.Zero) { drawImage(b, alpha = S["forest"]) } }
    if (S["city"] > .02f) {
        C.city?.let { b -> scale(inv, inv, Offset.Zero) { drawImage(b, alpha = S["city"]) } }
    }
    if (S["fire"] > .02f) {
        val fl = .75f + .25f * sin(t * 9f) * sin(t * 5.3f)
        drawRect(Brush.radialGradient(listOf(rgba(255, 150, 60, .35f * S["fire"] * fl), rgba(255, 90, 40, 0f)), Offset(W / 2, H), H * .8f), size = Size(W, H))
        for (e in embers) {
            val y = (1 - ((e.y + t * .14f * e.z) % 1f)) * H; val x = e.x * W + sin(t * 1.3f + e.p) * 18
            drawRect(rgba(255, (150 + e.z * 70).toInt(), 70, .9f * S["fire"] * y / H), Offset(x, y), Size(e.z * 3, e.z * 3))
        }
    }
    if (S["forest"] > .05f) for (f in flies) {
        val x = f.x * W + sin(t * .4f + f.p) * 30 + sin(t * 1.1f + f.p * 2) * 6; val y = f.y * H + cos(t * .55f + f.p) * 14
        val pl = (.25f + .75f * max(0f, sin(t * 1.5f + f.p))) * S["forest"]
        drawCircle(Brush.radialGradient(listOf(rgba(255, 236, 130, .55f * pl), rgba(214, 255, 120, .18f * pl), rgba(214, 255, 120, 0f)), Offset(x, y), 11f), 11f, Offset(x, y))
        drawCircle(rgba(255, 250, 200, pl), 1.7f, Offset(x, y))
    }
    val puff = { cx: Float, cy: Float, pw: Float, ph: Float, a: Float ->
        drawOval(Brush.radialGradient(listOf(rgba(30, 44, 98, .95f * a), rgba(30, 44, 98, 0f)), Offset(cx + pw / 2, cy + ph / 2), pw / 2), Offset(cx, cy), Size(pw, ph))
    }
    if (S["fog"] > .02f) for (k in 0 until 3) { val cx = (((t * .012f * (1 + k * .5f) + k * .37f) % 1.5f) - .25f) * W; puff(cx - W * .3f, H * (.62f + k * .08f), W * .6f, H * .3f, S["fog"] * .5f) }
    if (S["leaves"] > .02f) for (f in leaves) {
        val x = ((((f.x - t * .025f * f.z) % 1f) + 1f) % 1f) * W + sin(t * 1.3f + f.p) * 14; val y = ((f.y + t * .05f * f.z) % 1f) * H
        rotate((t * 1.6f + f.p) * 57.2958f, Offset(x, y)) { ell(x, y, 3.2f * f.z, 1.5f * f.z, rgba(210, 150, 70, .65f * S["leaves"])) }
    }
    if (S["water"] > .02f) {
        val wa = S["water"]
        // soft caustic light ribbons rising from the lower hero
        for (k in 0 until 4) {
            val p = Path(); p.moveTo(0f, H)
            var x = 0f
            while (x <= W) { p.lineTo(x, H * (.62f + k * .08f) + sin(x * .014f + t * (.5f + k * .17f) + k * 1.3f) * H * .035f + sin(x * .037f - t * .8f + k) * H * .012f); x += 14f }
            p.lineTo(W, H); p.close()
            drawPath(p, Brush.verticalGradient(listOf(rgba(90, 190, 255, .0f), rgba(90, 190, 255, .10f * wa), rgba(20, 70, 170, .18f * wa)), H * .6f, H))
        }
        // glints on the surface
        for (i in 0 until 26) {
            val gx = ((i * .382f + sin(t * .2f + i) * .015f) % 1f) * W
            val gy = H * (.66f + ((i * .271f) % 1f) * .3f)
            val tw = max(0f, sin(t * (1.1f + (i % 5) * .3f) + i * 2.1f))
            val gr = (1.2f + (i % 3)) * tw
            if (gr > .2f) {
                drawCircle(rgba(200, 240, 255, .55f * tw * wa), gr, Offset(gx, gy))
                drawLine(rgba(220, 245, 255, .3f * tw * wa), Offset(gx - gr * 3.2f, gy), Offset(gx + gr * 3.2f, gy), .8f)
            }
        }
    }
    if (S["water"] > .02f) for (b in bubs) {
        val y = H - ((b.y + t * .07f * b.z) % 1f) * H * .6f; val x = b.x * W + sin(t * 1.5f + b.p) * 7; val r = 1.6f + b.z * 2.8f
        val a = S["water"] * sin(((H - y) / (H * .6f)).coerceIn(0f, 1f) * PI.toFloat())
        drawCircle(Brush.radialGradient(listOf(rgba(200, 240, 255, .05f * a), rgba(150, 215, 255, .25f * a)), Offset(x, y), r), r, Offset(x, y))
        drawCircle(rgba(190, 235, 255, .7f * a), r, Offset(x, y), style = Stroke(.9f))
        drawCircle(rgba(255, 255, 255, .85f * a), r * .22f, Offset(x - r * .35f, y - r * .35f))
    }
    if (S["bats"] > .02f) for (k in 0 until 3) {
        val ph = (t * .05f * (1 + k * .3f) + k * .33f) % 1f; val x = (1 - ph) * (W + 60) - 30; val y = H * (.22f + k * .1f) + sin(t * 2.2f + k * 2) * H * .06f
        val fl = sin(t * 14f + k) * .6f; val s = 6 + k * 1.5f
        val p = Path(); p.moveTo(x, y); p.quadraticBezierTo(x - s * .6f, y - s * (.7f + fl), x - s * 1.5f, y + s * .1f); p.quadraticBezierTo(x - s * .8f, y + s * .1f, x, y + s * .35f)
        p.quadraticBezierTo(x + s * .8f, y + s * .1f, x + s * 1.5f, y + s * .1f); p.quadraticBezierTo(x + s * .6f, y - s * (.7f + fl), x, y); p.close()
        drawPath(p, rgba(2, 5, 16, .9f * S["bats"]))
    }
    if (S["notes"] > .02f && playing) for (n in notes) {
        val ph = (t * .05f * n.z + n.y) % 1f; val x = n.x * W + sin(t * .9f + n.p) * 12; val y = H * .85f - ph * H * .7f; val al = sin(ph * PI.toFloat())
        val c = rgba(190, 225, 255, .75f * S["notes"] * al)
        ell(x, y, 2.6f * n.z, 1.9f * n.z, c); drawRect(c, Offset(x + 2 * n.z, y - 8 * n.z), Size(1f, 8 * n.z))
    }
    if (S["shoot"] > .02f) {
        val ph = (t * .07f) % 1f
        if (ph < .12f) { val q = ph / .12f; val x = W * (.1f + .35f * q); val y = H * (.05f + .3f * q); drawLine(rgba(235, 245, 255, (1 - q) * .9f * S["shoot"]), Offset(x, y), Offset(x - W * .08f, y - H * .1f), 1.6f) }
    }
    if (S["steam"] > .02f) for (k in 0 until 4) {
        val bx = W * (.38f + k * .07f); val ph = (t * .3f + k * .27f) % 1f
        val p = Path()
        for (q in 0..8) { val yy = H * .9f - q * H * .055f - ph * H * .05f; val xx = bx + sin(q * .8f + t * 1.4f + k) * 5; if (q == 0) p.moveTo(xx, yy) else p.lineTo(xx, yy) }
        drawPath(p, rgba(230, 238, 255, .28f * S["steam"]), style = Stroke(2f, cap = StrokeCap.Round))
    }
    if (S["lantern"] > .02f) for (l in lants) {
        val ph = (t * .012f * l.z + l.y) % 1f; val x = l.x * W + sin(t * .4f + l.p) * 10; val y = H * 1.05f - ph * H * 1.2f; val s = 3 + l.z * 3
        drawCircle(Brush.radialGradient(listOf(rgba(255, 200, 110, .6f * S["lantern"]), rgba(255, 200, 110, 0f)), Offset(x, y), s * 3), s * 3, Offset(x, y))
        drawRect(rgba(255, 170, 70, .9f * S["lantern"]), Offset(x - s * .5f, y - s * .7f), Size(s, s * 1.4f))
    }
    if (S["wind"] > .02f) for (k in 0 until 7) {
        val sp = .05f + k * .012f; val x = (((t * sp + k * .31f) % 1.4f) - .2f) * W; val y = H * (.14f + k * .1f) + sin(t + k) * 5; val L = 36 + k * 9f
        val p = Path(); p.moveTo(x, y); p.cubicTo(x + L * .3f, y - 5, x + L * .6f, y + 5, x + L, y - 2)
        drawPath(p, rgba(200, 225, 255, .22f * S["wind"]), style = Stroke(1.2f, cap = StrokeCap.Round))
    }
    if (S["ripple"] > .02f) for (k in 0 until 4) {
        val ph = (t * .35f + k * .25f) % 1f; val cx = W * (.18f + k * .22f + sin(k * 3f) * .05f); val r = ph * 34
        val cy = H * (.9f + (k % 2) * .04f)
        drawOval(rgba(170, 225, 255, (1 - ph) * .5f * S["ripple"]), Offset(cx - r, cy - r * .28f), Size(r * 2, r * .56f), style = Stroke(1f))
    }
    if (S["drops"] > .02f) for (d in gdrops) {
        val ph = (t * .09f * d.z + d.y) % 1f; val x = d.x * W; val y = ph * H * .95f
        drawLine(rgba(190, 230, 255, .18f * S["drops"]), Offset(x, y - 18 * d.z), Offset(x, y), 1.2f)
        ell(x, y, 1.6f * d.z, 2.4f * d.z, rgba(210, 238, 255, .55f * S["drops"]))
    }
    if (S["horror"] > .02f) {
        val hz = S["horror"]
        drawCircle(rgba(230, 10, 10, hz), G.mr * 1.03f, Offset(G.mx, G.my), blendMode = BlendMode.Multiply)
        drawRect(Brush.radialGradient(listOf(rgba(255, 30, 20, .55f * hz), rgba(170, 10, 20, .2f * hz), rgba(120, 0, 0, 0f)), Offset(G.mx, G.my), G.mr * 2.6f), size = Size(W, H))
        heyes.forEachIndexed { k, e ->
            val ph = (t * .25f + e.p) % 1f
            if (ph < .7f) {
                val a = sin(ph / .7f * PI.toFloat()) * hz; val bl = if (sin(t * 3f + k * 9) > .96f) .2f else 1f
                for (dx in listOf(-3f, 3f)) {
                    drawCircle(Brush.radialGradient(listOf(rgba(255, 40, 30, a * .5f), rgba(255, 40, 30, 0f)), Offset(e.x * W + dx, e.y * H), 6f), 6f, Offset(e.x * W + dx, e.y * H))
                    ell(e.x * W + dx, e.y * H, 1.6f, 1.1f * bl, rgba(255, 40, 30, a))
                }
            }
        }
        for (k in 0 until 3) {
            val ph = (t * .04f + k * .33f) % 1f; val x = W * (.15f + k * .3f) + sin(t * .7f + k * 2) * 18; val y = H * (.85f - ph * .65f)
            val c = rgba(210, 225, 255, sin(ph * PI.toFloat()) * .16f * hz)
            ell(x, y, 9f, 16f, c); ell(x - 4, y - 14, 6f, 6f, c)
        }
    }
    val cl = max(S["rain"], S["storm"])
    if (cl > .02f) for (k in 0 until 5) { val cx = (((k * .24f + t * .01f * (1 + k * .2f)) % 1.3f) - .15f) * W; puff(cx - W * .2f, H * (.02f + (k % 3) * .05f), W * .4f, H * .3f, cl * .9f) }
    if (S["rain"] > .02f) {
        val wd = S["rain"]
        for (r in rips) { val ph = (t * 1.3f + r.p) % 1f; val rx = ph * 11; drawOval(rgba(200, 225, 255, .5f * wd), Offset(r.x * W - rx - .1f, r.y * H - rx * .3f - .1f), Size((rx + .1f) * 2, (rx * .3f + .1f) * 2), style = Stroke(1f)) }
    }
}
