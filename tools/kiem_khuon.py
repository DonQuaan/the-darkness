"""Kho khuôn (khuon/khuon.zip) có đúng là làm từ bộ mod và datapack đang có không. Mod có thể đổi luật nâng cấp mà tên khuôn trong kho
không đổi theo, nên chỉ nhìn tệp zip thì không biết kho đã cũ.
  python -I -X utf8 tools/kiem_khuon.py          so với khuon/dau.json; mã 0 khớp, 2 lệch hoặc thiếu
  python -I -X utf8 tools/kiem_khuon.py --ghi    vừa làm lại kho và đã soát 0 lệch, 0 thiếu (khuon/HUONG-DAN.txt): ghi dấu mới
"""
import hashlib, json, pathlib, sys, zipfile

GOC = pathlib.Path(__file__).resolve().parent.parent
ZIP, DAU = GOC / "khuon/khuon.zip", GOC / "khuon/dau.json"


def bam(p):
    with open(p, "rb") as f:
        return hashlib.file_digest(f, "sha1").hexdigest()


def dau():
    if not ZIP.is_file() and not DAU.is_file():
        sys.exit(print("không dùng kho khuôn"))  # kho dựng lại từ mã công khai: không bắt buộc có
    if not ZIP.is_file():
        sys.exit(print("thiếu khuon/khuon.zip: xem khuon/HUONG-DAN.txt") or 2)
    mod = sorted((GOC / "server-mods").glob("*.jar"))
    if len(mod) < 100:
        sys.exit(print(f"server-mods/ chỉ có {len(mod)} jar, không so được") or 2)
    with zipfile.ZipFile(ZIP) as z:
        ten = z.namelist()
    nguon = [f"{p.name} {bam(p)}" for p in mod] + [f"{p.relative_to(GOC).as_posix()} {bam(p)}" for p in sorted((GOC / "datapacks").rglob("*.nbt"))]
    return {"zip": bam(ZIP), "khuon": len(ten), "ban": sorted({t.split("-")[0] for t in ten}), "nguon": hashlib.sha1("\n".join(nguon).encode()).hexdigest()}


nay = dau()
if "--ghi" in sys.argv:
    DAU.write_text(json.dumps(nay, indent=1) + "\n", encoding="utf8", newline="\n")
    print("đã ghi", nay)
else:
    cu = json.loads(DAU.read_text(encoding="utf8"))
    lech = [k for k in nay if nay[k] != cu.get(k)]
    if lech:
        chu = {"nguon": "bộ mod hoặc khuôn trong datapack đã đổi", "zip": "tệp zip không phải bản đã soát", "ban": "data version khác", "khuon": "số khuôn khác"}
        print("kho khuôn không khớp:", "; ".join(chu[k] for k in lech) + ". Làm lại theo khuon/HUONG-DAN.txt")
        sys.exit(2)
    print(f"kho khuôn khớp bộ mod đang có, {nay['khuon']} khuôn")
