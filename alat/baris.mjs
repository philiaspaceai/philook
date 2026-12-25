// Mesin baris cerdas: mencari titik patah alami sebuah kata/ungkapan Jepang. Dipakai sekali saat data dibuat.
// Hasil untuk tiap kata: [[posisi, biaya], ...]; biaya 0 = sangat alami, makin besar makin janggal. Posisi yang tidak disebut = dilarang.
import {DatabaseSync} from 'node:sqlite';
import {createRequire} from 'node:module';
import {readFileSync} from 'node:fs';
import {resolve} from 'node:path';
import {LanguageTransformer} from './yomitan/language/language-transformer.js';
import {japaneseTransforms} from './yomitan/language/ja/japanese-transforms.js';
const mesin = new LanguageTransformer(); mesin.addDescriptor(japaneseTransforms);
const cocokAturan = (syarat, aturan) => syarat === 0 || (syarat & mesin.getConditionFlagsFromPartsOfSpeech((aturan ?? '').split(' '))) !== 0;
const {loadDefaultJapaneseParser} = createRequire(resolve(process.env.BUDOUX ?? '.', 'x.js'))('budoux');
const budoux = loadDefaultJapaneseParser();

const KT = /[\u30a1-\u30fa\u30fc-\u30ff]/, KJ = /[\u3400-\u9fff々〆ヶ〇]/, HR = /[\u3041-\u309f]/;
const PISAH = /[・＝=、。，,\s　＆&〜～：]/;
const TAK_DI_AWAL = /^[ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮヵヶーんン々・、。」）＝，：]/;
const semuaKT = (s) => [...s].every((c) => KT.test(c));
const semuaHR = (s) => [...s].every((c) => HR.test(c) || c === 'ー');
const hash = (s) => { let h = 7; for (const c of s) h = (h * 31 + c.codePointAt(0)) >>> 0; return h; };

// Kata tugas: menempel ke kata sebelumnya, jadi tidak boleh ada patah di depannya.
const TUGAS = new Set(('は が を に へ と で も の や か から まで より ば て ては ても でも など なり だ です だった でした な なら ならば ぞ よ ね さ し つつ ながら のみ だけ ばかり しか こそ さえ すら ほど くらい ぐらい ' +
    'からず からぬ かりけり かるべし たし たき たり だり けれど けど のに ので とも ども ず ぬ たる べき べからず べし らしい ごとし ごとく ごとき には では とは へは からは にも とも へと での への との からの までの よりも をも がら ずに ずつ って たら だら ます ません ました さん ちゃん さま くん どの ' +
    'にして にて について において による により によって によると として としては とともに と共に という と言う といえども といえば とすれば にとって に対する に対して に関する に基づく を以て をもって にも では でも じゃ じゃない だろう でしょう なのは なのに なので だの やら だが かも かな かしら まい そう そうな そうに みたい みたいな みたいに よう ような ように ようだ ようと ようとも とて てな たって').split(' '));
const HABIS_ALAMI = new Set('は が を に へ も から まで より ば には では とは にも ては ても でも つつ ながら ずに ず とも ども たら ので のに けど けれど なら ならば ように より よりも て って'.split(' '));
// Ungkapan berpartikel di tengah (目を付ける) tidak dianggap satu potongan, supaya bagian dalamnya terlihat.
const IDIOM = /^(もの|こと)[にがはを].|[\u3400-\u9fff々].*[をにがはと].|^ように./;
const PREDIKAT = /verba (godan|ichidan)|adjektiva-i/;
const BANTU = new Set('いる ある おる なる する くる いく ゆく おく しまう くれる もらう くださる ください いただく みる やる できる ない なし いない ならない いけない あり おり なり すぎる いたす いたします います あります ございます'.split(' '));

// Akhiran yang aman dijadikan batas pada nama spesies dan istilah teknis tanpa titik pemisah (dikurasi).
const EKOR = new Set(('オオトカゲ スズメダイ チョウチョウウオ コウモリ イソハゼ バタフライフィッシュ フクロウ ベニハゼ アザラシ アルマジロ キツネザル マングース ゴキブリ ハリネズミ ヤマネコ スズメバチ ギンザメ ペンギン モモンガ メンフクロウ オオカミ フエダイ トラザメ トガリネズミ オウギハクジラ オオコウモリ メジロザメ ヒキガエル ヘラザメ シュモクザメ ' +
    'サンショウウオ イノシシ ジェントルキツネザル カンガルー アナグマ シマウマ ムシクイ ドジョウ ビャクシン シャクナゲ アジサイ ミツスイ チョウザメ ジネズミ テングハギ ハタタテダイ ネコザメ ノウサギ ワラビー カワイルカ カマイルカ ウミガメ ライオン ゴムノキ アカガエル アマツバメ キツツキ ライチョウ カボチャ キンチャクダイ キツネベラ テンジクザメ ホシザメ フクロモモンガ カメムシ ヤドクガエル セミクジラ ' +
    'キクガシラコウモリ チョウチンアンコウ チョウゲンボウ ヤマアカガエル カツオブシムシ バンディクート ウォンバット カンムリカッコウ フィッシュ エンジェルフィッシュ ダムセルフィッシュ サージャンフィッシュ ウイルス ボックス システム グループ メディア ネットワーク コンピュータ コンピューター コンピューティング エレクトロニクス プロセッサ プロセッサー セラピー フルオロカーボン フェノール ステーション クロマトグラフィー ' +
    'コンプレックス コミュニケーション プログラミング マーケティング テクノロジー テクノロジスト アーティスト トレーニング イオン カッター ウィンドウ ターミネータ ナイフ フロア').split(' '));
// Potongan yang tampak seperti kata padahal cuma akhiran, jadi tidak boleh berdiri di awal baris.
const SEMU = new Set('レーション リング シップ ライク ネーション ティック スティック ティー マチック ティーン メンタル メトリック スタント ピューター ジュール トリック スティング ション チュール カリスト クリスト ホリック ソニック ロジカル メンタリズム キュレーション トラクト クリティカル メトリックス テックス リアリズム ミッション フォーメーション ラッピング プレゼンス'.split(' '));

export function siapkan(db, {lipat = -1, dari = 5} = {}) {
    const d = new DatabaseSync(db, {readOnly: true});
    const baris = d.prepare('select kata, baca, kelas, jpdb, umum, (select group_concat(aturan, \' \') from entri where hal = halaman.id) aturan from halaman').all();
    const kata = new Map(), baca = new Map(), titik = new Map(), bacaan = new Map();
    for (const x of baris) {
        const n = {peringkat: x.jpdb ?? (x.umum ? 30000 : 150000), kelas: x.kelas ?? '', aturan: x.aturan ?? ''};
        const a = kata.get(x.kata); if (!a || a.peringkat > n.peringkat) kata.set(x.kata, n); else a.aturan += ' ' + n.aturan;
        if (x.baca && x.baca !== x.kata) { const b = baca.get(x.baca); if (!b || b.peringkat > n.peringkat) baca.set(x.baca, n); }
        if (!bacaan.has(x.kata)) bacaan.set(x.kata, new Set()); bacaan.get(x.kata).add(x.baca ?? x.kata);
        if (x.kata.includes('・') && semuaKT(x.kata.replaceAll('・', ''))) titik.set(x.kata.replaceAll('・', ''), x.kata.split('・'));
    }
    // Pola katakana: seberapa sering sebuah potongan berdiri sendiri di antara titik.
    const hitung = new Map(); let total = 0;
    const unit = new Set(); const kenal = new Map(); // versi bertitik yang boleh dipakai
    for (const [utuh, bagian] of titik) {
        if (lipat >= 0 && hash(utuh) % dari === lipat) continue;
        if (!kata.has(utuh) && lipat >= 0 && hash(utuh) % dari === lipat) continue;
        kenal.set(utuh, bagian);
        for (const b of bagian) { unit.add(b); hitung.set(b, (hitung.get(b) ?? 0) + 1); total++; }
    }
    for (const [k, n] of kata) if (semuaKT(k) && k.length >= 2 && !titik.has(k)) { const t = n.peringkat < 5000 ? 3 : n.peringkat < 30000 ? 1.5 : .5; hitung.set(k, (hitung.get(k) ?? 0) + t); total += t; }
    return {d, baris, kata, baca, bacaan, titik, kenal, unit, hitung, total};
}

const biayaKT = (S, s) => {
    const n = [...s].length, c = S.hitung.get(s) ?? 0;
    if (!c) return Infinity;
    return Math.log(S.total / c) + (n === 1 ? 9 : n === 2 ? 5 : n === 3 ? 1.6 : 0);
};
export const SETEL = {ktA: +(process.env.KTA ?? 14), ktB: +(process.env.KTB ?? 1.2), ktSambung: .4};
// Kata benda formal: maknanya bergantung pada kata sebelumnya.
const FORMAL = new Set('うち こと もの もん ところ とき ため わけ はず まま ほう 方 上 中 内 時 事 物 者 所 よう ほど'.split(' '));

// Koreksi manual untuk kasus yang tidak bisa ditebak dengan aturan.
export const TANGAN = new Map(readFileSync(new URL('./tangan.txt', import.meta.url), 'utf8').split(/\s+/).filter(Boolean).map((x) => [x.replaceAll('|', ''), x.split('|')]));
const LATIN = /[\uff10-\uff19\uff21-\uff3a\uff41-\uff5a0-9A-Za-z.．]/;

const singkatan = new Map();
/** Lemma dari bentuk konjugasi, kalau ada di kamus. */
function konjugasi(S, s, teks) {
    const kunci = s;
    if (!singkatan.has(kunci)) {
        let hasil = null;
        if (HR.test(s.at(-1)) && !KT.test(s)) for (const {text, conditions, trace} of mesin.transform(s)) {
            if (!trace.length || text.length < 2) continue;
            for (const [peta, denda] of [[S.kata, 0], [S.baca, 2.5]]) {
                const n = peta.get(text);
                if (n && n.aturan && !(/ungkapan/.test(n.kelas) && ([...text].length >= 6 || IDIOM.test(text))) && [...text].length < 9 && cocokAturan(conditions, n.aturan)) { const p = n.peringkat * (denda ? 3 : 1); if (!hasil || p < hasil.p) hasil = {p, n, text, denda, jejak: trace.length}; }
            }
        }
        singkatan.set(kunci, hasil);
    }
    return singkatan.get(kunci);
}

/** Potong teks menjadi satuan makna (Viterbi). Teks utuh sengaja tidak boleh dipakai sebagai satu potongan. */
export function potong(S, teks) {
    const h = [...teks], n = h.length, best = Array(n + 1).fill(null); best[0] = {c: 0, p: -1, t: null};
    const maju = (i, j, c, jenis, lain) => { const k = best[i].c + c; if (!best[j] || k < best[j].c) best[j] = {c: k, p: i, jenis, s: h.slice(i, j).join(''), ...lain}; };
    for (let i = 0; i < n; i++) {
        if (!best[i]) continue;
        if (PISAH.test(h[i])) { maju(i, i + 1, 0, 'pisah'); continue; }
        let akhirKT = i; while (akhirKT < n && KT.test(h[akhirKT])) akhirKT++;
        if (akhirKT > i) {
            const awal = i === 0 || !KT.test(h[i - 1]);
            for (let j = i + 1; j <= akhirKT; j++) {
                if (j < n && TAK_DI_AWAL.test(h[j]) && KT.test(h[j])) continue;
                const s = h.slice(i, j).join('');
                if ((!(i === 0 && j === n) || S.unit.has(s)) && !(i > 0 && SEMU.has(s))) { const c = biayaKT(S, s); if (c < Infinity) maju(i, j, c + SETEL.ktSambung, 'kt', {tahu: true}); }
                maju(i, j, SETEL.ktA + SETEL.ktB * (j - i) + (awal && j === akhirKT ? 0 : 4), 'kt', {tahu: false});
            }
        }
        for (let j = i + 1; j <= Math.min(n, i + 14); j++) {
            const s = h.slice(i, j).join(''), m = j - i;
            if (akhirKT > i && j <= akhirKT) continue;
            if (PISAH.test(h[j - 1])) break;
            const sebelum = best[i].jenis;
            if (TUGAS.has(s) && i > 0 && sebelum !== 'pisah') maju(i, j, m === 1 ? 5.5 : 5, 'tugas');
            if (i === 0 && j === n) continue;
            if (/^[おご御]$/.test(s) && j < n && KJ.test(h[j])) { maju(i, j, 5.5, 'isi', {pre: true}); continue; }
            if (FORMAL.has(s) && i > 0) maju(i, j, sebelum === 'konj' || sebelum === 'tugas' || best[i].n && PREDIKAT.test(best[i].n.kelas) ? 6.5 : 11, 'isi', {n: S.kata.get(s), suf: KJ.test(s) && KJ.test(h[i - 1])});
            const e = S.kata.get(s);
            if (e && i > 0 && sebelum !== 'pisah' && sebelum !== 'tugas' && m >= 3 && /^[とにをはがもの]/.test(s) && /ungkapan|partikel|konjungsi/.test(e.kelas)) { maju(i, j, 6.5, 'tugas'); continue; }
            const ungkapan = e && (/ungkapan/.test(e.kelas) && m >= 6 && !/ように$/.test(s)) || (e && /ungkapan/.test(e.kelas) && m >= 4 && IDIOM.test(s));
            if (e && !ungkapan) {
                const hr = semuaHR(s);
                let c = 7 + Math.log2(1 + e.peringkat / 1500) * .8;
                if (hr) c += m === 1 ? 14 : m === 2 ? 6.5 : m === 3 ? 1.5 : 0; if (hr && m < 5 && i > 0 && /^[にを]/.test(s)) c += 5; else if (hr && m < 4 && i > 0 && KJ.test(h[i - 1]) && /^[はが]/.test(s) && e.peringkat > 3000) c += 4; if (hr) ; else if (m === 1) c += 3.5;
                const suf = /sufiks|penggolong/.test(e.kelas) && !/[一二三四五六七八九十百千万]/.test(s), pre = /prefiks/.test(e.kelas);
                maju(i, j, c, 'isi', {suf, pre, n: e});
            }
            if (m >= 2 && semuaHR(s)) { const b = S.baca.get(s); if (b) maju(i, j, 13.5 + Math.log2(1 + b.peringkat / 1500) - Math.min(m, 6) * .7, 'isi', {n: b}); }
            if (m >= 2 && HR.test(h[j - 1])) { const k = konjugasi(S, s); if (k) maju(i, j, 7.6 + k.denda + Math.log2(1 + k.p / 1500) * .8 + (semuaHR(s) ? (m === 2 ? 8 : m === 3 ? 3 : .5) + (i > 0 && sebelum !== 'pisah' && m <= 4 && /^[にをはがも]/.test(s) ? 5 : 0) : 0) + k.jejak * .15, 'konj', {lemma: k.text, n: k.n}); }
        }
        maju(i, i + 1, 19, 'asing');
    }
    const o = []; for (let j = n; j > 0; j = best[j].p) o.unshift({...best[j], i: best[j].p, j});
    return o;
}

/** Titik patah beserta biayanya. */
export function titikPatah(S, teks, {jawaban = true} = {}) {
    const h = [...teks], n = h.length, T = new Map();
    const set = (i, c) => { if (i > 0 && i < n && !(LATIN.test(h[i]) && LATIN.test(h[i - 1])) && !TAK_DI_AWAL.test(h[i])) T.set(i, Math.min(T.get(i) ?? Infinity, c)); };
    if (jawaban && TANGAN.has(teks)) { let i = 0; for (const b of TANGAN.get(teks)) { i += [...b].length; set(i, 0); } return [...T]; }
    if (jawaban && S.kenal.has(teks)) { let i = 0; for (const b of S.kenal.get(teks)) { i += [...b].length; set(i, 0); } return [...T]; }
    const p = potong(S, teks), bx = new Set(); { let i = 0; for (const s of budoux.parse(teks)) { i += [...s].length; bx.add(i); } }
    for (let a = 1; a < p.length; a++) {
        const x = p[a - 1], y = p[a], i = y.i, z = h[i - 1], c0 = h[i];
        if (y.jenis === 'pisah') continue;
        if (x.jenis === 'pisah') { set(i, /[／&＆]/.test(z) ? 1 : 0); continue; }
        if (y.jenis === 'tugas' && y.j - y.i >= 3 && x.jenis !== 'tugas' && !(x.j - x.i === 1 && p[a - 2]?.jenis !== 'tugas')) { set(i, /^[にとを]/.test(y.s) ? 3.6 : bx.has(i) ? 2 : 2.6); continue; }
        if (y.jenis === 'tugas' || y.jenis === 'asing' || x.jenis === 'asing') continue;
        if (y.suf && y.j - y.i <= 2 && x.jenis !== 'tugas' && !HR.test(z)) continue;
        if (x.pre && x.j - x.i <= 2) continue;
        const xs = x.j - x.i === 1 && x.jenis === 'isi', ys = y.j - y.i === 1 && y.jenis === 'isi';
        if (xs && (x.pre || !x.suf || a === 1)) continue; // satu huruf lepas ikut kata sesudahnya, kecuali akhiran
        if (ys && !y.pre && !/pronomina/.test(y.n?.kelas ?? '') && x.jenis !== 'tugas' && x.jenis !== 'konj' && !HR.test(z)) continue;
        let c;
        if (x.jenis === 'kt' && y.jenis === 'kt') c = (x.tahu && y.tahu ? .6 : 2.6) + (S.kata.has(x.s + y.s) && !(x.i === 0 && y.j === n) ? 1.6 : 0);
        else if (x.jenis === 'tugas') c = x.s === 'と' && p[a - 2]?.jenis === 'konj' ? .1 : HABIS_ALAMI.has(x.s) ? (y.jenis === 'konj' || PREDIKAT.test(y.n?.kelas ?? '') ? 1.1 : .4) : x.s === 'の' ? 1.9 : x.s === 'と' || x.s === 'で' || x.s === 'な' ? 1 : 1.2;
        else if (x.jenis === 'konj') c = /[てでばくずにし]$/.test(x.s) || /konjungsi/.test(y.n?.kelas ?? '') ? .2 : 1.3;
        else if (x.jenis === 'kt' || y.jenis === 'kt') c = 1;
        else c = x.j - x.i > 1 && y.j - y.i > 1 && KJ.test(z) && KJ.test(c0) ? 1.4 : 1.8;
        const inti = y.lemma ?? y.s;
        if (BANTU.has(inti) || BANTU.has(y.s)) c += x.jenis === 'tugas' ? .9 : /[てで]$/.test(x.s) ? 1.6 : y.j - y.i >= 4 ? .3 : x.jenis === 'isi' ? 2.6 : 1.5;
        if (/^(いたし|致し|申し上げ|ござい|くださ|下さ|いただ|頂)/.test(y.s) && y.j - y.i >= 4 && x.jenis !== 'tugas') c = Math.min(c, 1.4);
        if (FORMAL.has(y.s) || /^(方が|事が|事は|事じゃ|事も|ことが|ことは|こともな|よう[になだで]|ものか|わけが|はずが)/.test(y.s)) c += x.jenis !== 'tugas' ? 2 : x.s === 'の' ? 1.2 : 0;
        if (FORMAL.has(x.s) && y.jenis === 'isi') c = Math.min(c, 1.2);
        // Kedua sisi adalah kata sendiri di kamus = batas yang kuat.
        const kiri = h.slice(0, i).join(''), kanan = h.slice(i).join('');
        if (S.kata.has(kiri) && i > 1) c -= .4; if (S.kata.has(kanan) && n - i > 1) c -= .4;
        const huruf = KT.test(z) && KT.test(c0);
        if (!huruf) c += bx.has(i) ? -.4 : x.jenis === 'tugas' ? .3 : .5;
        set(i, Math.max(0, Math.round(c * 10) / 10));
    }
    const inti = teks.replace(/[属科類目]$/, '');
    if (semuaKT(inti)) { const m = [...inti].length; for (let i = 2; i <= m - 3; i++) if (EKOR.has(h.slice(i, m).join(''))) { for (const k of T.keys()) if (k > i) T.set(k, T.get(k) + 1.5); set(i, .3); break; } }
    // Kalimat berpasangan (XはY / ZはW): kedua belahan punya rangka partikel yang sama, jadi batasnya di tengah pasangan itu.
    const rangka = (q) => q.map((t) => t.jenis === 'tugas' ? (/^(は|も|に|を|が|の|と|へ|では|には|とは)$/.test(t.s) ? t.s : '') : t.jenis === 'konj' && /[てば]$/.test(t.s) ? t.s.at(-1) : '').filter(Boolean).join(' ');
    for (let a = 2; a <= p.length - 2; a++) {
        const i = p[a].i; if (p[a].jenis === 'tugas' || /^(は|も|に|を|が|の|と|へ)$/.test(p[a - 1].s) || p[a].jenis === 'asing' || p[a - 1].jenis === 'asing' || p[a - 1].pre || (KJ.test(h[i]) && KJ.test(h[i - 1]) && (p[a].j - p[a].i === 1 || p[a - 1].j - p[a - 1].i === 1)) || TAK_DI_AWAL.test(h[i]) || Math.abs(2 * i - n) > 3) continue;
        const r = rangka(p.slice(0, a)); if (!r || r !== rangka(p.slice(a))) continue;
        for (const k of T.keys()) T.set(k, T.get(k) + 1.5); T.set(i, 0); break;
    }
    // Di dalam potongan yang panjang boleh dipatah juga, dengan biaya tambahan.
    for (const x of p) if (x.jenis === 'isi' && !/verba (godan|ichidan)|adjektiva-i/.test(x.n?.kelas ?? '') && x.j - x.i >= 6 && x.j - x.i < n && /[^\u30a1-\u30ff]/.test(x.s)) for (const [q, c] of titikPatah(S, x.s, {jawaban})) set(x.i + q, Math.round((c + (KJ.test(h[x.i + q]) && KJ.test(h[x.i + q - 1]) ? 2 : .8)) * 10) / 10);
    return [...T].sort((a, b) => a[0] - b[0]);
}

const hira = (s) => s.replace(/[ァ-ヶ]/g, (c) => String.fromCharCode(c.charCodeAt(0) - 96));
const TEBAL = {か: 'が', き: 'ぎ', く: 'ぐ', け: 'げ', こ: 'ご', さ: 'ざ', し: 'じ', す: 'ず', せ: 'ぜ', そ: 'ぞ', た: 'だ', ち: 'ぢ', つ: 'づ', て: 'で', と: 'ど', は: 'ばぱ', ひ: 'びぴ', ふ: 'ぶぷ', へ: 'べぺ', ほ: 'ぼぽ'};
/** Sejajarkan tulisan dengan cara bacanya: posisi di tulisan menjadi posisi di cara baca. */
export function sejajar(S, teks, baca, posisi, tambahan = []) {
    const h = [...teks], batas = [0, ...posisi, h.length], r = [...hira(baca)], m = r.length;
    let depan = new Map([[0, {c: 0, jalur: []}]]);
    for (let k = 0; k + 1 < batas.length; k++) {
        const s = h.slice(batas[k], batas[k + 1]).join(''), sh = hira(s), kj = [...s].filter((c) => KJ.test(c)).length;
        const tahu = new Set([...(S.bacaan.get(s) ?? []), ...(tambahan[k] ?? [])].map(hira));
        for (const t of [...tahu]) for (const v of TEBAL[t[0]] ?? '') tahu.add(v + t.slice(1));
        const pola = new RegExp('^' + [...sh].map((c) => /[\u3041-\u309fー]/.test(c) ? c : KJ.test(c) || LATIN.test(c) ? '.+?' : '.?').join('') + '$');
        const baru = new Map();
        for (const [i, d] of depan) for (let j = i + 1; j <= m; j++) {
            const t = r.slice(i, j).join(''); let c;
            if (tahu.has(t) || t === sh) c = 0; else if (pola.test(t)) c = 1 + Math.abs(t.length - ([...s].length - kj + kj * 1.9)) * .6; else continue;
            const total = d.c + c; if (!baru.has(j) || baru.get(j).c > total) baru.set(j, {c: total, jalur: [...d.jalur, j]});
        }
        depan = baru;
    }
    return depan.get(m) ?? null;
}
/** Pindahkan titik patah ke cara baca, supaya kanji dan hiraganya patah di tempat yang sama. */
export function patahBaca(S, teks, baca, patah) {
    if (!patah.length) return [];
    const hasil = sejajar(S, teks, baca, patah.map((x) => x[0])), r = [...hira(baca)]; if (!hasil) return null;
    return hasil.jalur.slice(0, -1).map((j, k) => [j, patah[k][1]]).filter(([j]) => !TAK_DI_AWAL.test(r[j]));
}

/* ---------- romaji berspasi ---------- */
const HURUF = 'あa いi うu えe おo かka きki くku けke こko さsa しshi すsu せse そso たta ちchi つtsu てte とto なna にni ぬnu ねne のno はha ひhi ふfu へhe ほho まma みmi むmu めme もmo やya ゆyu よyo らra りri るru れre ろro わwa をo んn がga ぎgi ぐgu げge ごgo ざza じji ずzu ぜze ぞzo だda ぢji づzu でde どdo ばba びbi ぶbu べbe ぼbo ぱpa ぴpi ぷpu ぺpe ぽpo ゔvu ぁa ぃi ぅu ぇe ぉo ゎwa'.split(' ').reduce((m, x) => (m[x[0]] = x.slice(1), m), {});
// Bunyi asing: ティ ファ ウィ シェ dan sejenisnya.
const ASING = {てぃ: 'ti', でぃ: 'di', とぅ: 'tu', どぅ: 'du', でゅ: 'dyu', てゅ: 'tyu', ふぁ: 'fa', ふぃ: 'fi', ふぇ: 'fe', ふぉ: 'fo', ふゅ: 'fyu', うぃ: 'wi', うぇ: 'we', うぉ: 'wo', ゔぁ: 'va', ゔぃ: 'vi', ゔぇ: 've', ゔぉ: 'vo', ゔゅ: 'vyu', しぇ: 'she', じぇ: 'je', ちぇ: 'che', つぁ: 'tsa', つぃ: 'tsi', つぇ: 'tse', つぉ: 'tso', くぁ: 'kwa', くぃ: 'kwi', くぇ: 'kwe', くぉ: 'kwo', ぐぁ: 'gwa', いぇ: 'ye'};
export const rom = (teks) => {
    const s = hira(teks); let o = '', ganda = false;
    for (let i = 0; i < s.length; i++) {
        const c = s[i], dua = s.slice(i, i + 2);
        if (c === 'っ') { ganda = true; continue; }
        if (c === 'ー') { o += /[aiueo]$/.test(o) ? o.at(-1) : ''; continue; }
        let r = HURUF[c] ?? (/[a-z0-9]/i.test(c) ? c : '');
        if (ASING[dua]) { r = ASING[dua]; i++; } else if (/[ゃゅょ]/.test(s[i + 1] ?? '') && r.endsWith('i')) { const v = {ゃ: 'a', ゅ: 'u', ょ: 'o'}[s[i + 1]]; r = /^(sh|ch|j)/.test(r) ? r.slice(0, -1) + v : r.slice(0, -1) + 'y' + v; i++; }
        if (ganda) { r = (r.startsWith('ch') ? 't' : r[0] ?? '') + r; ganda = false; }
        o += r;
    }
    return o;
};
const PARTIKEL = {がいい: 'ga ii', がよい: 'ga yoi', がない: 'ga nai', がある: 'ga aru', もと: 'moto', なんの: 'nan no', ですか: 'desu ka', ですが: 'desu ga', でもない: 'de mo nai', でもなく: 'de mo naku', でございます: 'de gozaimasu', となる: 'to naru', となって: 'to natte', になる: 'ni naru', にして: 'ni shite', かのように: 'ka no you ni', かのような: 'ka no you na', のように: 'no you ni', のような: 'no you na', ように: 'you ni', ような: 'you na', ごとに: 'goto ni', ではない: 'de wa nai', ではありません: 'de wa arimasen', のでは: 'no de wa', なくては: 'nakute wa', のに: 'no ni', ものか: 'mono ka', のみに: 'nomi ni', は: 'wa', へ: 'e', を: 'o', には: 'ni wa', では: 'de wa', とは: 'to wa', へは: 'e wa', からは: 'kara wa', へと: 'e to', への: 'e no', にも: 'ni mo', での: 'de no', との: 'to no', からの: 'kara no', までの: 'made no', よりも: 'yori mo', をも: 'o mo', じゃない: 'ja nai', について: 'ni tsuite', において: 'ni oite', による: 'ni yoru', により: 'ni yori', によって: 'ni yotte', によると: 'ni yoru to', として: 'to shite', としては: 'to shite wa', とともに: 'to tomo ni', と共に: 'to tomo ni', という: 'to iu', と言う: 'to iu', といえども: 'to iedomo', といえば: 'to ieba', とすれば: 'to sureba', にとって: 'ni totte', に対する: 'ni taisuru', に対して: 'ni taishite', に関する: 'ni kansuru', に基づく: 'ni motozuku', を以て: 'o motte', をもって: 'o motte', なのは: 'na no wa', ようとも: 'you to mo'};
// Akhiran kata kerja/sifat yang menempel tanpa spasi.
const LEKAT = new Set('ませ んば ば て た ても ては たり だり たら だら つつ ず ずに ぬ ん ます ません ました し たし たき からず からぬ かりけり かるべし がら てな たって そう そうな そうに さ まい'.split(' '));
const SALAM = {さようなら: 'sayounara', ただいま: 'tadaima', ありがとう: 'arigatou', ごめんなさい: 'gomen nasai', はじめまして: 'hajimemashite', いらっしゃいませ: 'irasshaimase', おはよう: 'ohayou', よろしく: 'yoroshiku', ください: 'kudasai', その: 'sono', この: 'kono', あの: 'ano', どの: 'dono', かの: 'kano', なんも: 'nanmo', よかったら: 'yokattara', まちがいない: 'machigai nai', まちがいなく: 'machigai naku', まちがいなし: 'machigai nashi', ああでもないこうでもない: 'aa de mo nai kou de mo nai', ぼーるぺん: 'boorupen', だれが: 'dare ga', なんの: 'nan no', こんにちは: 'konnichiwa', こんばんは: 'konbanwa', または: 'matawa', あるいは: 'aruiwa', もしくは: 'moshikuwa', ではまた: 'de wa mata', それでは: 'sore de wa', では: 'de wa', これはこれは: 'kore wa kore wa'};
// Awalan dan pangkal kimia: titik patah barisnya bukan batas kata, jadi romajinya tetap menyatu.
const AWALAN = new Set('ディス ミス インター ニュー アン オキシ オルソ トランス ネオ ディ インフラ フェロ ベータ テトラヒドロ ジエチル ヘキサメチレン ポリテトラ クロロジフェニル ブラックス ハイドロキシ アンフィ シュリンク エチレン ヘキサシアノ ノルジヒドロ メタロ アントレプレナー'.split(' '));
const KHUSUS = {一将功成って万骨枯る: 'isshou kou natte bankotsu karu', 旅の恥はかき捨て: 'tabi no haji wa kakisute', 立つ鳥あとを濁さず: 'tatsu tori ato o nigosazu', 立つ鳥跡を濁さず: 'tatsu tori ato o nigosazu', 玉磨かざれば光なし: 'tama migakazareba hikari nashi', タネも仕掛けもない: 'tane mo shikake mo nai', 種も仕掛けもない: 'tane mo shikake mo nai', キリスト教徒: 'kirisutokyouto', 貧者一灯: 'hinja no ittou', 言いっこなし: 'iikko nashi', 言いっこ無し: 'iikko nashi', 固いことは言いっこなし: 'katai koto wa iikko nashi', 涙がちょちょ切れる: 'namida ga chochogireru', 涙がちょちょぎれる: 'namida ga chochogireru'};
const ANGKA = /^[一二三四五六七八九十百千万０-９0-9]+$/;

/** Cara baca yang mungkin untuk bentuk konjugasi, diturunkan dari cara baca kata dasarnya. */
const bacaKonj = (S, t) => {
    if (!t.lemma) return []; const L = [...t.lemma], o = [];
    for (const r0 of S.bacaan.get(t.lemma) ?? []) { const r = [...hira(r0)]; let k = 0; while (k < L.length && k < r.length && HR.test(L.at(-1 - k)) && L.at(-1 - k) === r.at(-1 - k)) k++; const ak = L.slice(0, L.length - k).join(''), ab = r.slice(0, r.length - k).join(''); if (ak && t.s.startsWith(ak)) o.push(ab + t.s.slice(ak.length)); }
    return o;
};
// Kata kana pendek yang berisi partikel atau diawali partikel.
const kanaPendek = (s, kelas) => {
    if (PARTIKEL[s]) return PARTIKEL[s];
    const u = /ungkapan|partikel|konjungsi|interjeksi|adverbia|kopula|bantu/.test(kelas); let m;
    if (u && (m = s.match(/^(で|に|と)は(.+)$/)) && m[2].length > 1) return rom(m[1]) + ' wa ' + rom(m[2]);
    if (u && (m = s.match(/^(.{2,})(が|も|は|に|を)(ない|ある|なる|いい|する|なく|なし|よい|ならない|なりません|ありません)$/)) && !/^(とん|つま|たま|まと|すで)$/.test(m[1])) return rom(m[1]) + ' ' + (PARTIKEL[m[2]] ?? rom(m[2])) + ' ' + rom(m[3]);
    if (u && (m = s.match(/^(に|と|を)(し|よ[るりれっ]|つい|おい|おけ|とっ|たい|かん|もと|いえ|いう|いっ|いい|すれ|なる|なっ|くら|つれ|わた|あた|かか)(.*)$/)) && !/^(にし|にし[きん].*|とし|とい|とよ.*|とつい.*)$/.test(s) && s.length > 3) return rom(m[1]) + ' ' + rom(m[2] + m[3]);
    if (u && s.length > 2 && /[でにとの]は$/.test(s)) return rom(s.slice(0, -1)) + ' wa';
    return null;
};

/** Romaji berspasi. Kalau hurufnya sampai berbeda dari cara bacanya, dipakai romaji tanpa spasi. */
export function romaji(S, kata, baca, kelas = '', dalam = 0) {
    baca ||= kata;
    if (/[＆&]/.test(kata)) { const a = kata.split(/[＆&]/), b = baca.split(/・?(?:アンド|あんど)・?/); if (a.length === b.length && a.every(Boolean) && b.every(Boolean)) return a.map((x, k) => romaji(S, x, b[k], kelas, dalam)).join(' ando '); }
    const o = romajiInti(S, kata, baca, kelas, dalam); if (dalam || !o.includes(' ') || KHUSUS[kata]) return o;
    const satu = rom(baca.replace(/[^\u3041-\u30ffA-Za-z0-9]/g, '')), pola = new RegExp('^' + satu.replace(/ha/g, '(?:ha|wa)').replace(/he/g, '(?:he|e)').replace(/yuu/g, '(?:yuu|iu)') + '$');
    return pola.test(o.replace(/[ ,]/g, '')) ? o : satu;
}
function romajiInti(S, kata, baca, kelas, dalam) {
    baca ||= kata; if (KHUSUS[kata]) return KHUSUS[kata]; if (SALAM[hira(baca)]) return SALAM[hira(baca)];
    const h = [...kata], n = h.length, satu = rom(baca.replace(/[^\u3041-\u30ffA-Za-z0-9]/g, ''));
    const ungkapan = /ungkapan|interjeksi/.test(kelas), kana = semuaHR(kata), kt = semuaKT(kata.replaceAll('・', ''));
    if (kana) { const k = kanaPendek(kata, kelas); if (k) return k; }
    if (n > 2 && /^(に|と|を)$/.test(h[0]) && KJ.test(h[1]) && baca.startsWith(h[0]) && /ungkapan|konjungsi|partikel/.test(kelas)) return rom(h[0]) + ' ' + romaji(S, h.slice(1).join(''), baca.slice(1), '', dalam + 1);
    // 一緒に, 少しも, 誰が, 無くては: partikel di ujung kata dipisah kalau sisanya memang kata.
    if (n > 1 && dalam <= 4 && /[にもがはで]/.test(h.at(-1)) && baca.at(-1) === h.at(-1) && KJ.test(kata) && !/verba|nomina|adjektiva/.test(kelas.replace(/adverbia|pronomina/g, ''))) {
        const d = h.slice(0, -1).join(''), db = baca.slice(0, -1);
        if ((/[がで]/.test(h.at(-1)) ? [...d].length > 1 || /[誰何]/.test(d) : true) && ([...(S.bacaan.get(d) ?? [])].map(hira).includes(hira(db)) || /[てで]$/.test(d) && h.at(-1) === 'は' || d === '毎')) return romaji(S, d, db, '', dalam + 1) + ' ' + (PARTIKEL[h.at(-1)] ?? rom(h.at(-1)));
    }
    if (n > 1 && h.at(-1) === 'の' && baca.endsWith('の') && KJ.test(h.at(-2))) return romaji(S, h.slice(0, -1).join(''), baca.slice(0, -1), '', dalam + 1) + ' no';
    if (n < 3 || dalam > 4 || (kana && (n < 7 || !ungkapan))) return satu;
    if (kt) { // Katakana hanya diberi spasi di batas yang sudah pasti.
        const pasti = kata.includes('・') || S.kenal.has(kata), T = titikPatah(S, kata), aman = pasti || TANGAN.has(kata) || n > 8 ? T.map((x) => x[0]).sort((a, b) => a - b) : [];
        const b = [0, ...aman, n], bag = b.slice(1).map((x, k) => h.slice(b[k], x).join('').replaceAll('・', '')).filter(Boolean);
        return bag.map((x, k) => rom(x) + (k < bag.length - 1 && (pasti || !AWALAN.has(x)) ? ' ' : '')).join('');
    }
    const p = []; // っ tidak boleh jadi ujung potongan: bunyinya milik huruf sesudahnya.
    for (const t of potong(S, kata)) {
        const q = p.at(-1), y = {...t};
        if (q && q.s === 'も' && y.s === 'と' && p.at(-2)?.s === 'の') { q.s = 'もと'; q.j = y.j; } // 成功のもと
        else if (q && /[っッ]$/.test(q.s) && y.s[0] === 'と' && [...y.s].length > 1) { q.s += 'と'; q.j++; q.jenis = 'gabung'; y.i++; y.s = y.s.slice(1); y.jenis = 'gabung'; y.n = null; p.push(y); }
        else if (q && (/[っッ]$/.test(q.s) || /^[っッー]/.test(y.s))) { q.s += y.s; q.j = y.j; q.jenis = 'gabung'; q.n = null; }
        else p.push(y);
    }
    const isi = (t) => t.jenis === 'isi' || t.jenis === 'konj' || t.jenis === 'kt', lebar = (t) => t.j - t.i;
    const adaPartikel = p.some((t, a) => t.jenis === 'tugas' && a && a < p.length - 1 && /^[のをにがはへともで]$/.test(t.s) && isi(p[a - 1]) && isi(p[a + 1]) && /[\u30a1-\u30fa\u3400-\u9fff]/.test(p[a - 1].s));
    if (p.some((t) => t.jenis === 'asing') && !ungkapan && n <= 8) return satu;
    const kataKerja = /verba|adjektiva-i/.test(kelas);
    if (!ungkapan && !adaPartikel && n <= 8 && (kataKerja && !/suru/.test(kelas) || HR.test(kata) && !kata.match(KT))) return satu;
    // Tentukan spasi di depan tiap potongan.
    const spasi = [];
    p.forEach((y, a) => {
        const x = p[a - 1], z = h[y.i - 1]; let sp = true;
        const kk = KJ.test(h[y.i]) && KJ.test(z ?? ''), benda = y.jenis === 'isi' && !HR.test(y.s) && !PREDIKAT.test(y.n?.kelas ?? '');
        const sifat = p[a + 1]?.jenis === 'tugas' && /^(からず|からぬ|し|き|ず|かりけり)$/.test(p[a + 1].s); // 殆+からず
        if (!x || x.jenis === 'pisah' || y.jenis === 'pisah') sp = false;
        else if (y.s === 'し' && KJ.test(z) && /^(ます|まし|ませ)/.test(p[a + 1]?.s ?? '')) sp = true; // 
        else if (/^します/.test(y.s + (p[a + 1]?.s ?? '')) && /^[おご]/.test(x.s) && /り$/.test(x.s)) sp = true;
        else if (/^ん/.test(y.s)) sp = false; // 失礼 shimasu
        else if (y.jenis === 'tugas') sp = !(LEKAT.has(y.s) && x.jenis !== 'kt');
        else if (y.jenis === 'asing' || x.jenis === 'asing') sp = x.jenis === 'tugas';
        else if (x.jenis === 'tugas') sp = true;
        else if (/^(ない|なく|なかった|なければ|なくて)/.test(y.s) && /[\u3041-\u309f]$/.test(x.s) && KJ.test(x.s) && !S.bacaan.has(x.s)) sp = false; // 欠かせ+ない
        else if (x.pre && lebar(x) === 1) sp = false;
        else if (y.suf && lebar(y) === 1 && !FORMAL.has(y.s) && y.s !== '様' && !ANGKA.test(y.s)) sp = false;
        else if (lebar(y) === 1 && (kk || KT.test(z)) && benda && !sifat && !ANGKA.test(y.s)) sp = false;
        else if (lebar(x) === 1 && kk && benda && !y.s.includes('の') && (a === 1 || spasi[a - 1]) && p[a - 2]?.jenis !== 'tugas') sp = false;
        else if (x.jenis === 'kt' && y.jenis === 'kt') sp = !AWALAN.has(x.s) && (titikPatah(S, kata).some((t) => t[0] === y.i) || (x.tahu && y.tahu));
        spasi.push(sp);
    });
    if (!spasi.some(Boolean) && !p.some((t) => t.jenis === 'pisah' || (p.length > 1 && /[\u3400-\u9fff][のがをに][\u3400-\u9fff]/.test(t.s)))) return satu;
    const r = sejajar(S, kata, baca, p.slice(0, -1).map((t) => t.j), p.map((t) => bacaKonj(S, t))); if (!r) return satu;
    const b = [...baca], batas = [0, ...r.jalur], seg = p.map((_, k) => b.slice(batas[k], batas[k + 1]).join(''));
    // Kata pendek seperti 下さい dan 有り難う: jangan dipisah kalau potongannya tidak dibaca seperti kata aslinya.
    if (n <= 6 && p.some((t, k) => (t.jenis === 'isi' && KJ.test(t.s) || t.jenis === 'konj' && KJ.test(t.s)) && (spasi[k] || spasi[k + 1]) && !(t.jenis === 'konj' ? bacaKonj(S, t) : [...(S.bacaan.get(t.s) ?? [])]).map(hira).includes(hira(seg[k])) && !/[のをにがはも]/.test(kata))) return satu;
    // Gabungan pendek tanpa partikel hanya dipisah kalau tiap sisi cukup panjang dan dibaca persis seperti kata aslinya (tanpa perubahan bunyi).
    if (!ungkapan && !adaPartikel && n <= 8) {
        const kel = []; p.forEach((t, k) => { if (k && !spasi[k]) { kel.at(-1).s += t.s; kel.at(-1).g = true; } else kel.push({s: t.s, k, jenis: t.jenis}); });
        if (b.length < 5 || kel.some((t) => [...t.s].length < 2 || (!t.g && t.jenis === 'isi' && S.bacaan.has(t.s) && ![...S.bacaan.get(t.s)].map(hira).includes(hira(seg[t.k]))))) return satu;
    }
    // っ di ujung cara baca (いっ+さい) menempel ke potongan berikutnya.
    seg.forEach((x, k) => { if (/[っッ]$/.test(x) && k + 1 < seg.length) spasi[k + 1] = false; });
    let o = ''; p.forEach((t, k) => {
        if (t.jenis === 'pisah') { o = o.trimEnd() + (/[、，,]/.test(t.s) ? ', ' : ' '); return; }
        const teks = t.jenis === 'tugas' ? PARTIKEL[t.s] ?? rom(seg[k]) : t.jenis === 'isi' || t.jenis === 'kt' ? romaji(S, t.s, seg[k], t.n?.kelas ?? '', dalam + 1) : kanaPendek(seg[k], semuaHR(t.s) ? 'ungkapan' : '') ?? rom(seg[k]);
        o += (spasi[k] && o && !o.endsWith(' ') ? ' ' : '') + (k && /[っッ]$/.test(seg[k - 1]) ? (teks.startsWith('ch') ? 't' : teks[0]) : '') + teks;
    });
    if (ungkapan) o = o.replace(/([td]e)(orimasu|gozaimasu|kudasai)\b/g, '$1 $2').replace(/(te|de|koto)ha\b/g, '$1 wa').replace(/desu(ka|ga)\b/g, 'desu $1');
    return o.replace(/ +/g, ' ').trim();
}
