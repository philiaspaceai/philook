/* Lensa: kaca pembesar yang jadi logo, tombol cari, dan alat baca sekaligus. */
const lup = $('#lup'), klon = $('#klon'), label = $('#label'), putar = $('#putar');
const L = { x: 0, y: 0, s: .4, r: 0, tx: 0, ty: 0, ts: .4, vx: 0, vy: 0, vs: 0, mode: 'dok', tarik: false, jalan: false, aktif: null, sumber: null, z: 1.45 };
const Z = 1.45, JARI = 138;
const pos = {
  dok: () => [W / 2, H - 92 - TB, .45],
  ikon: () => [36, $('#fcari').offsetTop + 36, .17],
  sembunyi: () => [W / 2, H + 260, .6],
  diam: () => [L.tx, L.ty, 1],
};

function mode(m) {
  L.mode = m; L.miring = 0; lup.classList.toggle('dok', m === 'dok' || m === 'ikon'); lup.classList.remove('baca');
  [L.tx, L.ty, L.ts] = pos[m]();
  if (m === 'dok' || m === 'ikon') { L.aktif = null; tulis(m === 'dok' ? 'Cari' : ''); }
  lup.style.pointerEvents = m === 'ikon' ? 'none' : ''; lup.setAttribute('aria-hidden', m === 'sembunyi'); lup.tabIndex = m === 'dok' ? 0 : -1;
  gerak();
}

function tulis(t, pop) {
  label.textContent = t; const p = Math.max(1, ...t.split(/[\s-]/).map((x) => x.length));
  // Lensa yang terpotong tepi layar: tulisannya digeser ke bagian kaca yang masih kelihatan.
  const kiri = L.mode === 'diam' ? Math.max(0, 80 - L.tx) : 0, kanan = L.mode === 'diam' ? Math.max(0, 80 - (W - L.tx)) : 0, sempit = (140 - kiri - kanan) / 140, atas = L.mode === 'diam' ? Math.max(0, 80 + TA - L.ty) : 0;
  label.style.padding = `${14 + atas}px ${14 + kanan}px 14px ${14 + kiri}px`; label.style.fontSize = t === 'Cari' ? '46px' : Math.max(14, Math.min(38, 225 / p, t.length > 16 ? 25 : 38) * sempit) + 'px';
  if (pop && !tenang) { label.classList.remove('pop'); void label.offsetWidth; label.classList.add('pop'); }
}

// Isi kaca: salinan yang diperbesar dari apa pun yang ada di bawah lensa.
function pasang(el) {
  L.sumber = el; klon.innerHTML = ''; if (!el) return;
  if (el === bidang) { klon.append(P.salin = Object.assign(new Image(), { src: P.url, draggable: false })); aturFoto(); return; }
  const c = el.cloneNode(true); c.removeAttribute('id');
  c.style.cssText = `position:absolute;inset:auto;left:0;top:0;width:${W}px;height:${H}px;animation:none;overflow:hidden;background:${el.id === 'poster' ? 'var(--bg)' : 'none'}`;
  klon.append(c);
}

function kena() {
  if (!L.sumber || L.mode !== 'diam' || L.kunci) return;
  if (L.sumber === bidang) return kenaFoto();
  const k = hp.getBoundingClientRect(); let ter = null, jr = 1e9;
  for (const w of $$('.w', L.sumber)) for (const r of w.getClientRects()) {
    const x = L.x + k.left, y = L.y + k.top, p = 8;
    if (x > r.left - p && x < r.right + p && y > r.top - p && y < r.bottom + p) { const d = Math.hypot(x - (r.left + r.right) / 2, y - (r.top + r.bottom) / 2); if (d < jr) { jr = d; ter = w; } }
  }
  const kini = ter ? ter.dataset.g : null; if (kini === L.aktif) return;
  L.aktif = kini; lup.classList.toggle('kosong', !ter);
  if (ter) { getar(9); L.saatKena?.(+kini); } else tulis('');
}

let akhir = 0;
function gerak() { if (!L.jalan) { L.jalan = true; akhir = performance.now(); requestAnimationFrame(tik); } }
function tik(t) {
  // Waktu dari requestAnimationFrame bisa lebih awal daripada performance.now() kalau HP-nya tersendat; jangan sampai minus.
  const dt = Math.max(.004, Math.min(.032, (t - akhir) / 1000)); akhir = t;
  if (tenang) { L.x = L.tx; L.y = L.ty; L.s = L.ts; L.vx = L.vy = L.vs = 0; } else for (let i = 0; i < 2; i++) {
    const d = dt / 2, k = L.tarik ? 900 : 210, c = L.tarik ? 52 : 20;
    L.vx += ((L.tx - L.x) * k - L.vx * c) * d; L.x += L.vx * d; L.vy += ((L.ty - L.y) * k - L.vy * c) * d; L.y += L.vy * d;
    L.vs += ((L.ts - L.s) * 260 - L.vs * 22) * d; L.s += L.vs * d;
  }
  L.r += ((L.miring || 0) + (L.mode === 'diam' ? Math.max(-16, Math.min(16, -L.vx * .022)) : 0) - L.r) * .2;
  lup.style.transform = `translate(${L.x}px,${L.y}px) rotate(${L.r}deg) scale(${L.s})`; putar.style.transform = `rotate(${-L.r}deg)`;
  klon.style.transform = `translate(${-L.x * L.z}px,${-L.y * L.z}px) scale(${L.z})`; kena();
  const diam = !L.tarik && Math.abs(L.tx - L.x) + Math.abs(L.ty - L.y) < .3 && Math.abs(L.vx) + Math.abs(L.vy) < 3 && Math.abs(L.ts - L.s) < .002 && Math.abs(L.r - (L.miring || 0)) < .1;
  if (diam) L.jalan = false; else requestAnimationFrame(tik);
}

let mulaiTarik = null;
lup.addEventListener('pointerdown', (e) => {
  e.preventDefault(); if (mulaiTarik) return; const [x, y] = titik(e);
  mulaiTarik = { x: e.clientX, y: e.clientY, id: e.pointerId, geser: false, dok: L.mode === 'dok', ox: L.x - x, oy: L.y - y }; lup.setPointerCapture(e.pointerId);
});
lup.addEventListener('pointermove', (e) => {
  const m = mulaiTarik; if (!m || m.id !== e.pointerId) return;
  if (!m.geser && Math.hypot(e.clientX - m.x, e.clientY - m.y) < 7) return;
  if (!m.geser) {
    m.geser = true; L.tarik = true; L.kunci = false; L.disentuh = true;
    if (L.mode === 'dok') { L.mode = 'diam'; L.aktif = undefined; lup.classList.remove('dok'); lup.classList.add('kosong'); }
  }
  // Lensa selalu di atas jari, jadi tulisannya tidak tertutup tangan.
  const [x, y] = titik(e), oy = m.dok ? -JARI : Math.min(m.oy, -70), ox = m.dok ? 0 : m.ox;
  L.tx = Math.max(20, Math.min(W - 20, x + ox)); L.ty = Math.max(TA + 12, Math.min(H - 60, y + oy)); L.ts = 1; gerak();
});
const lepasTarik = (e) => {
  const m = mulaiTarik; if (!m || m.id !== e.pointerId) return; mulaiTarik = null; L.tarik = false;
  if (!m.geser && e.type === 'pointerup') { if (L.mode === 'dok') bukaCari(); else if (layar === 'foto') ketukLensa(...titik(e)); return; }
  if (layar === 'beranda') mode('dok'); gerak();
};
lup.addEventListener('pointerup', lepasTarik); lup.addEventListener('pointercancel', lepasTarik);
lup.addEventListener('keydown', (e) => { if ((e.key === 'Enter' || e.key === ' ') && L.mode === 'dok') { e.preventDefault(); bukaCari(); } });
const terbang = (x, y) => { L.miring = 0; L.mode = 'diam'; lup.classList.remove('dok'); L.tx = x; L.ty = y; L.ts = 1; gerak(); };
