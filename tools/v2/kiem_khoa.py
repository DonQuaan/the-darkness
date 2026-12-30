"""Soát khoá công tắc của 2.0 trước khi đóng jar: đúng mẫu của CongTac.khai, không dài quá 40 ký tự (trang quản trị), lớp trong dangky có tệp mã.
Khoá lấy từ đúng những nơi Khoi2 khai: dangky, coche có lớp riêng, vai và danh sách KHOA trong mã.

python -I -X utf8 tools/v2/kiem_khoa.py     dòng cuối 'KHOA: DAT <số khoá>' và mã thoát 0 là đạt
"""
import json, pathlib, re, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
RES = GOC / "mod/res/dq2"
MAU = re.compile(r"[a-z0-9_]+(\.[a-z0-9_]+)*")
loi, khoa = [], {}


def them(k, nguon):
    if not isinstance(k, str):
        loi.append(f"{nguon}: khoá không phải chữ: {k!r}")
        return
    khoa.setdefault(k, nguon)
    if not MAU.fullmatch(k):
        loi.append(f"{nguon}: khoá sai dạng: {k}")
    if len(k) > 40:
        loi.append(f"{nguon}: khoá dài {len(k)} ký tự, quá 40: {k}")


for f in sorted((RES / "dangky").glob("*.json")):
    try:
        o = json.loads(f.read_text("utf-8"))
    except Exception as e:  # tệp hỏng thì server chỉ bỏ hệ ấy, nhưng vẫn là lỗi phải sửa
        loi.append(f"dangky/{f.name}: không đọc được: {e}")
        continue
    for k in o.get("khoa", []):
        them(k, f"dangky/{f.name}")
    for lop in o.get("lop", []):
        if not isinstance(lop, str):
            loi.append(f"dangky/{f.name}: lop không phải chữ: {lop!r}")
            continue
        duong = lop.split("$")[0].replace(".", "/") + ".java"
        if not any((GOC / goc / duong).is_file() for goc in ("mod/src", "mod/rieng/src")):
            loi.append(f"dangky/{f.name}: không thấy tệp mã của lớp {lop}")
# cơ chế chỉ có khoá riêng khi có lớp và hết nháp (Khoi2.khoaCoChe); tệp "trong_he" bật tắt theo khoá của hệ chứa nó
for f in sorted((RES / "coche").glob("*.json")):
    try:
        o = json.loads(f.read_text("utf-8"))
    except Exception as e:
        loi.append(f"coche/{f.name}: không đọc được: {e}")
        continue
    if "lop" in o and o.get("nhap") is not True:
        them("cc." + f.stem, f"coche/{f.name}")
for f in sorted((RES / "vai").glob("*.json")):
    them("vai." + f.stem, f"vai/{f.name}")
# khoá cha và khoá không gắn với tệp dữ liệu nằm trong mã
khoi2 = GOC / "mod/src/dq2nen/Khoi2.java"
m = re.search(r"List<String> KHOA = List\.of\((.*?)\);", khoi2.read_text("utf-8") if khoi2.is_file() else "", re.S)
trong_ma = re.findall(r'"([^"]*)"', m[1]) if m else []
if not trong_ma:
    loi.append("Khoi2.java: không thấy danh sách KHOA")
for k in trong_ma:
    them(k, "Khoi2.java")

for x in loi:
    print("LOI", x)
print(f"KHOA: {'DAT' if not loi else 'HONG'} {len(khoa)} khoa, {len(loi)} loi")
sys.exit(1 if loi else 0)
