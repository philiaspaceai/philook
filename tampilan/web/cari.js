/* Cari: kanji, kana, romaji, bentuk konjugasi, atau satu kalimat utuh. */
let riwayat = [], nomorCari = 0, dariFoto = false;
const kotakCari = $('#q'), hasil = $('#hasil');

function bukaCari(q = '', foto = false) {
  dariFoto = foto; layar = 'cari'; $('#cari').classList.toggle('atas', foto); buka($('#cari'), L.x, L.y); mode('ikon'); kotakCari.value = q; tampil();
  kotakCari.focus({ preventScroll: true }); if (diHp && !q) tanya('hp/papan-ketik'); bilah();
}

// Rangkaian yang mengubah artinya disebut juga: 帰らないといけない = harus pulang.
const imbuhan = (x) => { const n = x.n?.find((n) => n === 'harus' || n.startsWith('jangan')); return n ? n + ' ' : ''; };
const barisKata = (x) => { const e = kenali(x.e), c = asalBentuk(x); return `<li><button class="${panjang(e.k) ? 'panjang' : ''}" data-k="${aman(kunci(e))}"><b ${PAS(e, 20, 2)}>${aman(e.k)}</b><span>${e.k === e.b ? '' : `<small lang="ja">${aman(e.b)}</small>`}${aman(e.nm ? ringkasNama(e, true) : e.a)}${c ? `<small>${c}</small>` : ''}</span></button></li>`; };
const utamaKata = (x) => {
  const e = kenali(x.e), c = asalBentuk(x), i = e.k === e.b ? `<i>${aman(e.r)}</i>` : panjang(e.b) ? `<i ${PAS(e, 17, 3, 'b')}>${aman(e.b)}</i><i>${aman(e.r)}</i>` : `<i lang="ja">${aman(e.b)} · ${aman(e.r)}</i>`;
  return `<button class="utama" data-k="${aman(kunci(e))}"><b ${PAS(e, Math.round(tur.n ? Math.min(200, (H - TA - TB) * .27) : Math.min(270, H * .34)))}>${aman(e.k)}</b>${i}<span>${aman(e.nm ? besarkan(ringkasNama(e, true)) : e.a.split(';').slice(0, 3).join(';'))}</span>${c ? `<em>${c}</em>` : ''}</button>`;
};

async function tampil() {
  const n = ++nomorCari, q = kotakCari.value.trim();
  if (!q && tur.n) { hasil.innerHTML = '<div class="sepi"><h2>neko, ねこ, 猫. Sama tidak, ya?</h2></div>'; turHasil(false); return; }
  if (!q) {
    hasil.innerHTML = `<div class="sepi"><h2>Mau cari kata apa?</h2>${riwayat.length ? `<h3>Terakhir dicari</h3><div class="saran">${riwayat.map((r) => `<button class="pil garis" data-q="${aman(r)}">${aman(r)}</button>`).join('')}</div>` : ''}<h3>${riwayat.length ? 'Atau coba ini' : 'Coba ini'}</h3><div class="saran">${['taberu', '木漏れ日', 'おいしかった', '日本語を勉強しています'].filter((r) => !riwayat.includes(r)).map((r) => `<button class="pil garis" data-q="${r}">${r}</button>`).join('')}</div></div>`; return;
  }
  const r = await tanya('cari', { q }); if (n !== nomorCari) return; hasil.scrollTop = 0; turHasil(!!(r.kalimat || r.hasil.length || r.nama.length));
  if (r.kalimat) {
    hasil.innerHTML = `<h2 class="judul-kalimat">Dibaca kata demi kata</h2><div class="kalimat">${r.kalimat.map((x) => { const e = kenali(x.e); return `<button data-k="${aman(kunci(e))}" style="--pw:${warna(e)}"><b lang="ja">${aman(x.s)}</b><span>${aman(imbuhan(x) + singkat(e))}</span></button>`; }).join('')}</div>${r.hasil.length ? `<ul class="lain">${r.hasil.map(barisKata).join('')}</ul>` : ''}`; pas(hasil); return;
  }
  if (!r.hasil.length && !r.nama.length) {
    hasil.innerHTML = `<div class="sepi"><img src="${maskot('melayang')}" alt=""><h2>Belum ketemu</h2><p>Cek ejaannya, atau ketik awal katanya saja. Bisa pakai kanji, kana, atau romaji.</p></div>`; return;
  }
  // Kosakata selalu di depan. Nama baru menjadi hasil utama kalau tidak ada kosakata yang cocok persis.
  const namaDulu = r.nama.length && !r.tepat && r.namaTepat, kosakata = r.hasil.length ? `<ul class="lain">${r.hasil.slice(namaDulu ? 0 : 1).map(barisKata).join('')}</ul>` : '', nama = r.nama.slice(namaDulu ? 1 : 0);
  const judulKata = '<h2 class="bagian">Kosakata <small>dari Jitendex</small></h2>', judulNama = '<h2 class="bagian nm">Nama <small>orang, tempat, dan lainnya, dari JMnedict</small></h2>', daftarNama = nama.length ? `<ul class="lain">${nama.map(barisKata).join('')}</ul>` : '';
  hasil.innerHTML = namaDulu ? judulNama + utamaKata(r.nama[0]) + daftarNama + (kosakata && judulKata + kosakata) : (r.hasil.length ? judulKata + utamaKata(r.hasil[0]) + kosakata : '') + (daftarNama && judulNama + daftarNama);
  if (r.kanji) hasil.insertAdjacentHTML('afterbegin', `<button class="kartu-kanji" data-kj="${aman(r.kanji.k)}"><b lang="ja">${aman(r.kanji.k)}</b><span>Kanji ini sendiri: ${aman(r.kanji.a.split(';').slice(0, 3).join(','))}</span></button>`);
  pas(hasil);
}
let jamCari; kotakCari.oninput = () => { clearTimeout(jamCari); jamCari = setTimeout(tampil, 60); };
const ingat = (q) => { if (!q || tur.n) return; riwayat = [q, ...riwayat.filter((x) => x !== q)].slice(0, 6); setel('riwayat', JSON.stringify(riwayat)); };

hasil.onclick = (e) => {
  const b = e.target.closest('button'); if (!b) return;
  if (b.dataset.q) { kotakCari.value = b.dataset.q; tampil(); return; }
  if (b.dataset.kj) { kotakCari.blur(); bukaKanji(b.dataset.kj, ...titik(e)); return; }
  ingat(kotakCari.value.trim()); kotakCari.blur(); bukaKata(PETA.get(b.dataset.k), ...titik(e));
};
$('#fcari').onsubmit = (e) => { e.preventDefault(); clearTimeout(jamCari); tampil().then(() => $('.utama,.kalimat button', hasil)?.click()); };
function tutupCari() {
  kotakCari.blur(); ukur(); tutup($('#cari'), W / 2, H - 92); nomorCari++;
  if (dariFoto && P.id) { dariFoto = false; layar = 'foto'; L.z = 2; pasang(bidang); L.aktif = undefined; if (P.kata[P.aktif]) terbangKe(P.aktif); else terbang(W / 2, H * .4); bilah(); } else pulang();
}
$('#c-tutup').onclick = tutupCari;
saat('teks', ({ teks }) => { if (tur.n || layar === 'kenal') lewatiKenal(); if (!$('#kata').hidden) tutupSemuaKata(); $('#dalam').hidden = true; bukaCari(teks); });
