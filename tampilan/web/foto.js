/* Foto: kamera atau galeri, lalu tulisan Jepangnya ditandai dan bisa disentuh. Yang terlewat dibaca ulang begitu lensa diam di atasnya. */
const bidang = $('#bidang'), adegan = $('#adegan'), tanda = $('#tanda'), foto = $('#foto'), bakiEl = $('#baki'), bManga = $('#b-manga');
const P = { id: 0, url: '', w: 0, h: 0, s: 1, s0: 1, x: 0, y: 0, kata: [], maju: 0, selesai: false, dibaca: [], tunggu: null, aktif: -1 };
const BAWAH = () => 200 + TB;

/* ---------- letak foto di layar ---------- */
const muatkan = (w, h) => { const t = H - TA - BAWAH(), s = Math.min(W / w, t / h); return { s, x: (W - w * s) / 2, y: TA + (t - h * s) / 2 }; };
function aturFoto() {
  const t = `translate(${P.x}px,${P.y}px) scale(${P.s})`; bidang.style.transform = t;
  if (P.salin) { P.salin.style.cssText = `position:absolute;left:0;top:0;max-width:none;transform-origin:0 0;width:${P.w}px;height:${P.h}px;transform:${t}`; }
}
function geserFoto(x, y, s) {
  s = Math.max(P.s0, Math.min(P.s0 * 8, s)); const w = P.w * s, h = P.h * s, a = TA, b = H - BAWAH();
  P.s = s; P.x = w <= W ? (W - w) / 2 : Math.max(W - w, Math.min(0, x)); P.y = h <= b - a ? a + (b - a - h) / 2 : Math.max(b - h, Math.min(a, y));
  aturFoto(); L.aktif = undefined; if (L.mode === 'diam') gerak();
}

/* ---------- kamera ---------- */
async function bukaFoto(langsung) {
  const b = $('#b-foto').getBoundingClientRect(), k = hp.getBoundingClientRect(); layar = 'foto'; mode('sembunyi');
  P.id = 0; adegan.hidden = bakiEl.hidden = $('#izin').hidden = bManga.hidden = true; $('#bidik').hidden = true;
  if (foto.hidden) buka(foto, b.left - k.left + b.width / 2, b.top - k.top + 30); bilah();
  if (langsung !== true) hidup();
}
async function hidup(izinBaru) {
  P.id = 0; tanya('tutup-foto'); mode('sembunyi'); pasang(null); adegan.hidden = bakiEl.hidden = bManga.hidden = true; bakiEl.style.animation = '';
  const r = muatkan(3, 4), kotak = { x: 0, y: r.y, w: W, h: r.s * 4 };
  Object.assign($('#jendela').style, { left: r.x + 'px', top: r.y + 'px', width: 3 * r.s + 'px', height: 4 * r.s + 'px' });
  kotak.x = r.x; kotak.w = 3 * r.s;
  const j = await tanya('hp/kamera', { on: 1, ...kotak, minta: izinBaru ? 1 : 0 }); if (layar !== 'foto') return;
  if (!j?.izin) { mintaIzin(j?.tolak); return; }
  $('#izin').hidden = true; $('#bidik').hidden = false; tanya('siap-foto');
  $('#senter').style.visibility = j.senter ? '' : 'hidden'; $('#senter').setAttribute('aria-pressed', false);
  setTimeout(() => { if (layar === 'foto' && !P.id && !$('#bidik').hidden) document.documentElement.classList.add('tembus'); }, tenang ? 0 : 440);
}
function mintaIzin(tolak) {
  $('#bidik').hidden = true; const i = $('#izin'); i.hidden = false;
  i.innerHTML = `<img src="${maskot('kedip')}" alt=""><div class="ucap"><h1>${tolak ? 'Kameranya masih terkunci' : 'Pinjam kameranya, boleh, ya?'}</h1><p>${tolak ? 'Izinnya bisa dinyalakan di setelan HP, bagian Izin. Atau pakai foto yang sudah ada di galeri.' : 'Dipakai cuma buat memotret tulisan Jepang. Fotonya dibaca di HP ini dan tidak dikirim ke mana pun.'}</p><div class="tumpuk-tombol"><button class="pil" data-x="${tolak ? 'setelan' : 'boleh'}">${tolak ? 'Buka setelan' : 'Boleh'}</button><button class="pil garis" data-x="galeri">Dari galeri</button></div><div><button class="lewat" data-x="contoh">Coba foto contoh</button><button class="lewat" data-x="pulang">Nanti saja</button></div></div>`;
}
$('#izin').onclick = (e) => {
  const x = e.target.closest('[data-x]')?.dataset.x; if (!x) return;
  if (x === 'boleh') hidup(true); else if (x === 'setelan') tanya('hp/setelan'); else if (x === 'galeri') tanya('hp/galeri'); else if (x === 'contoh') tanya('hp/contoh'); else tutupFoto();
};
saat('izin', ({ ok, tolak }) => { if (layar !== 'foto' || P.id) return; if (ok) hidup(); else mintaIzin(tolak); });

let memotret = false;
$('#rana').onclick = async () => {
  if (tur.n) { turJepret(); return; }
  if (memotret) return; memotret = true; getar(18); $('#kilat').animate([{ opacity: .9 }, { opacity: 0 }], { duration: 380 }); $('#rana').classList.add('kerja');
  if (await tanya('hp/jepret') === false) { memotret = false; $('#rana').classList.remove('kerja'); pesan('Kameranya belum siap, coba sekali lagi'); }
};
$('#galeri').onclick = () => tanya('hp/galeri');
$('#contoh').onclick = () => tanya('hp/contoh');
$('#senter').onclick = async (e) => { const b = e.currentTarget, on = b.getAttribute('aria-pressed') !== 'true'; b.setAttribute('aria-pressed', on); await tanya('hp/senter', { on: on ? 1 : 0 }); };
saat('potret-gagal', ({ sebab }) => { memotret = false; $('#rana').classList.remove('kerja'); pesan(sebab || 'Fotonya gagal diambil, coba lagi'); });

function tutupFoto() {
  document.documentElement.classList.remove('tembus'); P.id = 0; clearTimeout(P.tunggu?.jam); tanya('hp/kamera', { on: 0 }); tanya('tutup-foto');
  tutup(foto, W - 60, H - 60); pulang();
}
$('#f-tutup').onclick = tutupFoto; $('#b-foto').onclick = bukaFoto;

/* ---------- foto masuk ---------- */
saat('foto-siap', ({ i, w, h }) => {
  if (tur.n || layar === 'kenal') lewatiKenal();
  memotret = false; $('#rana').classList.remove('kerja');
  if (layar !== 'foto') { if (!$('#kata').hidden) tutupSemuaKata(); $('#dalam').hidden = $('#cari').hidden = $('#koleksi').hidden = true; bukaFoto(true); }
  Object.assign(P, { id: i, url: `/foto/${i}.jpg`, w, h, kata: [], maju: 0, selesai: false, dibaca: [], aktif: -1, manga: false, ulang: false }, muatkan(w, h)); P.s0 = P.s; bManga.hidden = true;
  document.documentElement.classList.remove('tembus'); $('#bidik').hidden = $('#izin').hidden = true; tanya('hp/kamera', { on: 0 });
  bidang.style.width = w + 'px'; bidang.style.height = h + 'px'; const g = $('#gambar'); g.src = P.url; P.img = g; tanda.setAttribute('viewBox', `0 0 ${w} ${h}`); tanda.innerHTML = '';
  adegan.hidden = false; adegan.classList.add('membaca'); aturFoto(); L.z = 2; L.disentuh = false; L.aktif = undefined; pasang(bidang); baki();
  jadi('sembunyi'); L.x = W * .8; L.y = -160; L.s = 1; tanya('baca', { i });
});
saat('foto-gagal', ({ i, sebab }) => { if (i !== P.id) return; console.error(sebab); P.selesai = true; P.ulang = false; adegan.classList.remove('membaca'); lup.classList.remove('baca'); pesan('Fotonya gagal dibaca. Coba foto lagi, ya.'); baki(); });

// Tombol Manga: menyala sendiri kalau fotonya dikenali sebagai halaman manga, dan bisa dibalik kalau tebakannya salah.
bManga.onclick = () => {
  if (!P.id || !P.selesai) return; getar(12); P.manga = !P.manga; P.selesai = false; P.ulang = true; P.maju = .5; P.aktif = -1; L.aktif = undefined; clearTimeout(P.tunggu?.jam); P.tunggu = null;
  bManga.setAttribute('aria-pressed', P.manga); adegan.classList.add('membaca'); $('.on', tanda)?.classList.remove('on'); sorot(); lup.classList.add('baca'); baki(); tanya('manga', { i: P.id, on: P.manga ? 1 : 0 });
};

const tengah = (q) => [(q[0] + q[2] + q[4] + q[6]) / 4, (q[1] + q[3] + q[5] + q[7]) / 4];
const jati = (x) => { const [a, b] = tengah(x.q[0]); return x.s + '|' + Math.round(a / P.w * 40) + '|' + Math.round(b / P.h * 40); };
saat('foto-kata', ({ i, kata, maju, selesai, bagian, manga }) => {
  if (i !== P.id) return; const lama = new Set(P.kata.map(jati)), pilih = P.kata[P.aktif];
  P.kata = kata; P.maju = maju; if (selesai) { P.selesai = true; P.ulang = false; P.manga = manga; bManga.hidden = !kata.length || !!tur.n; bManga.setAttribute('aria-pressed', manga); } for (const x of kata) kenali(x.e);
  let n = 0; const tepi = 5 / P.s0;
  tanda.innerHTML = kata.map((x, j) => {
    const baru = !lama.has(jati(x)), k = x.kc ? 'kc' : x.rg ? 'rg' : '';
    return `<g data-j="${j}" class="${k}${baru && !x.kc ? ' baru' : ''}" ${baru && !x.kc ? `style="--n:${Math.min(24, n++)}"` : ''}>${x.q.map((q) => { const d = `d="M${lebarkan(q, tepi).join(' ')}z"`; return `<path class="bayang" ${d}/><path ${d}/>`; }).join('')}</g>`;
  }).join('');
  if (selesai) adegan.classList.remove('membaca');
  P.aktif = -1; L.aktif = undefined; lup.classList.remove('baca');
  if (pilih) { const j = P.kata.findIndex((x) => jati(x) === jati(pilih)); if (j < 0) baki(); else if (L.mode !== 'diam') { P.aktif = j; baki(); } }
  if (!tur.n && !L.disentuh && L.mode === 'sembunyi' && kata.some((x) => !x.kc)) terbangKe(paling()); else gerak();
  if (P.aktif < 0 && !pilih) baki();
  if (selesai && manga && !bagian) sekali('manga', 'foto', 'bingung-polos', 'Ini halaman manga, ya? Kalau tebakanku salah, tekan tombol Manga di atas.');
  if (bagian) { P.usai = [L.x, L.y]; setTimeout(() => { if (P.id === i && P.aktif < 0) baki('kosong'); }, 60); }
});
// Garis tanda sedikit di luar hurufnya.
const lebarkan = (q, d) => { const [cx, cy] = tengah(q); return [0, 1, 2, 3].map((i) => { const x = q[i * 2], y = q[i * 2 + 1], r = Math.hypot(x - cx, y - cy) || 1; return `${(x + (x - cx) / r * d).toFixed(1)} ${(y + (y - cy) / r * d).toFixed(1)}`; }); };
// Kata pertama yang disorot: tulisannya besar, dekat tengah foto, dan sebisa mungkin berkanji.
const paling = () => {
  let best = 0, nilai = -1;
  P.kata.forEach((x, j) => { if (x.kc) return; const q = x.q[0], [a, b] = tengah(q), t = Math.min(Math.hypot(q[0] - q[6], q[1] - q[7]), Math.hypot(q[0] - q[2], q[1] - q[3])) / P.h, v = t * (1.3 - Math.hypot(a / P.w - .5, b / P.h - .45)) * (x.y > .85 ? 1 : .6) * (/[\u3400-\u9fff]/.test(x.s) ? 1 : [...x.s].length > 2 ? .8 : .35); if (v > nilai) { nilai = v; best = j; } });
  return best;
};
// Kata yang sedang di luar layar (fotonya diperbesar) digeser masuk dulu.
const terbangKe = (j) => {
  const [a, b] = tengah(P.kata[j].q[0]), x = P.x + a * P.s, y = P.y + b * P.s, atas = TA + 12, bawah = H - BAWAH() + 10;
  if (x < 0 || x > W || y < atas || y > bawah) geserFoto(x < 0 || x > W ? W / 2 - a * P.s : P.x, y < atas || y > bawah ? (atas + bawah) / 2 - b * P.s : P.y, P.s);
  terbang(P.x + a * P.s, Math.max(atas, P.y + b * P.s));
};

/* ---------- lensa di atas foto ---------- */
const jarakKotak = (q, x, y) => {
  let dalam = true, d = 1e9;
  for (let i = 0; i < 4; i++) {
    const ax = q[i * 2], ay = q[i * 2 + 1], bx = q[(i * 2 + 2) % 8], by = q[(i * 2 + 3) % 8], ex = bx - ax, ey = by - ay, l = ex * ex + ey * ey || 1;
    if (ex * (y - ay) - ey * (x - ax) < 0) dalam = false; const t = Math.max(0, Math.min(1, ((x - ax) * ex + (y - ay) * ey) / l)); d = Math.min(d, Math.hypot(x - ax - ex * t, y - ay - ey * t));
  }
  return dalam ? 0 : d;
};
function diTitik(sx, sy, longgar = 9) {
  const x = (sx - P.x) / P.s, y = (sy - P.y) / P.s, maks = longgar / P.s; let best = -1, nilai = 1e18;
  P.kata.forEach((k, j) => { for (const q of k.q) { const d = jarakKotak(q, x, y); if (d > maks) continue; const [a, b] = tengah(q), v = d * 1e4 + Math.hypot(a - x, b - y) + (k.kc ? 1 : 0); if (v < nilai) { nilai = v; best = j; } } });
  return best;
}
// Kacanya bening: hanya kata yang sedang dibahas kartu di bawah yang diberi garis tipis.
function sorot() { const s = $('#sorot'), k = P.kata[P.aktif]; if (s) s.innerHTML = k ? k.q.map((q) => `<path stroke-width="${2.5 / P.s / L.z}" d="M${lebarkan(q, 3 / P.s).join(' ')}z"/>`).join('') : ''; }
function kenaFoto() {
  if (!P.id) return; const j = diTitik(L.x, L.y);
  if (j !== L.aktif) {
    L.aktif = P.aktif = j; $('.on', tanda)?.classList.remove('on'); sorot();
    if (j >= 0) { getar(9); $(`[data-j="${j}"]`, tanda)?.classList.add('on'); baki(); }
  }
  if (j >= 0 || !P.selesai) { clearTimeout(P.tunggu?.jam); P.tunggu = null; return; }
  if (P.tunggu && Math.hypot(P.tunggu.x - L.x, P.tunggu.y - L.y) < 12) return;
  clearTimeout(P.tunggu?.jam); P.tunggu = { x: L.x, y: L.y, jam: setTimeout(bacaDiSini, 620) };
}
// Lensa diam di bagian tanpa tanda: potong bagian itu, perbesar, dan baca lagi.
function bacaDiSini() {
  if (tur.n || !P.id || !P.selesai || L.mode !== 'diam' || P.aktif >= 0 || layar !== 'foto' || !$('#kata').hidden) return;
  const x = (L.x - P.x) / P.s, y = (L.y - P.y) / P.s, r = Math.max(70, 118 / P.s); if (x < 0 || y < 0 || x > P.w || y > P.h) return;
  if (P.dibaca.some((d) => Math.hypot(d.x - x, d.y - y) < r * .35 && d.r < r * 1.4)) return;
  P.dibaca.push({ x, y, r }); lup.classList.add('baca'); baki('sini');
  const a = Math.max(0, x - r), b = Math.max(0, y - r); tanya('bagian', { i: P.id, x: Math.round(a), y: Math.round(b), w: Math.round(Math.min(P.w, x + r) - a), h: Math.round(Math.min(P.h, y + r) - b) });
}
// Ketukan di lensa: di dalam kaca membuka kata lengkapnya, di luar kaca berarti menyentuh kata lain di bawahnya.
function ketukLensa(x, y) { if (Math.hypot(x - L.x, y - L.y) < 92) { const k = P.kata[P.aktif]; if (k) bukaKata(k.e, L.x, L.y); } else ketukFoto(x, y); }
function ketukFoto(x, y) { L.disentuh = true; const j = diTitik(x, y, 16); if (j >= 0) terbangKe(j); else terbang(x, Math.max(TA + 12, y)); }

/* ---------- geser dan cubit foto ---------- */
const jariFoto = new Map(); let cubit = null;
adegan.addEventListener('pointerdown', (e) => {
  adegan.setPointerCapture(e.pointerId); jariFoto.set(e.pointerId, titik(e)); const j = [...jariFoto.values()];
  cubit = { x: P.x, y: P.y, s: P.s, j: j.map((p) => [...p]), jauh: j.length > 1 ? 99 : 0 };
});
adegan.addEventListener('pointermove', (e) => {
  if (!jariFoto.has(e.pointerId) || !cubit) return; jariFoto.set(e.pointerId, titik(e)); const a = cubit.j, b = [...jariFoto.values()];
  cubit.jauh = Math.max(cubit.jauh, Math.hypot(b[0][0] - a[0][0], b[0][1] - a[0][1])); if (cubit.jauh < 8) return; L.disentuh = true;
  if (b.length === 1) { geserFoto(cubit.x + b[0][0] - a[0][0], cubit.y + b[0][1] - a[0][1], cubit.s); return; }
  const d = (p) => Math.hypot(p[0][0] - p[1][0], p[0][1] - p[1][1]), t = (p) => [(p[0][0] + p[1][0]) / 2, (p[0][1] + p[1][1]) / 2], [ax, ay] = t(a), [bx, by] = t(b);
  const s = Math.max(P.s0, Math.min(P.s0 * 8, cubit.s * d(b) / d(a))); geserFoto(bx - (ax - cubit.x) * s / cubit.s, by - (ay - cubit.y) * s / cubit.s, s);
});
for (const n of ['pointerup', 'pointercancel']) adegan.addEventListener(n, (e) => {
  if (!jariFoto.delete(e.pointerId)) return; const c = cubit;
  if (jariFoto.size) cubit = { x: P.x, y: P.y, s: P.s, j: [...jariFoto.values()].map((p) => [...p]), jauh: 99 }; else { cubit = null; if (n === 'pointerup' && c && c.jauh < 8 && P.id) ketukFoto(...titik(e)); }
});

/* ---------- baki hasil ---------- */
// Potongan foto aslinya ditampilkan di samping hasil, jadi pembaca bisa mencocokkan sendiri.
function cuplik(x) {
  if (x.q.length > 1) {
    const k = x.q.map((q) => { const a = [q[0], q[2], q[4], q[6]], b = [q[1], q[3], q[5], q[7]], l = Math.min(...a), t = Math.min(...b); return [l, t, Math.max(...a) - l, Math.max(...b) - t]; }), kiri = Math.min(...k.map((v) => v[0])), atas = Math.min(...k.map((v) => v[1]));
    const luas = (Math.max(...k.map((v) => v[0] + v[2])) - kiri) * (Math.max(...k.map((v) => v[1] + v[3])) - atas);
    if (luas > 2.2 * k.reduce((n, v) => n + v[2] * v[3], 0)) return jejerkan(k);
  }
  const t = x.q.flatMap((q) => [0, 1, 2, 3].map((i) => [q[i * 2], q[i * 2 + 1]])), xs = t.map((p) => p[0]), ys = t.map((p) => p[1]);
  let a = Math.min(...xs), b = Math.min(...ys), w = Math.max(...xs) - a, h = Math.max(...ys) - b; const d = Math.min(w, h) * .18; a = Math.max(0, a - d); b = Math.max(0, b - d); w = Math.min(P.w - a, w + 2 * d); h = Math.min(P.h - b, h + 2 * d);
  const s = Math.min(116 / w, 84 / h), c = document.createElement('canvas'), r = Math.min(3, devicePixelRatio || 1); c.className = 'cuplik'; c.width = Math.max(1, w * s * r); c.height = Math.max(1, h * s * r); c.style.width = w * s + 'px'; c.style.height = h * s + 'px';
  try { c.getContext('2d').drawImage(P.img, a, b, w, h, 0, 0, c.width, c.height); } catch { /* fotonya belum selesai dimuat */ }
  return c;
}
// Kata yang terpotong ganti baris: potongannya dijejerkan supaya tetap terbaca utuh.
function jejerkan(k) {
  const tegak = k[0][3] > k[0][2] * 1.2 && k.length > 1, tebal = Math.max(...k.map((v) => v[tegak ? 2 : 3])), skala = k.map((v) => tebal / v[tegak ? 2 : 3]), panjang = k.reduce((n, v, i) => n + v[tegak ? 3 : 2] * skala[i], 0);
  const [w, h] = tegak ? [tebal, panjang] : [panjang, tebal], s = Math.min(116 / w, 84 / h), r = Math.min(3, devicePixelRatio || 1), c = document.createElement('canvas'), g = c.getContext('2d'); c.className = 'cuplik'; c.width = Math.max(1, w * s * r); c.height = Math.max(1, h * s * r); c.style.width = w * s + 'px'; c.style.height = h * s + 'px';
  let n = 0; k.forEach((v, i) => { const a = v[2] * skala[i] * s * r, b = v[3] * skala[i] * s * r; try { g.drawImage(P.img, ...v, tegak ? 0 : n, tegak ? n : 0, a, b); } catch { /* fotonya belum selesai dimuat */ } n += tegak ? b : a; }); return c;
}
function baki(keadaan) {
  if (tur.n && !P.kata[P.aktif]) { bakiEl.hidden = true; return; }
  const b = bakiEl, x = P.kata[P.aktif], baruMuncul = b.hidden, e = x?.e; b.hidden = false; b.style.setProperty('--pw', e ? warna(e) : '#fff'); if (!baruMuncul) b.style.animation = 'none';
  const n = P.kata.filter((k) => !k.kc).length, tombol = `<button class="pil garis" data-x="ulang">Foto lagi</button>`;
  if (e) {
    const c = [x.lb ? `${aman(x.s)} = ${aman(x.lb)}` : asalBentuk(x), x.rg ? 'Ada huruf yang kurang yakin. Cocokkan dengan fotonya, ya.' : ''].filter(Boolean).join('<br>');
    b.innerHTML = `<div class="isi">${e.nm ? CAP_NAMA : ''}<h2 ${PAS(e, 27, 2)}>${aman(e.k)}</h2>${e.k === e.b ? '' : `<small ${PAS(e, 15, 2, 'b')}>${aman(e.b)}</small>`}<p>${aman(e.nm ? besarkan(ringkasNama(e, true)) : e.a)}</p>${c ? `<em>${c}</em>` : ''}</div><button class="bulat bunyi" aria-label="Dengarkan">${SPK}</button><div class="aksi">${tur.n ? '' : `${tombol}<button class="pil garis" data-x="betulkan">Betulkan</button>`}<button class="pil lebar" data-x="buka">Lengkapnya</button></div>`;
    b.prepend(cuplik(x)); pas(b); turKena(); if (x.rg) sekali('ragu', 'foto', 'bingung-polos', 'Garis putus-putus artinya aku kurang yakin. Cocokkan dengan fotonya, atau tekan Betulkan.'); return;
  }
  const t = keadaan === 'sini' ? 'Bagian ini belum terbaca. Diperbesar dulu, lalu dibaca lagi…'
    : keadaan === 'kosong' ? 'Di sini belum ada tulisan Jepang yang kebaca. Perbesar fotonya dengan dua jari, lalu taruh lensanya lagi.'
      : P.ulang ? P.manga ? 'Dibaca ulang sebagai manga…' : 'Dibaca ulang seperti foto biasa…'
      : !P.selesai ? n ? `${n} kata ketemu, masih lanjut membaca…` : 'Sedang membaca fotonya…'
        : n ? `${n} kata ketemu. Geser lensanya, atau sentuh katanya langsung.` : 'Belum ada tulisan Jepang yang kebaca. Coba lebih dekat, atau cari tempat yang lebih terang.';
  b.innerHTML = `<p class="kabar">${t}</p>${P.selesai ? '' : `<div class="maju"><i style="width:${Math.max(6, P.maju * 100)}%"></i></div>`}<div class="aksi">${tombol}<button class="pil garis" data-x="pulang">Beranda</button></div>`;
}
bakiEl.onclick = (ev) => {
  const b = ev.target.closest('button'), x = P.kata[P.aktif]; if (!b) return;
  if (b.classList.contains('bunyi')) ucap(x.e, b); else if (b.dataset.x === 'ulang') hidup(); else if (b.dataset.x === 'pulang') tutupFoto();
  else if (b.dataset.x === 'betulkan') bukaCari(x.s, true); else bukaKata(x.e, L.x, L.y);
};
