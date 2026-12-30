"""Sinh src/congtrinh-mien.json: bảng công trình của Miền Thắp Đêm cho trang bản đồ (tên, việc phải làm, quái, boss), đọc từ mod/res/dq2.

Tách khỏi src/congtrinh.json vì tệp ấy còn đóng vào jar; src/ban-do.ts ghép hai bảng lại. Thêm công trình, quái hay boss thì chạy lại là đủ.
Dùng: python -I -X utf8 tools/tao_ct_mien.py [--kiem]      --kiem: chỉ so, lệch thì thoát 1
"""
import json, pathlib, sys

GOC = pathlib.Path(__file__).resolve().parent.parent
NGUON, RA = GOC / "mod/res/dq2", GOC / "src/congtrinh-mien.json"
VUNG = {"bai_trieu": "Bãi Triều", "bien_sau": "Biển Sâu", "bau_troi": "Bầu Trời", "co_may": "Cỗ Máy", "nether": "Hoả Ngục", "the_end": "Hư Vô", "long_dat": "Lòng Đất",
        "nghia_dia": "Nghĩa Địa", "nui_bang": "Núi Băng", "phe_tich": "Phế Tích", "rung_dam": "Rừng Đầm", "sa_mac": "Sa Mạc", "san_chuong": "Sân Chuông"}
KIEU = {"san_boss": "Sân đấu boss", "o_quai": "Ổ quái", "di_tich": "Di tích câu đố", "hiem": "Chốn hiểm", "lang": "Làng nghỉ", "bia": "Bia chữ"}
VUNG_THAY = {"bau_troi": "the_end", "co_may": "long_dat", "nghia_dia": "phe_tich"}  # như ViecBoss.VUNG_THAY: vùng chưa có boss riêng thì mượn


def doc(muc):
    return [json.loads(f.read_text("utf-8")) for f in sorted((NGUON / muc).glob("*.json"))]


quai = {q["ma"]: q["ten"] for q in doc("quai")}
boss = {}
for b in doc("boss"):
    if not b.get("nhap"):
        boss.setdefault(b["vung"], []).append(b["ten"])
ct = {}
for c in doc("congtrinh"):
    if c.get("nhap"):
        continue
    san, v = c["kieu"] == "san_boss", c["vung"]
    o = {"ten": c["ten"], "cap": c["hang_ruong"], "loot": c["hang_ruong"], "boss": san, "loai": f'{KIEU[c["kieu"]]} · vùng {VUNG[v]}',
         "quai": [quai[q] for q in c["quai"]], "viec": c["viec"], "ghiChu": c["su"]}
    if san:
        o["trum"] = boss.get(v) or boss[VUNG_THAY[v]]
    ct["thapdem:" + c["ma"]] = o
moi = json.dumps(ct, ensure_ascii=False, separators=(",", ":")) + "\n"
if "--kiem" in sys.argv:
    if not RA.exists() or RA.read_text("utf-8") != moi:
        sys.exit("src/congtrinh-mien.json lệch với mod/res/dq2: chạy tools/tao_ct_mien.py")
else:
    RA.write_text(moi, "utf-8", newline="\n")
print(f"{len(ct)} công trình, {sum(o['boss'] for o in ct.values())} sân boss, {len(moi.encode()) // 1024} KB")
