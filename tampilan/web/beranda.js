/* Beranda: kata hari ini setinggi layar. Tiap bagiannya bisa dibuka dengan lensa, seperti teka-teki kecil. */
let KATA = [], ke = 0, dapat = new Set();
const poster = $('#poster');

// Satu kata tidak pernah dipatah: di beranda selalu satu kolom tegak.
function kolom(teks, bag) {
  const h = [...teks], milik = bag.flatMap(([p], j) => [...p].map(() => j)), atas = 62 + TA + (!kabar.hidden ? kabar.offsetHeight + 12 : tipEl.hidden || !tipEl.classList.contains('beranda') ? 0 : tipEl.offsetHeight + 26), bawah = 150 + TB, u = Math.floor(Math.min((H - atas - bawah) / h.length, W * .5));
  return [`<div class="raksasa" lang="ja" style="font-size:${u}px;right:18px;top:${atas + (H - atas - bawah - u * h.length) / 2}px">${h.map((c, i) => `<span class="w" data-g="${milik[i]}">${aman(c)}</span>`).join('')}</div>`, u];
}

function beranda() {
  const w = KATA[ke]; if (!w) return; const e = w.e;
  document.documentElement.style.setProperty('--bg', warna(e)); dapat = new Set();
  const [isi, u] = kolom(e.k, w.bag); poster.innerHTML = isi; $('#rumus').style.right = u + 34 + 'px';
  $('#titik').innerHTML = KATA.map((x, i) => `<button aria-label="Kata ${i + 1}, ${aman(x.e.k)}" aria-pressed="${i === ke}" data-i="${i}"></button>`).join('');
  rumus(); if (layar === 'beranda') pasang(poster);
}

function rumus() {
  const { e, bag } = KATA[ke], penuh = dapat.size === bag.length;
  $('#rumus').innerHTML = !dapat.size
    ? `<span class="sama" lang="ja">${aman(e.b)}</span><small>Kata hari ini. Tarik lensa ke hurufnya buat lihat arti tiap bagian.</small>`
    : penuh ? `${bag.map((b, i) => `<span>${i ? '+ ' : ''}${aman(b[1])}</span>`).join('')}<span class="sama">${aman(singkat(e))}</span>`
      : bag.map((b, i) => `<span ${dapat.has(i) ? '' : 'style="opacity:.45"'}>${i ? '+ ' : ''}${dapat.has(i) ? aman(b[1]) : '?'}</span>`).join('');
}
const temukan = (i) => { if (!dapat.has(i)) { dapat.add(i); rumus(); if (dapat.size === KATA[ke].bag.length) getar([12, 40, 22]); tutupTip(); } };

const ganti = (i) => {
  ke = (i + KATA.length) % KATA.length; beranda();
  if (!tenang) poster.animate([{ transform: 'translateX(30px)', opacity: 0 }, { transform: 'none', opacity: 1 }], { duration: 260, easing: 'ease-out' });
};
$('#titik').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) ganti(+b.dataset.i); });
let awalUsap = null;
poster.addEventListener('pointerdown', (e) => { awalUsap = [e.clientX, e.clientY]; });
$('#beranda').addEventListener('pointerup', (e) => {
  if (!awalUsap) return; const d = e.clientX - awalUsap[0], v = e.clientY - awalUsap[1]; awalUsap = null;
  if (Math.abs(d) > 45 && Math.abs(d) > Math.abs(v)) ganti(ke + (d < 0 ? 1 : -1));
  else if (Math.hypot(d, v) < 8 && e.target.closest('.raksasa')) bukaKata(KATA[ke].e, ...titik(e));
});

const pulang = () => { layar = 'beranda'; L.saatKena = temukan; L.kunci = false; L.z = Z; pasang(poster); mode('dok'); bilah(); terapkanKamus(); };
$('#merek').onclick = (e) => bukaTentang(...titik(e));
