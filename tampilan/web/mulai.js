/* Titik mulai, tombol kembali HP, dan perubahan ukuran layar. */
let info = { jumlah: 0 }, dimulai = false;
// Tempat dan besar φ di layar pembuka. Lensa menunggu persis di situ sampai layar pembukanya hilang.
const diTempatPhi = () => { [L.x, L.y, L.s] = [L.tx, L.ty, L.ts] = [W / 2, H / 2 - 16, .607]; L.vx = L.vy = L.vs = L.r = 0; gerak(); };

// Tombol kembali HP. Mengembalikan false kalau sudah di beranda, supaya aplikasinya ditutup.
window.mundur = () => {
  if (terbuka($('#raya'))) { tutup($('#raya'), W / 2, H - 60); return true; }
  if (!halKata.hidden && jejak.length) { mundurKata(); return true; }
  if (terbuka(dalam)) { tutupTentang(); return true; }
  if (tur.n) { mundurTur(); return true; }
  if (layar === 'kenal') { selesaiTur(!kenalEl.classList.contains('siap')); return true; }
  if (layar === 'cari') { tutupCari(); return true; }
  if (layar === 'koleksi') { if (!$('#daftar').hidden) $('#k-mode').click(); else tutupKoleksi(); return true; }
  if (layar === 'foto') { if (P.id) hidup(); else tutupFoto(); return true; }
  return false;
};

addEventListener('resize', () => {
  ukur(); if (W < 50) return; pas();
  if (!dimulai) { if (KATA.length) { beranda(); diTempatPhi(); } return; }
  if (layar === 'cari') { [L.tx, L.ty, L.ts] = pos.ikon(); gerak(); return; }
  if (layar === 'beranda') { beranda(); mode('dok'); }
  if (layar === 'foto' && P.id) { Object.assign(P, muatkan(P.w, P.h)); P.s0 = P.s; aturFoto(); if (tur.n === 1) letakJendela(); }
  if (layar === 'kenal') lensaDiTangan();
});

const muatAwal = (a) => { info = a; isiKata = null; PETA.clear(); KATA = a.harian.map((x) => ({ e: kenali(x.e), bag: x.bag })); koleksi = a.koleksi.map((x) => kenali(x.e)); };

(async () => {
  ukur(); const a = await tanya('awal', { hari: hariKe }); Object.assign(setelan, a.setelan); versi = a.versi || (await tanya('hp/versi'))?.versi || '';
  if (a.tepi) pakaiTepi(a.tepi.a, a.tepi.b); else { const t = await tanya('hp/tepi'); if (t) pakaiTepi(t.a, t.b); }
  pakaiHuruf(setelan.huruf); try { riwayat = JSON.parse(setelan.riwayat || '[]'); } catch { riwayat = []; }
  muatAwal(a);
  // Halaman bisa jalan sebelum Android memberi ukuran layarnya.
  while (ukur(), W < 50 || H < 50) await new Promise((r) => setTimeout(r, 16));
  beranda(); L.z = Z;
  L.kunci = false; lup.style.visibility = 'visible'; diTempatPhi();
  document.fonts.addEventListener('loadingdone', () => { pas(); if (layar === 'beranda') pasang(poster); }); await Promise.race([document.fonts.ready, new Promise((r) => setTimeout(r, 700))]);
  requestAnimationFrame(() => requestAnimationFrame(async () => {
    const hilang = new Promise((r) => { saat('pembuka-hilang', r); setTimeout(r, 2000); }); await tanya('hp/siap'); if (diHp) await hilang; // layar pembukanya memudar dulu
    dimulai = true; setTimeout(cekHarian, 2500); if (layar !== 'beranda') return;
    if (setelan.kenal) pulang(); else kenal();
  }));
})();
