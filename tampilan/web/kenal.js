/* Halaman Tentang: huruf, pembaca foto, pembaruan, dan sumber datanya. */
const HURUF = [['gothic', 'Sans'], ['mincho', 'Serif'], ['klee', 'Pena']];
const pakaiHuruf = (h) => { if (!HURUF.some((x) => x[0] === h)) h = 'gothic'; document.documentElement.dataset.huruf = h; return h; };
const dalam = $('#dalam'); let asalDalam = [0, 0], versi = '';
const SUMBER = [
  ['Jitendex JP-ID', 'Arti, penjelasan, dan terjemahan contoh kalimat bahasa Indonesia oleh Philia Space. CC BY-SA 4.0.', 'https://github.com/philiaspaceai/jitendex-jp-id'],
  ['Jitendex', '© Stephen Kraus, CC BY-SA 4.0. Struktur entrinya.', 'https://jitendex.org'],
  ['JMdict', '© Electronic Dictionary Research and Development Group, CC BY-SA 4.0.', 'https://www.edrdg.org/jmdict/j_jmdict.html'],
  ['JMnedict JP-ID', 'Nama orang, tempat, dan perusahaan, dengan keterangan bahasa Indonesia oleh Philia Space. CC BY-SA 4.0.', 'https://github.com/philiaspaceai/jmnedict-jp-id'],
  ['JMnedict', '© Electronic Dictionary Research and Development Group, CC BY-SA 4.0. Data namanya.', 'https://www.edrdg.org/enamdict/enamdict_doc.html'],
  ['KANJIDIC JP-ID', 'Arti kanji bahasa Indonesia oleh Philia Space. CC BY-SA 4.0.', 'https://github.com/philiaspaceai/kanjidic-jp-id'],
  ['KANJIDIC2', '© Electronic Dictionary Research and Development Group, CC BY-SA 4.0. Data kanjinya.', 'https://www.edrdg.org/wiki/index.php/KANJIDIC_Project'],
  ['Tatoeba', 'Kalimat contoh bahasa Jepang, CC BY 2.0 FR.', 'https://tatoeba.org'],
  ['大辞泉 lewat kotu.io', 'Nada pengucapan (pitch accent).', 'https://kotu.io'],
  ['JPDB', 'Peringkat frekuensi v2.2, disusun Kuuube.', 'https://jpdb.io'],
  ['JIDict', 'Level JLPT oleh Philia Space.', 'https://github.com/philiaspaceai/jidict-frequency-yomitan'],
  ['Hoshi Reader Android', 'Cara mengambil suara, dan mesin kamus hoshidicts. GPLv3.', 'https://github.com/HuangAntimony/hoshi-reader-android'],
  ['PaddleOCR PP-OCRv6', 'Model pembaca tulisan di foto. Apache 2.0.', 'https://github.com/PaddlePaddle/PaddleOCR'],
  ['PP-OCRv6 manga', 'Pembaca kedua untuk manga, tulisan tangan, dan huruf bergaya, dilatih ulang oleh Kellenok antara lain dengan Manga109-s. Apache 2.0.', 'https://huggingface.co/Kellenok/PP-OCRv6_manga'],
  ['CharSpot', 'Pembaca balon manga oleh muscgab. Apache 2.0.', 'https://huggingface.co/muscgab/manga-ocr-charspot'],
  ['NDL Koten OCR-Lite', 'Pembaca naskah kuno (unduhan tambahan) oleh National Diet Library Jepang. CC BY 4.0.', 'https://github.com/ndl-lab/ndlkotenocr-lite'],
  ['ONNX Runtime', 'Menjalankan modelnya di HP. MIT.', 'https://onnxruntime.ai'],
  ['BudouX', 'Batas baris bahasa Jepang. Apache 2.0.', 'https://github.com/google/budoux'],
  ['Huruf', 'Zen Kaku Gothic New, Zen Old Mincho, Klee One, dan Onest. SIL Open Font License.', 'https://fonts.google.com'],
];
function bukaTentang(x = 60, y = 40) {
  asalDalam = [x, y]; const h = document.documentElement.dataset.huruf;
  dalam.innerHTML = `<div class="gulir"><header><button class="bulat kembali" aria-label="Kembali"></button><h1>PhiLook</h1></header>
<section><h2>Bentuk huruf Jepang</h2><div class="pilihan">${HURUF.map(([i, n]) => `<button data-h="${i}" aria-pressed="${i === h}"><b lang="ja" class="h-${i}">永遠</b>${n}</button>`).join('')}</div></section>
<section id="pembaca"></section>
<section id="baru"></section>
<section class="philia"><img src="${maskot('peace')}" alt="Maskot Philia Space"><div><h2><span lang="ja">愛間</span> Philia Space</h2><p>PhiLook dibuat komunitas belajar bahasa Jepang Philia Space. Gratis, tanpa iklan, dan kodenya terbuka.</p><p class="taut"><a href="https://philiaspace.my.id/">Web Philia Space</a><a href="https://philiaspace.my.id/join">Discord</a><a href="https://kamusjepang.id">Kamus versi web</a></p></div></section>
<section><h2>Yang ada di dalam</h2><p><span id="jumlah-kata">${angka(info.jumlah)}</span> kata Jepang dengan arti bahasa Indonesia. Pencarian dan pembaca foto jalan tanpa internet, dan fotonya tidak keluar dari HP. Internet cuma dipakai buat mengambil suara, mengecek pembaruan, dan mengunduh yang kamu minta. <a href="https://github.com/philiaspaceai/philook/blob/main/PRIVASI.md">Kebijakan privasi</a></p>${setelan['dtk-foto'] ? `<p>Foto terakhir selesai dibaca dalam ${aman(setelan['dtk-foto'].replace('.', ','))} detik.</p>` : ''}<p><button class="pil" data-x="kenal">Ulangi perkenalan</button></p></section>
<section><h2>Sumber dan lisensi</h2><ul>${SUMBER.map(([n, t, u]) => `<li><a href="${u}">${jepang(n)}</a><span>${aman(t)}</span></li>`).join('')}</ul><p>Foto dan ilustrasi di halaman kata: sumbernya tertulis di bawah tiap gambar.</p><p>Kode PhiLook berlisensi GPLv3 dan bisa dilihat di <a href="https://github.com/philiaspaceai/philook">GitHub</a>. Aplikasi komunitas ini tidak berafiliasi dengan Jitendex, EDRDG, Tatoeba, maupun JPDB.</p><p class="versi">${versi ? 'Versi ' + aman(versi) : ''}</p></section></div>`;
  buka(dalam, x, y); bilah(); muatPembaca(); mintaBaru();
}

/* ---------- pembaca foto ---------- */
const AHLI = {
  cetak: ['Tulisan cetak', 'Papan, buku, dan layar. Selalu aktif.'],
  teliti: ['Tulisan susah', 'Membaca ulang yang kecil, buram, atau miring.'],
  kedua: ['Tulisan tangan dan bergaya', 'Membaca dengan cara lain, lalu hasilnya dicocokkan.'],
  balon: ['Balon manga', 'Membaca satu balon utuh sekaligus.'],
  'balon-presisi': ['Manga presisi', 'Menggantikan Balon manga. Lebih teliti, tapi lebih lama.'],
  kuno: ['Naskah kuno', 'Tulisan kuas dan cetakan kayu dari zaman Edo atau sebelumnya.'],
};
let pembaca = null; const turun = {}; // turun = kemajuan unduhan yang sedang berjalan
const MB = (n) => Math.round(n / 1e6) + '\u00a0MB';
function gambarPembaca() {
  const s = $('#pembaca'); if (!s || !pembaca) return; const kustom = pembaca.mode === 'kustom', turunkan = (x) => x.id in turun || pembaca.unduh.includes(x.id);
  s.innerHTML = `<h2>Pembaca foto</h2><div class="pilihan dua">${[['otomatis', 'Otomatis'], ['kustom', 'Kustom']].map(([i, n]) => `<button data-mode="${i}" aria-pressed="${i === pembaca.mode}">${n}</button>`).join('')}</div>
<p>${kustom ? 'Nyalakan keahlian yang mau dipakai. Makin banyak yang nyala, makin lama bacanya.' : 'PhiLook memilih sendiri keahlian bawaan yang cocok buat tiap tulisan di fotomu.'}</p>${kustom ? `<ul class="ahli">${pembaca.daftar.map((x) => {
    const [n, t] = AHLI[x.id], jalan = turunkan(x), maju = turun[x.id] ?? x.maju ?? 0;
    const urus = jalan ? `<button class="pil garis" data-batal="${x.id}">Berhenti</button>` : x.ada ? `<button class="saklar" role="switch" data-pakai="${x.id}" aria-checked="${x.pakai}" aria-label="${n}" ${x.wajib ? 'disabled' : ''}></button>${x.unduhan ? `<button class="hapus" data-hapus="${x.id}" aria-label="Hapus ${n}">Hapus</button>` : ''}` : `<button class="pil" data-unduh="${x.id}">${maju > 0 ? 'Lanjutkan' : 'Unduh'}</button>`;
    return `<li><div><b>${n}</b><span>${t}</span><small data-ukuran="${x.id}">${jalan ? kabarTurun(x, maju) : MB(x.ukuran) + (x.unduhan ? x.ada ? ', sudah diunduh' : maju > 0 ? `, baru masuk ${Math.floor(maju * 100)}%` : ', belum diunduh' : ', bawaan')}</small></div><div class="urus">${urus}</div>${jalan ? `<div class="maju"><i data-maju="${x.id}" style="width:${Math.max(3, maju * 100)}%"></i></div>` : ''}</li>`;
  }).join('')}</ul>` : ''}`;
}
const kabarTurun = (x, maju) => `${MB(maju * x.ukuran)} dari ${MB(x.ukuran)}`;
const muatPembaca = async (q) => { pembaca = await tanya('pembaca', q); gambarPembaca(); };
saat('unduhan', ({ id, maju, selesai, gagal }) => {
  if (selesai) { delete turun[id]; if (gagal) pesan(gagal, 5200); muatPembaca(); return; }
  const lama = id in turun; turun[id] = maju; const x = pembaca?.daftar.find((d) => d.id === id), b = $(`[data-maju="${id}"]`); if (!lama || !x || !b) { gambarPembaca(); return; }
  b.style.width = Math.max(3, maju * 100) + '%'; $(`[data-ukuran="${id}"]`).textContent = kabarTurun(x, maju);
});
function ketukPembaca(b) {
  const d = b.dataset;
  if (d.mode) muatPembaca({ mode: d.mode }); else if (d.pakai) muatPembaca({ pakai: d.pakai, on: b.getAttribute('aria-checked') === 'true' ? 0 : 1 });
  else if (d.unduh) { turun[d.unduh] = pembaca.daftar.find((x) => x.id === d.unduh).maju || 0; muatPembaca({ unduh: d.unduh }); } else if (d.batal) tanya('pembaca', { batal: d.batal }); else if (d.hapus) muatPembaca({ hapus: d.hapus }); else return false;
  return true;
}
const tutupTentang = () => { tutup(dalam, ...asalDalam); setTimeout(bilah, 0); };
dalam.onclick = (e) => {
  const b = e.target.closest('button'), a = e.target.closest('a'); if (a) { e.preventDefault(); tanya('hp/buka', { url: a.href }); return; } if (!b) return;
  if (ketukPembaca(b) || ketukBaru(b)) return;
  if (b.classList.contains('kembali')) tutupTentang(); else if (b.dataset.x === 'kenal') { dalam.hidden = true; kenal(); }
  else if (b.dataset.h) { setel('huruf', pakaiHuruf(b.dataset.h)); $$('[data-h]', dalam).forEach((x) => x.setAttribute('aria-pressed', x === b)); document.fonts.ready.then(() => { pas(); if (layar === 'beranda') beranda(); }); }
};
