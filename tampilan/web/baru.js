/* Pembaruan: kabar kecil di beranda, dan bagian Pembaruan di layar Tentang. Unduhannya dikerjakan mesin (Pembaruan.kt). */
let baru = null, menerapkan = false;
const kabar = $('#kabar');
const mintaBaru = async (q = {}) => { baru = await tanya('pembaruan', q); gambarBaru(); terapkanKamus(); };
const tanggalEdisi = (r) => { const [t, b, h, ke] = r.split('.').map(Number); return new Date(t, b - 1, h).toLocaleDateString('id-ID', { day: 'numeric', month: 'long', year: 'numeric' }) + (ke ? ` (${ke + 1})` : ''); };

// Cincin yang terisi mengikuti unduhan; 新 artinya "baru".
const CINCIN = (maju) => `<svg class="cincin-maju" viewBox="0 0 48 48" width="46" height="46" aria-hidden="true"><circle cx="24" cy="24" r="21"/><circle cx="24" cy="24" r="21" pathLength="100" stroke-dasharray="${maju * 100} 100"/><text x="24" y="31" lang="ja">新</text></svg>`;
const kemajuan = (x) => `${Math.floor(x.maju * x.ukuran / 1e6)} dari ${MB(x.ukuran)}`;
const tombolBaru = (apa, x) => x.siap && apa === 'aplikasi' ? ['pasang', 'Pasang'] : ['unduh', x.maju > 0 ? 'Lanjutkan' : apa === 'kamus' ? 'Perbarui' : 'Unduh'];

/* ---------- di beranda ---------- */
function kabarKini() {
  if (!baru) return null; const { kamus: k, aplikasi: a } = baru, mau = (x) => x?.baru && !x.nanti;
  return a?.jalan ? 'aplikasi' : k.jalan ? 'kamus' : mau(a) ? 'aplikasi' : mau(k) && !k.siap ? 'kamus' : null;
}
let kabarLama = '';
function gambarKabar() {
  const apa = kabarKini(), x = apa && baru[apa], nama = apa === 'kamus' ? 'kamus' : 'PhiLook';
  if (!apa) { if (!kabar.hidden) { kabar.hidden = true; kabarLama = ''; beranda(); } return; }
  const [judul, isi] = x.memasang ? ['Memasang ' + nama, 'Sebentar lagi selesai'] : x.jalan ? ['Mengunduh ' + nama, kemajuan(x)]
    : [apa === 'kamus' ? 'Ada kamus baru' : `PhiLook ${x.baru}`, x.siap ? 'Tinggal dipasang' : x.maju > 0 ? kemajuan(x) : (apa === 'kamus' ? '' : 'Versi baru, ') + MB(x.ukuran)];
  const bentuk = [apa, x.baru, x.jalan, x.memasang, x.siap].join(), [aksi, tulisan] = tombolBaru(apa, x);
  if (bentuk === kabarLama) { $('small', kabar).textContent = isi; $('circle + circle', kabar).setAttribute('stroke-dasharray', `${x.maju * 100} 100`); return; }
  const muncul = kabar.hidden; kabarLama = bentuk; kabar.hidden = false; if (tipEl.classList.contains('beranda')) tutupTip(); kabar.classList.toggle('memasang', x.memasang);
  kabar.innerHTML = `${CINCIN(x.siap ? 1 : x.maju)}<p><b>${aman(judul)}</b><small>${isi}</small></p>${x.memasang ? '' : x.jalan ? `<button class="pil garis" data-baru="batal" data-apa="${apa}">Berhenti</button>` : `<button class="pil" data-baru="${aksi}" data-apa="${apa}">${tulisan}</button><button class="silang" data-baru="nanti" data-apa="${apa}" aria-label="Nanti saja"></button>`}`;
  if (muncul) { beranda(); if (!tenang) kabar.animate([{ transform: 'translateY(-140%) rotate(-3deg)' }, { transform: 'none' }], { duration: 520, easing: 'cubic-bezier(.2,1.35,.4,1)' }); }
}
kabar.onclick = (e) => { const b = e.target.closest('[data-baru]'); if (b) ketukBaru(b); };

/* ---------- di layar Tentang ---------- */
function gambarTentangBaru() {
  const s = $('#baru'); if (!s || !baru) return; const { kamus: k, aplikasi: a } = baru;
  const baris = (apa, nama, kini, x) => {
    const [aksi, tulisan] = tombolBaru(apa, x), kabarnya = x.memasang ? 'Sedang dipasang' : x.jalan ? kemajuan(x) : !x.baru ? baru.cek ? 'Sudah yang terbaru' : ''
      : x.siap ? 'Sudah diunduh, tinggal dipasang' : x.maju > 0 ? 'Baru masuk ' + kemajuan(x) : `${apa === 'aplikasi' ? 'Ada versi ' + aman(x.baru) : x.jlptSaja ? 'Ada data JLPT baru' : 'Ada edisi ' + tanggalEdisi(x.baru)}, ${MB(x.ukuran)}`;
    return `<li><div><b>${nama}</b><span>${kini}</span><small data-kabar="${apa}">${kabarnya}</small>${apa === 'aplikasi' && x.baru ? `<a href="https://github.com/philiaspaceai/philook/releases/tag/v${aman(x.baru)}">Lihat yang baru</a>` : ''}</div><div class="urus">${x.memasang || !x.baru ? '' : x.jalan ? `<button class="pil garis" data-baru="batal" data-apa="${apa}">Berhenti</button>` : `<button class="pil" data-baru="${aksi}" data-apa="${apa}">${tulisan}</button>`}</div>${x.jalan ? `<div class="maju"><i data-maju-baru="${apa}" style="width:${Math.max(3, x.maju * 100)}%"></i></div>` : ''}</li>`;
  };
  const bentuk = JSON.stringify([k, a].map((x) => x && { ...x, maju: x.maju > 0 }).concat(baru.otomatis, baru.memeriksa, baru.cek));
  if (s.dataset.bentuk === bentuk) { for (const [n, x] of [['kamus', k], ['aplikasi', a]]) if (x?.jalan && !x.memasang) { $(`[data-maju-baru=${n}]`).style.width = Math.max(3, x.maju * 100) + '%'; $(`[data-kabar=${n}]`).textContent = kemajuan(x); } return; }
  s.dataset.bentuk = bentuk;
  s.innerHTML = `<h2>Pembaruan</h2><ul class="ahli">${baris('kamus', 'Kamus', 'Edisi ' + tanggalEdisi(k.kini), k)}${a ? baris('aplikasi', 'Aplikasi', 'Versi ' + aman(a.kini), a) : `<li><div><b>Aplikasi</b><span>${versi ? 'Versi ' + aman(versi) : ''}</span><small>Diperbarui lewat Play Store</small></div></li>`}
<li><div><b>Cek otomatis</b><span>Paling sering sekali sehari, waktu PhiLook dibuka. Unduhannya selalu menunggu persetujuanmu.</span></div><div class="urus"><button class="saklar" role="switch" data-baru="otomatis" aria-checked="${baru.otomatis}" aria-label="Cek otomatis"></button></div></li></ul>
<p class="cek"><button class="pil garis" data-baru="cek" ${baru.memeriksa ? 'disabled' : ''}>${baru.memeriksa ? 'Mengecek...' : 'Cek sekarang'}</button>${baru.cek ? `<small>Terakhir dicek ${new Date(baru.cek).toLocaleString('id-ID', { day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' })}</small>` : ''}</p>`;
}

const gambarBaru = () => { gambarKabar(); gambarTentangBaru(); };
function ketukBaru(b) {
  const { baru: aksi, apa } = b.dataset; if (!aksi) return false;
  if (aksi === 'pasang') pasangAplikasi(); else mintaBaru(aksi === 'cek' ? { cek: 'sekarang' } : aksi === 'otomatis' ? { otomatis: baru.otomatis ? 0 : 1 } : { [aksi]: apa });
  return true;
}
const pasangAplikasi = async () => { if (!await tanya('hp/pasang')) pesan('Berkasnya sudah tidak ada. Unduh sekali lagi.', 4200); };

saat('pembaruan', (x) => {
  const { pesan: sebab, ...isi } = x, selesai = !baru?.aplikasi?.siap && isi.aplikasi?.siap && baru?.aplikasi?.jalan; baru = isi; gambarBaru(); if (sebab) pesan(sebab, 5200);
  if (selesai && !document.hidden) pasangAplikasi(); terapkanKamus();
});

// Kamus baru dipakai begitu berandanya sedang terlihat. Nomor katanya berubah, jadi semua kata di layar dimuat ulang.
async function terapkanKamus() {
  if (menerapkan || !dimulai || !baru?.kamus.siap || layar !== 'beranda' || !halKata.hidden || !$('#raya').hidden || L.tarik) return; menerapkan = true;
  try { const b = await tanya('pembaruan', { pakai: 1 }); muatAwal(await tanya('awal', { hari: hariKe })); baru = b; beranda(); gambarBaru(); if (terbuka(dalam)) $('#jumlah-kata').textContent = angka(info.jumlah); pesan('Kamusnya sudah diperbarui'); getar([12, 40, 22]); } finally { menerapkan = false; }
}
// Pengecekan harian, dijaga mesinnya supaya tidak lebih dari sekali sehari.
const cekHarian = () => { if (dimulai && !document.hidden) mintaBaru({ cek: 1 }); };
document.addEventListener('visibilitychange', cekHarian);
