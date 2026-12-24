#!/usr/bin/env python3
"""Máy mẫu + bài thử: kho lọc 5x5 + huỷ tràn + công tắc + đồng hồ bơm đồ lẫn lộn + dân làng + biển.
    python tools/litematic/vi_du.py h1         # dán lên máy thử, so khối, chạy, chấm đúng/sai
    python tools/litematic/thu.py tinh tools/litematic/vi_du.py lop   # chỉ xem bản vẽ"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import modun
from build import Build, trade

LOC = ["cobblestone", "iron_ingot", "redstone", "bone_meal", ("ender_pearl", 16)]
# 9 ô dropper: 5 loại đúng cột + 3 thứ phải bị huỷ (que thường không được lẫn vào que lót đã đổi tên)
BOM = [("cobblestone", 64), ("iron_ingot", 64), ("redstone", 64), ("bone_meal", 64), ("ender_pearl", 16),
       ("dirt", 64), ("stick", 32), ("gravel", 16)]
CAN_GAT = (-4, 1, 0)
NGUON = (-1, 0, 0)  # đặt CẠNH hopper vào: đặt phía trên thì hopper tự hút, công tắc vô dụng


def may():
    b = Build("vi-du", author="the-darkness")
    b.put(modun.kho_loc(LOC, tang=5), (0, 0, 0))
    b.dropper(NGUON, "east", [(i, ten, so) for i, (ten, so) in enumerate(BOM)])
    b.put(modun.dong_ho(1, 1), (-3, 0, 0))   # khối ra (-2,0,0) sát dropper nguồn
    b.put(modun.cong_tac(), (-4, 0, 0))      # đèn nằm sau comparator của đồng hồ
    b.fill((-6, -1, 3), (-4, -1, 5), "smooth_stone", mode="keep")
    b.villager((-5, 0, 4), "librarian", level=2, noai=True, name="Thủ thư",
               offers=[trade(("emerald", 24), ("enchanted_book", 1, {"minecraft:stored_enchantments": {"minecraft:mending": 1}}), ("book", 1), toi_da=8),
                       trade(("paper", 24), ("emerald", 1), toi_da=16, xp=2)])
    b.sign((-6, 0, 3), ["MÁY MẪU", "Gạt: chạy", "Đồ vào dropper", "Kho ở phía nam"], rot=8)
    return b


def thu(ten_may):
    import thu as T
    hong = []

    def cham(dk, ghi):
        print(("ĐẠT  " if dk else "HỎNG ") + ghi)
        if not dk:
            hong.append(ghi)

    b = may()
    cb = b.check()
    print("kiểm tĩnh:", cb)
    m = T.May(ten_may).san_sang("trong")
    ban = m.dat(b)
    khac = ban.so_khoi()
    cham(not khac, f"so khối: {len(b.o)} ô, {len(khac)} khác biệt {khac[:8]}")
    x, y, z = ban.w((-5, 0, 4))
    tra = m.r(f"data get entity @e[type=villager,limit=1,sort=nearest,x={x},y={y},z={z}] Offers",
              f"data get entity @e[type=villager,limit=1,sort=nearest,x={x},y={y},z={z}] VillagerData")
    cham("mending" in tra[0] and "librarian" in tra[1], "dân làng giữ nghề + Offers: " + tra[1][-80:])
    sx, sy, sz = ban.w((-6, 0, 3))
    tra = m.r(f"data get block {sx} {sy} {sz} front_text.messages")
    cham("MÁY MẪU" in tra, "biển: " + tra.split("data:")[-1].strip())

    a = ban.dem()
    ban.sprint(400)
    d = ban.dem()
    cham(a.o[NGUON] == d.o[NGUON], f"công tắc TẮT: 400 tick dropper nguồn không đổi ({sum(d.o[NGUON].values())} món)")

    moi = ban.gat(CAN_GAT)
    cham(moi is True and ban.khoi((-4, 0, 0))[1]["lit"] == "true", "gạt BẬT: cần powered, đèn sáng")
    ban.sprint(100)
    ban.gat(CAN_GAT)
    a = ban.dem()
    ban.sprint(400)
    d = ban.dem()
    cham(a.o[NGUON] == d.o[NGUON] and sum(d.o[NGUON].values()) > 0, f"gạt TẮT giữa chừng: dropper nguồn đứng ở {sum(d.o[NGUON].values())} món")
    ban.bat(CAN_GAT, True)
    ban.sprint(6000)
    d = ban.dem()
    cham(sum(d.o.get(NGUON, {}).values()) == 0, f"bơm hết dropper nguồn: còn {dict(d.o.get(NGUON, {}))}")
    for i, muc in enumerate(LOC):
        ten, so = muc if isinstance(muc, str) else muc[0], dict(BOM)[muc if isinstance(muc, str) else muc[0]]
        u = 1 + 2 * i
        ruong = sum((d.o.get((u + k, yy, 2), {}) .get(ten, 0)) for k in (0, 1) for yy in range(-3, -8, -1))
        la = {t for k in (0, 1) for yy in range(-3, -8, -1) for t in d.o.get((u + k, yy, 2), {})} - {ten}
        cot = sum(d.o.get((u, yy, 1), {}).get(ten, 0) for yy in range(-2, -8, -1)) + d.o.get((u, -2, 0), {}).get(ten, 0)
        cham(ruong + cot == so and not la, f"cột {i + 1} {ten}: rương {ruong} + hopper cột {cot} / {so}, đồ lạ {la or 'không'}")
    thua = sum(v for t, v in d.kho.items() if t in ("dirt", "gravel")) + d.roi.get("dirt", 0)
    cham(thua == 0 and not d.roi, f"đồ thừa bị huỷ: còn dirt/gravel {thua}, đồ rơi {dict(d.roi)}")
    cham(d.kho.get("stick", 0) == 20, f"chỉ còn đúng 20 que lót (que thường bị huỷ): {d.kho.get('stick', 0)}")
    loc = [d.o.get((1 + 2 * i, -1, 0), {}) for i in range(5)]
    cham(all(sum(c.values()) in (45, 14) for c in loc), f"hopper lọc giữ nguyên mẫu: {[dict(c) for c in loc]}")
    ban.bat(CAN_GAT, False)
    print("KẾT QUẢ:", "ĐẠT HẾT" if not hong else f"{len(hong)} mục hỏng")
    return ban, hong


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    sys.exit(1 if thu(sys.argv[1] if len(sys.argv) > 1 else "h1")[1] else 0)
