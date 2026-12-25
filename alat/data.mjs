// Menyusun bahan kamus PhiLook dari kamus.db milik Jitendex ID.
//   WEB=<folder jitendex-jp-id-web> BUDOUX=<folder berisi node_modules/budoux> node alat/data.mjs <folder hasil>
// Hasil: halaman.bin, isi.bin, urut-*.bin, katamata.bin, info.json, dan banku/ (bahan zip Yomitan untuk mesin hoshidicts).
import {mkdirSync, writeFileSync} from 'node:fs';
import {join} from 'node:path';
import {siapkan, titikPatah, patahBaca, romaji, rom} from './baris.mjs';

const KE = process.argv[2]; mkdirSync(join(KE, 'banku'), {recursive: true});
const S = siapkan(), d = S.d;
const hira = (s) => s.replace(/[ァ-ヶ]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 96));
// Ejaan romaji yang longgar (toukyou = tokyo, koohii = kohi), supaya orang tidak harus hafal vokal panjang.
const lentur = (s) => s.toLowerCase().replace(/[^a-z0-9]/g, '').replace(/ou/g, 'o').replace(/([aiueo])\1+/g, '$1');
const TANDA = ['★', 'bentuk prioritas', 'bentuk tak beraturan', 'bentuk kanji lama', 'bacaan usang', 'bentuk jarang dipakai', 'bentuk ateji', 'bacaan khusus'];
const info = Object.fromEntries(d.prepare('select kunci, nilai from info').all().map((x) => [x.kunci, x.nilai]));

/* ---------- halaman ---------- */
const H = d.prepare('select * from halaman order by id').all(), E = new Map();
if (H.some((h, i) => h.id !== i + 1)) throw new Error('id halaman tidak berurutan');
for (const e of d.prepare('select hal, isi, tanda, aturan from entri order by hal, urut').all()) { if (!E.has(e.hal)) E.set(e.hal, []); E.get(e.hal).push(e); }
const bersih = (s) => (s ?? '').replace(/[\t\n]/g, ' ');
const patah = (t) => t.map(([i, c]) => `${i}:${c}`).join(' ');
const rek = [], kunciBaca = [], kunciRomaji = [];
for (const h of H) {
    const baca = h.baca ?? h.kata, T = titikPatah(S, h.kata);
    const t = [...h.kata].length > 8 ? T : [], u = baca !== h.kata && [...baca].length > 8 ? patahBaca(S, h.kata, baca, T) ?? [] : [];
    const r = romaji(S, h.kata, baca, (h.kelas ?? '').split('|').join(', ')) || rom(baca);
    const isi = (E.get(h.id) ?? []).map((e) => `${e.isi}:${TANDA.reduce((n, x, i) => n | ((e.tanda ?? '').includes(x) ? 1 << i : 0), 0)}`).join('|');
    rek.push([h.kata, h.baca ?? '', h.arti, h.kelas, h.umum, h.jlpt ?? '', h.jpdb ?? '', h.pitch ?? '', r, patah(t), patah(u), isi, h.utama ?? ''].map((x) => bersih(String(x ?? ''))).join('\t'));
    kunciBaca.push(hira(baca)); kunciRomaji.push(lentur(r));
}
const paket = (nama, potongan) => { // u32 n, u32 offset[n+1], isi
    const b = potongan.map((x) => Buffer.isBuffer(x) ? x : Buffer.from(x)), k = Buffer.alloc(8 + 4 * b.length); let o = 0;
    k.writeUInt32LE(b.length, 0); b.forEach((x, i) => { k.writeUInt32LE(o, 4 + 4 * i); o += x.length; }); k.writeUInt32LE(o, 4 + 4 * b.length);
    writeFileSync(join(KE, nama), Buffer.concat([k, ...b])); return o;
};
console.log('halaman', H.length, (paket('halaman.bin', rek) / 1e6).toFixed(1) + ' MB');

/* ---------- urutan untuk saran ketikan ---------- */
const u32 = (nama, a) => writeFileSync(join(KE, nama), Buffer.from(Uint32Array.from(a).buffer));
const urut = (k) => H.map((_, i) => i).sort((a, b) => (k[a] < k[b] ? -1 : k[a] > k[b] ? 1 : a - b));
u32('urut-baca.bin', urut(kunciBaca)); u32('urut-romaji.bin', urut(kunciRomaji)); u32('urut-kata.bin', urut(H.map((h) => h.kata)));
u32('peringkat.bin', H.map((h) => Math.round((h.jpdb ?? (h.umum ? 30000 : 400000)) * (h.utama ? 3 : 1))));

/* ---------- isi lengkap: blok deflate, sama seperti di kamus.db ---------- */
const blok = d.prepare('select id, data from blok order by id').all(); if (blok.some((b, i) => b.id !== i)) throw new Error('blok bolong');
console.log('isi', blok.length, (paket('isi.bin', blok.map((b) => Buffer.from(b.data))) / 1e6).toFixed(1) + ' MB');

/* ---------- mesin hoshidicts ---------- */
const kunciHal = new Map(H.map((h) => [h.kata + '\t' + (h.baca ?? h.kata), h.id])), aturan = (id) => [...new Set((E.get(id) ?? []).flatMap((e) => (e.aturan ?? '').split(' ')).filter(Boolean))].join(' ');
const istilah = H.map((h) => [h.kata, h.baca ?? '', '', aturan(h.id), 0, h.id, h.id, '']); let luput = 0;
for (const a of d.prepare('select kata, ke, baca from alih').all()) {
    const id = kunciHal.get(a.ke + '\t' + a.baca); if (!id) { luput++; continue; }
    if (a.kata !== a.ke) istilah.push([a.kata, a.baca, '', aturan(id), 0, -id, id, '']);
}
writeFileSync(join(KE, 'banku/index.json'), JSON.stringify({title: 'philook', format: 3, revision: info.revisi}));
for (let i = 0, n = 1; i < istilah.length; i += 10000, n++) writeFileSync(join(KE, `banku/term_bank_${n}.json`), JSON.stringify(istilah.slice(i, i + 10000)));
console.log('istilah', istilah.length, 'alih tanpa tujuan', luput);

/* ---------- daftar kata untuk pembetul hasil baca foto ---------- */
const KJ = /[\u3400-\u9fff々]/, HR = /[\u3041-\u309f]/, W = new Map();
const taruh = (k, r) => { if (k.length === [...k].length && (!W.has(k) || W.get(k) > r)) W.set(k, r); };
for (const h of H) {
    const k = h.kata.normalize('NFKC').replaceAll('・', ''), r = Math.log(h.jpdb || (h.umum ? 30000 : 400000));
    if (k.length <= 16) taruh(k, r);
    // Pangkal kata kerja/sifat supaya bentuk konjugasinya ikut dikenali.
    if (k.length > 1 && /verba|adjektiva-i/.test(h.kelas ?? '') && HR.test(k.at(-1)) && KJ.test(k)) taruh(k.slice(0, -1), r + .8);
}
for (const x of 'は が を に へ と で も の や か から まで より など です ます した して する ください でした ました ません あり ある ない いる います って では には とは ための による について において'.split(' ')) taruh(x, 3);
const w = [...W].filter(([k]) => k && (k.length > 1 || KJ.test(k) || 'はがをにへとでものやか'.includes(k))).sort((a, b) => (a[0] < b[0] ? -1 : 1));
const kep = Buffer.alloc(8 + 4 * w.length), harga = Buffer.alloc(2 * w.length); let o = 0;
kep.writeUInt32LE(w.length, 0); w.forEach(([k, r], i) => { kep.writeUInt32LE(o, 4 + 4 * i); o += k.length; harga.writeUInt16LE(Math.round(r * 4000), 2 * i); }); kep.writeUInt32LE(o, 4 + 4 * w.length);
writeFileSync(join(KE, 'katamata.bin'), Buffer.concat([kep, harga, Buffer.from(w.map((x) => x[0]).join(''), 'utf16le')]));
console.log('kata mata', w.length);
writeFileSync(join(KE, 'info.json'), JSON.stringify({revisi: info.revisi, jlpt: info.revisiJlpt, halaman: H.length, entri: +info.jumlahEntri, perBlok: +info.perBlok}));
