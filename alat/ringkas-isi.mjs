// Mengubah structured-content Jitendex menjadi JSON ringkas yang ditampilkan di halaman kata (isi.bin).
const daftar = (x) => (x === null || typeof x === 'undefined' || x === '' ? [] : Array.isArray(x) ? x : [x]);
const jenis = (x) => x?.data?.content ?? '';
const kelasCss = (x) => x?.data?.class ?? '';

/** Teks polos tanpa furigana. Glyph HanaMinA diganti karakter aslinya. */
export const teks = (x) => {
    if (typeof x === 'string') { return x; }
    if (Array.isArray(x)) { return x.map(teks).join(''); }
    if (!x || x.tag === 'rt') { return ''; }
    if (x.tag === 'img') { return x.alt ?? ''; }
    return teks(x.content ?? '');
};
const bacaan = (x) => {
    if (typeof x === 'string') { return x; }
    if (Array.isArray(x)) { return x.map(bacaan).join(''); }
    if (!x) { return ''; }
    if (x.tag === 'ruby') { return daftar(x.content).filter((y) => y?.tag === 'rt').map((y) => teks(y.content)).join(''); }
    return bacaan(x.content ?? '');
};

/** Potongan [teks, furigana?, kataKunci?] untuk kalimat contoh dan tautan. */
const potong = (x, kunci = false, hasil = []) => {
    for (const y of daftar(x)) {
        if (typeof y === 'string') { hasil.push(kunci ? [y, '', 1] : [y]); } else if (y.tag === 'ruby') {
            const [b, f] = [teks(y.content), bacaan(y)];
            hasil.push(kunci ? [b, f, 1] : [b, f]);
        } else { potong(y.content, kunci || jenis(y) === 'example-keyword', hasil); }
    }
    return hasil;
};

/** Nama kamus referensi. Catatan yang memuatnya sengaja dibuang dan tidak boleh ikut ke aplikasi. */
const REFERENSI = /k(?:ou|ō|o)jien|(?:ou|ō|o)bunsha|sankoku|sanseid(?:ou|ō|o)|shinmeikai|daijisen|daijirin|広辞苑|旺文社|新明解|三省堂|大辞泉|大辞林/i;
const KURUNG_REFERENSI = new RegExp(`\\s*[(（][^()（）]*(?:${REFERENSI.source})[^()（）]*[)）]`, 'gi');

export function pembuatIsi() {
    const catat = {referensi: 0, asing: new Map()};
    const asing = (tempat, x) => {
        const n = `${tempat} > ${typeof x === 'string' ? 'teks' : `${x.tag}:${jenis(x)}`}`;
        catat.asing.set(n, (catat.asing.get(n) ?? 0) + 1);
    };
    /** Catatan proses penyusunan kamus, bukan informasi untuk pembaca. */
    const PROSES = /monolingual|kerangka JMdict|\bbrief\b|\bdeca\b/i;
    const boleh = (t, ke) => {
        const s = t.trim();
        if (s === '') { return; }
        if (REFERENSI.test(s) || PROSES.test(s)) { catat.referensi++; } else { ke.push(s); }
    };
    const isiKotak = (x) => teks(daftar(x.content).filter((y) => !jenis(y).endsWith('-label')));
    const nama = (x) => (x.title || teks(x.content)).trim();

    const rujukan = (x, macam) => {
        const r = {jenis: macam, kata: '', arti: ''};
        for (const y of daftar(x.content)) {
            if (jenis(y).endsWith('-glossary')) { r.arti = teks(y.content).replace(KURUNG_REFERENSI, '').trim(); continue; }
            for (const a of daftar(y.content)) {
                if (a.tag !== 'a') { continue; }
                const q = new URLSearchParams(a.href.slice(1));
                r.kata = q.get('query') ?? teks(a.content);
                const b = q.get('primary_reading') ?? '';
                if (b && b !== r.kata) { r.baca = b; }
            }
        }
        return r;
    };
    const contoh = (x) => {
        const c = {ja: [], id: ''};
        for (const y of daftar(x.content)) {
            if (jenis(y) === 'example-sentence-a') { c.ja = potong(y.content); } else {
                c.id = teks(daftar(y.content).filter((z) => jenis(z) !== 'attribution-footnote')).trim();
            }
        }
        if (/^\d+$/.test(x.data?.source ?? '')) { c.tatoeba = Number(x.data.source); }
        return c;
    };
    const gambar = (x) => {
        const g = {berkas: '', sumber: []};
        for (const y of daftar(x.content)) {
            if (y.tag === 'img') { g.berkas = y.path.split('/').pop(); g.lebar = Math.round(y.width); g.tinggi = Math.round(y.height); } else {
                g.sumber = daftar(y.content).map((z) => (typeof z === 'string' ? [z] : [teks(z.content), z.href]));
            }
        }
        return g;
    };

    const tambah = (o, k, v) => { (o[k] ??= []).push(v); };
    const info = (x, m) => {
        const isi = [];
        switch (jenis(x)) {
            case 'sense-note': boleh(isiKotak(x), isi); for (const t of isi) { tambah(m, 'catatan', t); } return true;
            case 'info-gloss': boleh(isiKotak(x), isi); for (const t of isi) { tambah(m, 'penjelasan', t); } return true;
            case 'lang-source': tambah(m, 'asal', isiKotak(x).trim()); return true;
            case 'xref': tambah(m, 'rujukan', rujukan(x, 'lihat')); return true;
            case 'antonym': tambah(m, 'rujukan', rujukan(x, 'antonim')); return true;
            case 'example-sentence': tambah(m, 'contoh', contoh(x)); return true;
            case 'graphic': tambah(m, 'gambar', gambar(x)); return true;
            default: return false;
        }
    };
    const label = (x, o) => {
        const n = nama(x);
        switch (jenis(x)) {
            case 'part-of-speech-info': tambah(o, 'kelas', n); return true;
            case 'misc-info': case 'field-info': case 'dialect-info': tambah(o, 'label', n); return true;
            default:
                if (x.tag === 'span' && daftar(x.content).some((y) => kelasCss(y) === 'form-special')) {
                    o.batas = teks(daftar(x.content).filter((y) => kelasCss(y) !== 'form-special')).trim(); return true;
                }
                return false;
        }
    };
    const makna = (x) => {
        const m = {arti: []};
        for (const y of daftar(x.content)) {
            if (jenis(y) === 'glossary') {
                for (const li of daftar(y.content)) {
                    for (const t of (Array.isArray(li.content) && li.content.every((z) => typeof z === 'string') ? li.content : [li.content])) {
                        const s = teks(t).trim();
                        if (s) { m.arti.push(s); }
                    }
                }
            } else if (jenis(y) === 'extra-info') {
                for (const d of daftar(y.content)) {
                    for (const z of jenis(d) ? [d] : daftar(d.content)) { if (!info(z, m)) { asing('extra-info', z); } }
                }
            } else if (typeof y === 'string' || !label(y, m)) { asing('sense', y); }
        }
        return m;
    };
    const grup = (x) => {
        const g = {makna: []};
        const isi = (y) => {
            if (jenis(y) === 'sense') { g.makna.push(makna(y)); } else if (y.tag === 'ol') { daftar(y.content).forEach(isi); } else if (typeof y === 'string' || !label(y, g)) { asing('sense-group', y); }
        };
        daftar(x.content).forEach(isi);
        return g;
    };
    const STATUS = {'form-pri': 'prioritas', 'form-irr': 'tak beraturan', 'form-out': 'usang', 'form-old': 'kanji lama', 'form-rare': 'jarang', 'form-valid': 'sah'};
    const bentuk = (x) => {
        for (const y of daftar(x.content)) {
            if (y.tag === 'ul') { return {daftar: daftar(y.content).map((li) => teks(li.content).trim())}; }
            if (y.tag !== 'table') { continue; }
            const t = {kanji: [], baris: []};
            for (const tr of daftar(y.content)) {
                const sel = daftar(tr.content);
                if (jenis(tr) === 'forms-header-row') {
                    t.kanji = sel.map((c) => teks(c.content)).filter(Boolean);
                } else if (jenis(tr) !== 'forms-col-senses-row') {
                    const th = sel.filter((c) => c.tag === 'th' && jenis(c) !== 'forms-row-senses');
                    t.baris.push([teks(th.at(-1)?.content ?? ''), ...sel.filter((c) => c.tag === 'td').map((c) => STATUS[kelasCss(c)] ?? '')]);
                }
            }
            return t;
        }
        return null;
    };

    /** Mengembalikan {alih} untuk entri pengalihan, atau isi lengkapnya. */
    const buat = (glosarium) => {
        const isi = {grup: []};
        for (const g of glosarium) {
            if (Array.isArray(g)) { continue; }
            for (const x of daftar(g.content)) {
                switch (jenis(x)) {
                    case 'redirect-glossary': {
                        const a = daftar(x.content).find((y) => y.tag === 'a');
                        const q = new URLSearchParams(a.href.slice(1));
                        return {alih: [q.get('query'), q.get('primary_reading') || q.get('query')]};
                    }
                    case 'info-gloss': { const k = []; boleh(isiKotak(x), k); if (k[0]) { isi.konsep = isi.konsep ? `${isi.konsep} ${k[0]}` : k[0]; } break; }
                    case 'sense-note': info(x, isi); break;
                    case 'sense-group': isi.grup.push(grup(x)); break;
                    case 'sense-groups':
                        for (const li of daftar(x.content)) {
                            if (jenis(li) === 'sense-group') { isi.grup.push(grup(li)); } else if (jenis(li) === 'forms') { isi.bentuk = bentuk(li); } else { asing('sense-groups', li); }
                        }
                        break;
                    case 'forms': isi.bentuk = bentuk(x); break;
                    case 'attribution': break; // JMdict dirangkai dari seq, Tatoeba disimpan per kalimat
                    default: asing('akar', x);
                }
            }
        }
        return isi;
    };
    return {buat, catat};
}
