package id.my.philiaspace.philook.inti

/** Penulis JSON kecil. [Mentah] disisipkan apa adanya (isi kamus memang sudah JSON). */
class Mentah(val s: String)

fun json(v: Any?): String = StringBuilder().also { tulis(it, v) }.toString()

private fun tulis(o: StringBuilder, v: Any?) {
    when (v) {
        null -> o.append("null")
        is Mentah -> o.append(v.s)
        is Boolean -> o.append(v)
        is Float -> o.append(Math.round(v * 1000) / 1000.0)
        is Double -> o.append(Math.round(v * 1000) / 1000.0)
        is Number -> o.append(v)
        is Map<*, *> -> {
            o.append('{'); var n = 0
            for ((k, x) in v) { if (x == null) continue; if (n++ > 0) o.append(','); kutip(o, k.toString()); o.append(':'); tulis(o, x) }
            o.append('}')
        }
        is Iterable<*> -> { o.append('['); v.forEachIndexed { i, x -> if (i > 0) o.append(','); tulis(o, x) }; o.append(']') }
        is FloatArray -> tulis(o, v.asIterable())
        is IntArray -> tulis(o, v.asIterable())
        else -> kutip(o, v.toString())
    }
}

private fun kutip(o: StringBuilder, s: String) {
    o.append('"')
    for (c in s) when {
        c == '"' || c == '\\' -> o.append('\\').append(c)
        c < ' ' || c == '\u2028' || c == '\u2029' -> o.append("\\u%04x".format(c.code))
        else -> o.append(c)
    }
    o.append('"')
}

/** Pembaca JSON kecil untuk isi kamus sendiri: objek menjadi Map, larik menjadi List, angka menjadi Double. */
fun bacaJson(s: String): Any? {
    var i = 0; fun lewati() { while (s[i] <= ' ') i++ }
    fun kutipan(): String { val o = StringBuilder(); i++; while (s[i] != '"') { if (s[i] == '\\') { i++; when (s[i]) { 'n' -> o.append('\n'); 't' -> o.append('\t'); 'r' -> o.append('\r'); 'b' -> o.append('\b'); 'f' -> o.append('\u000c'); 'u' -> { o.append(s.substring(i + 1, i + 5).toInt(16).toChar()); i += 4 }; else -> o.append(s[i]) } } else o.append(s[i]); i++ }; i++; return o.toString() }
    fun nilai(): Any? {
        lewati()
        return when (s[i]) {
            '{' -> LinkedHashMap<String, Any?>().also { o -> i++; lewati(); while (s[i] != '}') { val k = kutipan(); lewati(); i++; o[k] = nilai(); lewati(); if (s[i] == ',') i++; lewati() }; i++ }
            '[' -> ArrayList<Any?>().also { o -> i++; lewati(); while (s[i] != ']') { o.add(nilai()); lewati(); if (s[i] == ',') i++; lewati() }; i++ }
            '"' -> kutipan()
            't' -> { i += 4; true }; 'f' -> { i += 5; false }; 'n' -> { i += 4; null }
            else -> { val a = i; while (i < s.length && (s[i].isLetterOrDigit() || s[i] in "+-.")) i++; s.substring(a, i).toDouble() }
        }
    }
    return nilai()
}
