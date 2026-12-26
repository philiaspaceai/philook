#!/usr/bin/env python3
"""Menguji kirim-play.py dengan server Google Play tiruan: masuk, unggah yang sempat putus, rilis, kirim ulang, dan penolakan."""
import base64, hashlib, http.server, json, os, pathlib, re, subprocess, sys, tempfile, threading, urllib.parse

SKRIP = pathlib.Path(__file__).with_name('kirim-play.py')
CATATAN = SKRIP.parent.parent / 'toko/catatan.txt'
sementara = tempfile.TemporaryDirectory()
F = pathlib.Path(sementara.name)
subprocess.run(['openssl', 'genpkey', '-algorithm', 'RSA', '-pkeyopt', 'rsa_keygen_bits:2048', '-out', F / 'k.pem'], check=True, capture_output=True)
subprocess.run(['openssl', 'pkey', '-in', F / 'k.pem', '-pubout', '-out', F / 'p.pem'], check=True)
K = dict(rilis=[], sah=0, buang=0, terima=b'', tolak=False, tingkah=[], baru=None)


class Play(http.server.BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    log_message = lambda *a: None

    def jawab(self, kode, isi=b'', **kepala):
        b = json.dumps(isi).encode() if not isinstance(isi, bytes) else isi
        self.send_response(kode)
        for k, v in kepala.items():
            self.send_header(k, v)
        self.send_header('Content-Length', str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def layani(self):
        isi, p = self.rfile.read(int(self.headers.get('Content-Length') or 0)), self.path
        if p == '/token':
            jwt = urllib.parse.parse_qs(isi.decode())['assertion'][0]
            teks, tanda = jwt.rsplit('.', 1)
            (F / 't').write_bytes(base64.urlsafe_b64decode(tanda + '=='))
            subprocess.run(['openssl', 'dgst', '-sha256', '-verify', F / 'p.pem', '-signature', F / 't'], input=teks.encode(), check=True, capture_output=True)
            klaim = json.loads(base64.urlsafe_b64decode(teks.split('.')[1] + '=='))
            assert klaim['aud'].endswith('/token') and klaim['scope'].endswith('/androidpublisher')
            return self.jawab(200, {'access_token': 'rahasia'})
        if p.startswith('/unggah'):
            rentang = self.headers['Content-Range']
            m = re.fullmatch(r'bytes (\d+)-(\d+)/(\d+)', rentang)
            if m:
                assert int(m[1]) == len(K['terima']), rentang
                tingkah = K['tingkah'].pop(0) if K['tingkah'] else ''
                if tingkah == 'putus':  # sebagian sampai, lalu sambungannya mati
                    K['terima'] += isi[:1000]
                    self.close_connection = True
                    return self.connection.close()
                if tingkah == '503':
                    return self.jawab(503)
                K['terima'] += isi
            if len(K['terima']) == int(rentang.rsplit('/', 1)[1]):
                return self.jawab(200, {'versionCode': 9, 'sha256': hashlib.sha256(K['terima']).hexdigest()})
            return self.jawab(308, Range=f"bytes=0-{len(K['terima']) - 1}") if K['terima'] else self.jawab(308)
        assert self.headers['Authorization'] == 'Bearer rahasia'
        assert '/applications/id.my.philiaspace.philook/edits' in p
        if K['tolak']:
            return self.jawab(403, {'error': {'message': 'The caller does not have permission'}})
        if p.endswith('/edits'):
            return self.jawab(200, {'id': 'e1'})
        if p.startswith('/upload/'):
            return self.jawab(200, Location=f'http://127.0.0.1:{self.server.server_port}/unggah')
        if p.endswith('/tracks/alpha'):
            if self.command == 'PUT':
                K['baru'] = json.loads(isi)['releases']
            return self.jawab(200, {'releases': K['baru'] or K['rilis']})
        if p.endswith('/e1:commit'):
            K['rilis'], K['sah'] = K['baru'], K['sah'] + 1
            return self.jawab(200, {'id': 'e1'})
        assert self.command == 'DELETE' and p.endswith('/e1'), p
        K['buang'] += 1
        self.jawab(204)

    do_GET = do_POST = do_PUT = do_DELETE = layani


server = http.server.ThreadingHTTPServer(('127.0.0.1', 0), Play)
threading.Thread(target=server.serve_forever, daemon=True).start()
alamat = f'http://127.0.0.1:{server.server_port}'
akun = json.dumps({'client_email': 'robot@uji', 'private_key': (F / 'k.pem').read_text(), 'token_uri': alamat + '/token'})
versi = CATATAN.read_text('utf8').split('\n', 1)[0].strip()
aab = F / 'uji.aab'
aab.write_bytes(os.urandom(40_000_000))


def jalankan(*p, akses=akun):
    lingkungan = {k: v for k, v in os.environ.items() if not k.lower().endswith('_proxy')}
    r = subprocess.run([sys.executable, SKRIP, *map(str, p)], env={**lingkungan, 'PLAY_API': alamat, 'PLAY_AKUN': akses, 'PLAY_JEDA': '0'}, capture_output=True, text=True)
    assert 'PRIVATE KEY' not in r.stdout + r.stderr, 'kunci bocor ke catatan'
    return r


def pastikan(syarat, nama, r):
    print('lulus' if syarat else 'GAGAL', nama)
    if not syarat:
        sys.exit(r.stdout + r.stderr)


r = jalankan('cek')
pastikan(r.returncode == 0 and 'Aksesnya benar' in r.stdout and K['buang'] == 1 and K['sah'] == 0, 'cek tidak mengubah apa pun', r)
K['tingkah'] = ['', 'putus', '503']
r = jalankan('kirim', aab, versi, 9)
pastikan(r.returncode == 0 and K['sah'] == 1 and K['terima'] == aab.read_bytes(), 'unggahan yang putus dilanjutkan dan isinya utuh', r)
x = K['rilis'][0]
pastikan(x['versionCodes'] == ['9'] and x['status'] == 'completed' and x['releaseNotes'][0]['language'] == 'id' and x['name'] == versi, 'rilis dan catatannya benar', r)
r = jalankan('kirim', aab, versi, 9)
pastikan(r.returncode == 0 and 'tidak dikirim lagi' in r.stdout and K['sah'] == 1, 'kirim ulang dilewati', r)
K.update(rilis=[], baru=None, terima=b'')
r = jalankan('kirim', aab, versi, 10)
pastikan(r.returncode == 1 and 'Nomor versi' in r.stdout and K['sah'] == 1, 'AAB yang salah tidak dirilis', r)
r = jalankan('kirim', aab, '0.0.1', 9)
pastikan(r.returncode == 1 and 'catatan.txt' in r.stdout, 'catatan versi lama ditolak', r)
K['tolak'] = True
r = jalankan('cek')
pastikan(r.returncode == 1 and '403' in r.stdout and 'izin' in r.stdout and 'Traceback' not in r.stderr, 'penolakan dijelaskan', r)
r = jalankan('cek', akses='bukan json')
pastikan(r.returncode == 1 and 'PLAY_AKUN' in r.stdout and 'Traceback' not in r.stderr, 'secret yang salah dijelaskan', r)
