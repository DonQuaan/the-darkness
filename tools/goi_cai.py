"""Dựng thư mục tai/ cho trang tải mod pack.example.com: danh sách mod, bộ cài .bat/.ps1, mod đường hầm, .mrpack.
Chạy lại mỗi khi đổi mod, sau tools/mods.py --chi-client; hoặc chạy cả chuỗi: npm run deploy:tai

Dùng: python -X utf8 tools/goi_cai.py
Gói hình/shader đi kèm (nếu có): đặt vào them-client/resourcepacks hoặc them-client/shaderpacks.
"""
import datetime, hashlib, html, io, json, pathlib, re, shutil, urllib.request, zipfile

from goi_client import BAN_CAN, GOI_TUY_CHON, MC, PACK_VERSION, TUY_CHON_MOI, LOADER as FABRIC, bo_cai, goi_lech

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT, SRC = ROOT / "tai", ROOT / "cai-dat"
GIOI_HAN = 25 * 1024 * 1024  # trần mỗi tệp của Workers static assets

shutil.rmtree(OUT, ignore_errors=True)
OUT.mkdir()
lock = json.loads((ROOT / "mods.lock.json").read_text(encoding="utf-8"))
# tuyChon: thiếu thì vẫn vào được server (mod duongham không nhắc). neuChua: chỉ chép khi máy chưa có, để giữ cài đặt của người chơi.
files = [{"path": "mods/" + f["filename"], "url": f["url"], "size": f["size"], "sha512": f["hashes"]["sha512"]} for _, f in lock["client"]]
files += [{"path": f"{loai}/{f['filename']}", "url": f["url"], "size": f["size"], "sha512": f["hashes"]["sha512"], "tuyChon": True} for loai, _, f in [["resourcepacks", s, f] for s, _, f in lock["datapack"] if f] + lock["goi"]]


def kem(tep, path, vao=files, **co):
    data = tep.read_bytes()
    if len(data) > GIOI_HAN:
        raise SystemExit(f"{tep.name} lon hon 25 MB")
    url = path if path.startswith(("config/", "schematics/")) else tep.name
    (OUT / url).parent.mkdir(parents=True, exist_ok=True)
    (OUT / url).write_bytes(data)
    vao.append({"path": path, "url": url, "size": len(data), "sha512": hashlib.sha512(data).hexdigest(), **co})


mod = list((ROOT / "mod" / "dist").glob("the-darkness-*.jar"))
if len(mod) != 1:
    raise SystemExit("can dung 1 jar trong mod/dist")
kem(mod[0], "mods/" + mod[0].name)
for loai in ("resourcepacks", "shaderpacks"):
    for tep in sorted((ROOT / "them-client" / loai).glob("*.zip")):
        kem(tep, f"{loai}/{tep.name}")
cau_hinh, cau_hinh_ds = ROOT / "them-client" / "config", []  # trường riêng "cauHinh": bộ cài bản cũ bạn bè đã lưu không nhận đường dẫn config/ trong "files"
for tep in sorted(cau_hinh.rglob("*")):
    if tep.is_file():
        kem(tep, "config/" + tep.relative_to(cau_hinh).as_posix(), cau_hinh_ds, tuyChon=True, neuChua=True)
ban_ve, ban_ve_ds = ROOT / "them-client" / "schematics", []  # trường riêng "banVe", cùng lý do với "cauHinh"
for tep in sorted(ban_ve.rglob("*.litematic")):
    path = "schematics/" + tep.relative_to(ban_ve).as_posix()
    if not re.fullmatch(r"schematics/([\w-][\w.-]*/)*[\w-][\w.-]*\.litematic", path):
        raise SystemExit(f"ten ban ve chi duoc chu, so, gach, cham (khong dau cach): {path}")
    kem(tep, path, ban_ve_ds, tuyChon=True)

with urllib.request.urlopen(f"https://meta.fabricmc.net/v2/versions/loader/{MC}/{FABRIC}/profile/json", timeout=60) as r:
    fabric = json.load(r)
# Thứ tự bật gói hình (sau đè trước): gói từ Modrinth theo GOI_NGOAI, rồi gói của server
ten_goi = {slug: f["filename"] for _, slug, f in lock["goi"]}
goi_nang = {ten_goi[nhe]: ten_goi[nang] for nang, nhe in GOI_TUY_CHON.items()}  # {gói nhẹ đang bật: gói 64x cho máy nhiều RAM}
goi_hinh = [t for t in (f["path"].split("/")[1] for f in files if f["path"].startswith("resourcepacks/")) if t not in goi_nang.values()]
lech = [t for t in goi_hinh + list(goi_nang.values()) if goi_lech(next(p for p in (ROOT / "client-goi" / t, ROOT / "them-client" / "resourcepacks" / t) if p.is_file()))]
files.sort(key=lambda f: f["path"])
ma = hashlib.sha256("".join(f["path"] + f["sha512"] for f in files + cau_hinh_ds + ban_ve_ds).encode()).hexdigest()[:12]
(OUT / "goi.json").write_text(json.dumps({"id": ma, "minecraft": MC, "fabric": FABRIC, "files": files, "cauHinh": cau_hinh_ds, "banVe": ban_ve_ds, "goiHinh": goi_hinh, "goiNang": goi_nang, "goiLech": lech, "tuyChonMoi": TUY_CHON_MOI, "fabricJson": fabric}), encoding="utf-8")

# Bộ cài bản 1.3 còn trên máy bạn bè chỉ nhận ra bản đã cài qua duongham-*.jar. Worker trang tải nối mục này vào goi.json ở tên miền CŨ;
# jar không có fabric.mod.json nên Fabric bỏ qua, bộ cài mới chạy sau thì cất nó đi như jar thừa.
dem = io.BytesIO()
with zipfile.ZipFile(dem, "w") as z:
    z.writestr(zipfile.ZipInfo("doc.txt", (2026, 1, 1, 0, 0, 0)), "Mod cu da gop vao the-darkness. Tep giu cho de bo cai cu nhan ra may da cai, khong phai mod.\n")
data = dem.getvalue()
(OUT / "duongham-da-gop.jar").write_bytes(data)
(OUT / "goi-cu-them.json").write_text(json.dumps({"path": "mods/duongham-da-gop.jar", "url": "duongham-da-gop.jar", "size": len(data), "sha512": hashlib.sha512(data).hexdigest()}), encoding="utf-8")

for ten, data in bo_cai().items():
    (OUT / ten).write_bytes(data)

# Trang tải: điền dung lượng thật và danh sách mod
goi_zip, goi_mr = ROOT / "mods-cho-ban-be.zip", ROOT / "mods-cho-ban-be.mrpack"
for t in (goi_zip, goi_mr):
    if not t.is_file():
        raise SystemExit(f"thieu {t.name}: chay tools/mods.py --chi-client truoc")
shutil.copy(goi_mr, OUT / goi_mr.name)
# Ba đường tải phải cho cùng một bộ tệp: build lại jar mà quên đóng gói lại thì người cài tay cứ bị nhắc "Thiếu 1 mod"
with zipfile.ZipFile(goi_zip) as z:
    co_zip = {i.filename: i for i in z.infolist()}
    tat_ca = files + cau_hinh_ds + ban_ve_ds
    for f in tat_ca:
        if f["path"] not in co_zip or hashlib.sha512(z.read(f["path"])).hexdigest() != f["sha512"]:
            raise SystemExit(f"{goi_zip.name} thieu hoac khac {f['path']}: chay lai tools/mods.py --chi-client")
    thua = [n for n in co_zip if n.startswith(("mods/", "resourcepacks/", "shaderpacks/", "config/", "schematics/")) and not n.endswith("/") and n not in {f["path"] for f in tat_ca}]
    if thua or z.read(goi_mr.name) != goi_mr.read_bytes():
        raise SystemExit(f"{goi_zip.name} thua tep hoac mrpack cu: {thua}")


def mb(n):
    return f"{n / 1e6:.0f} MB" if n >= 1e6 else f"{max(1, round(n / 1e3))} KB"


def muc(f):
    ten = f["path"].split("/")[1]
    return f'<li><a href="{html.escape(f["url"], quote=True)}">{html.escape(ten)}</a> <span>{mb(f["size"])}</span></li>'


mods = [f for f in files if f["path"].startswith("mods/")]
hinh, shader = ([f for f in files if f["path"].startswith(x)] for x in ("resourcepacks/", "shaderpacks/"))
trang = (SRC / "index.html").read_text(encoding="utf-8")
for k, v in {"BAN": PACK_VERSION, "CAN": BAN_CAN, "MC": MC, "FABRIC": FABRIC, "NGAY": datetime.date.today().strftime("%d/%m/%Y"), "ZIP": mb(goi_zip.stat().st_size), "MRPACK": mb(goi_mr.stat().st_size),
             "SO_MOD": str(len(mods)), "MODS": "\n".join(map(muc, sorted(mods, key=lambda f: f["path"].lower()))), "HINH": "\n".join(map(muc, hinh)), "SHADER": "\n".join(map(muc, shader))}.items():
    trang = trang.replace(f"@@{k}@@", v)
if "@@" in trang:
    raise SystemExit("index.html con cho chua dien")
(OUT / "index.html").write_text(trang, encoding="utf-8")
shutil.copyfile(SRC / "favicon.svg", OUT / "favicon.svg")  # trang báo lỗi của Worker còn dùng
for nguon, dich in (("banner.png", "banner.png"), ("logo-128.png", "logo.png")):  # chữ tiêu đề và logo của thương hiệu
    shutil.copyfile(ROOT / "thuong-hieu" / nguon, OUT / dich)
shutil.copyfile(SRC / "huong-dan.html", OUT / "huong-dan.html")  # sinh bởi cai-dat/tao_huong_dan.py; sách trong game trỏ tới /huong-dan
print(f"goi {ma}: {len(files)} tep, {sum(f['size'] for f in files) / 1e6:.0f} MB")
