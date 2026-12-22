package com.nightcafe.app

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt

val BG = Color(0xFF050918)
val CARD = Color(0xFF0D1431)
val CARD2 = Color(0xFF131D44)
val INK = Color(0xFFE8EFFF)
val MUTE = Color(0xFF8896C2)
val LINE = Color(0x24829FFF)
val CY = Color(0xFF62E0FF)
val BL = Color(0xFF4F7DFF)
val DARK = Color(0xFF041030)
val Sacramento = FontFamily(Font(R.font.sacramento))
val Serif = FontFamily.Serif

fun hsl(h: Float, s: Float, l: Float, a: Float = 1f): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val hh = ((h % 360f) + 360f) % 360f / 60f
    val x = c * (1f - abs(hh % 2f - 1f))
    val (r1, g1, b1) = when {
        hh < 1 -> Triple(c, x, 0f); hh < 2 -> Triple(x, c, 0f); hh < 3 -> Triple(0f, c, x)
        hh < 4 -> Triple(0f, x, c); hh < 5 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
    }
    val m = l - c / 2f
    return Color(r1 + m, g1 + m, b1 + m, a)
}

val NoSrc = androidx.compose.foundation.interaction.MutableInteractionSource()
fun Modifier.tap(onClick: () -> Unit): Modifier = this.clickable(interactionSource = NoSrc, indication = null, onClick = onClick)

private val pathCache = HashMap<String, Path>()
private fun parsed(d: String): Path = pathCache.getOrPut(d) { PathParser().parsePathString(d).toPath() }

@Composable
fun NIcon(name: String, size: Dp, color: Color, modifier: Modifier = Modifier, stroke: Float = 1.6f) {
    val parts = Icons.map[name] ?: Icons.map["note"]!!
    androidx.compose.foundation.Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, Offset.Zero) {
            for (p in parts) {
                val path = parsed(p.d)
                if (p.fill) drawPath(path, color, style = Fill)
                drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
fun Chip(text: String, on: Boolean, icon: String? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.background(if (on) CY else CARD, shape)
            .border(1.dp, if (on) CY else LINE, shape)
            .tap { onClick() }.padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) NIcon(icon, 14.dp, if (on) DARK else INK)
        Text(text, color = if (on) DARK else INK, fontSize = 12.5.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, off: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF101A40), Color(0xFF0B1230))), shape)
            .border(1.dp, LINE, shape).padding(16.dp),
        content = content
    )
}

@Composable
fun H3(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), color = CY, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.2.sp, modifier = modifier.padding(bottom = 10.dp, top = 2.dp))
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) {
    Text(text, color = MUTE, fontSize = 12.sp, lineHeight = 18.sp, modifier = modifier.padding(top = 10.dp))
}

@Composable
fun Sw(on: Boolean, onChange: (Boolean) -> Unit) {
    Box(
        Modifier.size(46.dp, 26.dp).clip(RoundedCornerShape(13.dp)).background(if (on) BL else Color(0xFF26336A)).tap { onChange(!on) }
    ) {
        val x by androidx.compose.animation.core.animateDpAsState(if (on) 23.dp else 3.dp, label = "sw")
        Box(Modifier.offset(x, 3.dp).size(20.dp).clip(CircleShape).background(if (on) Color.White else Color(0xFF9FB0E0)))
    }
}

@Composable
fun SwRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = INK, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(sub, color = MUTE, fontSize = 12.sp, modifier = Modifier.padding(top = 1.dp))
        }
        Sw(on, onChange)
    }
}

@Composable
fun Btn(text: String, main: Boolean = false, danger: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier.clip(shape)
            .then(if (main) Modifier.background(Brush.linearGradient(listOf(CY, BL))) else Modifier.background(CARD2).border(1.dp, LINE, shape))
            .tap { onClick() }.padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (main) DARK else if (danger) Color(0xFFFF9DB0) else INK, fontWeight = if (main) FontWeight.SemiBold else FontWeight.Medium, fontSize = 14.5.sp) }
}

@Composable
fun NSlider(value: Float, min: Float = 0f, max: Float = 100f, modifier: Modifier = Modifier, onChange: (Float) -> Unit) {
    val cur by rememberUpdatedState(onChange)
    val v = ((value - min) / (max - min)).coerceIn(0f, 1f)
    Box(
        modifier.fillMaxWidth().height(24.dp)
            .pointerInput(min, max) { detectTapGestures { o -> cur((min + (max - min) * (o.x / size.width).coerceIn(0f, 1f))) } }
            .pointerInput(min, max) { detectHorizontalDragGestures { c, _ -> c.consume(); cur((min + (max - min) * (c.position.x / size.width).coerceIn(0f, 1f))) } }
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val cy = size.height / 2; val pad = 9.dp.toPx(); val w = size.width - pad * 2
            drawRoundRect(Color(0x33829FFF).copy(alpha = 0.2f), Offset(pad, cy - 2.dp.toPx()), Size(w, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
            drawRoundRect(CY, Offset(pad, cy - 2.dp.toPx()), Size(w * v, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
            drawCircle(CY.copy(alpha = 0.3f), 12.dp.toPx(), Offset(pad + w * v, cy))
            drawCircle(Color(0xFFEAF9FF), 9.dp.toPx(), Offset(pad + w * v, cy))
        }
    }
}

@Composable
fun SRow(label: String, value: Int, unit: String = "%", min: Int = 0, max: Int = 100, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, color = INK, fontSize = 13.sp, modifier = Modifier.width(78.dp))
        NSlider(value.toFloat(), min.toFloat(), max.toFloat(), Modifier.weight(1f)) { onChange(it.roundToInt()) }
        Text("$value$unit", color = MUTE, fontSize = 13.sp, modifier = Modifier.width(44.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
fun Fader(i: Int) {
    val v = Engine.eq[i]
    val hz = Engine.EQF[i].let { if (it < 1000) it.toString() else (it / 1000).toString() + "k" }
    Column(Modifier.width(30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text((if (v > 0) "+" else "") + v, color = CY, fontSize = 10.sp, modifier = Modifier.height(12.dp))
        Box(
            Modifier.width(30.dp).height(160.dp)
                .pointerInput(i) {
                    detectTapGestures(onDoubleTap = { Engine.eq[i] = 0; Engine.curFx = ""; Engine.applyFxAll(); Engine.savePrefs() }) { o ->
                        val x = 12f - (o.y / size.height) * 24f
                        Engine.eq[i] = (Math.round(x.coerceIn(-12f, 12f) * 2f) / 2f).toInt(); Engine.curFx = ""; Engine.applyFxAll(); Engine.savePrefs()
                    }
                }
                .pointerInput(i) {
                    detectVerticalDragGestures { c, _ ->
                        c.consume()
                        val x = 12f - (c.position.y / size.height) * 24f
                        Engine.eq[i] = (Math.round(x.coerceIn(-12f, 12f) * 2f) / 2f).toInt(); Engine.curFx = ""; Engine.applyFxAll(); Engine.savePrefs()
                    }
                }
        ) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2
                drawRoundRect(Color(0x33829FFF), Offset(cx - 1.5.dp.toPx(), 0f), Size(3.dp.toPx(), size.height), CornerRadius(2.dp.toPx()))
                drawLine(Color(0x59829FFF), Offset(6.dp.toPx(), size.height / 2), Offset(size.width - 6.dp.toPx(), size.height / 2), 1.dp.toPx())
                val py = (12f - v) / 24f * size.height
                val top = minOf(py, size.height / 2); val hh = abs(py - size.height / 2)
                drawRoundRect(Brush.verticalGradient(listOf(CY, BL), top, top + hh + 1f), Offset(cx - 1.5.dp.toPx(), top), Size(3.dp.toPx(), hh), CornerRadius(2.dp.toPx()))
                drawCircle(CY.copy(alpha = 0.25f), 15.dp.toPx(), Offset(cx, py))
                drawCircle(Color(0xFFEAF9FF), 11.dp.toPx(), Offset(cx, py))
            }
        }
        Text(hz, color = MUTE, fontSize = 10.sp)
    }
}
