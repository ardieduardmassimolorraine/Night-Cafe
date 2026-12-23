@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.nightcafe.app

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun fmtDur(s: Int) = (s / 60).toString() + ":" + (s % 60).toString().padStart(2, '0')
val PICON = mapOf("Christmas" to "gift", "Horror" to "skull", "Love" to "heart", "Family" to "home", "Nostalgia" to "clock", "Music" to "note", "Luxury" to "gem", "Beach" to "sun", "Sleep" to "moon", "Sacred" to "church", "Focus" to "book", "Nature" to "tree", "Cozy" to "flame", "Travel" to "train", "City" to "crowd", "Meditate" to "sparkle", "Noise" to "noise")

// ================= Tiles =================
@Composable
fun SoundTile(it: Item, editing: Boolean, key: String, arr: List<Item>, onMove: (Item) -> Unit, onRemove: (Item) -> Unit, modifier: Modifier = Modifier) {
    val id = it.id
    val on = Engine.active.containsKey(id)
    val h = Lib.hueOf(it.section)
    val shape = RoundedCornerShape(14.dp)
    val bg = if (on) Brush.linearGradient(listOf(Color(0xBF284096), Color(0xF214214F))) else Brush.linearGradient(listOf(Color(0x80 shl 24 or 0x1C2C6C), Color(0xEB0C132E)))
    Column(
        modifier.background(bg, shape).border(1.dp, if (on) hsl(h, .9f, .66f, .75f) else LINE, shape)
            .tap { Engine.toggle(id, if (it.music) 70 else 50); if (!on) Engine.curPreset = "" }.padding(8.dp, 8.dp, 9.dp, 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(if (on) hsl(h, .82f, .6f) else hsl(h, .8f, .55f, .16f)), contentAlignment = Alignment.Center) {
                NIcon(it.icon, 18.dp, if (on) Color(0xFF06102E) else hsl(h, .9f, .76f))
            }
            Column(Modifier.weight(1f)) {
                Text(it.name, color = INK, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                Text(if (it.music) (it.sub.ifEmpty { it.section }) + (if (it.dur > 0) " · " + fmtDur(it.dur) else "") else it.section, color = if (it.music) Color(0xFF9FB4EE) else MUTE, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (it.custom || editing) Text("×", color = MUTE, fontSize = 20.sp, modifier = Modifier.tap { onRemove(it) }.padding(horizontal = 6.dp))
        }
        if (on) Box(Modifier.padding(top = 2.dp)) { NSlider((Engine.active[id] ?: 50).toFloat()) { v -> Engine.setVol(id, v.toInt()) } }
        if (editing) Row(Modifier.fillMaxWidth().padding(top = 3.dp).drawBehind { drawLine(LINE, Offset(0f, 0f), Offset(size.width, 0f), 1f) }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Color(0xFF9FC4FF), fontSize = 17.sp, modifier = Modifier.tap { Lib.shift(key, arr, it, -1) }.padding(horizontal = 14.dp, vertical = 3.dp))
            Text("⇄ Move", color = CY, fontSize = 12.5.sp, modifier = Modifier.tap { onMove(it) }.padding(vertical = 3.dp))
            Text("›", color = Color(0xFF9FC4FF), fontSize = 17.sp, modifier = Modifier.tap { Lib.shift(key, arr, it, 1) }.padding(horizontal = 14.dp, vertical = 3.dp))
        }
    }
}

@Composable
fun AddTile(label: String, icon: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).border(1.dp, LINE, shape).tap { onClick() }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        NIcon(icon, 20.dp, CY)
        Text(label, color = MUTE, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun GroupHead(name: String, icon: String, sub: String, hue: Float, buttons: List<Pair<String, () -> Unit>>) {
    Row(Modifier.fillMaxWidth().padding(2.dp, 4.dp, 2.dp, 0.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        NIcon(icon, 17.dp, hsl(hue, .9f, .72f))
        Text(name, color = INK, fontFamily = Serif, fontStyle = FontStyle.Italic, fontSize = 18.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(sub, color = MUTE, fontSize = 11.5.sp)
        for ((l, f) in buttons) {
            val s = RoundedCornerShape(14.dp)
            Text(l, color = CY, fontSize = 12.sp, modifier = Modifier.clip(s).border(1.dp, LINE, s).tap { f() }.padding(horizontal = 10.dp, vertical = 4.dp))
        }
    }
    Box(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 9.dp).height(1.dp).background(Brush.horizontalGradient(listOf(hsl(hue, .9f, .66f, .55f), Color.Transparent), 0f, 900f)))
}

// ================= Sounds =================
@Composable
fun SoundsScreen(onAdd: (String, String) -> Unit, flash: (String) -> Unit) {
    var section by UI::section
    var sub by UI::sub
    var q by UI::q
    var editing by UI::editing
    var moving by remember { mutableStateOf<Item?>(null) }
    var confirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }
    val state = UI.soundsList
    val secs by remember { derivedStateOf { Lib.sectionList() } }
    val all by remember { derivedStateOf { Lib.allItems() } }
    val ql = q.trim().lowercase()
    // new section / sub-section chosen -> start at the top; coming back from another tab keeps the position
    LaunchedEffect(section, sub) {
        val k = "$section|$sub"
        if (UI.lastKey != k) { UI.lastKey = k; state.scrollToItem(0) }
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.background(BG).padding(horizontal = 12.dp).padding(top = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                val shape = RoundedCornerShape(50)
                Row(Modifier.weight(1f).clip(shape).background(Color(0xFF0A1030)).border(1.dp, LINE, shape).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    NIcon("search", 16.dp, MUTE)
                    Box(Modifier.weight(1f)) {
                        if (q.isEmpty()) Text("Search " + all.distinctBy { it.id }.size + " sounds", color = MUTE, fontSize = 14.5.sp)
                        BasicTextField(q, { q = it }, singleLine = true, textStyle = TextStyle(color = INK, fontSize = 14.5.sp), cursorBrush = SolidColor(CY), modifier = Modifier.fillMaxWidth())
                    }
                }
                Box(Modifier.size(42.dp).clip(CircleShape).background(if (editing) CY else Color.Transparent).border(1.dp, Color(0x8062E0FF), CircleShape).tap { editing = !editing; flash(if (editing) "Edit mode: × remove, ⇄ move, ‹ › reorder, ↑ ↓ sections" else "Done") }, contentAlignment = Alignment.Center) { NIcon("sliders", 20.dp, if (editing) DARK else CY) }
                Box(Modifier.size(42.dp).clip(CircleShape).border(1.dp, Color(0x8062E0FF), CircleShape).tap { onAdd(section, sub) }, contentAlignment = Alignment.Center) { NIcon("plus", 20.dp, CY) }
            }
            LazyRow(state = UI.chipsRow, horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.systemGestureExclusion().padding(bottom = 8.dp)) {
                item { Chip("All", section == "All") { section = "All"; sub = "All" } }
                items(secs) { n -> Chip(n, section == n, Lib.iconOf(n)) { section = n; sub = "All" } }
            }
            if (section == "Music" && ql.isEmpty()) LazyRow(state = UI.subRow, horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.systemGestureExclusion().padding(bottom = 8.dp)) {
                items(listOf("All") + Lib.subList()) { n -> Chip(n, sub == n) { sub = n } }
            }
        }
        LazyColumn(Modifier.weight(1f), state = state, contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 150.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            if (ql.isNotEmpty()) {
                val r = all.filter { it.name.lowercase().contains(ql) || it.section.lowercase().contains(ql) || it.sub.lowercase().contains(ql) }.distinctBy { it.id }
                if (r.isEmpty()) item { Text("No sounds match.", color = MUTE, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(36.dp)) }
                items(r.chunked(2), key = { row -> "q|" + row[0].id }, contentType = { "row" }) { row -> TileRow(row, editing, "Q", r, { moving = it }, { x -> confirm = Triple<String, String, () -> Unit>("Remove \"" + x.name + "\" from the list?", "Remove", { removeItem(x) }) }) }
            } else {
                val showSecs = if (section == "All") secs else listOf(section)
                for (name in showSecs) {
                    val mine = Lib.cSec.contains(name) || name == "My Sounds"
                    val itemsAll = all.filter { it.section == name }
                    if (itemsAll.isEmpty() && !mine) continue
                    val hue = Lib.hueOf(name); val ic = Lib.iconOf(name)
                    if (name == "Music") {
                        if (section == "All") {
                            item(key = "m-all") {
                                Column(Modifier.padding(bottom = 16.dp)) {
                                    GroupHead("Music", "note", itemsAll.size.toString() + " songs", hue, emptyList())
                                    AddTile("Open Music", "note", Modifier.fillMaxWidth(.5f).padding(end = 4.dp)) { section = "Music"; sub = "All" }
                                }
                            }
                        } else {
                            for (sn in Lib.subList().filter { sub == "All" || it == sub }) {
                                val its = itemsAll.filter { it.sub == sn }
                                if (its.isEmpty() && sn == "My Songs") {
                                    item(key = "mh-$sn") { GroupHead(sn, "note", "0 songs", hue, emptyList()) }
                                    item(key = "ma-$sn") { Row(Modifier.fillMaxWidth().padding(bottom = 16.dp)) { AddTile("Add songs", "plus", Modifier.weight(1f).padding(end = 4.dp)) { onAdd("Music", "My Songs") }; Spacer(Modifier.weight(1f)) } }
                                }
                                if (its.isEmpty()) continue
                                val o = Lib.ordered("M|$sn", its)
                                item(key = "mh-$sn") { GroupHead(sn, "note", its.size.toString() + " songs", hue, listOf("Play all" to { Engine.playGroup(o.map { it.id }, false) }, "Shuffle" to { Engine.playGroup(o.map { it.id }, true) })) }
                                items(o.chunked(2), key = { row -> "m|$sn|" + row[0].id }, contentType = { "row" }) { row -> TileRow(row, editing, "M|$sn", o, { moving = it }, { x -> confirm = Triple<String, String, () -> Unit>("Remove \"" + x.name + "\" from the list?", "Remove", { removeItem(x) }) }) }
                                item(key = "ms-$sn") { Spacer(Modifier.height(16.dp)) }
                            }
                        }
                        continue
                    }
                    val o = Lib.ordered("S|$name", itemsAll)
                    item(key = "h-$name") {
                        val btns = ArrayList<Pair<String, () -> Unit>>()
                        if (itemsAll.size > 2) btns.add("Random mix" to { randomMix(name); flash("Mix from $name") })
                        if (editing) {
                            val L = Lib.sectionList()
                            if (name == "My Sounds") { } else if (mine) btns.add("Delete section" to { confirm = Triple<String, String, () -> Unit>("Delete section \"$name\" and its sounds?", "Delete", { deleteSection(name); section = "All" }) })
                            else btns.add("Hide section" to { confirm = Triple<String, String, () -> Unit>("Hide the section \"$name\"?", "Hide", { Lib.hidS.add(name); Lib.save(); section = "All" }) })
                            btns.add("↑" to { moveSec(name, -1) }); btns.add("↓" to { moveSec(name, 1) })
                        }
                        GroupHead(name, ic, itemsAll.size.toString() + " sounds", hue, btns)
                    }
                    val rows = o.chunked(2)
                    items(rows, key = { row -> "s|$name|" + row[0].id }, contentType = { "row" }) { row -> TileRow(row, editing, "S|$name", o, { moving = it }, { x -> confirm = Triple<String, String, () -> Unit>("Remove \"" + x.name + "\" from the list?", "Remove", { removeItem(x) }) }) }
                    if (mine) item(key = "a-$name") { Row(Modifier.fillMaxWidth().padding(top = 8.dp)) { AddTile("Add sound", "plus", Modifier.weight(1f).padding(end = 4.dp)) { onAdd(name, "") }; Spacer(Modifier.weight(1f)) } }
                    item(key = "s-$name") { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
    moving?.let { m ->
        MoveDialog(m, { moving = null }) { sec, sb -> Lib.mv[m.id] = if (sb.isEmpty()) listOf(sec) else listOf(sec, sb); Lib.save(); moving = null; flash("Moved to " + (if (sb.isEmpty()) sec else sb)) }
    }
    confirm?.let { (msg, lab, act) ->
        AlertDialog(onDismissRequest = { confirm = null }, containerColor = Color(0xFF0A1030), title = { Text(msg, color = INK, fontSize = 17.sp) },
            confirmButton = { TextButton(onClick = { act(); confirm = null }) { Text(lab, color = CY) } }, dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel", color = MUTE) } })
    }
}

fun removeItem(x: Item) {
    if (x.custom) Engine.removeCustom(x.id) else { Engine.stop(x.id); Lib.hid.add(x.id); Lib.save() }
}
fun deleteSection(name: String) {
    Engine.customs.filter { it.section == name }.map { it.id }.forEach { Engine.removeCustom(it) }
    Lib.cSec.remove(name); Lib.save()
}
fun moveSec(name: String, dx: Int) {
    val L = Lib.sectionList().toMutableList(); val i = L.indexOf(name); val j = i + dx
    if (i < 0 || j < 0 || j >= L.size) return
    val t = L[i]; L[i] = L[j]; L[j] = t
    Lib.secOrd.clear(); Lib.secOrd.addAll(L); Lib.save()
}
fun randomMix(sec: String) {
    val pool = Lib.allItems().filter { it.section == sec && !it.music }
    if (pool.isEmpty()) return
    val n = minOf(4, pool.size)
    val picks = pool.shuffled().take(n)
    val keepFx = Engine.presetFx; Engine.presetFx = false
    val m = HashMap<String, Int>()
    picks.forEachIndexed { i, p -> m[p.id] = (if (i == 0) 62 else listOf(40, 32, 26, 24, 22, 20)[minOf(i, 5)]) + (Math.random() * 12).toInt() }
    Engine.applyPreset(Preset("", "", "", m, null))
    Engine.presetFx = keepFx
}

@Composable
fun TileRow(row: List<Item>, editing: Boolean, key: String, arr: List<Item>, onMove: (Item) -> Unit, onRemove: (Item) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        for (it in row) SoundTile(it, editing, key, arr, onMove, onRemove, Modifier.weight(1f))
        if (row.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
fun MoveDialog(m: Item, dismiss: () -> Unit, pick: (String, String) -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss, containerColor = Color(0xFF0A1030),
        title = { Text("Move \"" + m.name + "\" to", color = INK, fontSize = 17.sp) },
        text = {
            LazyColumn(Modifier.heightIn(max = 380.dp)) {
                items(Lib.allSections().filter { it != "Music" }) { s -> Text(s, color = INK, modifier = Modifier.fillMaxWidth().tap { pick(s, "") }.padding(vertical = 10.dp)) }
                items(Lib.subList() + listOf("My Songs").filter { it !in Lib.subList() }) { s -> Text("Music › $s", color = INK, modifier = Modifier.fillMaxWidth().tap { pick("Music", s) }.padding(vertical = 10.dp)) }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onClick = dismiss) { Text("Cancel", color = MUTE) } }
    )
}

// ================= Layers =================
@Composable
fun NowList(flash: (String) -> Unit) {
    val ids = Engine.active.keys.toList()
    if (ids.isEmpty()) { Text("Nothing playing yet.", color = MUTE, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp)); return }
    val items = Lib.allItems().associateBy { it.id }
    ids.forEachIndexed { idx, id ->
        val itm = items[id]; val sec = itm?.section ?: Catalog.defMap[id]?.section ?: "Music"
        val h = Lib.hueOf(sec)
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).then(if (idx < ids.size - 1) Modifier.drawBehind { drawLine(LINE, Offset(0f, size.height), Offset(size.width, size.height), 1f) } else Modifier), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(hsl(h, .82f, .6f)), contentAlignment = Alignment.Center) { NIcon(itm?.icon ?: "note", 18.dp, Color(0xFF06102E)) }
            Column(Modifier.weight(1f)) {
                Text(Engine.nameOf(id), color = INK, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sec, color = MUTE, fontSize = 11.5.sp)
                NSlider((Engine.active[id] ?: 0).toFloat()) { v -> Engine.setVol(id, v.toInt()) }
            }
            Box(Modifier.size(32.dp).clip(CircleShape).border(1.dp, LINE, CircleShape).tap { Engine.stop(id) }, contentAlignment = Alignment.Center) { Text("×", color = MUTE, fontSize = 18.sp) }
        }
    }
}

@Composable
fun LayersScreen(flash: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    LazyColumn(Modifier.fillMaxSize(), state = UI.layersList, contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 150.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel {
                H3("Your layers"); NowList(flash)
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn("Remove all", danger = true, modifier = Modifier.weight(1f)) { Engine.clearAll() }
                    Btn("Vary volumes", modifier = Modifier.weight(1f)) { Engine.varyVolumes() }
                }
            }
        }
        item {
            Panel {
                H3("Save this mix")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A1030)).border(1.dp, LINE, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
                        if (name.isEmpty()) Text("Name your mix", color = MUTE, fontSize = 14.5.sp)
                        BasicTextField(name, { name = it }, singleLine = true, textStyle = TextStyle(color = INK, fontSize = 14.5.sp), cursorBrush = SolidColor(CY), modifier = Modifier.fillMaxWidth())
                    }
                    Btn("Save", main = true) {
                        val n = name.trim()
                        if (n.isEmpty() || Engine.active.isEmpty()) flash("Name the mix and choose sounds") else {
                            Lib.mixes.removeAll { it.name == n }
                            Lib.mixes.add(Preset(n, "My Mixes", "Your mix", HashMap(Engine.active), Fx(Engine.eq.toList(), Engine.space, Engine.mix, Engine.dist, Engine.sway, Engine.comp)))
                            Lib.save(); name = ""; flash("Saved to Presets")
                        }
                    }
                }
                Note("A saved mix keeps its sounds, volumes, equalizer and space. Find it in Presets under My Mixes.")
            }
        }
    }
}

// ================= Presets =================
@Composable
fun PresetCard(p: Preset, modifier: Modifier = Modifier, hue: Float, icon: String, on: Boolean, editing: Boolean, onClick: () -> Unit, onX: (() -> Unit)?) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier.heightIn(min = 104.dp).clip(shape)
            .background(Brush.linearGradient(if (on) listOf(hsl(hue, .75f, .5f, .55f), CARD2) else listOf(hsl(hue, .7f, .45f, .38f), CARD), Offset(0f, 0f), Offset(400f, 600f)))
            .border(1.dp, if (on) hsl(hue, .95f, .75f, .95f) else LINE, shape).tap { onClick() }.padding(13.dp)
    ) {
        Column {
            NIcon(icon, 18.dp, hsl(hue, .95f, .82f), Modifier.padding(bottom = 8.dp))
            Text(p.name, color = INK, fontFamily = Serif, fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 19.sp)
            Text(p.desc, color = Color(0xFFCFDCFF), fontSize = 11.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 3.dp))
            if (p.s.isNotEmpty()) Text(p.s.keys.take(4).joinToString(" · ") { Engine.nameOf(it) }, color = MUTE, fontSize = 10.5.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 6.dp))
        }
        if (onX != null) Text("×", color = MUTE, fontSize = 20.sp, modifier = Modifier.align(Alignment.TopEnd).tap { onX() }.padding(8.dp, 0.dp, 2.dp, 4.dp))
    }
}

@Composable
fun PresetsScreen(flash: (String) -> Unit, editing: Boolean) {
    var cat by UI::pcat
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val base = Lib.presets()
    val names = listOf("All") + Catalog.pcats.map { it.first }.filter { n -> base.any { it.cat == n } } + (if (Lib.mixes.isNotEmpty()) listOf("My Mixes") else emptyList())
    val list = (if (cat == "All" || cat == "My Mixes") Lib.mixes.toList() else emptyList()) + base
    val shown = list.filter { cat == "All" || it.cat == cat }
    Column(Modifier.fillMaxSize()) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 8.dp)) { items(names) { n -> Chip(n, cat == n) { cat = n } } }
        LazyColumn(Modifier.weight(1f), state = UI.presetsList, contentPadding = PaddingValues(12.dp, 2.dp, 12.dp, 150.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            if (shown.isEmpty()) item { Text("Nothing here yet.", color = MUTE, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(36.dp)) }
            items(shown.chunked(2)) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    for (p in row) {
                        val mine = p.cat == "My Mixes"
                        val hue = if (mine) 212f else (Catalog.pcats.firstOrNull { it.first == p.cat }?.second ?: 212f)
                        PresetCard(p, Modifier.weight(1f).fillMaxHeight(), hue, if (mine) "star" else (PICON[p.cat] ?: "noise"), Engine.curPreset == p.name, editing,
                            { try { Engine.usePreset(p) } catch (e: Throwable) { flash("Preset error: " + (e.message ?: e.toString())) } },
                            if (mine) ({ confirm = Pair<String, () -> Unit>("Delete this mix?", { Lib.mixes.removeAll { m -> m.name == p.name }; Lib.save() }) }) else if (editing) ({ confirm = Pair<String, () -> Unit>("Remove \"" + p.name + "\" from Presets?", { Lib.hidP.add(p.name); Lib.save() }) }) else null)
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    confirm?.let { (msg, act) ->
        AlertDialog(onDismissRequest = { confirm = null }, containerColor = Color(0xFF0A1030), title = { Text(msg, color = INK, fontSize = 17.sp) },
            confirmButton = { TextButton(onClick = { act(); confirm = null }) { Text("OK", color = CY) } }, dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel", color = MUTE) } })
    }
}

// ================= Studio =================
private val EQP = listOf("Flat" to listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0), "Warm" to listOf(4, 4, 3, 2, 0, -1, -2, -3, -4, -5), "Deep" to listOf(8, 7, 4, 1, -1, -3, -4, -5, -6, -7), "Sleep" to listOf(4, 4, 3, 1, -1, -3, -5, -7, -9, -11),
    "Dream" to listOf(3, 3, 2, 0, -2, -3, -3, -4, -6, -8), "Clear" to listOf(-3, -2, 0, 0, 1, 2, 3, 4, 4, 3), "Focus" to listOf(-4, -2, 0, 1, 2, 2, 1, -1, -3, -5), "Bright" to listOf(-2, -1, 0, 0, 1, 2, 4, 5, 5, 4))
private val SPACES = listOf("none" to "No space", "tile" to "Tiled", "room" to "Room", "forest" to "Open air", "hall" to "Hall", "church" to "Church", "cave" to "Cave", "dream" to "Dream", "abyss" to "Abyss")
private val COMPN = mapOf("off" to "No processing. Loud and quiet moments stay exactly as recorded.", "soft" to "Gently evens out the mix. Good for everyday listening.", "night" to "Strong. Thunder, crashes and sudden peaks are pulled down to a whisper.")

@Composable
fun StudioScreen(onPerms: () -> Unit) {
    var restoreTick by remember { mutableStateOf(0) }
    LazyColumn(Modifier.fillMaxSize(), state = UI.studioList, contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 150.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel {
                SwRow("Effects", "Space, equalizer and compressor. Turn off to hear sounds as recorded.", Engine.fxOn) { Engine.fxOn = it; Engine.applyFxAll(); Engine.savePrefs() }
                SwRow("Presets change effects", "Off: a preset only changes the sounds and keeps your effects.", Engine.presetFx) { Engine.presetFx = it; Engine.savePrefs() }
            }
        }
        item {
            Panel {
                H3("Sound character")
                Text("One tap sets space, equalizer, distance and compressor together.", color = MUTE, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp))
                Catalog.fxps.chunked(2).forEachIndexed { r, row ->
                    Row(Modifier.padding(bottom = 9.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        row.forEachIndexed { c, f ->
                            val i = r * 2 + c
                            PresetCard(Preset(f.name, "", f.desc, emptyMap(), null), Modifier.weight(1f).fillMaxHeight(), 200f + i * 5, "sliders", Engine.curFx == f.name, false, { Engine.applyFxPreset(f) }, null)
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Panel(off = !Engine.fxOn || !Engine.spaceOn) {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { H3("Space and distance", Modifier.padding(0.dp)) }; Sw(Engine.spaceOn) { Engine.spaceOn = it; Engine.applyFxAll(); Engine.savePrefs() } }
                Column(Modifier.alpha2(Engine.fxOn && Engine.spaceOn)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                        items(SPACES) { (k, l) -> Chip(l, Engine.space == k) { Engine.space = k; Engine.curFx = ""; if (k != "none" && Engine.mix < 10) Engine.mix = 30; Engine.applyFxAll(); Engine.savePrefs() } }
                    }
                    SRow("Reverb", Engine.mix) { Engine.mix = it; Engine.curFx = ""; Engine.applyFxAll(); Engine.savePrefs() }
                    SRow("Distance", Engine.dist) { Engine.dist = it; Engine.curFx = ""; Engine.applyFxAll(); Engine.savePrefs() }
                    SRow("Sway", Engine.sway) { Engine.sway = it; Engine.curFx = ""; Engine.savePrefs() }
                    Note("Space places the sound in a room. Distance moves it away and softens the highs. Sway makes that softness slowly breathe.")
                }
            }
        }
        item {
            Panel {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { H3("Equalizer", Modifier.padding(0.dp)) }; Sw(Engine.eqOn) { Engine.eqOn = it; Engine.applyFxAll(); Engine.savePrefs() } }
                Column(Modifier.alpha2(Engine.fxOn && Engine.eqOn)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                        items(EQP) { (l, v) -> Chip(l, false) { for (i in 0 until 10) Engine.eq[i] = v[i]; Engine.curFx = ""; Engine.applyFxAll(); Engine.savePrefs() } }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) { for (i in 0 until 10) Fader(i) }
                    Note("Drag a fader up or down. Double tap to reset it.")
                }
            }
        }
        item {
            Panel {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { H3("Compressor", Modifier.padding(0.dp)) }; Sw(Engine.compOn) { Engine.compOn = it; Engine.savePrefs() } }
                Column(Modifier.alpha2(Engine.fxOn && Engine.compOn)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                        for ((k, l) in listOf("off" to "Off", "soft" to "Soft", "night" to "Night")) Chip(l, Engine.comp == k) { Engine.comp = k; Engine.curFx = ""; Engine.savePrefs() }
                    }
                    Note(COMPN[Engine.comp] ?: "")
                }
            }
        }
        item {
            Panel {
                H3("Songs")
                Text("When a song ends", color = MUTE, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    for ((k, l) in listOf("next" to "Next song", "shuffle" to "Shuffle", "repeat" to "Repeat", "stop" to "Stop")) Chip(l, Engine.endMode == k) { Engine.endMode = k; Engine.savePrefs() }
                }
                Text("When you tap a song", color = MUTE, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Chip("Random point", Engine.randStart) { Engine.randStart = true; Engine.savePrefs() }
                    Chip("Beginning", !Engine.randStart) { Engine.randStart = false; Engine.savePrefs() }
                }
            }
        }
        item {
            Panel {
                H3("Master")
                SRow("Volume", Engine.master) { Engine.master = it; Engine.refreshVolumes(); Engine.savePrefs() }
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Background playback", color = INK, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("Notifications and battery access so the sound keeps going with the screen off.", color = MUTE, fontSize = 12.sp)
                    }
                    Btn("Allow") { onPerms() }
                }
                Text("Animations", color = INK, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 7.dp))
                Text(when (Engine.animLevel) { 0 -> "Everything is still. Best battery."; 1 -> "Low: only the night scene at the top. Smoothest."; else -> "High: also rain, snow, fire glow and lightning over the whole screen." }, color = MUTE, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    Chip("Off", Engine.animLevel == 0) { Engine.animLevel = 0; Engine.savePrefs() }
                    Chip("Low", Engine.animLevel == 1) { Engine.animLevel = 1; Engine.savePrefs() }
                    Chip("High", Engine.animLevel == 2) { Engine.animLevel = 2; Engine.savePrefs() }
                }
                val n = Lib.hid.size + Lib.hidP.size + Lib.hidS.size
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("Removed items", color = INK, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(if (n > 0) "$n removed. Restore brings everything back." else "Nothing removed.", color = MUTE, fontSize = 12.sp)
                    }
                    if (n > 0 || Lib.mv.isNotEmpty() || Lib.ord.isNotEmpty()) Btn("Restore") { Lib.hid.clear(); Lib.hidP.clear(); Lib.hidS.clear(); Lib.mv.clear(); Lib.ord.clear(); Lib.secOrd.clear(); Lib.save(); restoreTick++ }
                }
            }
        }
    }
}

fun Modifier.alpha2(on: Boolean): Modifier = this.then(if (on) Modifier else Modifier.alpha(.42f))
private fun Modifier.alpha(a: Float): Modifier = this.then(Modifier.graphicsLayer(alpha = a))

// ================= Timer =================
private fun fmt(ms: Long): String { val s = Math.max(0L, Math.round(ms / 1000.0)); val h = s / 3600; return (if (h > 0) "$h:" else "") + ((s / 60) % 60).toString().padStart(2, '0') + ":" + (s % 60).toString().padStart(2, '0') }

@Composable
fun TimerScreen(flash: (String) -> Unit) {
    var stopMin by UI::tStop
    var startIn by UI::tStart
    var fadeOut by UI::tFadeOut
    var fadeIn by UI::tFadeIn
    var startAt by UI::tStartAt
    var stopAt by UI::tStopAt
    var dlg by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Engine.timerPending()) { now = System.currentTimeMillis(); if (Engine.timerPending()) while (true) { kotlinx.coroutines.delay(1000); now = System.currentTimeMillis() } }
    val stops = listOf(15, 30, 45, 60, 90, 120, 240, 480)
    val starts = listOf(0, 3, 5, 15, 30, 60)
    fun lab(m: Int) = if (m >= 60) (if (m % 60 == 0) "${m / 60} h" else String.format("%.1f h", m / 60f)) else "$m min"
    fun hm(v: Int) = if (v < 0) "--:-- --" else { val h = v / 60; val ap = if (h >= 12) "PM" else "AM"; val h12 = if (h % 12 == 0) 12 else h % 12; "%02d:%02d %s".format(h12, v % 60, ap) }
    fun pickTime(cur: Int, set: (Int) -> Unit) {
        val c = if (cur < 0) java.util.Calendar.getInstance().let { it.get(java.util.Calendar.HOUR_OF_DAY) * 60 + it.get(java.util.Calendar.MINUTE) } else cur
        android.app.TimePickerDialog(ctx, { _, h, m -> set(h * 60 + m) }, c / 60, c % 60, false).show()
    }
    val waiting = Engine.timerStart > now
    val target = if (waiting) Engine.timerStart else Engine.timerStop
    val from = if (waiting) Engine.timerMade else maxOf(Engine.timerMade, Engine.timerStart)
    val left = target - now
    val has = Engine.timerPending()
    val prog = if (has && target > from) (1f - left.toFloat() / (target - from)).coerceIn(0f, 1f) else 0f
    LazyColumn(Modifier.fillMaxSize(), state = UI.timerList, contentPadding = PaddingValues(12.dp, 12.dp, 12.dp, 150.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Panel {
                Box(Modifier.size(196.dp).align(Alignment.CenterHorizontally).padding(0.dp), contentAlignment = Alignment.Center) {
                    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                        val sw = 3f * size.width / 120f; val r = 54f * size.width / 120f; val c = Offset(size.width / 2, size.height / 2)
                        drawCircle(Color(0x24829FFF), r, c, style = Stroke(sw))
                        drawArc(CY, -90f, 360f * prog, false, Offset(c.x - r, c.y - r), androidx.compose.ui.geometry.Size(r * 2, r * 2), style = Stroke(sw, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (has && target > 0) fmt(left) else "--:--", color = INK, fontSize = 40.sp, fontWeight = FontWeight.ExtraLight)
                        Text(if (!has) "NO TIMER" else if (waiting) "STARTS IN" else if (Engine.timerStop > 0) "STOPS IN" else "RUNNING", color = MUTE, fontSize = 11.sp, letterSpacing = 1.5.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))
                H3("Exact clock times")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((lbl, v, setter) in listOf(Triple("Start at", startAt, { x: Int -> startAt = x }), Triple("Stop at", stopAt, { x: Int -> stopAt = x }))) {
                        Column(Modifier.weight(1f)) {
                            Text(lbl, color = MUTE, fontSize = 12.sp)
                            Row(Modifier.padding(top = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A1030)).border(1.dp, LINE, RoundedCornerShape(12.dp)).tap { pickTime(v, setter) }.padding(14.dp, 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(hm(v), color = if (v < 0) MUTE else INK, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
                                if (v >= 0) Text("×", color = MUTE, fontSize = 16.sp, modifier = Modifier.tap { setter(-1) }) else NIcon("clock", 16.dp, MUTE)
                            }
                        }
                    }
                }
                Note("Optional. When set, these replace the options below.")
                Spacer(Modifier.height(14.dp))
                H3("Stop after")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (m in stops) Chip(lab(m), stopMin == m) { stopMin = m }
                    Chip("Custom", stopMin > 0 && stopMin !in stops) { dlg = "stop" }
                }
                Spacer(Modifier.height(14.dp)); H3("Start in")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    for (m in starts) Chip(if (m == 0) "Now" else lab(m), startIn == m) { startIn = m }
                    Chip("Custom", startIn > 0 && startIn !in starts) { dlg = "start" }
                }
                Spacer(Modifier.height(14.dp)); H3("Fade out")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    for ((l, v) in listOf("None" to 0, "10 s" to 10, "30 s" to 30, "1 min" to 60, "2 min" to 120, "5 min" to 300)) Chip(l, fadeOut == v) { fadeOut = v }
                }
                Spacer(Modifier.height(14.dp)); H3("Fade in")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    for ((l, v) in listOf("None" to 0, "10 s" to 10, "30 s" to 30, "1 min" to 60, "3 min" to 180)) Chip(l, fadeIn == v) { fadeIn = v }
                }
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn("Start timer", main = true, modifier = Modifier.weight(1f)) {
                        if (stopMin == 0 && startIn == 0 && startAt < 0 && stopAt < 0) flash("Pick a stop or start time") else { Engine.setTimer(stopMin, startIn, fadeOut, fadeIn, startAt, stopAt); flash("Timer set") }
                    }
                    Btn("Cancel", modifier = Modifier.weight(1f)) { Engine.cancelTimer(); flash("Timer cancelled") }
                }
            }
        }
        item { Panel { H3("Playing now"); NowList(flash) } }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.width(40.dp).height(1.dp).background(LINE))
                Text("Atlas Company", color = MUTE, fontSize = 13.sp, letterSpacing = 3.sp, modifier = Modifier.padding(top = 12.dp))
                val ver = remember { try { "v" + ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName } catch (e: Throwable) { "" } }
                Text(ver, color = CY, fontSize = 12.sp, letterSpacing = 2.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
    if (dlg.isNotEmpty()) {
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dlg = "" }, containerColor = Color(0xFF0A1030),
            title = { Text(if (dlg == "stop") "Stop after (minutes)" else "Start in (minutes)", color = INK, fontSize = 17.sp) },
            text = {
                BasicTextField(txt, { txt = it.filter { c -> c.isDigit() }.take(4) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), textStyle = TextStyle(color = INK, fontSize = 22.sp), cursorBrush = SolidColor(CY),
                    modifier = Modifier.fillMaxWidth().background(CARD2, RoundedCornerShape(10.dp)).padding(12.dp))
            },
            confirmButton = { TextButton(onClick = { val v = txt.toIntOrNull() ?: 0; if (v > 0) { if (dlg == "stop") stopMin = v else startIn = v }; dlg = "" }) { Text("OK", color = CY) } },
            dismissButton = { TextButton(onClick = { dlg = "" }) { Text("Cancel", color = MUTE) } }
        )
    }
}
