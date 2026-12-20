package com.nightcafe.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions

val BG = Color(0xFF07102B)
val CARD = Color(0xFF0F1B45)
val CARD2 = Color(0xFF16275E)
val ACC = Color(0xFF62E0FF)
val TXT = Color(0xFFEAF9FF)
val SUB = Color(0xFF8FB4FF)
val Sacramento = FontFamily(Font(R.font.sacramento))

fun hue(h: Float, s: Float = 0.55f, v: Float = 0.95f) = Color.hsv(h.coerceIn(0f, 359f), s, v)

fun glyph(sec: String): String = when (sec) {
    "Rain" -> "☂"; "Weather" -> "≋"; "Ocean" -> "∿"; "Water" -> "◌"; "Forest" -> "♣"; "Night" -> "☾"; "Fire" -> "♨"
    "Animals" -> "♥"; "Luxury" -> "◆"; "Music" -> "♪"; "Christmas" -> "❄"; "Horror" -> "☠"; "Cozy" -> "⌂"; "Places" -> "☕"
    "City" -> "▦"; "Transport" -> "⇄"; "Sacred" -> "✝"; "Noise" -> "▒"; "Tones" -> "✦"; else -> "•"
}

@Composable
fun Chip(text: String, sel: Boolean, accent: Color = ACC, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (sel) accent.copy(alpha = 0.22f) else CARD)
            .border(1.dp, if (sel) accent else Color(0x33FFFFFF), RoundedCornerShape(50)).clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) { Text(text, color = if (sel) accent else TXT, fontSize = 13.sp, maxLines = 1) }
}

@Composable
fun NcSlider(value: Int, range: IntRange = 0..100, accent: Color = ACC, onChange: (Int) -> Unit) {
    Slider(
        value = value.toFloat(), onValueChange = { onChange(it.toInt()) },
        valueRange = range.first.toFloat()..range.last.toFloat(),
        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent, inactiveTrackColor = Color(0x33FFFFFF))
    )
}

@Composable
fun SearchBox(q: String, hint: String, onChange: (String) -> Unit) {
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CARD).padding(horizontal = 14.dp, vertical = 10.dp)) {
        if (q.isEmpty()) Text(hint, color = SUB.copy(alpha = 0.6f), fontSize = 14.sp)
        BasicTextField(q, onChange, singleLine = true, textStyle = TextStyle(color = TXT, fontSize = 14.sp), cursorBrush = SolidColor(ACC), modifier = Modifier.fillMaxWidth())
    }
}

// ---------------- Sounds ----------------
@Composable
fun SoundsScreen(onAdd: (String) -> Unit) {
    var sec by remember { mutableStateOf("Rain") }
    var sub by remember { mutableStateOf("All") }
    var q by remember { mutableStateOf("") }
    val secs = Catalog.sections
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SearchBox(q, "Search sounds") { q = it } }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(42.dp).clip(CircleShape).background(ACC.copy(alpha = 0.2f)).border(1.dp, ACC, CircleShape).clickable { onAdd(if (sec == "Music") "Cozy" else sec) }, contentAlignment = Alignment.Center) {
                Text("+", color = ACC, fontSize = 22.sp)
            }
        }
        if (q.isEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(secs) { s -> Chip(glyph(s.name) + " " + s.name, sec == s.name, hue(s.hue)) { sec = s.name; sub = "All" } }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (q.isNotEmpty()) {
            val ql = q.lowercase()
            val ds = Catalog.defs.filter { it.name.lowercase().contains(ql) } + Catalog.defs.take(0)
            val cs = Engine.customs.filter { !it.song && it.name.lowercase().contains(ql) }
            val ss = Catalog.songs.filter { it.name.lowercase().contains(ql) }
            LazyColumn(contentPadding = PaddingValues(14.dp, 0.dp, 14.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ds) { d -> RowSound(d.id, d.name, glyph(d.section), hue(d.hue)) }
                items(cs) { c -> RowSound(c.id, c.name, "★", ACC) }
                items(ss) { s -> RowSound(s.id, s.name, "♪", ACC) }
            }
        } else if (sec == "Music") MusicList(sub) { sub = it }
        else {
            val ds = Catalog.defs.filter { it.section == sec }
            val cs = Engine.customs.filter { !it.song && it.section == sec }
            val color = hue(secs.firstOrNull { it.name == sec }?.hue ?: 200f)
            LazyVerticalGrid(GridCells.Fixed(2), contentPadding = PaddingValues(14.dp, 0.dp, 14.dp, 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                gridItems(ds, key = { it.id }) { d -> Tile(d.id, d.name, glyph(d.section), hue(d.hue), false) }
                gridItems(cs, key = { it.id }) { c -> Tile(c.id, c.name, "★", color, true) }
            }
        }
    }
}

@Composable
fun Tile(id: String, name: String, ic: String, color: Color, removable: Boolean) {
    val on = Engine.active.containsKey(id)
    val v = Engine.active[id] ?: 50
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(if (on) Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), CARD)) else Brush.verticalGradient(listOf(CARD, CARD)))
            .border(1.dp, if (on) color else Color(0x22FFFFFF), RoundedCornerShape(18.dp))
            .clickable { Engine.toggle(id, 50); if (!on) Engine.curPreset = "" }.padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(ic, color = color, fontSize = 22.sp)
            Spacer(Modifier.weight(1f))
            if (removable) Text("✕", color = SUB, fontSize = 14.sp, modifier = Modifier.clickable { Engine.removeCustom(id) }.padding(4.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(name, color = TXT, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
        if (on) Box(Modifier.height(30.dp)) { NcSlider(v, accent = color) { Engine.setVol(id, it) } } else Spacer(Modifier.height(30.dp))
    }
}

@Composable
fun RowSound(id: String, name: String, ic: String, color: Color) {
    val on = Engine.active.containsKey(id)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) color.copy(alpha = 0.18f) else CARD)
            .border(1.dp, if (on) color else Color(0x22FFFFFF), RoundedCornerShape(14.dp))
            .clickable { Engine.toggle(id, if (Engine.isSong(id)) 70 else 50) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(ic, color = color, fontSize = 20.sp)
        Spacer(Modifier.width(12.dp))
        Text(name, color = TXT, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(if (on) "❚❚" else "▶", color = color, fontSize = 15.sp)
    }
}

@Composable
fun MusicList(sub: String, setSub: (String) -> Unit) {
    val subs = listOf("All") + Catalog.subs
    LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(subs) { s -> Chip(s, sub == s) { setSub(s) } }
    }
    Spacer(Modifier.height(8.dp))
    val ss = Catalog.songs.filter { sub == "All" || it.sub == sub }
    val cs = Engine.customs.filter { it.song && (sub == "All" || sub == "My Songs") }
    LazyColumn(contentPadding = PaddingValues(14.dp, 0.dp, 14.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(cs, key = { it.id }) { c -> RowSong(c.id, c.name, "My Songs", c.dur, true) }
        items(ss, key = { it.id }) { s -> RowSong(s.id, s.name, s.sub, s.dur, false) }
    }
}

@Composable
fun RowSong(id: String, name: String, sub: String, dur: Int, removable: Boolean) {
    val on = Engine.songId == id
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) ACC.copy(alpha = 0.16f) else CARD)
            .border(1.dp, if (on) ACC else Color(0x22FFFFFF), RoundedCornerShape(14.dp))
            .clickable { if (on) Engine.stop(id) else Engine.start(id, 70) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (on) "❚❚" else "▶", color = ACC, fontSize = 16.sp, modifier = Modifier.width(30.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = TXT, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub + if (dur > 0) " · " + (dur / 60) + ":" + (dur % 60).toString().padStart(2, '0') else "", color = SUB, fontSize = 11.sp)
        }
        if (removable) Text("✕", color = SUB, modifier = Modifier.clickable { Engine.removeCustom(id) }.padding(6.dp))
    }
}

// ---------------- Presets ----------------
@Composable
fun PresetsScreen() {
    var cat by remember { mutableStateOf("All") }
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) { SearchBox(q, "Search mixes") { q = it } }
        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Chip("All", cat == "All") { cat = "All" } }
            items(Catalog.pcats) { c -> Chip(c.first, cat == c.first, hue(c.second)) { cat = c.first } }
        }
        Spacer(Modifier.height(8.dp))
        val ql = q.lowercase()
        val list = Catalog.presets.filter { (cat == "All" || it.cat == cat) && (ql.isEmpty() || it.name.lowercase().contains(ql) || it.desc.lowercase().contains(ql)) }
        LazyColumn(contentPadding = PaddingValues(14.dp, 0.dp, 14.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.name }) { p ->
                val col = hue(Catalog.pcats.firstOrNull { it.first == p.cat }?.second ?: 200f)
                val on = Engine.curPreset == p.name
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(col.copy(alpha = if (on) 0.35f else 0.15f), CARD)))
                        .border(1.dp, if (on) col else Color(0x22FFFFFF), RoundedCornerShape(18.dp))
                        .clickable { Engine.usePreset(p) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(p.name, color = TXT, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(p.desc, color = SUB, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(p.cat + " · " + p.s.size + " sounds", color = col, fontSize = 11.sp)
                    }
                    Text(if (on && Engine.playing) "❚❚" else "▶", color = col, fontSize = 20.sp)
                }
            }
        }
    }
}

// ---------------- Mix ----------------
@Composable
fun MixScreen() {
    val ids = Engine.active.keys.toList()
    Column(Modifier.fillMaxSize().padding(horizontal = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            Text("Now playing · " + ids.size, color = TXT, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Chip("✦ Surprise me", false) { Engine.surprise() }
            Spacer(Modifier.width(8.dp))
            Chip("Clear", false, Color(0xFFFF7A7A)) { Engine.clearAll() }
        }
        if (ids.isEmpty()) Text("Nothing playing yet. Pick a sound or a mix.", color = SUB, fontSize = 14.sp, modifier = Modifier.padding(top = 20.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 14.dp)) {
            items(ids, key = { it }) { id ->
                val d = Catalog.defMap[id]
                val col = if (d != null) hue(d.hue) else ACC
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CARD).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(Engine.nameOf(id), color = TXT, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text((Engine.active[id] ?: 0).toString(), color = SUB, fontSize = 12.sp)
                        Text("✕", color = SUB, modifier = Modifier.clickable { Engine.stop(id) }.padding(start = 12.dp, top = 4.dp, bottom = 4.dp))
                    }
                    Box(Modifier.height(32.dp)) { NcSlider(Engine.active[id] ?: 0, accent = col) { Engine.setVol(id, it) } }
                }
            }
        }
    }
}

// ---------------- Timer ----------------
@Composable
fun TimerScreen() {
    var stopMin by remember { mutableStateOf(30) }
    var startMin by remember { mutableStateOf(0) }
    var dlg by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); kotlinx.coroutines.delay(1000) } }
    fun fmt(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return (s / 3600).toString() + ":" + ((s / 60) % 60).toString().padStart(2, '0') + ":" + (s % 60).toString().padStart(2, '0') }
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Stop after", color = TXT, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(15, 30, 45, 60, 90, 120, 240, 480)) { m -> Chip(if (m >= 60) (m / 60).toString() + " h" + (if (m % 60 != 0) " " + (m % 60) else "") else "$m min", stopMin == m) { stopMin = m } }
            item { Chip("Custom ✎", stopMin !in listOf(15, 30, 45, 60, 90, 120, 240, 480) && stopMin > 0) { dlg = "stop" } }
            item { Chip("Never", stopMin == 0) { stopMin = 0 } }
        }
        Text("Start in", color = TXT, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(0, 1, 3, 5, 10, 30, 60)) { m -> Chip(if (m == 0) "Now" else "$m min", startMin == m) { startMin = m } }
            item { Chip("Custom ✎", startMin !in listOf(0, 1, 3, 5, 10, 30, 60)) { dlg = "start" } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(ACC.copy(alpha = 0.25f)).border(1.dp, ACC, RoundedCornerShape(14.dp)).clickable { Engine.setTimer(stopMin, startMin) }.padding(14.dp), contentAlignment = Alignment.Center) {
                Text("Set timer", color = ACC, fontWeight = FontWeight.SemiBold)
            }
            Box(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(CARD).border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(14.dp)).clickable { Engine.cancelTimer() }.padding(14.dp), contentAlignment = Alignment.Center) {
                Text("Cancel", color = TXT)
            }
        }
        if (Engine.timerStart > 0) Text("Starts in " + fmt(Engine.timerStart - now), color = SUB, fontSize = 15.sp)
        if (Engine.timerStop > 0) Text("Stops in " + fmt(Engine.timerStop - now) + " (fades the last minute)", color = SUB, fontSize = 15.sp)
        if (Engine.timerStart == 0L && Engine.timerStop == 0L) Text("No timer set.", color = SUB, fontSize = 14.sp)
    }
    if (dlg.isNotEmpty()) {
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dlg = "" },
            containerColor = CARD,
            title = { Text(if (dlg == "stop") "Stop after (minutes)" else "Start in (minutes)", color = TXT) },
            text = {
                BasicTextField(txt, { txt = it.filter { c -> c.isDigit() }.take(4) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(color = TXT, fontSize = 22.sp), cursorBrush = SolidColor(ACC),
                    modifier = Modifier.fillMaxWidth().background(CARD2, RoundedCornerShape(10.dp)).padding(12.dp))
            },
            confirmButton = { TextButton(onClick = { val v = txt.toIntOrNull() ?: 0; if (v > 0) { if (dlg == "stop") stopMin = v else startMin = v }; dlg = "" }) { Text("OK", color = ACC) } },
            dismissButton = { TextButton(onClick = { dlg = "" }) { Text("Cancel", color = SUB) } }
        )
    }
}

// ---------------- Studio ----------------
@Composable
fun StudioScreen(onPerms: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card("Master volume") {
                NcSlider(Engine.master) { Engine.master = it; Engine.refreshVolumes(); Engine.savePrefs() }
            }
        }
        item {
            Card("Effects") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enable EQ and reverb", color = TXT, modifier = Modifier.weight(1f))
                    Switch(Engine.fxOn, { Engine.fxOn = it; Engine.applyFxAll(); Engine.savePrefs() }, colors = SwitchDefaults.colors(checkedTrackColor = ACC, checkedThumbColor = Color.White))
                }
                Text("Space", color = SUB, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Catalog.spaces) { s -> Chip(s.replaceFirstChar { it.uppercase() }, Engine.space == s) { Engine.space = s; Engine.applyFxAll(); Engine.savePrefs() } }
                }
                Text("Reverb mix · " + Engine.mix, color = SUB, fontSize = 12.sp)
                NcSlider(Engine.mix, 0..100) { Engine.mix = it; Engine.applyFxAll(); Engine.savePrefs() }
            }
        }
        item {
            Card("Equalizer") {
                for (i in 0 until 10) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (Engine.EQF[i] >= 1000) (Engine.EQF[i] / 1000).toString() + "k" else Engine.EQF[i].toString(), color = SUB, fontSize = 12.sp, modifier = Modifier.width(36.dp))
                        Box(Modifier.weight(1f).height(30.dp)) { NcSlider(Engine.eq[i], -12..12) { Engine.eq[i] = it; Engine.applyFxAll(); Engine.savePrefs() } }
                        Text(Engine.eq[i].toString() + " dB", color = TXT, fontSize = 12.sp, modifier = Modifier.width(48.dp), textAlign = TextAlign.End)
                    }
                }
            }
        }
        item {
            Card("Sound presets") {
                for (f in Catalog.fxps) {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { Engine.applyFxPreset(f) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name, color = TXT, fontSize = 14.sp)
                            Text(f.desc, color = SUB, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        item {
            Card("Songs") {
                Text("When a song ends", color = SUB, fontSize = 12.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("next" to "Next", "shuffle" to "Shuffle", "repeat" to "Repeat", "stop" to "Stop")) { (k, n) -> Chip(n, Engine.endMode == k) { Engine.endMode = k; Engine.savePrefs() } }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Start songs at a random point", color = TXT, modifier = Modifier.weight(1f))
                    Switch(Engine.randStart, { Engine.randStart = it; Engine.savePrefs() }, colors = SwitchDefaults.colors(checkedTrackColor = ACC, checkedThumbColor = Color.White))
                }
            }
        }
        item {
            Card("Background playback") {
                Text("Allow notifications, audio access and unrestricted battery so playback continues with the screen off.", color = SUB, fontSize = 12.sp)
                Chip("Review permissions", false) { onPerms() }
            }
        }
    }
}

@Composable
fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(CARD).border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(18.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = TXT, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

// ---------------- Mini player ----------------
@Composable
fun MiniPlayer() {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(18.dp)).background(CARD2).padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(Engine.title(), color = TXT, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (Engine.playing) "Playing · " + Engine.active.size + " sounds" else "Paused", color = SUB, fontSize = 11.sp)
        }
        Text("«", color = ACC, fontSize = 24.sp, modifier = Modifier.clickable { Engine.skip(-1) }.padding(horizontal = 10.dp))
        Box(Modifier.size(42.dp).clip(CircleShape).background(ACC.copy(alpha = 0.25f)).border(1.dp, ACC, CircleShape).clickable { Engine.togglePlay() }, contentAlignment = Alignment.Center) {
            Text(if (Engine.playing) "❚❚" else "▶", color = ACC, fontSize = 16.sp)
        }
        Text("»", color = ACC, fontSize = 24.sp, modifier = Modifier.clickable { Engine.skip(1) }.padding(horizontal = 10.dp))
    }
}

@Composable
fun NavBar(tab: Int, set: (Int) -> Unit) {
    val items = listOf("☾" to "Sounds", "✦" to "Mixes", "≡" to "Mix", "◔" to "Timer", "◈" to "Studio")
    Row(Modifier.fillMaxWidth().background(Color(0xFF050A1F)).navigationBarsPadding().padding(vertical = 6.dp)) {
        items.forEachIndexed { i, (g, n) ->
            Column(Modifier.weight(1f).clickable { set(i) }.padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(g, color = if (tab == i) ACC else SUB, fontSize = 20.sp)
                Text(n, color = if (tab == i) ACC else SUB, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun AppRoot(onAdd: (String) -> Unit, onPerms: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    Column(Modifier.fillMaxSize().background(BG).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            Hero(Modifier.fillMaxSize())
            Text(
                "Night Café", fontFamily = Sacramento, fontSize = 44.sp, color = Color(0xFFBFF3FF), modifier = Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = 6.dp),
                style = TextStyle(shadow = Shadow(Color(0xFF62E0FF), Offset(0f, 0f), 18f), fontFamily = Sacramento, fontSize = 44.sp, color = Color(0xFFBFF3FF))
            )
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> SoundsScreen(onAdd)
                1 -> PresetsScreen()
                2 -> MixScreen()
                3 -> TimerScreen()
                else -> StudioScreen(onPerms)
            }
        }
        if (Engine.active.isNotEmpty() || Engine.playing) MiniPlayer()
        NavBar(tab) { tab = it }
    }
    if (Engine.message.isNotEmpty()) {
        val m = Engine.message
        LaunchedEffect(m) { kotlinx.coroutines.delay(2500); if (Engine.message == m) Engine.message = "" }
        Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 130.dp), contentAlignment = Alignment.BottomCenter) {
            Box(Modifier.clip(RoundedCornerShape(50)).background(Color(0xEE16275E)).padding(horizontal = 18.dp, vertical = 10.dp)) { Text(m, color = TXT, fontSize = 13.sp) }
        }
    }
}
