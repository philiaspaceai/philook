// Merakit kamus.db dari rilis Jitendex JP-ID dan JLPT terbaru, ditambah nada dan kekerapan di alat/sumber.
//   node alat/rakit.mjs <kamus.db> <folder gambar>
// Rilisnya dicari seperti di Yomitan: index.json menyebut nomor revisi dan alamat unduhannya.
// Gagal dengan pesan jelas kalau ada yang janggal, supaya data rusak tidak pernah diterbitkan.
import {existsSync, mkdirSync, readFileSync, unlinkSync, writeFileSync} from 'node:fs';
import {join} from 'node:path';
import {DatabaseSync} from 'node:sqlite';
import {deflateRawSync, gunzipSync} from 'node:zlib';
import {bukaZip} from './zip.mjs';
import {pembuatIsi} from './ringkas-isi.mjs';

const [DB, GAMBAR] = process.argv.slice(2), PER_BLOK = 32;
const pastikan = (syarat, pesan) => { if (!syarat) throw new Error(`Data ditolak: ${pesan}`); };
const hira = (s) => s.replace(/[ァ-ヶ]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 96));
const kunci = (kata, baca) => `${kata}\t${hira(baca || kata)}`;
const tambahKe = (peta, k, v) => { const s = peta.get(k); if (s) s.push(v); else peta.set(k, [v]); };

/* ---------- unduh ---------- */
async function ambil(url) {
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
async function rilis(repo) {
    const indeks = JSON.parse(await ambil(`https://github.com/philiaspaceai/${repo}/releases/latest/download/index.json`));
    const zip = bukaZip(await ambil(indeks.downloadUrl)), isi = zip.json('index.json');
    pastikan(isi.format === 3 && isi.revision === indeks.revision, `isi zip ${repo} (${isi.revision}) tidak sama dengan index.json (${indeks.revision})`);
    return {...zip, revisi: isi.revision};
}
const [kamus, rilisJlpt] = await Promise.all([rilis('jitendex-jp-id'), rilis('jidict-frequency-yomitan')]);
console.log(`Jitendex JP-ID ${kamus.revisi}, JLPT ${rilisJlpt.revisi}`);

/* ---------- entri ---------- */
const {buat, catat} = pembuatIsi(), entri = [], alih = [], isiUnik = new Map(), daftarIsi = [];
for (const nama of kamus.nama.filter((n) => /^term_bank_\d+\.json$/.test(n))) {
    for (const [kata, baca, tanda, aturan, skor, glosarium, seq] of kamus.json(nama)) {
        const isi = buat(glosarium);
        if (isi.alih) { alih.push([kata, ...isi.alih]); continue; }
        const s = JSON.stringify(isi); let id = isiUnik.get(s);
        if (id === undefined) { id = daftarIsi.length; isiUnik.set(s, id); daftarIsi.push(s); }
        entri.push({kata, baca: baca || kata, tanda: tanda.replaceAll('\u00a0', ' ').trim(), aturan, skor, seq, isi: id});
    }
}
isiUnik.clear();
const asing = [...catat.asing.values()].reduce((a, b) => a + b, 0);
if (asing) console.warn('Struktur yang belum dikenal:', Object.fromEntries(catat.asing));
pastikan(entri.length > 250_000 && alih.length > 100_000, 'jumlah entri jauh di bawah normal');
pastikan(asing < entri.length / 1000, 'terlalu banyak struktur yang belum dikenal');

/* ---------- nada, kekerapan, JLPT ---------- */
const tabel = (nama) => gunzipSync(readFileSync(new URL(`./sumber/${nama}.tsv.gz`, import.meta.url))).toString().trimEnd().split('\n').map((x) => x.split('\t'));
const nada = new Map(tabel('nada').map(([kata, baca, posisi]) => [`${kata}\t${baca}`, posisi]));
// Dua peringkat: saat ditulis seperti biasa, dan saat ditulis dengan kana saja.
const sering = new Map(tabel('kekerapan').map(([kata, baca, biasa, kana]) => [`${kata}\t${baca}`, [+biasa || null, +kana || null]]));
const jlpt = new Map();
for (const n of rilisJlpt.nama.filter((x) => x.startsWith('term_meta_bank'))) {
    for (const [kata, , d] of rilisJlpt.json(n)) {
        const level = Number(/N([1-5])/.exec((d.frequency ?? d).displayValue)?.[1]), k = kunci(kata, d.reading);
        pastikan(level, `level JLPT tidak dikenali untuk ${kata}`);
        jlpt.set(k, Math.max(level, jlpt.get(k) ?? 0)); // kalau dobel, pakai level termudah
    }
}
pastikan(nada.size > 80_000 && sering.size > 150_000 && jlpt.size > 12_000, `data pelengkap kurang (${nada.size}/${sering.size}/${jlpt.size})`);

/* ---------- halaman: satu untuk tiap pasangan kata + bacaan ---------- */
const halaman = new Map(), perSeq = new Map();
for (const e of entri) {
    const k = `${e.kata}\t${e.baca}`; let h = halaman.get(k);
    if (!h) { h = {id: halaman.size + 1, kata: e.kata, baca: e.baca, entri: []}; halaman.set(k, h); }
    e.hal = h; h.entri.push(e); tambahKe(perSeq, e.seq, e);
}
const semua = [...halaman.values()];
for (const h of semua) {
    h.entri.sort((a, b) => b.skor - a.skor || a.seq - b.seq);
    const k = kunci(h.kata, h.baca), [biasa, kana] = sering.get(k) ?? [null, null];
    h.jpdb = h.kata === h.baca ? kana ?? biasa : biasa ?? kana;
    h.jlpt = jlpt.get(k) ?? null; h.nada = nada.get(k) ?? null; h.umum = h.entri.some((e) => e.tanda.includes('★'));
}
// Kata di daftar JLPT yang ditulis dengan kana ikut ke kata berkanji, asal bacaannya hanya milik satu kata.
const terpakai = new Set(semua.filter((h) => h.jlpt).map((h) => kunci(h.kata, h.baca))), pemilik = new Map();
for (const h of semua) { const b = hira(h.baca); if (!pemilik.has(b)) pemilik.set(b, new Set()); pemilik.get(b).add(h.entri[0].seq); }
for (const [k, level] of jlpt) {
    const [kata, baca] = k.split('\t');
    if (terpakai.has(k) || hira(kata) !== baca || pemilik.get(baca)?.size !== 1) continue;
    const h = perSeq.get([...pemilik.get(baca)][0]).map((e) => e.hal).filter((x) => hira(x.baca) === baca).sort((a, b) => b.entri[0].skor - a.entri[0].skor)[0];
    h.jlpt ||= level;
}
// `utama` menunjuk ejaan yang paling lazim dari kata yang sama.
for (const h of semua) h.utama = perSeq.get(h.entri[0].seq).reduce((a, b) => (b.skor > a.skor || (b.skor === a.skor && (b.hal.jpdb ?? 1e9) < (a.hal.jpdb ?? 1e9)) ? b : a)).hal;
for (const h of semua) if (h.utama.utama !== h.utama) h.utama = h;

/* ---------- rujukan antar kata: tunjuk langsung ke halaman yang ada ---------- */
const kelompok = (dari) => {
    const m = new Map(); for (const h of semua) tambahKe(m, dari(h), h);
    for (const s of m.values()) s.sort((a, b) => b.umum - a.umum || (a.jpdb ?? 1e9) - (b.jpdb ?? 1e9) || a.id - b.id);
    return m;
};
const lewatKata = kelompok((h) => h.kata), lewatBaca = kelompok((h) => h.baca), lewatAlih = new Map(alih.map(([kata, ke, baca]) => [kata, `${ke}\t${baca}`]));
const lebarPenuh = (s) => s.replace(/[!-~]/g, (c) => String.fromCharCode(c.charCodeAt(0) + 0xfee0));
const cari = (kata, baca) => {
    for (const k of [kata, lebarPenuh(kata)]) {
        const h = halaman.get(`${k}\t${baca ?? k}`) ?? lewatKata.get(k)?.[0] ?? halaman.get(lewatAlih.get(k)) ?? lewatBaca.get(k)?.[0];
        if (h) return h;
    }
    return null;
};
daftarIsi.forEach((s, i) => {
    if (!s.includes('"rujukan"')) return;
    const isi = JSON.parse(s);
    for (const r of isi.grup.flatMap((g) => g.makna.flatMap((m) => m.rujukan ?? []))) {
        const h = cari(r.kata, r.baca);
        if (!h) { r.putus = 1; continue; }
        r.kata = h.kata; if (h.baca === h.kata) delete r.baca; else r.baca = h.baca;
    }
    daftarIsi[i] = JSON.stringify(isi);
});

/* ---------- tulis ---------- */
if (existsSync(DB)) unlinkSync(DB);
const db = new DatabaseSync(DB);
db.exec(`pragma journal_mode=off; pragma synchronous=off;
create table info(kunci text primary key, nilai text) without rowid;
create table halaman(id integer primary key, kata text, baca text, umum int, jlpt int, jpdb int, pitch text, utama int, arti text, kelas text);
create table entri(hal int, urut int, tanda text, aturan text, isi int, primary key(hal, urut)) without rowid;
create table alih(kata text, ke text, baca text);
create table blok(id integer primary key, data blob);
begin`);
const sisip = (t, n) => db.prepare(`insert into ${t} values(${Array(n).fill('?').join(',')})`);
const [iI, iH, iE, iA, iB] = [sisip('info', 2), sisip('halaman', 10), sisip('entri', 5), sisip('alih', 3), sisip('blok', 2)];
for (const h of semua) {
    const isi = JSON.parse(daftarIsi[h.entri[0].isi]), arti = isi.grup.flatMap((g) => g.makna.map((m) => m.arti[0])).filter(Boolean).slice(0, 3).join('; ');
    iH.run(h.id, h.kata, h.baca === h.kata ? null : h.baca, h.umum ? 1 : 0, h.jlpt, h.jpdb, h.nada, h.utama === h ? null : h.utama.id, arti || isi.konsep || '', (isi.grup[0]?.kelas ?? []).join('|'));
    h.entri.forEach((e, i) => iE.run(h.id, i, e.tanda || null, e.aturan || null, e.isi));
}
for (const a of alih) iA.run(...a);
for (let i = 0; i < daftarIsi.length; i += PER_BLOK) iB.run(i / PER_BLOK, deflateRawSync(daftarIsi.slice(i, i + PER_BLOK).join('\n'), {level: 9}));
for (const x of Object.entries({revisi: kamus.revisi, revisiJlpt: rilisJlpt.revisi, jumlahEntri: String(entri.length + alih.length), perBlok: String(PER_BLOK)})) iI.run(...x);
db.exec('commit');

/* ---------- periksa dengan kata yang jawabannya sudah pasti ---------- */
const satu = (kata, baca) => db.prepare('select * from halaman where kata=? and coalesce(baca,kata)=?').get(kata, baca), taberu = satu('食べる', 'たべる');
pastikan(taberu?.umum === 1 && taberu.jlpt === 5 && taberu.pitch === '2' && taberu.jpdb < 1000 && taberu.arti.includes('makan'), `食べる tidak sesuai: ${JSON.stringify(taberu)}`);
pastikan(satu('空', 'そら') && satu('空', 'から'), '空 kehilangan salah satu bacaannya');
db.close();

mkdirSync(GAMBAR, {recursive: true});
const gambar = kamus.nama.filter((n) => n.startsWith('jitendex/graphics/') && !n.endsWith('/'));
for (const n of gambar) writeFileSync(join(GAMBAR, n.split('/').pop()), kamus.baca(n));
console.log(`${semua.length} halaman, ${entri.length} entri, ${alih.length} pengalihan, ${gambar.length} gambar`);
