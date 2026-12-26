// Menyusun data kanji dari rilis KANJIDIC JP-ID, ditambah kata-kata lazim yang memakai tiap kanji.
//   node alat/kanji.mjs <folder kamus> [berkas zip yang sudah ada]
// Folder kamus harus sudah berisi halaman.bin dan peringkat.bin. Hasilnya kanji.bin, dibaca KamusKanji.kt.
import {readFileSync, writeFileSync} from 'node:fs';
import {join} from 'node:path';
import {ambil, bukaZip} from './zip.mjs';

const [KAMUS, LOKAL] = process.argv.slice(2), RILIS = 'https://github.com/philiaspaceai/kanjidic-jp-id/releases/latest/download/index.json', KATA = 24;
const pastikan = (syarat, pesan) => { if (!syarat) throw new Error(`Data kanji ditolak: ${pesan}`); };
const zip = bukaZip(LOKAL ? readFileSync(LOKAL) : await ambil(JSON.parse(await ambil(RILIS)).downloadUrl));
const K = zip.nama.filter((n) => /^kanji_bank_\d+\.json$/.test(n)).flatMap((n) => zip.json(n));
pastikan(K.length > 10_000 && K.every((x) => x[0] && x[4].length && x[5].strokes), 'jumlah atau bentuknya janggal');

// Kata yang memakai tiap kanji, dari yang paling sering dipakai. Ejaan sampingan dilewati.
const b = readFileSync(join(KAMUS, 'halaman.bin')), r = readFileSync(join(KAMUS, 'peringkat.bin')), n = b.readUInt32LE(0), awal = 8 + 4 * n, dipakai = new Map(K.map((x) => [x[0], []]));
for (let i = 0; i < n; i++) {
    const f = b.toString('utf8', awal + b.readUInt32LE(4 + 4 * i), awal + b.readUInt32LE(8 + 4 * i)).split('\t'); if (f[12]) continue;
    for (const c of new Set(f[0])) dipakai.get(c)?.push([r.readUInt32LE(4 * i), i, f[0], f[1]]);
}
const rapi = (s) => String(s ?? '').replace(/[\t\n]/g, ' ').trim();
const baris = K.sort((a, z) => (a[0] < z[0] ? -1 : 1)).map(([k, on, kun, tanda, arti, d]) => Buffer.from([k, on, kun, arti.join('; '), d.strokes, d.grade, tanda, d.freq,
    dipakai.get(k).sort((a, z) => a[0] - z[0] || a[1] - z[1]).slice(0, KATA).map((x) => `${x[2]}/${x[3]}`).join('|')].map(rapi).join('\t')));
const kep = Buffer.alloc(8 + 4 * baris.length); let o = 0; kep.writeUInt32LE(baris.length, 0); baris.forEach((x, i) => { kep.writeUInt32LE(o, 4 + 4 * i); o += x.length; }); kep.writeUInt32LE(o, 4 + 4 * baris.length);
writeFileSync(join(KAMUS, 'kanji.bin'), Buffer.concat([kep, ...baris]));
console.log(`KANJIDIC JP-ID ${zip.json('index.json').revision}: ${K.length} kanji, ${[...dipakai.values()].filter((x) => x.length).length} dipakai di kosakata, ${(o / 1e6).toFixed(1)} MB`);
