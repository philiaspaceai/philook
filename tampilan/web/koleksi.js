/* Koleksi: kata yang disimpan jadi stiker yang jatuh dan bertumpuk. Bisa dilempar-lempar, bisa juga dilihat sebagai daftar. */
const TEMPEL = (e, m = 34) => `<span class="tempel" ${PAS(e, m, m > 30 ? 3 : 2)} style="--pw:${warna(e)}">${aman(e.k)}</span>`;

function simpan(b) {
  const e = kataKini, q = { k: e.k, b: e.b };
  if (tersimpan(e)) { koleksi = koleksi.filter((x) => x.k !== e.k || x.b !== e.b); tanya('koleksi', { aksi: 'lepas', ...q }); b.classList.remove('sudah'); b.textContent = 'Simpan'; pesan('Dilepas dari Koleksi'); return; }
  const pertama = !setelan.pertama; koleksi.push(e); tanya('koleksi', { aksi: 'tambah', ...q }); b.classList.add('sudah'); b.textContent = 'Tersimpan'; getar([14, 60, 30]);
  if (pertama) setel('pertama', 1); if (tur.n === 3) turTersimpan(); else if (pertama) { setTimeout(rayakan, tenang ? 0 : 700, e); }
  const s = $('#stiker'); s.innerHTML = TEMPEL(e); const t = s.firstChild; pas(s); if (tenang) { s.innerHTML = ''; return; }
  const w = t.offsetWidth, h = t.offsetHeight, z = Math.min(1, W * .4 / w), a = `translate(${W / 2 - w / 2}px,${H * .28 - h / 2}px)`; t.style.display = 'block';
  t.animate([
    { transform: `${a} perspective(700px) rotateX(0) scale(${2.2 * z})`, opacity: 0 }, { transform: `${a} perspective(700px) rotateX(48deg) rotate(-7deg) scale(${2.3 * z})`, opacity: 1, offset: .3 },
    { transform: `translate(${W / 2 - w / 2}px,${H * .2}px) perspective(700px) rotateX(-8deg) rotate(8deg) scale(${1.7 * z})`, opacity: 1, offset: .6 }, { transform: `translate(${W * .12}px,${H + 80}px) rotate(-24deg) scale(${Math.max(.45, .8 * z)})`, opacity: 1 },
  ], { duration: 950, easing: 'cubic-bezier(.4,0,.4,1)' }).onfinish = () => { s.innerHTML = ''; };
}

// Kata pertama yang disimpan dirayakan sekali saja.
function rayakan(e) {
  const r = $('#raya'); r.innerHTML = `<img src="${maskot('peace')}" alt=""><div class="ucap"><h1>Kata pertamamu!</h1><p><span lang="ja">${aman(e.k)}</span> sekarang jadi stiker di Koleksi. Tiap kata yang kamu simpan bakal numpuk di sana.</p><div><button class="lewat" data-x="tutup">Lanjut</button><button class="pil" data-x="lihat">Lihat Koleksi</button></div></div>`;
  buka(r, W / 2, H - 60); getar([20, 50, 20, 50, 40]);
}
$('#raya').onclick = (e) => {
  const x = e.target.closest('[data-x]')?.dataset.x; if (!x) return; tutup($('#raya'), W / 2, H - 60);
  if (x === 'lihat') { tutupSemuaKata(); $('#cari').hidden = true; if (layar === 'foto') { document.documentElement.classList.remove('tembus'); P.id = 0; tanya('tutup-foto'); foto.hidden = true; } bukaKoleksi(); }
};

let benda = [], fisik = 0, t0 = 0, pegang = null;
function bukaKoleksi(diam) {
  layar = 'koleksi'; if (!diam) { mode('sembunyi'); buka($('#koleksi'), 60, H - 60); } bilah();
  const t = $('#tumpuk'), kosong = !koleksi.length, d = $('#daftar'); $('#k-mode').hidden = kosong;
  $('#k-kosong').hidden = !kosong || !d.hidden;
  // Stiker yang baru disimpan didahulukan. Kalau layarnya sudah penuh, sisanya tetap ada di daftar.
  t.innerHTML = koleksi.slice(-60).reverse().map((e) => TEMPEL(e)).join(''); pas(t); const muat = W * (H - 84 - TB - 150 - TA) * .62; let luas = 0; const semua = $$('.tempel', t), daftarKata = koleksi.slice(-60).reverse(); benda = [];
  semua.forEach((el, i) => {
    const w = el.offsetWidth, h = el.offsetHeight; luas += (w + 10) * (h + 14); if (luas > muat && i) { el.remove(); return; }
    benda.push({ el, e: daftarKata[i], w, h, m: Math.max(1, Math.round(w / h)), x: w / 2 + 20 + Math.random() * Math.max(0, W - w - 40), y: -60 - i * 95, a: (Math.random() - .5) * .8, vx: 0, vy: 0, va: (Math.random() - .5) * 2 });
  });
  const sisa = koleksi.length - benda.length; $('#k-sisa').textContent = sisa > 0 && d.hidden ? `${angka(koleksi.length)} kata, ${angka(benda.length)} yang terbaru ditumpuk di sini` : koleksi.length ? `${angka(koleksi.length)} kata` : '';
  d.innerHTML = [...koleksi].reverse().map((e) => `<li><button class="${panjang(e.k) ? 'panjang' : ''}" data-k="${aman(kunci(e))}">${TEMPEL(e, 21)}<span>${aman(e.nm ? ringkasNama(e, true) : e.a)}</span></button></li>`).join(''); pas(d);
  if (tenang) { let y = H - 90 - TB, x = 20, b0 = 0; for (const b of benda) { if (x > 20 && x + b.w > W - 20) { x = 20; y -= b0 + 22; b0 = 0; } b.x = x + b.w / 2; b.y = y - b.h / 2; b.a = 0; x += b.w + 18; b0 = Math.max(b0, b.h); taruh(b); } } else if (!fisik) { t0 = performance.now(); fisik = requestAnimationFrame(jatuh); }
}
const taruh = (b) => { b.el.style.transform = `translate(${b.x - b.w / 2}px,${b.y - b.h / 2}px) rotate(${b.a}rad)`; };
// Tiap stiker = deretan lingkaran, jadi yang panjang tetap bisa miring dan bertumpuk wajar.
const bulatan = (b) => { const r = b.h / 2 + 3, j = Math.max(0, b.w / 2 - r + 3), n = b.m, o = []; for (let i = 0; i < n; i++) { const d = n === 1 ? 0 : -j + 2 * j * i / (n - 1); o.push([b.x + Math.cos(b.a) * d, b.y + Math.sin(b.a) * d, r]); } return o; };
const dorong = (b, px, py, nx, ny, dalam, bagi) => {
  const rx = px - b.x, ry = py - b.y, I = (b.w * b.w + b.h * b.h) / 12, vx = b.vx - b.va * ry, vy = b.vy + b.va * rx, vn = vx * nx + vy * ny; b.x += nx * dalam * bagi; b.y += ny * dalam * bagi; if (vn >= 0) return;
  const rn = rx * ny - ry * nx, j = -1.18 * vn / (1 + rn * rn / I) * bagi; b.vx += j * nx; b.vy += j * ny; b.va += j * rn / I;
  const tx = -ny, ty = nx, vt = vx * tx + vy * ty, rt = rx * ty - ry * tx, f = -vt * .22 * bagi / (1 + rt * rt / I); b.vx += f * tx; b.vy += f * ty; b.va += f * rt / I;
};
function jatuh(t) {
  if (layar !== 'koleksi' || $('#tumpuk').hidden) { fisik = 0; return; }
  const dt = Math.max(0, Math.min(.03, (t - t0) / 1000)) / 3; t0 = t; const dasar = H - 84 - TB; let ribut = !!pegang;
  for (let s = 0; s < 3; s++) {
    for (const b of benda) { if (pegang?.b === b) { b.vx = (pegang.x - b.x) * 18; b.vy = (pegang.y - b.y) * 18; b.va *= .9; } else b.vy += 1900 * dt; b.vx *= .999; b.va *= .992; b.x += b.vx * dt; b.y += b.vy * dt; b.a += b.va * dt; }
    for (const b of benda) for (const [x, y, r] of bulatan(b)) { if (y + r > dasar) dorong(b, x, y + r, 0, -1, y + r - dasar, 1); if (x - r < 4) dorong(b, x - r, y, 1, 0, 4 - (x - r), 1); if (x + r > W - 4) dorong(b, x + r, y, -1, 0, x + r - W + 4, 1); }
    for (let i = 0; i < benda.length; i++) for (let j = i + 1; j < benda.length; j++) {
      const p = benda[i], q = benda[j]; if (Math.hypot(p.x - q.x, p.y - q.y) > (p.w + q.w) / 2 + 30) continue;
      for (const [x, y, r] of bulatan(p)) for (const [u, v, o] of bulatan(q)) { const dx = x - u, dy = y - v, d = Math.hypot(dx, dy) || 1, l = r + o - d; if (l > 0) { const nx = dx / d, ny = dy / d; dorong(p, x - nx * r, y - ny * r, nx, ny, l, .5); dorong(q, u + nx * o, v + ny * o, -nx, -ny, l, .5); } }
    }
  }
  for (const b of benda) { if (Math.abs(b.vx) + Math.abs(b.vy) < 26 && Math.abs(b.va) < .3) { b.vx *= .8; b.va *= .7; } else ribut = true; taruh(b); }
  // Semua sudah diam sekitar satu detik: berhenti menghitung supaya baterai tidak terpakai.
  tenangSejak = ribut ? t : tenangSejak; if (t - tenangSejak > 1200) { fisik = 0; return; } fisik = requestAnimationFrame(jatuh);
}
let tenangSejak = 0;
const tumpuk = $('#tumpuk');
tumpuk.addEventListener('pointerdown', (e) => {
  const el = e.target.closest('.tempel'); if (!el) return; const [x, y] = titik(e), b = benda.find((c) => c.el === el); pegang = { b, x, y, jauh: 0, sx: e.clientX, sy: e.clientY }; tumpuk.setPointerCapture(e.pointerId); getar(6);
  tenangSejak = performance.now(); if (!fisik && !tenang) { t0 = performance.now(); fisik = requestAnimationFrame(jatuh); }
});
tumpuk.addEventListener('pointermove', (e) => { if (!pegang) return; [pegang.x, pegang.y] = titik(e); pegang.jauh = Math.max(pegang.jauh, Math.hypot(e.clientX - pegang.sx, e.clientY - pegang.sy)); });
for (const n of ['pointerup', 'pointercancel']) tumpuk.addEventListener(n, () => { if (pegang && pegang.jauh < 8 && n === 'pointerup') bukaKata(pegang.b.e, pegang.x, pegang.y); pegang = null; });
$('#k-mode').onclick = () => { const d = $('#daftar').hidden; $('#daftar').hidden = !d; tumpuk.hidden = d; $('#k-mode').textContent = d ? 'Tumpukan' : 'Daftar'; pas($('#daftar')); bukaKoleksi(true); };
$('#daftar').onclick = (e) => { const b = e.target.closest('button'); if (b) bukaKata(PETA.get(b.dataset.k), ...titik(e)); };
const tutupKoleksi = () => { tutup($('#koleksi'), 60, H - 60); pulang(); };
$('#b-koleksi').onclick = () => bukaKoleksi(); $('#k-tutup').onclick = tutupKoleksi;
