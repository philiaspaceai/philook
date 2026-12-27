/* Halaman kata: tulisan besar, grafik nada, arti, contoh, dan suara. */
const halKata = $('#kata');
const besar = () => Math.round(Math.min(H * .27, 210));
const naik = (e) => { const m = mora(e.b), p = nadaKe(e); return m.map((_, i) => p === 0 ? i > 0 : p === 1 ? i === 0 : i > 0 && i < p).concat(p === 0); };
const lebarMora = (e) => Math.min(84, (W - 40) / (mora(e.b).length + 1));
function grafik(e) {
  if (nadaKe(e) == null) return ''; const m = [...mora(e.b), 'が'], n = m.length, u = lebarMora(e), t = naik(e), x = (i) => u * i + u / 2, y = (i) => t[i] ? 16 : 50;
  return `<div class="nada" role="img" aria-label="${aman(e.b)}, nada ${aman(NADA[pola(e)][1])}"><svg width="${u * n}" style="--hm:${Math.min(21, u * .92)}px" aria-hidden="true"><path d="M${m.map((_, i) => `${x(i)} ${y(i)}`).join('L')}"/>${m.map((s, i) => `<circle class="t" cx="${x(i)}" cy="${y(i)}" r="${Math.min(8, u * .3)}"/><text x="${x(i)}" y="90" ${i === n - 1 ? 'opacity=".5"' : ''}>${aman(s)}</text>`).join('')}<circle class="bola" r="${Math.min(13, u * .45)}" cx="0" cy="0" style="transform:translate(${x(0)}px,${y(0)}px)"/></svg></div>`;
}

/* ---------- isi ---------- */
const jepang = (t) => aman(t).replace(/[\u3005\u3040-\u30ff\u4e00-\u9fff\uff66-\uff9f]+/g, (x) => `<span lang="ja">${x}</span>`);
const kalimatRuby = (ja) => ja.map(([t, f, u]) => { const r = f ? `<ruby>${aman(t)}<rt>${aman(f)}</rt></ruby>` : aman(t); return u ? `<mark>${r}</mark>` : r; }).join('');
const LABEL_RUJUK = { lihat: 'Lihat juga', lawan: 'Lawan kata', antonim: 'Lawan kata' };
const rujukan = (l) => { const g = {}; for (const r of l) (g[r.jenis] ??= []).push(r); return Object.entries(g).map(([j, x]) => `<p class="rujuk">${aman(LABEL_RUJUK[j] || j[0].toUpperCase() + j.slice(1))}: ${x.map((r) => r.putus ? `<span lang="ja">${aman(r.kata)}</span>` : `<button data-rk="${aman(r.kata)}" data-rb="${aman(r.baca || '')}" lang="ja">${aman(r.kata)}</button>`).join(', ')}</p>`).join(''); };
const gambar = (l) => l.map((g) => `<figure><img src="gambar/${encodeURIComponent(g.berkas)}" alt="" loading="lazy">${g.sumber ? `<figcaption>${g.sumber.map(([t, u]) => u ? `<a href="${aman(u)}">${aman(t)}</a>` : aman(t)).join('')}</figcaption>` : ''}</figure>`).join('');
const keping = (l) => l?.length ? `<p class="keping">${l.map((x) => `<span>${aman(x)}</span>`).join('')}</p>` : '';
const makna = (m) => `<li><div>${keping([...(m.kelas || []), ...(m.label || []), ...(m.batas ? [`${m.batas}`] : [])])}<p>${jepang(m.arti.join('; '))}</p>${(m.penjelasan || []).map((x) => `<p class="jelas">${jepang(x)}</p>`).join('')}${(m.contoh || []).map((c) => `<div class="cth"><span lang="ja" class="ja">${kalimatRuby(c.ja)}</span><p>${aman(c.id)}</p></div>`).join('')}${(m.catatan || []).map((x) => `<p class="catat">${jepang(x)}</p>`).join('')}${m.asal ? `<p class="catat">Asal: ${jepang(m.asal.join(', '))}</p>` : ''}${m.rujukan ? rujukan(m.rujukan) : ''}${m.gambar ? gambar(m.gambar) : ''}</div></li>`;
const bentukLain = (b) => {
  const d = b.daftar ? b.daftar.map((x) => Array.isArray(x) ? x[0] : x) : [...(b.kanji || []), ...(b.baris || []).map((x) => x[0])];
  return [...new Set(d)].filter(Boolean);
};
// Arti yang dipakai di kalimat asal kata ini, menurut Yomiwake. Nomornya sama dengan di daftar lengkap di bawahnya.
const maknaKini = (d) => d.m == null ? null : d.entri[0]?.isi.grup.flatMap((g) => g.makna)[d.m];
function badan(d) {
  const banyak = d.entri.length > 1, kini = d.m > 0 && maknaKini(d); let nomor = 0;
  return (kini ? `<section class="entri kini"><h3>Kemungkinan arti di kalimat ini</h3><ol class="makna" style="counter-reset:n ${d.m}">${makna(kini)}</ol></section>` : '') + d.entri.map(({ tanda, isi }, i) => {
    const bentuk = isi.bentuk ? bentukLain(isi.bentuk).filter((x) => x !== d.k && x !== d.b) : [];
    return `<section class="entri">${banyak ? `<h3>Arti ${i + 1}</h3>` : ''}${isi.konsep ? `<p class="konsep">${jepang(isi.konsep)}</p>` : ''}${isi.grup.map((g) => `${keping([...(g.kelas || []), ...(g.label || []), ...(g.batas ? [g.batas] : [])])}<ol class="makna" style="counter-reset:n ${nomor}">${g.makna.map((m) => { nomor++; return makna(m); }).join('')}</ol>`).join('')}${(isi.catatan || []).map((x) => `<p class="catat">${jepang(x)}</p>`).join('')}${bentuk.length ? `<p class="rujuk">Tulisan lain: ${bentuk.map((x) => `<button data-rk="${aman(x)}" lang="ja">${aman(x)}</button>`).join(', ')}</p>` : ''}${tanda.filter((t) => t.length > 1).length ? `<p class="catat">${aman(d.k)} di sini: ${aman(tanda.filter((t) => t.length > 1).join(', '))}.</p>` : ''}</section>`;
  }).join('') + (d.lain.length ? `<h3>Cara baca lain untuk <span lang="ja">${aman(d.k)}</span></h3><ul class="lain">${d.lain.map((e) => { kenali(e); return `<li><button data-k="${aman(kunci(e))}"><b lang="ja">${aman(e.b)}</b><span>${aman(e.a)}</span></button></li>`; }).join('')}</ul>` : '');
}
// Judul arti cukup dua yang utama; selengkapnya ada di daftar bernomor di bawahnya.
const inti = (d) => { if (d.nm) return besarkan(ringkasNama(d)); if (d.sf) return d.a.split('; ').slice(0, 2).join('; '); const a = (maknaKini(d) || d.entri[0]?.isi.grup[0]?.makna[0])?.arti; return (a ? a.join(';').replace(/\s*\([^)]*\)/g, '').split(';').map((x) => x.trim()).filter(Boolean).slice(0, 2).join('; ') : '') || d.a; };

let jejak = [], kataKini = null, koleksi = [];
const tersimpan = (e) => koleksi.some((x) => x.k === e.k && x.b === e.b);
const daftarBaca = (judul, l) => l?.length ? `<h3>${judul}</h3><ul class="lain">${l.map((e) => { kenali(e); return `<li><button data-k="${aman(kunci(e))}"><b lang="ja">${aman(e.b)}</b><span>${aman(e.a)}</span></button></li>`; }).join('')}</ul>` : '';
// Halaman nama: jenis namanya, keterangannya kalau ada, lalu bacaan lain dan kosakata dengan tulisan yang sama.
function badanNama(d) {
  const ket = artiNama(d.a).filter(([, x]) => x), tulisan = `<span lang="ja">${aman(d.k)}</span>`;
  return ket.map(([j, x]) => keping([besarkan(j)]) + (besarkan(x) === inti(d) ? '' : `<p class="ket">${jepang(x)}</p>`)).join('') +
    daftarBaca(`${tulisan} sebagai kosakata`, d.kosakata) + daftarBaca(`Bacaan nama lain untuk ${tulisan}`, d.lain) +
    (d.lain.length ? '<p class="catat">Satu nama bisa punya banyak bacaan. Yang paling umum ditampilkan lebih dulu, tapi untuk nama orang bacaan yang benar tergantung orangnya.</p>' : '');
}
// Kanji penyusun kata. Sentuh salah satunya untuk membuka halaman kanjinya.
const kepingKanji = (l) => l?.length ? `<div class="kanji-kata">${l.map((x) => `<button data-kj="${aman(x.k)}"><b lang="ja">${aman(x.k)}</b><span>${aman(x.a.split(';').slice(0, 2).join(','))}</span></button>`).join('')}</div>` : '';
// Dua kata penyusun kata majemuk: 使いきる dari 使う dan 切る.
const kepingBagian = (l) => l?.length ? `<h3>Terdiri dari</h3><div class="kanji-kata">${l.map((e) => { kenali(e); return `<button data-k="${aman(kunci(e))}"><b lang="ja">${aman(e.k)}</b><span>${aman(e.a.split(';').slice(0, e.sf ? 1 : 2).join(','))}</span></button>`; }).join('')}</div>` : '';
const KELAS = (x) => x.s >= 1 && x.s <= 6 ? `diajarkan di kelas ${x.s} SD` : x.s === 8 ? 'diajarkan di SMP' : x.u === 'jinmeiyou' ? 'dipakai untuk nama orang' : '';
// た.べる: yang di belakang titik ditulis dengan kana. Tanda - berarti menempel ke kata lain.
const bacaanKanji = (judul, l, kun) => l ? `<h3>${judul}</h3><p class="bacaan" lang="ja">${[...new Set(l.split(' '))].map((x) => `<span>${kun ? aman(x).replace(/\.(.+)$/, '<i>$1</i>') : aman(x)}</span>`).join('')}</p>` : '';
const WARNA_KANJI = '#ffb454';
const tuas = (isi = '') => `<div class="tuas"><button class="bulat kembali" aria-label="Kembali"></button>${isi}</div>`;
/** Pasang isi halaman, dengan gerak buka, maju, atau mundur. */
function pasangHalaman(jejakBaru, x, y, balik, warnaHal, isi) {
  const s = halKata, baru = s.hidden || !jejak.length; if (!balik) { if (jejak.length) jejak.at(-1).gulir = $('.gulir', s)?.scrollTop ?? 0; jejak.push({ ...jejakBaru, asal: [x, y], gulir: 0 }); }
  s.style.setProperty('--pw', warnaHal); s.innerHTML = isi;
  getar(12); if (baru) buka(s, x, y); else if (!tenang) $('.gulir', s).animate([{ opacity: 0, transform: `translateX(${balik ? -26 : 26}px)` }, { opacity: 1, transform: 'none' }], { duration: 220, easing: 'ease-out' });
  pas(s); $('.gulir', s).scrollTop = s.scrollTop = balik ? jejak.at(-1).gulir : 0; bilah();
}
async function bukaKanji(k, x = W / 2, y = H / 2, balik) {
  const d = await tanya('kanji', { k }); if (!d) return; kataKini = null;
  const fakta = [`${d.g} goresan`, KELAS(d), d.f && `Peringkat #${angka(d.f)} di koran`].filter(Boolean).join(' · '), arti = d.a.split(';').map((a) => a.trim());
  pasangHalaman({ kj: k }, x, y, balik, WARNA_KANJI, `<div class="gulir"><h1 lang="ja" style="font-size:${besar()}px">${aman(d.k)}</h1><div class="badan"><p class="asal"><b>Kanji</b> dari KANJIDIC</p><h2>${aman(besarkan(arti.slice(0, 3).join(', ')))}</h2>${arti.length > 3 ? `<p class="ket">${aman(arti.slice(3).join(', '))}</p>` : ''}<p class="fakta">${fakta}</p>${bacaanKanji('Bacaan kun <small>asli Jepang</small>', d.kun, true)}${bacaanKanji('Bacaan on <small>serapan dari Tiongkok</small>', d.on)}${d.kata.length ? `<h3>Kata yang memakai <span lang="ja">${aman(d.k)}</span></h3><ul class="lain">${d.kata.map((e) => barisKata({ e })).join('')}</ul>` : ''}</div></div>${tuas()}`);
}
const bukaJejak = (j) => j.kj ? bukaKanji(j.kj, 0, 0, true) : bukaKata(j.e, 0, 0, true);
async function bukaKata(e, x = W / 2, y = H / 2, balik) {
  if (!e) return; const d = await tanya('kata', { i: e.i }); if (!d) return;
  // Dibuka sebagai akhiran kata kerja: kelompok arti itu yang didahulukan.
  if (e.sf) { d.sf = true; d.a = e.a; const akhiran = (g) => ['sufiks', 'verba bantu'].findIndex((x) => g.kelas?.includes(x)); for (const { isi } of d.entri) { const g = isi.grup.find((x) => akhiran(x) === 0) || isi.grup.find((x) => akhiran(x) === 1); if (g) isi.grup = [g, ...isi.grup.filter((x) => x !== g)]; } }
  if (e.m != null) { d.m = e.m; d.a = e.a; }
  kenali(d);
  kataKini = d; const sudah = tersimpan(d);
  const fakta = [aman(d.r), d.j && 'JLPT N' + d.j, d.f && 'Frekuensi #' + angka(d.f), nadaKe(d) != null && NADA[pola(d)][1]].filter(Boolean).join(' · ');
  pasangHalaman({ e: d }, x, y, balik, warna(d), `<div class="gulir"><h1 aria-label="${aman(d.k)}" ${PAS(d, besar())}>${aman(d.k)}</h1>${grafik(d) || (d.k === d.b ? '' : `<p class="baca" ${PAS(d, 24, 3, 'b')}>${aman(d.b)}</p>`)}<div class="badan"><p class="asal">${d.nm ? '<b>Nama</b> dari JMnedict' : '<b>Kosakata</b> dari Jitendex'}</p><h2>${aman(inti(d))}</h2><p class="fakta">${fakta}</p>${kepingKanji(d.kanji)}${kepingBagian(d.bagian)}${d.utama ? `<p class="rujuk">Ejaan lain dari <button data-rk="${aman(d.utama.k)}" data-rb="${aman(d.utama.b)}" lang="ja">${aman(d.utama.k)}</button></p>` : ''}${d.nm ? badanNama(d) : badan(d) + daftarBaca(`<span lang="ja">${aman(d.k)}</span> sebagai nama`, d.jadiNama)}</div></div>${tuas(`<button class="bulat bunyi" aria-label="Dengarkan pengucapan">${SPK}</button><button class="pil simpan ${sudah ? 'sudah' : ''}">${sudah ? 'Tersimpan' : 'Simpan'}</button>`)}`);
  turKata(d); if (!tur.n && d.kanji?.length) { if (setelan['pernah-kata']) sekali('kanji', 'bawah', 'intip-penasaran', 'Kanjinya juga bisa disentuh, lho. Arti dan bacaannya ada di sana.'); else setel('pernah-kata', 1); }
}
function mundurKata() {
  const j = jejak.pop(); if (jejak.length) { bukaJejak(jejak.at(-1)); return; }
  tutup(halKata, ...(j?.asal || [])); setTimeout(bilah, 0); if (tur.n === 3) turLensa(); if (layar === 'koleksi') bukaKoleksi(true);
}
const tutupSemuaKata = () => { jejak = []; halKata.hidden = true; };

halKata.onclick = async (ev) => {
  const b = ev.target.closest('button'), a = ev.target.closest('a');
  if (a) { ev.preventDefault(); tanya('hp/buka', { url: a.href }); return; }
  if (!b) { sentuhKalimat(ev); return; }
  if (b.dataset.t) pindahTur(b.dataset.t);
  else if (b.classList.contains('kembali')) mundurKata();
  else if (b.classList.contains('bunyi')) ucap(kataKini, b);
  else if (b.classList.contains('simpan')) simpan(b);
  else if (b.dataset.kj) bukaKanji(b.dataset.kj, ...titik(ev));
  else if (b.dataset.k) bukaKata(PETA.get(b.dataset.k), ...titik(ev));
  else if (b.dataset.rk) { const e = await tanya('kata', { k: b.dataset.rk, ...(b.dataset.rb ? { b: b.dataset.rb } : {}) }); if (e) bukaKata(e, ...titik(ev)); else pesan('Kata itu belum ada di kamus ini'); }
};
// Kata di kalimat contoh juga bisa disentuh.
async function sentuhKalimat(ev) {
  const s = ev.target.closest('.ja'); if (!s) return; const r = document.caretRangeFromPoint?.(ev.clientX, ev.clientY); if (!r || !s.contains(r.startContainer)) return;
  let teks = '', letak = -1; const jalan = document.createTreeWalker(s, NodeFilter.SHOW_TEXT, (n) => n.parentElement.closest('rt') ? NodeFilter.FILTER_REJECT : NodeFilter.FILTER_ACCEPT);
  const rt = r.startContainer.parentElement.closest('rt'), sasaran = rt ? rt.parentElement.firstChild : r.startContainer;
  for (let n = jalan.nextNode(); n; n = jalan.nextNode()) { if (n === sasaran) letak = teks.length + (rt ? 0 : Math.min(r.startOffset, n.length - 1)); teks += n.data; }
  if (letak < 0) return; const p = (await tanya('pecah', { t: teks })).find((x) => letak >= x.dari && letak < x.sampai);
  if (p?.e) bukaKata(kenali(p.e), ...titik(ev));
}

/* ---------- suara ---------- */
let nomorSuara = 0, pemutar = null, jamSuara; const tungguSuara = new Map();
async function ucap(e, tombol) {
  const bola = $('.bola', halKata);
  if (bola && !halKata.hidden && !tenang) { const t = naik(e), n = t.length, u = lebarMora(e); bola.animate(t.map((h, i) => ({ transform: `translate(${u * i + u / 2}px,${h ? 16 : 50}px)` })), { duration: 210 * n, easing: 'ease-in-out' }); }
  pemutar?.pause(); const n = String(++nomorSuara); tombol?.classList.add('tunggu'); tungguSuara.clear(); tungguSuara.set(n, { e, tombol });
  $$('.bunyi.tunggu').forEach((b) => { if (b !== tombol) b.classList.remove('tunggu'); }); clearTimeout(jamSuara); jamSuara = setTimeout(() => suaraHp(n), 9000); tanya('suara', { k: e.k, b: e.b, n });
}
async function suaraHp(n) {
  const x = tungguSuara.get(n); if (!x) return; tungguSuara.delete(n); clearTimeout(jamSuara); x.tombol?.classList.remove('tunggu');
  if (diHp) { const j = await tanya('hp/ucap', { t: x.e.b }); const ada = navigator.onLine; pesan(j ? (ada ? 'Belum ada rekamannya' : 'Tanpa internet') + ': pakai suara buatan HP' : ada ? 'Rekaman kata ini belum ada, dan HP ini belum punya suara Jepang.' : 'Suara Jepang belum ada di HP ini. Sambungkan internet, lalu coba lagi.', 3200); return; }
  const o = new SpeechSynthesisUtterance(x.e.b); o.lang = 'ja-JP'; o.rate = .85; speechSynthesis.speak(o); pesan('Suara buatan dari perangkat ini');
}
saat('suara', async ({ n, url, sumber }) => {
  const x = tungguSuara.get(n); if (!x) return; if (!url) return suaraHp(n);
  try {
    const b = URL.createObjectURL(await (await fetch(url)).blob()); if (!tungguSuara.has(n)) return; tungguSuara.delete(n); clearTimeout(jamSuara); x.tombol?.classList.remove('tunggu');
    pemutar = new Audio(b); pemutar.onended = () => URL.revokeObjectURL(b); await pemutar.play(); window.suaraTerakhir = sumber; if (sumber === 'Edge') pesan('Suara buatan (Edge)');
  } catch (e) { if (e.name !== 'AbortError') { tungguSuara.set(n, x); suaraHp(n); } }
});
