// Menyusun kamus nama (tempat, orang, perusahaan, ...) dari rilis JMnedict JP-ID.
//   node alat/nama.mjs <folder hasil> [berkas zip yang sudah ada]
// Hasil: isi.bin, kunci.bin, saring.bin, urut-baca.bin, info.json. Dibaca oleh KamusNama.kt.
import {mkdirSync, readFileSync, writeFileSync} from 'node:fs';
import {join} from 'node:path';
import {deflateRawSync} from 'node:zlib';
import {bukaZip} from './zip.mjs';

const [KE, LOKAL] = process.argv.slice(2), PER_BLOK = 64, RILIS = 'https://github.com/philiaspaceai/jmnedict-jp-id/releases/latest/download/index.json';
const pastikan = (syarat, pesan) => { if (!syarat) throw new Error(`Data nama ditolak: ${pesan}`); };
const hira = (s) => s.replace(/[ァ-ヶ]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 96));
const banding = (a, b) => (a < b ? -1 : a > b ? 1 : 0);
async function ambil(url) {
    for (let coba = 1; ; coba++) {
        try { const r = await fetch(url, {signal: AbortSignal.timeout(120_000)}); if (!r.ok) throw new Error(`HTTP ${r.status}`); return Buffer.from(await r.arrayBuffer()); } catch (e) {
            if (coba === 4) throw new Error(`Gagal mengunduh ${url}: ${e.message}`); await new Promise((s) => { setTimeout(s, 2000 * coba); });
        }
    }
}
const zip = bukaZip(LOKAL ? readFileSync(LOKAL) : await ambil(JSON.parse(await ambil(RILIS)).downloadUrl)), indeks = zip.json('index.json');

const N = [];
for (const b of zip.nama.filter((n) => /^term_bank_\d+\.json$/.test(n))) for (const [kata, baca, jenis, , nilai, arti] of zip.json(b)) N.push({kata, baca: baca || kata, jenis, nilai, arti: arti.join('; ').replace(/[\t\n]/g, ' ')});
pastikan(N.length > 600_000 && N.every((x) => x.kata && x.jenis && x.arti), 'jumlah atau bentuknya janggal');

// Seberapa dikenal sebuah nama: berapa banyak nama lain yang diawali atau diakhiri olehnya. Dipakai untuk mengurutkan hasil ketikan.
const ada = new Set(N.map((x) => x.kata)), dalam = new Map();
for (const k of ada) for (let i = 1; i < k.length; i++) for (const w of [k.slice(0, i), k.slice(i)]) if (w.length > 1 && ada.has(w)) dalam.set(w, (dalam.get(w) ?? 0) + 1);
for (const x of N) x.kenal = Math.max(0, Math.round(4 * Math.log2(1 + (dalam.get(x.kata) ?? 0))) + 4 * x.nilai);
N.sort((a, b) => banding(a.kata, b.kata) || b.nilai - a.nilai || banding(a.baca, b.baca));

mkdirSync(KE, {recursive: true});
const paket = (nama, b) => { // u32 n, u32 offset[n+1], isi
    const k = Buffer.alloc(8 + 4 * b.length); let o = 0; k.writeUInt32LE(b.length, 0); b.forEach((x, i) => { k.writeUInt32LE(o, 4 + 4 * i); o += x.length; }); k.writeUInt32LE(o, 4 + 4 * b.length); writeFileSync(join(KE, nama), Buffer.concat([k, ...b]));
};
const blok = []; for (let i = 0; i < N.length; i += PER_BLOK) blok.push(N.slice(i, i + PER_BLOK));
paket('isi.bin', blok.map((b) => deflateRawSync(b.map((x) => [x.kata, x.baca === x.kata ? '' : x.baca, x.jenis, x.arti, x.kenal || ''].join('\t')).join('\n'), {level: 9})));
paket('kunci.bin', blok.map((b) => Buffer.from(b[0].kata)));
writeFileSync(join(KE, 'urut-baca.bin'), Buffer.from(Uint32Array.from(N.map((x, i) => [hira(x.baca), i]).sort((a, b) => banding(a[0], b[0]) || a[1] - b[1]).map((x) => x[1])).buffer));
// Saringan Bloom, supaya tulisan yang bukan nama tidak perlu dicari. Rumusnya sama dengan KamusNama.kt.
const bit = ada.size * 12, saring = Buffer.alloc(Math.ceil(bit / 8));
for (const k of ada) { let h = 0, g = 7; for (let i = 0; i < k.length; i++) { h = Math.imul(h, 31) + k.charCodeAt(i) | 0; g = Math.imul(g ^ k.charCodeAt(i), 0x01000193); } for (let j = 0; j < 8; j++) { const p = ((h + Math.imul(j, g) + j * j) >>> 0) % (saring.length * 8); saring[p >> 3] |= 1 << (p & 7); } }
writeFileSync(join(KE, 'saring.bin'), saring);
writeFileSync(join(KE, 'info.json'), JSON.stringify({revisi: indeks.revision, nama: N.length, perBlok: PER_BLOK}));
console.log(`JMnedict JP-ID ${indeks.revision}: ${N.length} nama, ${ada.size} tulisan`);
