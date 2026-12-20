package com.nightcafe.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class Scene(val rain: Boolean, val storm: Boolean, val snow: Boolean, val fire: Boolean, val horror: Boolean, val forest: Boolean, val ocean: Boolean, val wind: Boolean, val night: Boolean)

fun sceneOf(ids: Collection<String>): Scene {
    var rain = false; var storm = false; var snow = false; var fire = false; var horror = false; var forest = false; var ocean = false; var wind = false; var night = false
    for (id in ids) {
        val d = Catalog.defMap[id]
        val sec = d?.section ?: ""
        if (sec == "Rain" || id.contains("rain")) rain = true
        if (id.contains("thunder") || id.contains("storm") || id.contains("lightning")) storm = true
        if (id.contains("snow") || id.contains("blizzard") || sec == "Christmas" || Catalog.songMap[id]?.sub == "Christmas") snow = true
        if (sec == "Fire") fire = true
        if (sec == "Horror") horror = true
        if (sec == "Forest" || sec == "Animals") forest = true
        if (sec == "Ocean" || sec == "Water") ocean = true
        if (sec == "Weather" || id.contains("wind")) wind = true
        if (sec == "Night") night = true
    }
    return Scene(rain, storm, snow, fire, horror, forest, ocean, wind, night)
}

private val rnd = Random(7)
private class P(val x: Float, val y: Float, val s: Float, val v: Float)
private val stars = List(70) { P(rnd.nextFloat(), rnd.nextFloat() * 0.7f, 0.6f + rnd.nextFloat() * 1.6f, rnd.nextFloat() * 6.28f) }
private val drops = List(90) { P(rnd.nextFloat(), rnd.nextFloat(), 0.5f + rnd.nextFloat(), 0.6f + rnd.nextFloat() * 0.8f) }
private val flakes = List(60) { P(rnd.nextFloat(), rnd.nextFloat(), 1f + rnd.nextFloat() * 2.2f, 0.2f + rnd.nextFloat() * 0.5f) }
private val flies = List(16) { P(0.05f + rnd.nextFloat() * 0.9f, 0.45f + rnd.nextFloat() * 0.4f, 1.2f + rnd.nextFloat(), rnd.nextFloat() * 6.28f) }
private val trees = List(26) { P(rnd.nextFloat(), 0.55f + rnd.nextFloat() * 0.35f, 0.5f + rnd.nextFloat() * 0.7f, rnd.nextFloat()) }
private val eyes = List(6) { P(0.08f + rnd.nextFloat() * 0.84f, 0.5f + rnd.nextFloat() * 0.25f, 0.8f + rnd.nextFloat() * 0.6f, rnd.nextFloat() * 8f) }

@Composable
fun Hero(modifier: Modifier = Modifier) {
    var t by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val t0 = withFrameNanos { it }
        while (true) { withFrameNanos { t = (it - t0) / 1e9f } }
    }
    val sc = sceneOf(Engine.active.keys.toList())
    val playing = Engine.playing
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) { draw(t, sc, playing) }
    }
}

private fun DrawScope.draw(t: Float, sc: Scene, playing: Boolean) {
    val w = size.width; val h = size.height
    val top = if (sc.horror) Color(0xFF1A0508) else Color(0xFF050A1F)
    val bot = if (sc.horror) Color(0xFF3A0D14) else Color(0xFF14285E)
    drawRect(Brush.verticalGradient(listOf(top, bot)), size = size)
    // stars
    for (s in stars) {
        val a = (0.45f + 0.55f * sin(t * 1.4f + s.v)).coerceIn(0f, 1f)
        drawCircle(Color.White.copy(alpha = a * 0.85f), s.s, Offset(s.x * w, s.y * h))
    }
    // shooting star
    val ph = (t % 11f)
    if (ph < 1.1f && !sc.horror) {
        val k = ph / 1.1f
        val sx = w * (0.15f + 0.4f * k); val sy = h * (0.05f + 0.25f * k)
        drawLine(Brush.linearGradient(listOf(Color.White, Color.Transparent), Offset(sx, sy), Offset(sx - 40f, sy - 18f)), Offset(sx, sy), Offset(sx - 46f, sy - 20f), 2.2f)
    }
    // moon
    val mc = Offset(w * 0.78f, h * 0.24f); val mr = h * 0.13f
    val moonCol = if (sc.horror) Color(0xFFC1121F) else Color(0xFFFFF3C4)
    drawCircle(Brush.radialGradient(listOf(moonCol.copy(alpha = 0.45f), Color.Transparent), mc, mr * 3.2f), mr * 3.2f, mc)
    drawCircle(moonCol, mr, mc)
    if (sc.horror) drawCircle(Color(0xFF7A0A12).copy(alpha = 0.55f), mr * 0.28f, mc + Offset(-mr * 0.3f, -mr * 0.2f))
    else { drawCircle(Color(0xFFE3D59A).copy(alpha = 0.6f), mr * 0.2f, mc + Offset(-mr * 0.3f, -mr * 0.15f)); drawCircle(Color(0xFFE3D59A).copy(alpha = 0.5f), mr * 0.13f, mc + Offset(mr * 0.28f, mr * 0.3f)) }
    // clouds / fog
    val cl = Color.White.copy(alpha = if (sc.horror) 0.07f else 0.06f)
    for (i in 0 until 3) {
        val cx = ((t * (6f + i * 3f) + i * w * 0.4f) % (w * 1.4f)) - w * 0.2f
        drawOval(cl, Offset(cx, h * (0.18f + i * 0.12f)), Size(w * 0.35f, h * 0.07f))
    }
    // far trees
    for (tr in trees) {
        if (tr.s > 0.9f) continue
        tree(tr.x * w, h * (0.78f), tr.s * h * 0.38f, Color(0xFF0A1633).copy(alpha = 0.9f), sc, t, tr.v)
    }
    // near trees
    val extra = if (sc.forest) 1f else 0.82f
    for (tr in trees) {
        if (tr.s <= 0.9f) continue
        tree(tr.x * w, h * (0.97f), tr.s * h * 0.62f * extra, Color(0xFF060D22), sc, t, tr.v)
    }
    // ground
    drawRect(Color(0xFF040918), Offset(0f, h * 0.93f), Size(w, h * 0.07f))
    // owl branch
    val bx = w * 0.26f; val by = h * 0.62f
    drawLine(Color(0xFF2A1A12), Offset(bx - w * 0.2f, by + 6f), Offset(bx + w * 0.16f, by - 2f), 9f)
    owl(Offset(bx, by - 2f), h * 0.25f, t, sc)
    // fire glow
    if (sc.fire) {
        val f = 0.55f + 0.2f * sin(t * 9f) + 0.1f * sin(t * 17f)
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFFFF7A1A).copy(alpha = 0.35f * f)), h * 0.4f, h), size = size)
        for (i in 0 until 5) {
            val fx = w * (0.4f + i * 0.04f); val fh = h * (0.12f + 0.05f * sin(t * 8f + i * 1.7f))
            val p = Path().apply { moveTo(fx - 8f, h * 0.95f); quadraticBezierTo(fx, h * 0.95f - fh * 1.6f, fx + 8f, h * 0.95f); close() }
            drawPath(p, Color(0xFFFFB347).copy(alpha = 0.85f))
        }
    }
    // rain
    if (sc.rain) for (d in drops) {
        val y = ((t * d.v * 0.9f + d.y) % 1f) * h; val x = (d.x * w + y * 0.12f) % w
        drawLine(Color(0xFFBFD8FF).copy(alpha = 0.5f), Offset(x, y), Offset(x - 3f, y + 14f * d.s), 1.3f)
    }
    // snow
    if (sc.snow) for (f in flakes) {
        val y = ((t * f.v * 0.18f + f.y) % 1f) * h; val x = (f.x * w + sin(t * 0.8f + f.s * 3f) * 14f) % w
        drawCircle(Color.White.copy(alpha = 0.85f), f.s, Offset(x, y))
    }
    // wind streaks
    if (sc.wind) for (i in 0 until 6) {
        val y = h * (0.3f + i * 0.09f); val x = ((t * (70f + i * 14f) + i * 90f) % (w + 140f)) - 120f
        drawLine(Color.White.copy(alpha = 0.18f), Offset(x, y), Offset(x + 90f, y + sin(t + i) * 4f), 1.4f)
    }
    // ocean ripples
    if (sc.ocean) for (i in 0 until 3) {
        val r = ((t * 0.35f + i / 3f) % 1f)
        drawOval(Color(0xFF9BD8FF).copy(alpha = 0.35f * (1f - r)), Offset(w * 0.5f - w * 0.3f * r, h * 0.95f - 8f * r), Size(w * 0.6f * r, 16f * r), style = Stroke(1.5f))
    }
    // fireflies
    if (sc.forest || sc.night || (!sc.rain && !sc.horror)) for (f in flies) {
        val x = (f.x + sin(t * 0.3f + f.v) * 0.05f) * w; val y = (f.y + cos(t * 0.4f + f.v) * 0.04f) * h
        val a = (0.5f + 0.5f * sin(t * 2.2f + f.v * 3f)).coerceIn(0f, 1f)
        val c = if (sc.horror) Color(0xFFFF4040) else Color(0xFFD6FF6B)
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a), Color.Transparent), Offset(x, y), 10f * f.s), 10f * f.s, Offset(x, y))
    }
    // horror
    if (sc.horror) {
        for (e in eyes) {
            val vis = sin(t * 0.7f + e.v)
            if (vis > 0.2f && abs(sin(t * 1.9f + e.v * 2f)) > 0.06f) {
                val a = ((vis - 0.2f) * 1.4f).coerceIn(0f, 1f); val x = e.x * w; val y = e.y * h
                drawOval(Color(0xFFFF1A1A).copy(alpha = a), Offset(x - 9f * e.s, y), Size(5f * e.s, 3f * e.s))
                drawOval(Color(0xFFFF1A1A).copy(alpha = a), Offset(x + 4f * e.s, y), Size(5f * e.s, 3f * e.s))
            }
        }
        for (i in 0 until 4) {
            val x = ((t * (14f + i * 5f) + i * w * 0.3f) % (w * 1.3f)) - w * 0.15f
            drawOval(Color(0xFFFFB0B0).copy(alpha = 0.08f), Offset(x, h * (0.6f + i * 0.07f)), Size(w * 0.5f, h * 0.06f))
        }
    }
    // lightning
    if (sc.storm) {
        val k = (t % 7f)
        if (k < 0.18f || (k > 0.3f && k < 0.4f)) drawRect(Color.White.copy(alpha = 0.22f), size = size)
    }
}

private fun DrawScope.tree(x: Float, baseY: Float, th: Float, col: Color, sc: Scene, t: Float, ph: Float) {
    val sway = if (sc.wind || sc.storm) sin(t * 1.6f + ph * 6f) * th * 0.03f else sin(t * 0.5f + ph * 6f) * th * 0.008f
    val tw = th * 0.5f
    for (i in 0 until 3) {
        val ty = baseY - th * (0.22f + i * 0.25f); val ww = tw * (1f - i * 0.28f)
        val p = Path().apply { moveTo(x + sway * (i + 1) * 0.5f, ty - th * 0.34f); lineTo(x - ww / 2, ty); lineTo(x + ww / 2, ty); close() }
        drawPath(p, col)
    }
    drawRect(col, Offset(x - 2f, baseY - th * 0.12f), Size(4f, th * 0.12f))
}

private fun DrawScope.owl(base: Offset, hh: Float, t: Float, sc: Scene) {
    val bw = hh * 0.62f; val bob = sin(t * 1.1f) * 1.2f
    val body = Color(0xFF6B4A32); val belly = Color(0xFFD9B88F); val dark = Color(0xFF3B281B)
    val cx = base.x; val bottom = base.y + bob
    drawOval(body, Offset(cx - bw / 2, bottom - hh * 0.85f), Size(bw, hh * 0.85f))
    drawOval(belly, Offset(cx - bw * 0.32f, bottom - hh * 0.6f), Size(bw * 0.64f, hh * 0.5f))
    for (i in 0 until 3) for (j in 0..1) drawArc(dark.copy(alpha = 0.5f), 200f, 140f, false, Offset(cx - bw * 0.2f + j * bw * 0.22f, bottom - hh * 0.5f + i * hh * 0.1f), Size(bw * 0.18f, hh * 0.08f), style = Stroke(1.4f))
    // ears
    val e1 = Path().apply { moveTo(cx - bw * 0.46f, bottom - hh * 0.72f); lineTo(cx - bw * 0.4f, bottom - hh * 1.0f); lineTo(cx - bw * 0.15f, bottom - hh * 0.8f); close() }
    val e2 = Path().apply { moveTo(cx + bw * 0.46f, bottom - hh * 0.72f); lineTo(cx + bw * 0.4f, bottom - hh * 1.0f); lineTo(cx + bw * 0.15f, bottom - hh * 0.8f); close() }
    drawPath(e1, body); drawPath(e2, body)
    // eyes
    val ey = bottom - hh * 0.66f; val er = hh * 0.13f
    val blink = (t % 5f) < 0.14f
    val glow = if (sc.horror) Color(0xFFFF3B3B) else Color(0xFFFFD54A)
    for (sx in listOf(-1f, 1f)) {
        val c = Offset(cx + sx * bw * 0.2f, ey)
        drawCircle(Color(0xFFFFF4D6), er * 1.2f, c)
        if (blink) drawLine(dark, c + Offset(-er, 0f), c + Offset(er, 0f), 2.4f)
        else {
            drawCircle(glow, er, c)
            drawCircle(Color.Black, er * 0.5f, c + Offset(sin(t * 0.6f) * er * 0.25f, 0f))
            drawCircle(Color.White.copy(alpha = 0.9f), er * 0.17f, c + Offset(-er * 0.25f, -er * 0.3f))
        }
    }
    val beak = Path().apply { moveTo(cx - hh * 0.04f, ey + er * 1.2f); lineTo(cx + hh * 0.04f, ey + er * 1.2f); lineTo(cx, ey + er * 2.2f); close() }
    drawPath(beak, Color(0xFFE8A33A))
    drawLine(Color(0xFFE8A33A), Offset(cx - bw * 0.14f, bottom + 1f), Offset(cx - bw * 0.14f, bottom + 4f), 3f)
    drawLine(Color(0xFFE8A33A), Offset(cx + bw * 0.14f, bottom + 1f), Offset(cx + bw * 0.14f, bottom + 4f), 3f)
}
