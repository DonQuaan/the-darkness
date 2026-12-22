"""Dựng thư mục tai/ cho trang tải mod files.example.com: danh sách mod, bộ cài .bat/.ps1, mod đường hầm, .mrpack.
Chạy lại mỗi khi đổi mod, sau tools/mods.py --chi-client; hoặc chạy cả chuỗi: npm run deploy:tai

Dùng: python -X utf8 tools/goi_cai.py
Gói hình/shader đi kèm (nếu có): đặt vào them-client/resourcepacks hoặc them-client/shaderpacks.
"""
import datetime, hashlib, html, json, pathlib, shutil, urllib.request

from goi_client import MC, LOADER as FABRIC, bo_cai

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT, SRC = ROOT / "tai", ROOT / "cai-dat"
GIOI_HAN = 25 * 1024 * 1024  # trần mỗi tệp của Workers static assets

shutil.rmtree(OUT, ignore_errors=True)
OUT.mkdir()
files = [{"path": "mods/" + f["filename"], "url": f["url"], "size": f["size"], "sha512": f["hashes"]["sha512"]}
         for _, f in json.loads((ROOT / "mods.lock.json").read_text(encoding="utf-8"))["client"]]


def kem(tep, path):
    data = tep.read_bytes()
    if len(data) > GIOI_HAN:
        raise SystemExit(f"{tep.name} lon hon 25 MB")
    (OUT / tep.name).write_bytes(data)
    files.append({"path": path, "url": tep.name, "size": len(data), "sha512": hashlib.sha512(data).hexdigest()})


tunnel = list((ROOT / "tunnel" / "dist").glob("duongham-*.jar"))
if len(tunnel) != 1:
    raise SystemExit("can dung 1 jar trong tunnel/dist")
kem(tunnel[0], "mods/" + tunnel[0].name)
for loai in ("resourcepacks", "shaderpacks"):
    for tep in sorted((ROOT / "them-client" / loai).glob("*.zip")):
        kem(tep, f"{loai}/{tep.name}")

with urllib.request.urlopen(f"https://meta.fabricmc.net/v2/versions/loader/{MC}/{FABRIC}/profile/json", timeout=60) as r:
    fabric = json.load(r)
files.sort(key=lambda f: f["path"])
ma = hashlib.sha256("".join(f["path"] + f["sha512"] for f in files).encode()).hexdigest()[:12]
(OUT / "goi.json").write_text(json.dumps({"id": ma, "minecraft": MC, "fabric": FABRIC, "files": files, "fabricJson": fabric}), encoding="utf-8")

for ten, data in bo_cai().items():
    (OUT / ten).write_bytes(data)

# Trang tải: điền dung lượng thật và danh sách mod
goi_zip, goi_mr = ROOT / "mods-cho-ban-be.zip", ROOT / "mods-cho-ban-be.mrpack"
for t in (goi_zip, goi_mr):
    if not t.is_file():
        raise SystemExit(f"thieu {t.name}: chay tools/mods.py --chi-client truoc")
shutil.copy(goi_mr, OUT / goi_mr.name)


def mb(n):
    return f"{n / 1e6:.0f} MB" if n >= 1e6 else f"{max(1, round(n / 1e3))} KB"


def muc(f):
    ten = f["path"].split("/")[1]
    return f'<li><a href="{html.escape(f["url"], quote=True)}">{html.escape(ten)}</a> <span>{mb(f["size"])}</span></li>'


mods = [f for f in files if f["path"].startswith("mods/")]
hinh = [f for f in files if not f["path"].startswith("mods/")]
trang = (SRC / "index.html").read_text(encoding="utf-8")
for k, v in {"MC": MC, "FABRIC": FABRIC, "NGAY": datetime.date.today().strftime("%d/%m/%Y"), "ZIP": mb(goi_zip.stat().st_size), "MRPACK": mb(goi_mr.stat().st_size),
             "SO_MOD": str(len(mods)), "MODS": "\n".join(map(muc, sorted(mods, key=lambda f: f["path"].lower()))), "HINH": "\n".join(map(muc, hinh))}.items():
    trang = trang.replace(f"@@{k}@@", v)
if "@@" in trang:
    raise SystemExit("index.html con cho chua dien")
(OUT / "index.html").write_text(trang, encoding="utf-8")
print(f"goi {ma}: {len(files)} tep, {sum(f['size'] for f in files) / 1e6:.0f} MB")
