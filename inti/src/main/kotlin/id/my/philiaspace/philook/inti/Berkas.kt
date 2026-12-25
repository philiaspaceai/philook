package id.my.philiaspace.philook.inti

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/** Tempat bahan bawaan (kamus dan model). Di HP isinya dibaca langsung dari dalam APK. */
interface Berkas {
    /** Buffer langsung (direct), urutan little endian. */
    fun buka(nama: String): ByteBuffer
    /** Isi berkas kecil. */
    fun baca(nama: String): ByteArray
    /** Siapkan folder yang bisa dibaca mesin hoshidicts. */
    fun folderMesin(): String
}

/** Bahan dari folder biasa, dipakai di komputer. */
class BerkasFolder(private val akar: File) : Berkas {
    override fun buka(nama: String): ByteBuffer = RandomAccessFile(File(akar, nama), "r").use {
        it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()).order(ByteOrder.LITTLE_ENDIAN)
    }
    override fun baca(nama: String) = File(akar, nama).readBytes()
    override fun folderMesin(): String {
        val f = File(akar, "kamus")
        val sah = File(f, ".hoshidicts_1"); if (!sah.exists()) sah.createNewFile()
        val index = File(f, "index.json"); if (!index.exists()) File(f, "mesin.json").copyTo(index)
        return f.path
    }
}

/** Kumpulan potongan: u32 jumlah, u32 batas[jumlah+1], lalu isinya. */
class Paket(b: ByteBuffer) {
    private val b: ByteBuffer = b.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    val jumlah = this.b.getInt(0)
    private val awal = 8 + 4 * jumlah
    fun bita(i: Int): ByteArray {
        val a = b.getInt(4 + 4 * i); val z = b.getInt(8 + 4 * i)
        val o = ByteArray(z - a); val d = b.duplicate(); (d as java.nio.Buffer).position(awal + a); d.get(o); return o
    }
    fun teks(i: Int) = String(bita(i), Charsets.UTF_8)
}

class Angka(b: ByteBuffer) {
    private val b: ByteBuffer = b.duplicate().order(ByteOrder.LITTLE_ENDIAN)
    val jumlah = this.b.capacity() / 4
    operator fun get(i: Int) = b.getInt(4 * i)
}
