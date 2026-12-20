package com.nightcafe.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Sec(val name: String, val icon: String, val hue: Float)
data class Def(val id: String, val name: String, val section: String, val icon: String, val hue: Float)
data class Song(val id: String, val name: String, val sub: String, val file: String, val g: Float, val dur: Int, val loop: Boolean)
data class Fx(val eq: List<Int>?, val space: String?, val mix: Int?, val dist: Int? = null, val sway: Int? = null, val comp: String? = null)
data class Preset(val name: String, val cat: String, val desc: String, val s: Map<String, Int>, val fx: Fx?)
data class FxPreset(val name: String, val desc: String, val fx: Fx)

object Catalog {
    var sections: List<Sec> = emptyList()
    var defs: List<Def> = emptyList()
    var songs: List<Song> = emptyList()
    var subs: List<String> = emptyList()
    var presets: List<Preset> = emptyList()
    var pcats: List<Pair<String, Float>> = emptyList()
    var fxps: List<FxPreset> = emptyList()
    var spaces: List<String> = emptyList()
    var defMap: Map<String, Def> = emptyMap()
    var songMap: Map<String, Song> = emptyMap()
    private var loaded = false

    private fun fxOf(o: JSONObject?): Fx? {
        if (o == null) return null
        var eq: List<Int>? = null
        val a = o.optJSONArray("eq")
        if (a != null) eq = List(a.length()) { Math.round(a.optDouble(it, 0.0)).toInt() }
        val sp = if (o.has("space")) o.optString("space") else null
        val mx = if (o.has("mix")) o.optInt("mix") else null
        val ds = if (o.has("dist")) o.optInt("dist") else null
        val sw = if (o.has("sway")) o.optInt("sway") else null
        val cp = if (o.has("comp")) o.optString("comp") else null
        return Fx(eq, sp, mx, ds, sw, cp)
    }

    fun load(c: Context) {
        if (loaded) return
        val txt = c.assets.open("catalog.json").bufferedReader().use { it.readText() }
        val d = JSONObject(txt)
        sections = d.getJSONArray("sections").let { a -> List(a.length()) { val o = a.getJSONObject(it); Sec(o.getString("name"), o.getString("icon"), o.optDouble("hue", 200.0).toFloat()) } }
        defs = d.getJSONArray("defs").let { a -> List(a.length()) { val o = a.getJSONObject(it); Def(o.getString("id"), o.getString("name"), o.getString("section"), o.optString("icon"), o.optDouble("hue", 200.0).toFloat()) } }
        songs = d.getJSONArray("music").let { a -> List(a.length()) { val o = a.getJSONObject(it); Song(o.getString("id"), o.getString("name"), o.getString("sub"), o.getString("file"), o.optDouble("g", 1.0).toFloat(), o.optInt("dur", 0), o.optBoolean("loop", false)) } }
        subs = d.getJSONArray("msubs").let { a -> List(a.length()) { a.getString(it) } }
        presets = d.getJSONArray("presets").let { a ->
            List(a.length()) {
                val o = a.getJSONObject(it)
                val so = o.getJSONObject("s")
                val m = HashMap<String, Int>()
                val ks = so.keys()
                while (ks.hasNext()) { val k = ks.next(); m[k] = so.optInt(k, 40) }
                Preset(o.getString("name"), o.optString("cat"), o.optString("desc"), m, fxOf(o.optJSONObject("fx")))
            }
        }
        pcats = d.getJSONArray("pcat").let { a -> List(a.length()) { val o = a.getJSONObject(it); Pair(o.getString("name"), o.optDouble("hue", 200.0).toFloat()) } }
        fxps = d.optJSONArray("fxp")?.let { a ->
            List(a.length()) { val t = a.getJSONArray(it); FxPreset(t.getString(0), t.getString(1), fxOf(t.getJSONObject(2)) ?: Fx(null, null, null)) }
        } ?: emptyList()
        spaces = d.getJSONArray("space").let { a -> List(a.length()) { a.getString(it) } }
        defMap = defs.associateBy { it.id }
        songMap = songs.associateBy { it.id }
        loaded = true
    }
}
