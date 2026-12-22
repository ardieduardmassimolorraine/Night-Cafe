package com.nightcafe.app

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONArray
import org.json.JSONObject

@androidx.compose.runtime.Immutable
class Item(val id: String, val name: String, val section: String, val sub: String, val icon: String, val music: Boolean, val dur: Int, val custom: Boolean)

object Lib {
    val hid = mutableStateListOf<String>()
    val hidP = mutableStateListOf<String>()
    val hidS = mutableStateListOf<String>()
    val mv = mutableStateMapOf<String, List<String>>()
    val ord = mutableStateMapOf<String, List<String>>()
    val secOrd = mutableStateListOf<String>()
    val cSec = mutableStateListOf<String>()
    val mixes = mutableStateListOf<Preset>()
    private var loaded = false

    fun load() {
        if (loaded) return
        loaded = true
        try {
            val p = Engine.app.getSharedPreferences("nc", android.content.Context.MODE_PRIVATE)
            val o = JSONObject(p.getString("lib", "{}") ?: "{}")
            fun strs(k: String): List<String> { val a = o.optJSONArray(k) ?: return emptyList(); return List(a.length()) { a.getString(it) } }
            hid.addAll(strs("hid")); hidP.addAll(strs("hidP")); hidS.addAll(strs("hidS")); secOrd.addAll(strs("secOrd")); cSec.addAll(strs("cSec"))
            o.optJSONObject("mv")?.let { m -> m.keys().forEach { k -> val a = m.getJSONArray(k); mv[k] = List(a.length()) { a.getString(it) } } }
            o.optJSONObject("ord")?.let { m -> m.keys().forEach { k -> val a = m.getJSONArray(k); ord[k] = List(a.length()) { a.getString(it) } } }
            o.optJSONArray("mixes")?.let { a ->
                for (i in 0 until a.length()) {
                    val m = a.getJSONObject(i); val so = m.getJSONObject("s"); val s = HashMap<String, Int>()
                    so.keys().forEach { k -> s[k] = so.getInt(k) }
                    val fo = m.optJSONObject("fx")
                    val eq = fo?.optJSONArray("eq")?.let { e -> List(e.length()) { e.getInt(it) } }
                    mixes.add(Preset(m.getString("name"), "My Mixes", m.optString("desc", "Your mix"), s, if (fo == null) null else Fx(eq, fo.optString("space", "room"), fo.optInt("mix", 12), fo.optInt("dist", 0), fo.optInt("sway", 0), fo.optString("comp", "soft"))))
                }
            }
        } catch (e: Throwable) { }
    }

    fun save() {
        try {
            val o = JSONObject()
            fun arr(l: List<String>) = JSONArray(l)
            o.put("hid", arr(hid)); o.put("hidP", arr(hidP)); o.put("hidS", arr(hidS)); o.put("secOrd", arr(secOrd)); o.put("cSec", arr(cSec))
            val m = JSONObject(); mv.forEach { (k, v) -> m.put(k, arr(v)) }; o.put("mv", m)
            val r = JSONObject(); ord.forEach { (k, v) -> r.put(k, arr(v)) }; o.put("ord", r)
            val ma = JSONArray()
            mixes.forEach { p ->
                val so = JSONObject(); p.s.forEach { (k, v) -> so.put(k, v) }
                val jo = JSONObject().put("name", p.name).put("desc", p.desc).put("s", so)
                p.fx?.let { f -> jo.put("fx", JSONObject().put("eq", JSONArray(f.eq ?: List(10) { 0 })).put("space", f.space ?: "room").put("mix", f.mix ?: 12).put("dist", f.dist ?: 0).put("sway", f.sway ?: 0).put("comp", f.comp ?: "soft")) }
                ma.put(jo)
            }
            o.put("mixes", ma)
            Engine.app.getSharedPreferences("nc", android.content.Context.MODE_PRIVATE).edit().putString("lib", o.toString()).apply()
        } catch (e: Throwable) { }
    }

    fun hueOf(sec: String): Float = Catalog.sections.firstOrNull { it.name == sec }?.hue ?: 212f
    fun iconOf(sec: String): String = Catalog.sections.firstOrNull { it.name == sec }?.icon ?: "note"

    fun sectionList(): List<String> {
        val base = (Catalog.sections.map { it.name } + "My Sounds" + cSec).filter { it !in hidS }.distinct()
        if (secOrd.isEmpty()) return base
        val first = secOrd.filter { it in base }
        return first + base.filter { it !in first }
    }
    fun allSections(): List<String> = (Catalog.sections.map { it.name } + "My Sounds" + cSec).distinct()

    fun allItems(): List<Item> {
        val out = ArrayList<Item>()
        for (d in Catalog.defs) out.add(Item(d.id, d.name, d.section, "", d.icon.ifEmpty { "note" }, false, 0, false))
        for (s in Catalog.songs) out.add(Item(s.id, s.name, "Music", s.sub, "note", true, s.dur, false))
        for (c in Engine.customs) out.add(Item(c.id, c.name, if (c.song) "Music" else c.section, if (c.song) c.sub else "", "note", c.song, c.dur, true))
        val res = ArrayList<Item>()
        for (i in out) {
            if (i.id in hid) continue
            val m = mv[i.id]
            if (m != null && m.isNotEmpty()) res.add(Item(i.id, i.name, m[0], if (m.size > 1) m[1] else i.sub, i.icon, i.music, i.dur, i.custom))
            else {
                res.add(i)
                // uploaded songs are listed in Music > My Songs and also in My Sounds
                if (i.custom && i.music) res.add(Item(i.id, i.name, "My Sounds", "", "note", true, i.dur, true))
            }
        }
        return res
    }

    fun ordered(key: String, items: List<Item>): List<Item> {
        val o = ord[key] ?: return items
        val pos = items.associateBy { it.id }
        val first = o.mapNotNull { pos[it] }
        return first + items.filter { it.id !in o }
    }
    fun shift(key: String, arr: List<Item>, it: Item, dx: Int) {
        val l = arr.map { x -> x.id }.toMutableList()
        val i = l.indexOf(it.id); val j = i + dx
        if (i < 0 || j < 0 || j >= l.size) return
        val t = l[i]; l[i] = l[j]; l[j] = t
        ord[key] = l; save()
    }
    fun subList(): List<String> = (Catalog.subs + "My Songs" + Engine.customs.filter { it.song }.map { it.sub }).filter { it.isNotEmpty() }.distinct()

    fun presets(): List<Preset> = (Catalog.presets.filter { it.name !in hidP }) 
    fun mixOf(name: String): Preset? = (Catalog.presets + mixes).firstOrNull { it.name == name }
}
