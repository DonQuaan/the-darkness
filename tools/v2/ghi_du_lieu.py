"""Ghi nhiều tệp dữ liệu một lượt từ MỘT tệp JSON, khỏi phải mở và sửa từng tệp.
  python -I -X utf8 tools/v2/ghi_du_lieu.py <mã gói> <tệp.json>
Tệp vào: {"boss": [{"ma": "...", ...}], "quai": [...], "vukhi": [...]}. Mục đã có tệp thì chỉ cần nêu trường muốn ĐỔI (trường khác giữ nguyên; danh sách và
đối tượng con thì thay trọn; giá trị null là xoá trường); mục mới thì nêu đủ trường. Dấu "nhap" tự xoá, muốn giữ nháp thì ghi "nhap": true.
Chỉ ghi được tệp thuộc tep_ghi của gói. Ghi xong tự chạy kiem_noi_dung.py --goi và trả mã thoát của nó.
"""
import json, pathlib, subprocess, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
if len(sys.argv) != 3:
    sys.exit(__doc__)
g = next((x for x in json.loads((GOC / "tai-lieu/v2.0/nuoc-rut/goi-viec.json").read_text("utf-8")) if x["ma"] == sys.argv[1]), None)
if g is None:
    sys.exit("khong co goi " + sys.argv[1])
vao = json.loads(pathlib.Path(sys.argv[2]).read_text("utf-8-sig"))
ghi = []
for loai, ds in vao.items():
    for o in ds:
        d = f"mod/res/dq2/{loai}/{o['ma']}.json"
        if not any(d == t or t.endswith(("/", "_", "-")) and d.startswith(t) for t in g["tep_ghi"]):
            sys.exit(f"{d} không thuộc tep_ghi của gói {g['ma']}; chưa ghi gì")
        f = GOC / d
        cu = json.loads(f.read_text("utf-8")) if f.exists() else {}
        cu.pop("nhap", None)
        cu.update(o)
        ghi.append((f, {k: v for k, v in cu.items() if v is not None}))


def dep(o):
    """Thụt 1 dấu cách; đối tượng hoặc danh sách con ngắn thì để một dòng cho dễ đọc."""
    def di(x, cap):
        s = json.dumps(x, ensure_ascii=False)
        if not isinstance(x, (dict, list)) or not x or cap and len(s) + cap <= 170:
            return s
        t, dg = " " * (cap + 1), " " * cap
        if isinstance(x, dict):
            return "{\n" + ",\n".join(f"{t}{json.dumps(k, ensure_ascii=False)}: {di(v, cap + 1)}" for k, v in x.items()) + f"\n{dg}}}"
        return "[\n" + ",\n".join(t + di(v, cap + 1) for v in x) + f"\n{dg}]"
    return di(o, 0) + "\n"


for f, o in ghi:
    f.parent.mkdir(parents=True, exist_ok=True)
    tam = f.with_suffix(".tam")
    tam.write_text(dep(o), "utf-8", newline="\n")
    tam.replace(f)
print("đã ghi", len(ghi), "tệp")
sys.exit(subprocess.run([sys.executable, "-I", "-X", "utf8", str(GOC / "tools/v2/kiem_noi_dung.py"), "--goi", g["ma"]]).returncode)
