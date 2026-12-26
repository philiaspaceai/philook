import {crc32, inflateRawSync} from 'node:zlib';

/** Unduh sebuah alamat, dicoba sampai empat kali. */
export async function ambil(url) {
    for (let coba = 1; ; coba++) {
        try {
            const r = await fetch(url, {signal: AbortSignal.timeout(120_000)});
            if (!r.ok) throw new Error(`HTTP ${r.status}`);
            return Buffer.from(await r.arrayBuffer());
        } catch (e) {
            if (coba === 4) throw new Error(`Gagal mengunduh ${url}: ${e.message}`);
            await new Promise((s) => { setTimeout(s, 2000 * coba); });
        }
    }
}

// Pembaca zip kecil: cukup untuk zip kamus Yomitan (stored/deflate, tanpa zip64).
export function bukaZip(buf) {
    let akhir = buf.length - 22;
    while (akhir >= 0 && buf.readUInt32LE(akhir) !== 0x06054b50) { akhir--; }
    if (akhir < 0) { throw new Error('Bukan berkas zip yang utuh'); }
    const berkas = new Map();
    let p = buf.readUInt32LE(akhir + 16);
    for (let i = buf.readUInt16LE(akhir + 10); i > 0; i--) {
        if (buf.readUInt32LE(p) !== 0x02014b50) { throw new Error('Direktori zip rusak'); }
        const nama = buf.toString('utf8', p + 46, p + 46 + buf.readUInt16LE(p + 28));
        berkas.set(nama, {
            metode: buf.readUInt16LE(p + 10), crc: buf.readUInt32LE(p + 16),
            padat: buf.readUInt32LE(p + 20), utuh: buf.readUInt32LE(p + 24), letak: buf.readUInt32LE(p + 42),
        });
        p += 46 + buf.readUInt16LE(p + 28) + buf.readUInt16LE(p + 30) + buf.readUInt16LE(p + 32);
    }
    const baca = (nama) => {
        const b = berkas.get(nama);
        if (!b) { throw new Error(`${nama} tidak ada di dalam zip`); }
        const awal = b.letak + 30 + buf.readUInt16LE(b.letak + 26) + buf.readUInt16LE(b.letak + 28);
        const mentah = buf.subarray(awal, awal + b.padat);
        const isi = b.metode === 0 ? mentah : inflateRawSync(mentah);
        if (isi.length !== b.utuh) { throw new Error(`${nama} terpotong`); }
        if (crc32(isi) !== b.crc) { throw new Error(`Checksum ${nama} tidak cocok`); }
        return isi;
    };
    return {nama: [...berkas.keys()], baca, json: (nama) => JSON.parse(baca(nama).toString('utf8'))};
}
