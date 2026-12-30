"""Sinh sáu sân đấu ra khuôn .nbt và bảng toạ độ.
  python -I -X utf8 tools/v2/san/sinh_san.py          ghi mod/res/data/thapdem/structure/san/<mã>/<0-8>.nbt và mod/res/dq2/bang/san.json
  python -I -X utf8 tools/v2/san/sinh_san.py --kiem   đọc lại tệp đã ghi, kiểm và vẽ ảnh vào .ai-tmp/goi/san-dau/"""
import json
import sys
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from khung import GOC  # noqa: E402
from mau_san import SAU_SAN  # noqa: E402

KHUON = GOC / "mod/res/data/thapdem/structure/san"
BANG = GOC / "mod/res/dq2/bang/san.json"
TAM = GOC / ".ai-tmp/goi/san-dau"


def sinh(khuon, bang):
    muc = {}
    for ham in SAU_SAN:
        s = ham()
        s.ghi(khuon)
        muc[s.ma] = s.moc()
    dong = ",\n".join(f'  "{ma}": {{\n' + ",\n".join(f'   "{k}": {json.dumps(v, ensure_ascii=False)}' for k, v in m.items()) + "\n  }"
                      for ma, m in muc.items())
    bang.parent.mkdir(parents=True, exist_ok=True)
    bang.write_bytes(('{\n "ma": "san",\n "muc": {\n' + dong + "\n }\n}\n").encode("utf-8"))
    return muc


def kiem():
    from kiem import doc_bang, kiem_san
    TAM.mkdir(parents=True, exist_ok=True)
    muc, dat = doc_bang()["muc"], 0
    lai = TAM / "lai"
    sinh(lai, lai / "san.json")
    for ma, m in muc.items():
        loi, so, ten, sang = kiem_san(KHUON / ma, m)
        if any((KHUON / ma / f"{i}.nbt").read_bytes() != (lai / ma / f"{i}.nbt").read_bytes() for i in range(9)):
            loi.append("dựng lại ra tệp khác byte")
        try:
            from ve import mat_bang, ve
            ve(ten, sang, TAM / f"{ma}.png")
            mat_bang(ten, TAM / f"{ma}-tren.png")
        except ImportError:
            print("  (không có Pillow nên bỏ qua ảnh)")
        print(f"{ma}: {'DAT' if not loi else 'TRUOT'}; " + ", ".join(f"{k} {v}" for k, v in so.items()))
        for d in loi:
            print("   -", d)
        dat += not loi
    if BANG.read_bytes() != (lai / "san.json").read_bytes():
        print("bang/san.json khác bản dựng lại")
        dat = 0
    if set(muc) != {p.name for p in KHUON.iterdir()} or len(muc) != 6:
        print("số sân trong bảng và trong thư mục khuôn không khớp")
        dat = 0
    print(f"SAN: DAT {dat}" if dat == 6 else f"SAN: TRUOT, chi dat {dat}/6")
    return 0 if dat == 6 else 1


if __name__ == "__main__":
    if "--kiem" in sys.argv[1:]:
        sys.exit(kiem())
    for ma in sinh(KHUON, BANG):
        co = sum((KHUON / ma / f"{i}.nbt").stat().st_size for i in range(9))
        print(f"{ma}: 9 mảnh, {co} byte")
