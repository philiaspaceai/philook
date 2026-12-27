package id.my.philiaspace.philook.yomiwake

import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.util.zip.InflaterInputStream

/**
 * Bobot Yomiwake. Tiap ciri di-hash ke salah satu dari 2^23 laci berukuran satu bait.
 *
 * Berkasnya dibuat pelatih di repo yomiwake: "YOMI", versi, skala, bias, daftar golongan kata, bentuk konjugasi terluar, kata
 * berbobot sendiri, dan kata berbacaan ganda, lalu semua laci (dikompres deflate).
 */
internal class Model(berkas: ByteArray) {
    val bobot = ByteArray(1 shl BIT)
    /** Pengurang nilai tiap potongan, dalam satuan bobot. */
    val bias: Int
    val skala: Float
    val golongan: List<String>; val luar: List<String>; val sendiri: IntArray; val ganda: IntArray

    init {
        val d = DataInputStream(ByteArrayInputStream(berkas))
        check(d.readInt() == 0x594f4d49 && d.readInt() == 1) { "bukan model Yomiwake" }
        skala = d.readFloat(); bias = Math.round(d.readFloat() * skala)
        golongan = List(d.readInt()) { d.readUTF() }; luar = List(d.readInt()) { d.readUTF() }
        sendiri = IntArray(d.readInt()) { d.readInt() }.apply { sort() }; ganda = IntArray(d.readInt()) { d.readInt() }.apply { sort() }
        DataInputStream(InflaterInputStream(d, java.util.zip.Inflater(), 1 shl 16)).use { it.readFully(bobot) }
    }

    companion object {
        const val BIT = 23
        /** Jauhnya konteks yang dibaca untuk memilih bacaan, dalam huruf. */
        const val KONTEKS = 10

        fun laci(jenis: Int, a: Int, b: Int): Int {
            var x = jenis * -0x61c8864680b583ebL + a * -0x3d4d51c2d82b14b1L; x = x xor (x ushr 29)
            x = (x + b) * -0x40a7b892e31b1a47L; x = x xor (x ushr 32)
            x *= -0x6b2fb644ecceee15L; x = x xor (x ushr 29)
            return (x ushr (64 - BIT)).toInt()
        }
        fun laci(jenis: Int, a: Int, b: Int, c: Int) = laci(jenis, a, b * 1000003 + c * 7919 + 17)
    }
}
