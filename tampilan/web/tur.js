/* Perkenalan: sapaan, empat langkah yang dikerjakan sendiri (potret, lensa, simpan, cari), lalu rangkuman.
   Langkahnya memakai layar yang sesungguhnya. Yang tiruan hanya fotonya: papan menu yang hasil bacanya sudah ikut di sini, supaya tidak perlu izin kamera dan tidak perlu menunggu. */
const kenalEl = $('#kenal'), isiKenal = $('#k-isi'), panduEl = $('#pandu');
// Foto contoh berukuran 1350 x 1360. Isinya: tulisan di foto, kata dan bacaannya di kamus, arti harganya, lalu keempat sudutnya.
const FOTO_TUR = [1350, 1360], KATA_TUR = [
  ['一八〇円', '円', 'えん', '180 yen', 118, 1105, 225, 1105, 225, 1279, 118, 1279],
  ['味噌汁', '味噌汁', 'みそしる', '', 118, 863, 225, 863, 225, 1091, 118, 1091],
  ['五五〇円', '円', 'えん', '550 yen', 631, 455, 694, 455, 694, 611, 631, 611],
  ['唐揚げ', '唐揚げ', 'からあげ', '', 611, 178, 707, 176, 712, 442, 616, 444],
  ['四八〇円', '円', 'えん', '480 yen', 150, 459, 212, 459, 212, 605, 150, 605],
  ['焼き鳥', '焼き鳥', 'やきとり', '', 131, 178, 223, 178, 223, 447, 131, 447],
  ['枝豆', '枝豆', 'えだまめ', '', 363, 206, 469, 207, 468, 351, 362, 350],
  ['冷奴', '冷奴', 'ひややっこ', '', 1096, 210, 1201, 207, 1205, 345, 1100, 348],
  ['熱燗', '熱燗', 'あつかん', '', 366, 851, 473, 851, 473, 1006, 366, 1006],
  ['餃子', '餃子', 'ギョーザ', '', 852, 204, 951, 204, 951, 340, 852, 340],
  ['漬物', '漬物', 'つけもの', '', 610, 862, 707, 862, 707, 1009, 610, 1009],
  ['二八〇円', '円', 'えん', '280 yen', 624, 1115, 682, 1115, 682, 1266, 624, 1266],
  ['三二〇円', '円', 'えん', '320 yen', 383, 457, 440, 459, 434, 611, 377, 608],
  ['三〇〇円', '円', 'えん', '300 yen', 1127, 460, 1180, 460, 1180, 608, 1127, 608],
  ['四二〇円', '円', 'えん', '420 yen', 866, 464, 919, 466, 915, 607, 862, 605],
  ['四五〇円', '円', 'えん', '450 yen', 400, 1122, 448, 1122, 448, 1261, 400, 1261],
];
const TINGGI_PANDU = 152;
const UCAPAN = {
  potret: ['menunjuk-ke-kamera', 'Ini papan menu kedai.', 'Tekan tombol bulat buat memotretnya.'],
  baca: ['memegang-kacamata', 'Sebentar, kubaca dulu…', ''],
  lensa: ['kepalan-semangat', `Ketemu ${KATA_TUR.length} tulisan!`, 'Geser lensanya ke salah satu kotak kuning.'],
  simpan: ['menyapa-condong-depan', 'Ini isi lengkapnya.', 'Tekan Simpan supaya tidak lupa.'],
  tersimpan: ['tertawa-menutup-mulut', 'Sudah jadi stiker!', 'Semua yang kamu simpan ada di Koleksi.'],
  cari: ['mikir-keras-miring', 'Tidak bisa difoto?', 'Ketik saja. Coba salah satu ini.'],
  ketemu: ['peace-miring-dinamis', 'Ketemu juga!', 'Romaji, kana, atau kanji, hasilnya sama.'],
};
// n: langkah yang sedang berjalan (1 sampai 4), 0 kalau tidak sedang perkenalan. Foto contohnya bernomor -1 supaya tidak dikirim ke pembaca foto.
const tur = { n: 0, kata: null, disimpan: null };

function ucapkan(apa, judul, isi) {
  const [g, a, b] = UCAPAN[apa] || [apa, judul, isi], i = $('img', panduEl), src = `img/pandu/${g}.webp`;
  if (i.getAttribute('src') !== src) { i.src = src; if (!tenang) i.animate([{ transform: 'translateY(38px)' }, { transform: 'none' }], { duration: 320, easing: 'cubic-bezier(.2,1.5,.4,1)' }); }
  $('b', panduEl).textContent = a; $('span', panduEl).textContent = b;
}
/** Pindah ke langkah n. Selama perkenalan, bagian atas layar dipakai pemandu, jadi semua layar bergeser ke bawahnya. */
function langkah(n) {
  tur.n = n; hp.classList.toggle('tur', n > 0); panduEl.inert = !n; $('#t-saran').hidden = $('#t-lanjut').hidden = true; tutupTip();
  if (GESER !== (n ? TINGGI_PANDU : 0)) { GESER = n ? TINGGI_PANDU : 0; pakaiTepi(TEPI, TB); }
  $$('.garis-maju i', panduEl).forEach((x, i) => { x.className = i < n - 1 ? 'sudah' : i === n - 1 ? 'kini' : ''; }); bilah();
}

/* ---------- sapaan dan rangkuman ---------- */
const lensaDiTangan = () => {
  const g = $('img', isiKenal); if (layar !== 'kenal' || kenalEl.classList.contains('siap') || !g?.naturalWidth) return;
  const r = g.getBoundingClientRect(), k = hp.getBoundingClientRect(), sk = r.height / (H * .55) * H / 1250, d = 205 * sk;
  L.miring = -13; L.ts = sk; L.tx = r.left - k.left + r.width * TANGAN.x - d * .225; L.ty = r.top - k.top + r.height * TANGAN.y - d * .974; gerak();
};
function kenal() {
  tutupTur(); layar = 'kenal'; kenalEl.classList.remove('siap'); if (kenalEl.hidden) buka(kenalEl);
  isiKenal.innerHTML = `<img src="${maskot('sambut')}" alt="Ayumu, maskot PhiLook, mengangkat kaca pembesar"><div class="ucap"><h1>Hai, aku Ayumu!</h1><p>Ketemu tulisan Jepang? Potret, lalu sentuh katanya. Artinya langsung muncul, tanpa internet.</p><div><button class="lewat" data-t="lewati">Lewati</button><button class="pil" data-t="1">Coba sekarang</button></div></div>`;
  pasang(null); jadi('diam'); L.aktif = null; L.kunci = true; const g = $('img', isiKenal); if (g.complete && g.naturalWidth) lensaDiTangan(); else g.onload = lensaDiTangan;
  bilah(); siapkanKata(); for (const [x] of Object.values(UCAPAN)) new Image().src = `img/pandu/${x}.webp`; new Image().src = 'img/pandu/warung.webp';
}
const IKON_FOTO = $('#b-foto svg').outerHTML, IKON_KOLEKSI = $('#b-koleksi svg').outerHTML, IKON_CARI = '<svg viewBox="0 0 28 28" width="28" height="28" aria-hidden="true"><circle cx="12" cy="12" r="7.5" fill="none" stroke="currentColor" stroke-width="2.6"/><path d="M17.5 17.5L25 25" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>';
function siap() {
  tutupTur(); setel('kenal', 2); layar = 'kenal'; kenalEl.classList.add('siap'); pasang(null); mode('sembunyi');
  isiKenal.innerHTML = `<img src="${maskot('peace')}" alt="Ayumu berpose peace"><div class="ucap"><h1>Siap dipakai!</h1><ul><li>${IKON_FOTO}<span><b>Foto</b> tulisan apa pun yang kamu temui</span></li><li>${IKON_CARI}<span><b>Cari</b> lewat lensa di tengah bawah</span></li><li>${IKON_KOLEKSI}<span><b>Koleksi</b> menyimpan kata pilihanmu</span></li></ul><div><button class="lewat" data-t="beranda">Ke beranda</button><button class="pil" data-t="foto">Potret sekarang</button></div></div>`;
  buka(kenalEl, W / 2, H - 60); getar([20, 50, 20, 50, 40]); bilah();
}

/* ---------- empat langkah ---------- */
// Isi kamus untuk kata di foto contoh, diambil selagi orangnya membaca sapaan.
let isiKata = null;
const siapkanKata = () => isiKata ??= (async () => { const e = new Map(); for (const [, k, b] of KATA_TUR) if (!e.has(k)) e.set(k, await tanya('kata', { k, b })); return KATA_TUR.map(([s, k, , lb, ...q]) => ({ s, e: e.get(k), lb: lb || undefined, y: 1, q: [q] })).filter((x) => x.e); })();
const letakJendela = () => { const r = muatkan(...FOTO_TUR); Object.assign($('#jendela').style, { left: r.x + 'px', top: r.y + 'px', width: P.w * r.s + 'px', height: P.h * r.s + 'px' }); };

function turPotret() {
  const baru = foto.hidden; layar = 'foto'; langkah(1); ucapkan('potret'); mode('sembunyi'); clearTimeout(P.tunggu?.jam); P.tunggu = null;
  Object.assign(P, { id: -1, url: 'img/pandu/warung.webp', w: FOTO_TUR[0], h: FOTO_TUR[1], kata: [], maju: 0, selesai: false, dibaca: [], aktif: -1, manga: false, ulang: false }, muatkan(...FOTO_TUR)); P.s0 = P.s;
  bidang.style.width = P.w + 'px'; bidang.style.height = P.h + 'px'; const g = $('#gambar'); g.src = P.url; P.img = g; tanda.setAttribute('viewBox', `0 0 ${P.w} ${P.h}`); tanda.innerHTML = ''; L.z = 2; pasang(bidang);
  adegan.hidden = $('#bidik').hidden = false; adegan.classList.remove('membaca'); bakiEl.hidden = bManga.hidden = $('#izin').hidden = true; aturFoto(); letakJendela();
  if (baru) buka(foto); if (!kenalEl.hidden) tutup(kenalEl);
}
async function turJepret() {
  if (P.selesai || adegan.classList.contains('membaca')) return;
  getar(18); $('#kilat').animate([{ opacity: .9 }, { opacity: 0 }], { duration: 380 }); $('#bidik').hidden = true; adegan.classList.add('membaca'); ucapkan('baca');
  const [kata] = await Promise.all([siapkanKata(), new Promise((r) => setTimeout(r, tenang ? 300 : 1700))]); if (tur.n !== 1) return;
  L.disentuh = false; L.aktif = undefined; peristiwa('foto-kata', { i: -1, kata, maju: 1, selesai: true, bagian: false, manga: false });
  jadi('sembunyi'); L.x = W * .8; L.y = -160; turLensa(); lambaikan();
}
function turLensa() { langkah(2); if (P.aktif >= 0) turKena(); else { ucapkan('lensa'); [L.tx, L.ty] = [P.x + 1080 * P.s, P.y + 1050 * P.s]; terbang(L.tx, L.ty); } }
// Lensanya bergoyang ke arah kotak sampai dipegang.
function lambaikan() { setTimeout(() => { if (tur.n !== 2 || L.disentuh || tenang) return; const x = L.tx; L.tx = x - 46; gerak(); setTimeout(() => { if (tur.n === 2 && !L.disentuh) { L.tx = x; gerak(); lambaikan(); } }, 260); }, 1900); }
/** Dipanggil baki waktu lensanya mengenai sebuah kata. */
function turKena() { const x = P.kata[P.aktif]; if (tur.n === 2 && x) ucapkan('lambaian-dua-tangan', `${x.s} itu ${x.lb || singkat(x.e)}.`, 'Coba kotak lain, atau tekan Lengkapnya.'); }
/** Dipanggil halaman kata waktu isinya terpasang. */
function turKata(d) { if (tur.n !== 2 && tur.n !== 3) return; tur.kata = d; langkah(3); if (tersimpan(d)) turTersimpan(); else ucapkan('simpan'); }
function turTersimpan() { ucapkan('tersimpan'); const b = $('.simpan', halKata); b.textContent = 'Lanjut'; b.dataset.t = 4; b.classList.remove('sudah'); }
function turCari() {
  langkah(4); ucapkan('cari'); tutupSemuaKata(); layar = 'cari'; dariFoto = false; $('#cari').classList.remove('atas'); $('#t-saran').hidden = false; bakiEl.hidden = true; pasang(null);
  buka($('#cari')); mode('ikon'); kotakCari.value = ''; tampil(); bilah();
}
/** Dipanggil pencarian: apakah ketikannya menemukan sesuatu. */
function turHasil(ada) { if (tur.n !== 4) return; ucapkan(ada ? 'ketemu' : 'cari'); $('#t-lanjut').hidden = !ada; }

/* ---------- keluar dan tombol ---------- */
// Membereskan layar yang dipakai langkah-langkahnya, dari mana pun keluarnya.
function tutupTur() {
  if (!tur.n) return; langkah(0); clearTimeout(P.tunggu?.jam); P.tunggu = null; P.id = 0; P.kata = []; tutupSemuaKata(); foto.hidden = $('#cari').hidden = $('#bidik').hidden = bakiEl.hidden = true; adegan.classList.remove('membaca'); kotakCari.value = ''; kotakCari.blur(); nomorCari++; beranda();
}
const lewatiKenal = () => { tutupTur(); setel('kenal', 2); L.kunci = false; kenalEl.hidden = true; layar = 'beranda'; };
function selesaiTur(lewat) {
  tutupTur(); setel('kenal', 2); tutup(kenalEl); pulang(); if (!kabar.hidden) return;
  tip('beranda', lewat ? 'acungan-jempol' : 'menunjuk-samping', lewat ? 'Oke! Perkenalannya bisa diulang kapan saja lewat logo PhiLook di atas.' : 'Tarik lensa Cari ke huruf besar di bawah. Tiap bagiannya punya arti!'); beranda();
}
function pindahTur(ke) {
  if (ke === 'lewati') selesaiTur(true); else if (ke === 'beranda') selesaiTur(); else if (ke === 'foto') { bukaFoto(true); tutup(kenalEl); hidup(true); }
  else if (ke === '1') { getar(12); turPotret(); } else if (ke === '4') turCari(); else if (ke === '5') siap();
}
for (const el of [isiKenal, panduEl, $('#fcari')]) el.addEventListener('click', (e) => { const b = e.target.closest('[data-t]'); if (b) pindahTur(b.dataset.t); });
$('#t-saran').onclick = (e) => { const b = e.target.closest('button'); if (b) { kotakCari.value = b.textContent; kotakCari.blur(); tampil(); } };
/** Tombol kembali HP selama perkenalan: selalu mundur satu langkah. */
function mundurTur() {
  if (tur.n === 1) kenal(); else if (tur.n === 2) turPotret(); else if (tur.n === 4) { $('#cari').hidden = true; layar = 'foto'; pasang(bidang); L.aktif = undefined; langkah(2); if (P.aktif >= 0) terbangKe(P.aktif); bukaKata(tur.kata); }
}

/* ---------- petunjuk sekali saja ---------- */
// Hal yang lebih jarang dipakai baru dijelaskan waktu pertama kali ditemui.
const tipEl = $('#tip'); let jamTip;
function tip(tempat, gambar, teks) {
  tipEl.className = tempat; tipEl.innerHTML = `<img src="img/chibi/${gambar}.webp" alt=""><p>${teks}</p><button class="silang" aria-label="Tutup petunjuk"></button>`; tipEl.hidden = false; tipEl.style.cssText = tempat === 'foto' && L.ty < H * .5 ? `top:auto;bottom:${H - bakiEl.offsetTop + 12}px` : ''; clearTimeout(jamTip); // di layar foto: menjauh dari lensanya
  if (tempat !== 'beranda') jamTip = setTimeout(tutupTip, 12000);
  if (!tenang) tipEl.animate([{ transform: 'translateY(24px) scale(.9)', opacity: 0 }, { transform: 'none', opacity: 1 }], { duration: 380, easing: 'cubic-bezier(.2,1.5,.4,1)' });
}
function tutupTip() { if (tipEl.hidden) return; clearTimeout(jamTip); tipEl.hidden = true; if (tipEl.className === 'beranda' && layar === 'beranda') beranda(); }
tipEl.onclick = tutupTip;
/** Tampilkan sekali seumur pemasangan. */
function sekali(nama, ...isi) { if (tur.n || setelan['tip-' + nama]) return; setel('tip-' + nama, 1); tip(...isi); }
