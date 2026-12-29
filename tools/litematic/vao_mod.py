#!/usr/bin/env python3
"""Đưa máy trong ra/ vào mod dqmay: chép <ten>.nbt và sinh <ten>.json đúng khoá mà mod/src/dqmay/Mau.java đọc.
    python tools/litematic/vao_mod.py [ten ...]        # không ghi tên = mọi máy đang có trong ra/
Sau đó dựng lại mod: bash mod/build.sh may. Thử trên máy thử: thu_vao_mod.py.
Khoá nào có sẵn trong ra/<ten>.json (tenHien, bien, cot, hop2, lenhSauDan...) thì dùng luôn, thiếu mới lấy ở bảng dưới."""
import json
import re
import shutil
import sys
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
from build import _do_duoc, doc, doc_nbt, ngan

RA, DICH = DAY / "ra", DAY.parent.parent / "mod" / "res" / "data" / "dqmay" / "may"
GAT = "Gạt cần để chạy"
# bien: bật tắt hoặc đứng đâu, cầm gì, lấy đồ ở đâu. cachDung để trống thì lấy trong ra/<ten>.json
BANG = {
    "da": {"tenHien": "Máy đá cuội", "bien": [GAT, "Tay không", "Rương trước mặt"], "cachDung": [
        "Đứng ở lối đi trước rương, gạt cần: máy chạy", "Đứng gần máy thì máy mới chạy. Lấy đá cuội ở 28 rương đôi trước mặt",
        "Gạt cần lại là tắt. Rương đầy thì đá thừa tự cháy"]},
    "cat": {"tenHien": "Máy cát", "bien": [GAT, "Bấm nút đổi cát", "Rương trước mặt"], "cachDung": [
        "Gạt cần ở trụ bên phải: máy chạy", "Bấm nút trên trụ bên trái mỗi dãy để đổi Cát, Cát đỏ, Sỏi", "Lấy đồ ở rương của dãy đó",
        "Gạt cần lại là tắt. Dãy đầy thì phần thừa tự mất"]},
    "blaze": {"tenHien": "Máy quỷ lửa", "chayXa": True, "bien": [GAT, "Cầm kiếm chém", "Đồ: xuống thang"], "cachDung": [
        "Vào cửa gỗ, gạt cần cạnh cửa: đèn trong buồng tắt, máy chạy", "Đứng ô vàng, chém vào khe. Kiếm có Looting III và Lưỡi Quét thì ra nhiều nhất",
        "Lấy que lửa: xuống thang ở góc phòng, có 25 rương đôi", "Nghỉ thì gạt cần tắt rồi chém nốt con còn lại. Đừng đặt đuốc gần buồng quỷ"]},
    "may-quai": {"tenHien": "Máy quái", "canQuai": True, "bien": [GAT, "Đứng yên ở đây", "Đồ: nhảy giếng"], "cachDung": [
        "Lên chỗ đứng bằng cột bong bóng hoặc cột dịch chuyển, gạt cần cạnh biển TREO MÁY Ở ĐÂY", "Đứng yên là đồ tự vào kho",
        "Lấy đồ: nhảy xuống giếng cạnh thang (đáy có nước), bốn kho xoè bốn phía",
        "Gạt cần lại là tắt: sàn ngập nước, quái không ra nữa"],
        "yeuCauCho": "Giữa đại dương sâu, trong 128 khối quanh chỗ đứng không có đất liền, góc máy ở y=63 (ngay trên mặt biển), cách Căn cứ từ 200 khối. "
                     "Hộp 42 x 138 x 46. Một người đứng là đủ."},
    "slime": {"tenHien": "Máy slime", "bien": [GAT, "Đứng yên ở đây", "Đồ: xuống hố"]},
    "sach": {"tenHien": "Nhà sách phép", "bien": ["Đứng sát quầy", "Cầm ngọc + sách", "Bấm vào dân"], "cachDung": [
        "Bấm nút đá cạnh cửa sắt phía tây để vào", "Quầy đầu bên trái: 24 giấy hoặc 4 sách đổi 1 ngọc. Quầy đầu bên phải: Tu sửa (Mending)",
        "Đứng sát quầy, bấm chuột phải vào thủ thư. Mỗi cuốn tốn ngọc và 1 sách thường", "Dãy trái: giáp, công cụ, cung nỏ, đồ Xerca, cuối dãy là đồ hiếm. Dãy phải: vũ khí, gậy phép, cuối dãy là vũ khí hiếm",
        "Biển trên quầy ghi tên, cấp, giá. Bán đủ mọi phép, trừ phép boss"],
        "yeuCauCho": "Thế giới thường, chỗ trống 86 x 8 x 17, cửa quay về tây. Đặt góc máy thấp hơn mặt đất 1 khối để sàn ngang mặt đất. Nên đặt gần Căn cứ."},
    "ngoc": {"tenHien": "Máy ngọc lục bảo", "bien": [GAT, "Bí đổi ra ngọc", "Rương sau lưng"], "cachDung": [
        "Bấm nút vào cửa sắt, gạt cần cạnh tường tây: máy chạy", "Đứng trước quầy, mở rương sau lưng lấy bí",
        "Bấm chuột phải vào nông dân: 1 bí đổi 1 ngọc, đổi mãi không hết lượt", "Gạt cần lại là tắt"]},
    "go": {"tenHien": "Máy gỗ", "bien": [GAT, "Cầm rìu + mầm", "Đồ: xuống thang"]},
    "bot-xuong": {"tenHien": "Máy bột xương", "bien": [GAT, "Đứng bệ kính", "Đồ: rương dưới"]},
}
CHIEU = {"nether": "minecraft:the_nether", "the_nether": "minecraft:the_nether", "end": "minecraft:the_end", "the_end": "minecraft:the_end"}
# cạnh những khối này không đặt cột: che mất lối bấm, hoặc cột làm nhiễu mạch
TRANH = ("chest", "lever", "button", "ladder", "door", "water", "lava", "observer", "redstone_wire", "repeater", "comparator", "piston", "torch",
         "dispenser", "dropper", "hopper", "sign", "bubble_column", "barrel", "command_block", "tripwire")
XUYEN = ("sign", "tripwire", "tripwire_hook", "redstone_wire", "torch", "button", "lever", "carpet")
BON = ((1, 0), (-1, 0), (0, 1), (0, -1))


def cau_choi(chu):
    """Bỏ câu dặn dán tay, đánh số từng bước để trang quản trị xuống dòng."""
    if isinstance(chu, str):
        chu = [d for d in re.split(r"\s*\d\) ", chu) if d.strip()] or [chu]
    ra = []
    for d in chu:
        cau = [c for c in re.split(r"(?<=[.!?]) ", d.strip()) if "/place" not in c and "/kill" not in c and not re.match(r"(Dán|\(lượt)", c)]
        if cau:
            ra.append(re.sub(r"dán ra là đang BẬT, gạt lại để tắt", "gạt là chạy, gạt lại là tắt", " ".join(cau)))
    return " ".join(f"{i}) {d.rstrip('.')}." for i, d in enumerate(ra, 1))


def dat_duoc(b, p, khi, trong=False):
    """Người đi được qua ô p: hai ô không cản (biển, dây... đi xuyên được), dưới có sàn. trong=True: phải trống hẳn."""
    for q in ((p[0], p[1], p[2]), (p[0], p[1] + 1, p[2])):
        if q not in khi or q in b.o and (trong or not ngan(b.o[q][0]).endswith(XUYEN)):
            return False
    san = b.o.get((p[0], p[1] - 1, p[2]))
    return bool(san) and (_do_duoc(*san) or ngan(san[0]).endswith("slab"))


def di_toi(b, dau, khi, bo=None):
    """Các ô cùng tầng đi bộ tới được từ `dau`, coi như ô `bo` đã bị chặn."""
    qua, cho = {dau}, [dau]
    while cho:
        x, y, z = cho.pop()
        for dx, dz in BON:
            q = (x + dx, y, z + dz)
            if q not in qua and q != bo and abs(q[0] - dau[0]) + abs(q[2] - dau[2]) < 24 and dat_duoc(b, q, khi):
                qua.add(q)
                cho.append(q)
    return qua


def tim_cot(b, cho, khi):
    """Ô đặt cột dịch chuyển: gần chỗ đứng, tựa tường, không chắn lối đi, không sát mạch hay thứ phải bấm."""
    toi = di_toi(b, cho, khi)
    ung = []
    for p in toi:
        xa = max(abs(p[0] - cho[0]), abs(p[2] - cho[2]))
        if not 2 <= xa <= 12 or not dat_duoc(b, p, khi, True) or ngan(b.o[(p[0], p[1] - 1, p[2])][0]).endswith(("slab", "leaves")):
            continue
        ke = [ngan(b.o[q][0]) for dx, dz in BON for dy in (0, 1) if (q := (p[0] + dx, p[1] + dy, p[2] + dz)) in b.o]
        if any(k.endswith(TRANH) for k in ke) or any(max(abs(e["pos"][i] - .5 - p[i]) for i in (0, 2)) < 2 for e in b.ent):
            continue
        kinh = ngan(b.o[(p[0], p[1] - 1, p[2])][0]).endswith("glass")  # sàn kính thường để nhìn xuống: hết chỗ mới đặt
        ung.append((xa + 2 * (8 - len(ke)) / 2 + 50 * kinh, p))
    for _, p in sorted(ung):
        if di_toi(b, cho, khi, p) == toi - {p}:
            return p
    return None


def dua(ten):
    tt = json.loads((RA / f"{ten}.json").read_text(encoding="utf-8"))
    bang = BANG.get(ten, {})
    lay = lambda k, mac=None: tt.get(k) if tt.get(k) is not None else bang.get(k, mac)
    b, tho = doc(RA / f"{ten}.nbt"), doc_nbt(RA / f"{ten}.nbt")
    khi = {tuple(int(v) for v in k["pos"]) for k in tho["blocks"]}  # ô bản vẽ có ghi; ô khác giữ đất cũ
    canh = []
    gat, cho = tt.get("canGat", tt.get("congTac")), tuple(tt.get("cho") or tt["choDung"])
    if gat:
        khoi, pr = b.o.get(tuple(gat), ("?", {}))
        if not khoi.endswith("lever"):
            raise SystemExit(f"{ten}: canGat {gat} là '{khoi}', không phải cần gạt")
        if pr.get("powered") == "true":
            canh.append("bản vẽ để cần gạt BẬT; mod sẽ tự gạt tắt sau khi đặt, nên sửa bản vẽ")
    if not all((cho[0], cho[1] + k, cho[2]) not in b.o for k in (0, 1)):
        canh.append(f"chỗ đứng {cho} không trống")
    cot = lay("cot") or tim_cot(b, cho, khi)
    if not cot:
        canh.append("không tìm được chỗ đặt cột dịch chuyển, ghi khoá \"cot\" vào ra/ hoặc BANG")
    bien = lay("bien")
    if not bien or len(bien) != 3 or any(len(d) > 15 for d in bien):
        raise SystemExit(f"{ten}: bien phải đủ 3 dòng, mỗi dòng tối đa 15 ký tự: {bien}")
    chieu = str(tt["chieu"]).split()[0].removeprefix("minecraft:")
    ra = {"ten": ten, "tenHien": lay("tenHien", tt["ten"]), "chieu": CHIEU.get(chieu, "minecraft:overworld"), "kichThuoc": [int(v) for v in tho["size"]],
          "canGat": gat, "cho": list(cho), "choDung": list(cho), "cot": list(cot) if cot else None, "bien": bien}
    ra |= {k: lay(k) for k in ("hop2", "lenhSauDan", "slimeChunk", "yGoc", "chiSinh", "canQuai", "chayXa", "xuong") if lay(k) is not None}
    ra |= {"msptThem": lay("msptThem", 0), "yeuCauCho": bang.get("yeuCauCho") or re.sub(r"\s*(Dán|/place)[^.]*\.?", "", tt["yeuCauCho"]),
           "cachDung": cau_choi(bang.get("cachDung") or tt["cachDung"]), "nangSuat": lay("nangSuat", ""),
           "kho": tt.get("kho") if isinstance(tt.get("kho"), str) else ""}
    DICH.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(RA / f"{ten}.nbt", DICH / f"{ten}.nbt")
    (DICH / f"{ten}.json").write_text(json.dumps(ra, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")
    print(f"{ten}: {ra['tenHien']}, hộp {ra['kichThuoc']}, cần gạt {gat}, đứng {cho}, cột {cot}, thực thể {len(b.ent)}", *canh, sep="\n   CHÚ Ý: ")


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    for ten in sys.argv[1:] or sorted(p.stem for p in RA.glob("*.nbt")):
        dua(ten)
