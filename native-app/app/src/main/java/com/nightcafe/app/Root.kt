package com.nightcafe.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.animation.core.animateFloat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Shadow

object UI {
    var section by mutableStateOf("All")
    var sub by mutableStateOf("All")
    var q by mutableStateOf("")
    var editing by mutableStateOf(false)
    var pcat by mutableStateOf("All")
    var tStop by mutableStateOf(0)
    var tStart by mutableStateOf(0)
    var tFadeOut by mutableStateOf(60)
    var tFadeIn by mutableStateOf(0)
    var tStartAt by mutableStateOf(-1)
    var tStopAt by mutableStateOf(-1)
    var tab by mutableStateOf(0)
    val soundsList = androidx.compose.foundation.lazy.LazyListState()
    val layersList = androidx.compose.foundation.lazy.LazyListState()
    val presetsList = androidx.compose.foundation.lazy.LazyListState()
    val studioList = androidx.compose.foundation.lazy.LazyListState()
    val timerList = androidx.compose.foundation.lazy.LazyListState()
    val chipsRow = androidx.compose.foundation.lazy.LazyListState()
    val subRow = androidx.compose.foundation.lazy.LazyListState()
    var lastKey = ""
    @Volatile var touching = false
    fun scrolling() = soundsList.isScrollInProgress || layersList.isScrollInProgress || presetsList.isScrollInProgress || studioList.isScrollInProgress || timerList.isScrollInProgress || chipsRow.isScrollInProgress || subRow.isScrollInProgress
}

@Composable
fun StatusText(modifier: Modifier = Modifier) {
    val now = remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Engine.timerStop, Engine.timerStart) { while (true) { now.value = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
    val n = Engine.active.size
    fun fm(ms: Long): String { val s = Math.max(0L, Math.round(ms / 1000.0)); val h = s / 3600; return (if (h > 0) "$h:" else "") + ((s / 60) % 60).toString().padStart(2, '0') + ":" + (s % 60).toString().padStart(2, '0') }
    val status = when {
        !Engine.playing -> if (n > 0) n.toString() + (if (n > 1) " sounds" else " sound") + " ready" else "Choose a sound or a preset"
        Engine.timerStart > now.value -> "Starts in " + fm(Engine.timerStart - now.value)
        else -> n.toString() + (if (n > 1) " sounds" else " sound") + (if (Engine.timerStop > 0) " · stops in " + fm(Engine.timerStop - now.value) else " playing")
    }
    Text(status, color = Color(0xFFA9B8E6), fontSize = 12.sp, modifier = modifier)
}

@Composable
fun NeonTitle(modifier: Modifier = Modifier) {
    val glow = listOf(Color(0xFFBFF0FF) to 4f, Color(0xFF62E0FF) to 11f, Color(0xFF3F8CFF) to 26f, Color(0xFF2F5BFF) to 52f)
    val tr = rememberInfiniteTransitionAlpha()
    // rasterised once into an offscreen layer; only the layer alpha animates (no recomposition, no re-blur)
    Box(modifier.androidx_layer(tr)) {
        for ((c, b) in glow) Text("Night Café", fontFamily = Sacramento, fontSize = 58.sp, color = c.copy(alpha = .85f), style = TextStyle(shadow = Shadow(c, Offset.Zero, b * 1.6f)))
        Text("Night Café", fontFamily = Sacramento, fontSize = 58.sp, color = Color(0xFFF2FCFF))
    }
}

private fun Modifier.androidx_layer(a: State<Float>): Modifier = this.graphicsLayer {
    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
    alpha = a.value
}

@Composable
fun rememberInfiniteTransitionAlpha(): State<Float> {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "neon")
    val t2 = t.animateFloat(1f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.keyframes {
        durationMillis = 5000; 1f at 0; 1f at 2300; .82f at 2400; 1f at 2500; .9f at 2600; 1f at 5000
    }), label = "a")
    return t2
}

@Composable
fun NavBar(tab: Int, set: (Int) -> Unit) {
    val items = listOf(Triple("Sounds", "grid", 0), Triple("Layers", "list", 1), Triple("Presets", "star", 2), Triple("Studio", "sliders", 3), Triple("Timer", "clock", 4))
    Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xF5090E24), Color(0xFF060A1C)))).drawBehind { drawLine(LINE, Offset(0f, 0f), Offset(size.width, 0f), 1f) }.navigationBarsPadding()) {
        for ((l, ic, i) in items) {
            val on = tab == i
            Column(Modifier.weight(1f).tap { set(i) }.padding(top = 8.dp, bottom = 7.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Box {
                    NIcon(ic, 21.dp, if (on) CY else MUTE)
                    if (i == 1 && Engine.active.isNotEmpty()) Box(Modifier.align(Alignment.TopEnd).offset(12.dp, (-5).dp).defaultMinSize(16.dp, 16.dp).clip(RoundedCornerShape(8.dp)).background(CY).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) { Text(Engine.active.size.toString(), color = DARK, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
                Text(l, color = if (on) CY else MUTE, fontSize = 10.5.sp, letterSpacing = .5.sp)
            }
        }
    }
}

@Composable
fun MiniBar(goLayers: () -> Unit, flash: (String) -> Unit) {
    val n = Engine.active.size
    val names = Engine.active.keys.map { Engine.nameOf(it) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.padding(horizontal = 8.dp).fillMaxWidth().clip(shape).background(Brush.verticalGradient(listOf(Color(0xF5182660), Color(0xF50E163A)))).border(1.dp, Color(0x38829FFF), shape).padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Brush.linearGradient(listOf(CY, BL))).tap { Engine.togglePlay() }, contentAlignment = Alignment.Center) { NIcon(if (Engine.playing) "pause" else "playi", 22.dp, DARK, stroke = 1.6f) }
        Column(Modifier.weight(1f).tap { goLayers() }) {
            Text(if (Engine.curPreset.isNotEmpty()) Engine.curPreset else if (n == 0) "Nothing playing" else if (n == 1) names[0] else "$n sounds", color = INK, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (n == 0) "Pick a sound or a preset" else names.take(3).joinToString(" · "), color = MUTE, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp))
        }
        if (Engine.songId != null) Box(Modifier.size(36.dp).clip(CircleShape).border(1.dp, LINE, CircleShape).tap { Engine.skip(1) }, contentAlignment = Alignment.Center) { NIcon("next", 18.dp, MUTE) }
        val fs = RoundedCornerShape(17.dp)
        Box(Modifier.height(34.dp).clip(fs).background(if (Engine.fxOn) Color(0x1A62E0FF) else Color.Transparent).border(1.dp, if (Engine.fxOn) CY else LINE, fs).tap { Engine.fxOn = !Engine.fxOn; Engine.applyFxAll(); Engine.savePrefs(); flash(if (Engine.fxOn) "Effects on" else "Effects off: sounds as recorded") }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(if (Engine.fxOn) "FX" else "FX off", color = if (Engine.fxOn) CY else MUTE, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .5.sp)
        }
        Box(Modifier.size(36.dp).clip(CircleShape).border(1.dp, LINE, CircleShape).tap { Engine.surprise() }, contentAlignment = Alignment.Center) { NIcon("dice", 18.dp, MUTE) }
        Box(Modifier.size(36.dp).clip(CircleShape).border(1.dp, LINE, CircleShape).tap { Engine.clearAll() }, contentAlignment = Alignment.Center) { NIcon("x", 18.dp, MUTE) }
    }
}

@Composable
fun AddDialog(initSec: String, initSub: String, dismiss: () -> Unit, pick: (String, String) -> Unit) {
    var sec by remember { mutableStateOf(if (initSec == "All" || initSec.isEmpty()) "My Sounds" else initSec) }
    var sub by remember { mutableStateOf(if (initSub == "All") "" else initSub) }
    var nw by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = dismiss, containerColor = Color(0xFF0A1030),
        title = { Text("Add your own sounds", color = INK, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Section", color = MUTE, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(listOf("My Sounds") + Lib.allSections().filter { it != "My Sounds" }) { s -> Chip(s, sec == s && nw.isEmpty()) { sec = s; nw = "" } }
                }
                Text("Or a new section", color = MUTE, fontSize = 12.sp)
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CARD2).padding(12.dp)) {
                    if (nw.isEmpty()) Text("Name it", color = MUTE, fontSize = 14.sp)
                    BasicTextField(nw, { nw = it }, singleLine = true, textStyle = TextStyle(color = INK, fontSize = 14.sp), cursorBrush = SolidColor(CY), modifier = Modifier.fillMaxWidth())
                }
                Text("Songs longer than about 2 minutes go to Music automatically. Shorter files loop as sounds.", color = MUTE, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { val s = nw.trim().ifEmpty { sec }; if (!Lib.allSections().contains(s)) { Lib.cSec.add(s); Lib.save() }; pick(s, sub) }) { Text("Choose files", color = CY) } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel", color = MUTE) } }
    )
}

@Composable
fun AppRoot(onAdd: (String, String) -> Unit, onPerms: () -> Unit) {
    var tab by UI::tab
    var toast by remember { mutableStateOf("") }
    var addFor by remember { mutableStateOf<Pair<String, String>?>(null) }
    val flash: (String) -> Unit = remember { { toast = it } }
    val reqAdd: (String, String) -> Unit = remember { { s, sb -> addFor = Pair(s, sb) } }
    val goLayers: () -> Unit = remember { { UI.tab = 1 } }
    LaunchedEffect(Engine.message) { if (Engine.message.isNotEmpty()) { toast = Engine.message; Engine.message = "" } }
    LaunchedEffect(toast) { if (toast.isNotEmpty()) { kotlinx.coroutines.delay(2500); toast = "" } }
    Box(Modifier.fillMaxSize().background(BG).pointerInput(Unit) {
        awaitPointerEventScope { while (true) { val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); UI.touching = e.changes.any { it.pressed } } }
    }) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().height(150.dp + WindowInsets.statusBars.asPaddingValues().calculateTopPadding())) {
                Hero(Modifier.fillMaxSize())
                Box(Modifier.fillMaxWidth().height(40.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent, BG))))
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    NeonTitle()
                    StatusText(Modifier.padding(top = 4.dp))
                }
            }
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> SoundsScreen(reqAdd, flash)
                    1 -> LayersScreen(flash)
                    2 -> PresetsScreen(flash, false)
                    3 -> StudioScreen(onPerms)
                    else -> TimerScreen(flash)
                }
                Column(Modifier.align(Alignment.BottomCenter)) { MiniBar(goLayers, flash); Spacer(Modifier.height(8.dp)) }
                if (toast.isNotEmpty()) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp).clip(RoundedCornerShape(30.dp)).background(Color(0xFF14204F)).border(1.dp, LINE, RoundedCornerShape(30.dp)).padding(16.dp, 10.dp)) { Text(toast, color = INK, fontSize = 13.sp, textAlign = TextAlign.Center) }
            }
            NavBar(tab) { UI.tab = it }
        }
        WeatherBack()
        WeatherFront()
    }
    addFor?.let { (s, sb) -> AddDialog(s, sb, { addFor = null }) { sec, sub -> addFor = null; onAdd(sec, sub) } }
}
