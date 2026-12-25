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
