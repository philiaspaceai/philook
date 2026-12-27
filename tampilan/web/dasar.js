'use strict';
/* Alat bersama: penghubung ke mesin, data kata, dan penata huruf. Semua berkas .js di sini berbagi satu ruang nama. */
const $ = (s, a = document) => a.querySelector(s), $$ = (s, a = document) => [...a.querySelectorAll(s)];
const hp = $('#hp');
const tenang = matchMedia('(prefers-reduced-motion:reduce)').matches;
const aman = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => `&#${c.charCodeAt(0)};`);
const getar = (n) => { try { navigator.vibrate?.(n); } catch { /* tidak semua HP punya */ } };
const angka = (n) => Number(n).toLocaleString('id-ID');

/* ---------- mesin ---------- */
const diHp = /PhiLookApp/.test(navigator.userAgent), uji = new URLSearchParams(location.search);
const tanya = async (alamat, q = {}) => (await fetch('/api/' + alamat + '?' + new URLSearchParams(q))).json();
const pendengar = {};
const saat = (nama, f) => { (pendengar[nama] ??= []).push(f); };
// Dipanggil langsung oleh aplikasi Android; di komputer lewat aliran peristiwa dari server uji.
window.peristiwa = (nama, isi) => { for (const f of pendengar[nama] || []) f(isi); };
if (!diHp) new EventSource('/api/peristiwa').onmessage = (e) => { const { nama, isi } = JSON.parse(e.data); window.peristiwa(nama, isi); };
const setelan = {};
const setel = (k, v) => { setelan[k] = String(v); return tanya('setel', { k, v }); };

/* ---------- ukuran layar ---------- */
let W = 0, H = 0, TA = 0, TB = 0, TEPI = 0, GESER = 0; // TA dan TB: bagian atas dan bawah layar yang tidak boleh ditempati. TEPI: tinggi bilah status HP. GESER: tinggi pemandu selama perkenalan
const ukur = () => { W = hp.clientWidth; H = hp.clientHeight; };
const pakaiTepi = (a, b) => { TEPI = a; TA = a + GESER; TB = b; const s = document.documentElement.style; s.setProperty('--tepi', a + 'px'); s.setProperty('--ta', TA + 'px'); s.setProperty('--tb', b + 'px'); };
saat('tepi', ({ a, b }) => { pakaiTepi(a, b); dispatchEvent(new Event('resize')); });
const titik = (e) => { const k = hp.getBoundingClientRect(); return [e.clientX - k.left, e.clientY - k.top]; };

/* ---------- tanggal ---------- */
const kini = uji.get('tgl') ? new Date(uji.get('tgl') + 'T10:00') : new Date();
const hariKe = Math.floor(Date.UTC(kini.getFullYear(), kini.getMonth(), kini.getDate()) / 864e5);

/* ---------- kata ---------- */
// e = {i:nomor, k:tulisan, b:cara baca, r:romaji, a:arti, p:[nada], j:JLPT, f:peringkat, c:kelas, t:patah tulisan, u:patah cara baca, nm:nama, m:nomor arti yang dipakai di kalimatnya}
// Tulisan dan bacaan yang sama bisa ada dua kali: sebagai kosakata (Jitendex) dan sebagai nama (JMnedict).
const PETA = new Map(), kunci = (e) => e.k + '|' + e.b + (e.nm ? '|nama' : '') + (e.sf ? '|akhiran' : '') + (e.m == null ? '' : '|' + e.m);
const kenali = (e) => { PETA.set(kunci(e), e); return e; };
const mora = (b) => b.match(/.[ゃゅょぁぃぅぇぉャュョァィゥェォ]?/g) || [];
// Warna halaman mengikuti pola nada katanya, jadi warnanya punya arti.
const NADA = {
  heiban: ['#5dbbff', 'Datar (heiban)'], atamadaka: ['#ff8aa0', 'Turun di awal (atamadaka)'], nakadaka: ['#ff7a2f', 'Turun di tengah (nakadaka)'],
  odaka: ['#36cb90', 'Turun di akhir (odaka)'], kosong: ['#ece9e2', 'Nada belum ada datanya'],
};
const nadaKe = (e) => e.p?.[0];
const pola = (e) => { const p = nadaKe(e); return p == null ? 'kosong' : p === 0 ? 'heiban' : p === 1 ? 'atamadaka' : p >= mora(e.b).length ? 'odaka' : 'nakadaka'; };
const WARNA_NAMA = '#c9b4ff'; // khusus nama, tidak dipakai pola nada mana pun
const warna = (e) => e.nm ? WARNA_NAMA : NADA[pola(e)][0];
const CAP_NAMA = '<span class="cap">Nama</span>';
// Arti nama: 'nama tempat; nama lengkap orang: Shohei Ohtani (1994.06.05-; pemain bisbol)' menjadi [jenis, isi].
const artiNama = (a) => a.split(/;\s*(?![^()]*\))/).map((x) => { const n = x.indexOf(': '); return n < 0 ? [x, ''] : [x.slice(0, n), x.slice(n + 2)]; });
// Ringkasnya: isinya kalau ada ('Stasiun Tsudanuma', 'Shohei Ohtani'), selain itu jenisnya ('nama tempat, keluarga').
const ringkasNama = (e, kurung) => {
  const a = artiNama(e.a), x = a.map(([, x]) => kurung ? x : x.replace(/\s*\([^)]*\)/g, '').trim()).find(Boolean);
  return x || [...new Set(a.map(([j]) => j))].map((j, i) => i ? j.replace(/^nama /, '') : j).join(', ');
};
const besarkan = (s) => s.charAt(0).toUpperCase() + s.slice(1);
const rata = (s) => s.toLowerCase().replace(/([aiueo])\1/g, '$1').replace(/ou/g, 'o');
// Partikel punya banyak arti di kamus. Di dalam lensa cukup tugasnya yang paling sering.
const PARTIKEL = {
  は: 'penanda topik', が: 'penanda subjek', を: 'penanda objek', に: 'di; ke; pada', で: 'di; dengan', と: 'dan; dengan', も: 'juga', の: 'milik; -nya', へ: 'ke arah', か: 'penanda tanya', や: 'dan lain-lain', から: 'dari; karena',
  まで: 'sampai', より: 'daripada', ね: 'ya, kan?', よ: 'lho', な: 'penghubung sifat', だ: 'adalah', です: 'adalah (sopan)', だけ: 'hanya', など: 'dan sebagainya', ので: 'karena', のに: 'padahal', けど: 'tapi',
};
// Arti pendek buat di dalam lensa: lewati arti yang cuma mengulang bunyi Jepangnya.
const singkat = (e) => {
  if (e.nm) return ringkasNama(e);
  if (e.k === e.b && PARTIKEL[e.k]) return PARTIKEL[e.k];
  const a = e.a.replace(/\([^)]*\)/g, '').split(';').map((x) => x.trim()).filter((x) => /\p{L}/u.test(x));
  return a.find((x) => rata(x) !== rata(e.r) && x.length < 27) || a[0] || e.a;
};
// Hasil konjugasi, misalnya: 食べました = bentuk sopan lampau dari 食べる
const asalBentuk = (x) => x.n?.length ? `${aman(x.s)} = bentuk ${aman([...x.n].reverse().join(', ').replace(/^bentuk /, ''))} dari ${aman(x.e.k)}` : x.dari ? `${aman(x.dari)} = ejaan lain dari ${aman(x.e.k)}` : '';

/* ---------- baris cerdas ----------
   Sampai 8 huruf selalu satu baris. Lebih dari itu dipatah jadi 2-3 baris, hanya di batas makna yang sudah dihitung waktu bahan
   kamus dibuat (e.t untuk tulisan, e.u untuk cara baca). Baru setelah itu hurufnya mengecil kalau masih belum muat. */
const SATU_BARIS = 8;
const lebarHuruf = (c) => /[\u0020-\u007e\uff61-\uff9f]/.test(c) ? .58 : 1;
function susun(teks, patah, ruang, maks, batasBaris = 3) {
  const h = [...teks], n = h.length, w = [0]; for (const c of h) w.push(w.at(-1) + lebarHuruf(c));
  const lebar = (a, b) => w[b] - w[a] - (/[\u3000 ]/.test(h[b - 1]) ? lebarHuruf(h[b - 1]) : 0);
  const satu = { f: Math.min(maks, ruang / w[n]), b: [teks], potong: [], skor: 0 }; satu.skor = 40 * Math.log2(satu.f) - 4 * Math.max(0, n - 9);
  if (n <= SATU_BARIS || !patah || !patah.length || satu.f >= maks) return satu;
  let best = satu;
  const coba = (potong, biaya) => {
    const t = [0, ...potong, n], p = t.slice(1).map((x, i) => lebar(t[i], x)), atas = Math.max(...p), bawah = Math.min(...p), f = Math.min(maks, ruang / atas);
    const pincang = bawah < 2 ? 14 : bawah < 3 && atas > 4 ? 4 : 0;
    const skor = 40 * Math.log2(f) - 8 * biaya - 8 * potong.length - pincang - 5 * (atas - bawah) / atas;
    if (skor > best.skor) best = { f, b: p.map((_, i) => h.slice(t[i], t[i + 1]).join('')), potong, skor };
  };
  for (let a = 0; a < patah.length; a++) {
    coba([patah[a][0]], patah[a][1]);
    if (batasBaris > 2) for (let b = a + 1; b < patah.length; b++) coba([patah[a][0], patah[b][0]], patah[a][1] + patah[b][1]);
  }
  return best;
}
// data-pas = ukuran huruf terbesar, data-kunci = kata di PETA, data-apa = k (tulisan) atau b (cara baca), data-baris = jumlah baris terbanyak.
// Memakai offsetWidth (bukan kotak di layar) supaya hasilnya tetap benar walau elemennya sedang dianimasikan.
function pas(akar = hp) {
  for (const el of $$('[data-pas]', akar)) {
    if (!el.offsetParent) continue;
    const e = PETA.get(el.dataset.kunci), apa = el.dataset.apa || 'k', teks = e ? e[apa] : el.textContent, n = [...teks].length, st = el.style;
    const maks = n > SATU_BARIS ? Math.min(+el.dataset.pas, W * .185) : +el.dataset.pas;
    el.textContent = teks; st.fontSize = maks + 'px';
    const g = getComputedStyle(el), tepi = parseFloat(g.paddingLeft) + parseFloat(g.paddingRight), ruang = el.clientWidth - tepi; if (ruang < 24) continue;
    const lebar = () => { st.width = 'max-content'; st.maxWidth = 'none'; const x = el.offsetWidth - tepi; st.width = st.maxWidth = ''; return x; };
    let isi = lebar(); if (isi <= ruang + 1) continue;
    const r = susun(teks, e && e[apa === 'k' ? 't' : 'u'], ruang - 1, maks, +el.dataset.baris || 3);
    if (r.b.length > 1) el.innerHTML = r.b.map((x) => `<span class="ln">${aman(x)}</span>`).join('');
    st.fontSize = Math.floor(r.f * 20) / 20 + 'px'; isi = lebar();
    if (isi > ruang + 1) st.fontSize = Math.floor(r.f * ruang / (isi + 1) * 20) / 20 + 'px';
  }
}
const PAS = (e, maks, baris = 3, apa = 'k') => `lang="ja" data-pas="${maks}" data-baris="${baris}" data-apa="${apa}" data-kunci="${aman(kunci(e))}"`;
const panjang = (t) => [...t].length > 7;

/* ---------- pesan singkat ---------- */
let jamPesan;
const pesan = (t, lama = 2200) => { const p = $('#pesan'); p.textContent = t; p.classList.add('on'); clearTimeout(jamPesan); jamPesan = setTimeout(() => p.classList.remove('on'), lama); };

/* ---------- pindah layar ---------- */
let layar = 'beranda';
const buka = (el, x = W / 2, y = H / 2) => {
  tutupTip(); el.getAnimations().forEach((a) => a.cancel()); el.hidden = false; delete el.dataset.menutup;
  if (!tenang) el.animate([{ clipPath: `circle(0px at ${x}px ${y}px)` }, { clipPath: `circle(${Math.hypot(W, H)}px at ${x}px ${y}px)` }], { duration: 430, easing: 'cubic-bezier(.3,.1,.2,1)' });
};
const tutup = (el, x = W / 2, y = H / 2) => {
  tutupTip(); if (tenang || el.hidden) { el.hidden = true; return; }
  el.dataset.menutup = 1; const a = el.animate([{ clipPath: `circle(${Math.hypot(W, H)}px at ${x}px ${y}px)` }, { clipPath: `circle(0px at ${x}px ${y}px)` }], { duration: 320, easing: 'cubic-bezier(.5,0,.6,1)', fill: 'forwards' });
  a.onfinish = () => { el.hidden = true; delete el.dataset.menutup; a.cancel(); };
};
const terbuka = (el) => !el.hidden && !el.dataset.menutup; // yang sedang menutup dianggap sudah tertutup
// Warna ikon di bilah status HP mengikuti halaman yang sedang terbuka.
let bilahLama = null;
const bilah = () => {
  const gelap = !tur.n && $('#kata').hidden && $('#dalam').hidden && (layar === 'foto' || layar === 'koleksi');
  if (gelap !== bilahLama) { bilahLama = gelap; if (diHp) tanya('hp/bilah', { gelap: gelap ? 1 : 0 }); }
};

const SPK = '<svg viewBox="0 0 28 28" width="26" height="26" aria-hidden="true"><path d="M4 10h5l7-6v20l-7-6H4z" fill="currentColor"/><path d="M20 9q4 5 0 10M23 5q8 9 0 18" fill="none" stroke="currentColor" stroke-width="2.8" stroke-linecap="round"/></svg>';
