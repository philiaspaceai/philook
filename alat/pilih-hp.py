"""Pilih HP asli dari daftar Test Lab (JSON di stdin): satu Xiaomi dan satu Samsung Galaxy A, atau ID yang diminta di argumen. Daftarnya dicetak ke stderr."""
import json, sys

ada = {}
for m in json.load(sys.stdin):
    versi = sorted((int(v) for v in m.get("supportedVersionIds", []) if v.isdigit() and int(v) >= 26), reverse=True)
    if m.get("form") != "PHYSICAL" or m.get("formFactor", "PHONE") != "PHONE" or not versi: continue
    if any("deprecated" in t or "reduced_stability" in t for t in m.get("tags", [])): continue
    nama = f"{m.get('brand', '')} {m.get('name', '')}"; print(f"{m['id']:<16}{nama}  API {versi}", file=sys.stderr); ada[m["id"]] = (nama.lower(), versi[0])
def cari(*merek, suka=""): return sorted((i for i, (n, _) in ada.items() if any(k in n for k in merek)), key=lambda i: (i != suka, i))[:1]
pilihan = [i for i in sys.argv[1:] if i in ada] or cari("xiaomi", "redmi", "poco") + cari("galaxy a", suka="a14m") or list(ada)[:1]
if not pilihan: sys.exit("Tidak ada HP asli di daftar")
for i in pilihan: print(f"model={i},version={ada[i][1]}")
