#!/usr/bin/env python3
"""Mengirim rilis ke Google Play lewat Google Play Developer API. Hanya memakai pustaka bawaan Python dan openssl.

    alat/kirim-play.py catatan <versi>                        periksa toko/catatan.txt, tanpa internet
    alat/kirim-play.py cek                                    periksa aksesnya, tidak mengubah apa pun
    alat/kirim-play.py kirim <berkas.aab> <versi> <nomor>     unggah lalu rilis; <nomor> = versionCode di dalam AAB

Akses dari variabel PLAY_AKUN, isi berkas JSON akun layanan Google Cloud. Aman diulang: versi yang sudah terkirim dilewati.
"""
import base64, json, os, pathlib, subprocess, sys, tempfile, time, urllib.error, urllib.parse, urllib.request

PAKET = 'id.my.philiaspace.philook'
JALUR = 'alpha'  # alpha = pengujian tertutup, production = publik
API = os.environ.get('PLAY_API', 'https://androidpublisher.googleapis.com')
CATATAN = pathlib.Path(__file__).resolve().parent.parent / 'toko/catatan.txt'


def gagal(pesan):
    print(f'::error::{pesan}')
    sys.exit(1)


def catatan(versi):
    """Baris pertama nomor versinya, supaya catatan versi lama tidak ikut terkirim lagi."""
    kepala, _, isi = CATATAN.read_text('utf8').partition('\n')
    isi = isi.strip()
    if kepala.strip() != versi:
        gagal(f'toko/catatan.txt masih untuk versi {kepala.strip()}, padahal yang dirilis {versi}.')
    if not 0 < len(isi) <= 500:
        gagal(f'Catatan rilis Play Store harus 1 sampai 500 huruf, sekarang {len(isi)}.')
    return isi


def minta(cara, alamat, isi=None, kepala=None, batas=120):
    data = json.dumps(isi).encode() if isinstance(isi, dict) else isi
    r = urllib.request.Request(alamat, data=data, method=cara, headers={'Content-Type': 'application/json', **(kepala or {})})
    with urllib.request.urlopen(r, timeout=batas) as j:
        return j.headers, j.read()


def b64(b):
    return base64.urlsafe_b64encode(b).rstrip(b'=').decode()


def masuk():
    try:
        akun = json.loads(os.environ['PLAY_AKUN'])
        email, kunci, alamat = akun['client_email'], akun['private_key'], akun['token_uri']
    except (KeyError, ValueError, TypeError):
        gagal('PLAY_AKUN kosong atau bukan berkas JSON akun layanan. Salin ulang seluruh isinya ke GitHub Secrets.')
    kini = int(time.time())
    klaim = {'iss': email, 'scope': 'https://www.googleapis.com/auth/androidpublisher', 'aud': alamat, 'iat': kini, 'exp': kini + 3600}
    teks = '.'.join(b64(json.dumps(x).encode()) for x in ({'alg': 'RS256', 'typ': 'JWT'}, klaim))
    with tempfile.TemporaryDirectory() as f:
        berkas = pathlib.Path(f, 'kunci.pem')
        berkas.touch(0o600)
        berkas.write_text(kunci)
        tanda = subprocess.run(['openssl', 'dgst', '-sha256', '-sign', str(berkas)], input=teks.encode(), capture_output=True, check=True).stdout
    isi = urllib.parse.urlencode({'grant_type': 'urn:ietf:params:oauth:grant-type:jwt-bearer', 'assertion': f'{teks}.{b64(tanda)}'}).encode()
    token = json.loads(minta('POST', alamat, isi, {'Content-Type': 'application/x-www-form-urlencoded'})[1])['access_token']
    print(f'::add-mask::{token}')
    print('Masuk sebagai', email)
    return {'Authorization': f'Bearer {token}'}


class Suntingan:
    """Perubahan di Play Console dikumpulkan dulu, dan baru berlaku setelah disahkan."""

    def __init__(self):
        self.izin = masuk()
        self.dasar = f'{API}/androidpublisher/v3/applications/{PAKET}/edits'
        self.id = self.panggil('POST', '', {})['id']

    def panggil(self, cara, alamat, isi=None):
        b = minta(cara, self.dasar + alamat, isi, self.izin)[1]
        return json.loads(b) if b else {}

    def jalur(self):
        return self.panggil('GET', f'/{self.id}/tracks/{JALUR}')

    def unggah(self, aab):
        """Diunggah per 16 MB. Kalau sambungannya putus, lanjut dari bagian yang sudah diterima."""
        n, potong = aab.stat().st_size, 16 << 20
        awal = f'{API}/upload/androidpublisher/v3/applications/{PAKET}/edits/{self.id}/bundles?uploadType=resumable'
        kepala, _ = minta('POST', awal, b'', {**self.izin, 'Content-Type': 'application/octet-stream', 'X-Upload-Content-Type': 'application/octet-stream', 'X-Upload-Content-Length': str(n)})
        tujuan, letak, putus = kepala['Location'], 0, 0
        with open(aab, 'rb') as f:
            while True:
                f.seek(letak)
                b = f.read(potong) if not putus else b''
                rentang = f'bytes {letak}-{letak + len(b) - 1}/{n}' if b else f'bytes */{n}'
                try:
                    return json.loads(minta('PUT', tujuan, b, {'Content-Type': 'application/octet-stream', 'Content-Range': rentang}, 300)[1])
                except urllib.error.HTTPError as e:
                    if e.code == 308:  # diterima, masih kurang
                        r = e.headers.get('Range')
                        letak, putus = int(r.rsplit('-', 1)[1]) + 1 if r else 0, 0
                        print(f'  {letak * 100 // n}%', flush=True)
                        continue
                    if e.code < 500:
                        raise
                except OSError:
                    pass
                putus += 1
                if putus > 6:
                    gagal('Unggahan ke Play Store terus terputus. Tekan "Re-run failed jobs".')
                time.sleep(min(60, 2 ** putus) * float(os.environ.get('PLAY_JEDA', 1)))

    def buang(self):
        self.panggil('DELETE', f'/{self.id}')


def cek():
    s = Suntingan()
    try:
        isi = [f"{r.get('name')} ({r.get('status')})" for r in s.jalur().get('releases', [])]
        print(f'Aksesnya benar. Jalur {JALUR}:', ', '.join(isi) or 'masih kosong')
    finally:
        s.buang()


def kirim(aab, versi, nomor):
    teks = catatan(versi)
    s = Suntingan()
    if any(str(nomor) in r.get('versionCodes', []) for r in s.jalur().get('releases', [])):
        s.buang()
        print(f'Versi {versi} ({nomor}) sudah ada di jalur {JALUR}, jadi tidak dikirim lagi.')
        return
    print(f'Mengunggah {aab.name}, {aab.stat().st_size / 1e6:.0f} MB')
    diterima = s.unggah(aab)['versionCode']
    if str(diterima) != str(nomor):
        gagal(f'Nomor versi di dalam AAB {diterima}, seharusnya {nomor}.')
    s.panggil('PUT', f'/{s.id}/tracks/{JALUR}', {'track': JALUR, 'releases': [
        {'name': versi, 'versionCodes': [str(nomor)], 'status': 'completed', 'releaseNotes': [{'language': 'id', 'text': teks}]}]})
    s.panggil('POST', f'/{s.id}:commit', {})
    print(f'PhiLook {versi} terkirim ke jalur {JALUR}. Penggunanya mendapat setelah ditinjau Google.')


def main():
    p = sys.argv[1:]
    try:
        if p[:1] == ['catatan'] and len(p) == 2:
            print(catatan(p[1]))
        elif p == ['cek']:
            cek()
        elif p[:1] == ['kirim'] and len(p) == 4:
            kirim(pathlib.Path(p[1]), p[2], p[3])
        else:
            sys.exit(__doc__)
    except urllib.error.HTTPError as e:
        isi = e.read().decode('utf8', 'replace')
        try:
            j = json.loads(isi)
            isi = j['error']['message'] if isinstance(j.get('error'), dict) else j.get('error_description', isi)
        except (ValueError, KeyError, AttributeError):
            pass
        arti = {401: ' Kuncinya ditolak.', 403: ' Periksa izin akun layanan di Play Console, dan API-nya sudah diaktifkan di Google Cloud.'}.get(e.code, '')
        gagal(f'Google Play menolak ({e.code}): {" ".join(isi.split())[:400]}.{arti}')


if __name__ == '__main__':
    main()
