"""Dựng thư mục tai/ cho trang cài mod setup.example.com: danh sách mod, file .bat, mod đường hầm. Chạy lại mỗi khi đổi mod, trước khi deploy.

Dùng: python -I tools/goi_cai.py
Gói hình/shader đi kèm (nếu có): đặt vào them-client/resourcepacks hoặc them-client/shaderpacks.
"""
import hashlib, json, pathlib, shutil, urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT, SRC = ROOT / "tai", ROOT / "cai-dat"
GOC = "https://setup.example.com"
MC, FABRIC = "26.4.1", "0.20.1"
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

ps = (SRC / "cai-dat.ps1").read_text(encoding="utf-8").replace("@@GOC@@", GOC)
bat = """@echo off
chcp 65001 >nul
title Cai mod vao server example.com
set "DQ_FILE=%~f0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "iex (([IO.File]::ReadAllText($env:DQ_FILE) -split '#--PS--#',3)[2])"
if errorlevel 1 if not defined DQ_THU pause
exit /b %errorlevel%
#--PS--#
""" + ps
(OUT / "CaiMod-DQ.bat").write_bytes(bat.replace("\r\n", "\n").replace("\n", "\r\n").encode("utf-8"))
shutil.copy(SRC / "index.html", OUT / "index.html")
print(f"goi {ma}: {len(files)} tep, {sum(f['size'] for f in files) / 1e6:.0f} MB")
