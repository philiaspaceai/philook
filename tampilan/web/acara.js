/* Kostum Ayumu menurut tanggal HP. Gambarnya di img/maskot/<kostum>, salinan dari repo publik ayumu-assets. */
// Bulan purnama Tsukimi pindah tiap tahun. Kostumnya tampil sejak dua hari sebelumnya.
const PURNAMA = [20270915, 20281003, 20290922, 20300912, 20311001, 20320919, 20330908, 20340927, 20350916, 20361004];
// [kostum, hari pertama, hari terakhir] sebagai angka MMDD, atau YYYYMMDD kalau hanya berlaku di tahun itu. Yang mundur melewati tanggal 1 jatuh di September (30 hari).
const JADWAL = [
  ['tahun-baru', 101, 103], ['setsubun', 202, 203], ['hinamatsuri', 301, 303], ['sakura', 325, 405], ['tanabata', 705, 707], ['musim-panas', 810, 816], ['halloween', 1029, 1031], ['natal', 1224, 1226],
  ...PURNAMA.map((p) => ['tsukimi', p % 100 > 2 ? p - 2 : p - 100 + 28, p]),
];
const kostumPada = (d) => { const h = (d.getMonth() + 1) * 100 + d.getDate(), t = d.getFullYear() * 1e4 + h; return JADWAL.find(([, a, b]) => a > 1e4 ? t >= a && t <= b : h >= a && h <= b)?.[0] || 'dasar'; };
const kostum = kostumPada(kini), maskot = (pose) => `img/maskot/${kostum}/${pose}.webp`;
// Titik gagang lensa di gambar `sambut` tiap kostum (bagian dari lebar gambarnya), supaya lensanya pas di tangannya. Tingginya sama semua.
const TANGAN = { y: .05, x: { dasar: .17, 'tahun-baru': .137, setsubun: .156, hinamatsuri: .149, sakura: .17, tanabata: .142, 'musim-panas': .136, tsukimi: .141, halloween: .153, natal: .17 }[kostum] };
