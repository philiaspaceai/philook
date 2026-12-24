"""Pilih HP asli dari daftar Test Lab (JSON di stdin): Xiaomi dulu, lalu Samsung, lalu yang lain. Daftarnya dicetak ke stderr."""
import json, sys

URUT = ["xiaomi", "redmi", "poco", "samsung", "oppo", "vivo", "realme", "motorola", "google"]
calon = []
for m in json.load(sys.stdin):
    versi = sorted((int(v) for v in m.get("supportedVersionIds", []) if v.isdigit() and int(v) >= 26), reverse=True)
    if m.get("form") != "PHYSICAL" or m.get("formFactor", "PHONE") != "PHONE" or not versi: continue
    if any("deprecated" in t or "reduced_stability" in t for t in m.get("tags", [])): continue
    merek = m.get("brand", "").lower(); print(f"{m['id']:<16}{m.get('brand', '')} {m.get('name', '')}  API {versi}", file=sys.stderr)
    calon.append((URUT.index(merek) if merek in URUT else len(URUT), -versi[0], m["id"], versi[0]))
if not calon: sys.exit("Tidak ada HP asli di daftar")
_, _, model, versi = min(calon); print(f"model={model},version={versi},locale=in,orientation=portrait")
