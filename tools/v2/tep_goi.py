"""In các tệp đang có của một gói: python tep_goi.py <mã gói> <đuôi> <tiền tố thư mục>...  Dùng bởi bien_dich_goi.sh, chay_thu_goi.sh."""
import json, pathlib, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
ma, duoi, tien = sys.argv[1], sys.argv[2], tuple(sys.argv[3:])
g = next((x for x in json.loads((GOC / "tai-lieu/v2.0/nuoc-rut/goi-viec.json").read_text("utf-8")) if x["ma"] == ma), None)
if g is None:
    print("khong co goi", ma, file=sys.stderr)
    sys.exit(2)
ra = set()
for t in g["tep_ghi"]:
    f = GOC / t
    if f.is_file():
        ra.add(f)
    elif f.is_dir():
        ra |= {x for x in f.rglob("*") if x.is_file()}
    else:  # tiền tố tên tệp
        ra |= {x for x in f.parent.glob(f.name + "*") if x.is_file()} if f.parent.is_dir() else set()
for x in sorted(ra):
    d = x.relative_to(GOC).as_posix()
    if d.endswith(duoi) and d.startswith(tien):
        print(d)
