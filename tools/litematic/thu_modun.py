#!/usr/bin/env python3
"""Thử từng mô-đun của modun.py trên máy thử: python tools/litematic/thu_modun.py h1
Chạy lại file này sau mỗi lần sửa modun.py."""
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import modun
import thu as T
from build import Build

GOC_NEN9, GOC_NEN4, GOC_HUY, GOC_NUOC = (0, 0, 0), (8, 0, 0), (16, 0, 0), (30, 0, 0)
DH = {(1, 1): 12, (1, 4): 36, (3, 4): 100}  # (tang, tre) -> chu kỳ theo công thức


def cong(a, b):
    return tuple(i + j for i, j in zip(a, b))


def may():
    b = Build("thu-modun", author="the-darkness")
    for goc, so_o, nl, so in ((GOC_NEN9, 9, "iron_nugget", 90), (GOC_NEN4, 4, "quartz", 40)):
        b.put(modun.nen_crafter(so_o), goc, name=f"nen{so_o}")
        b.hopper(cong(goc, (0, 1, 0)), "down")
        b.chest(cong(goc, (0, 2, 0)), "south", items=[(0, nl, so)])
        b.chest(cong(goc, (1, -1, 0)), "south")
    b.put(modun.huy_tran(), GOC_HUY)
    b.hopper(cong(GOC_HUY, (-1, 0, 0)), "east")
    b.chest(cong(GOC_HUY, (-1, 1, 0)), "south", items=[(i, "cobblestone", 64) for i in range(27)])
    # dàn nước: công tắc -> đồng hồ 36 tick -> dây -> 3 dispenser, nước chảy trong máng kính
    b.put(modun.xa_nuoc(3), GOC_NUOC)
    b.put(modun.dong_ho(1, 4), cong(GOC_NUOC, (-3, 1, 0)))
    b.put(modun.cong_tac(), cong(GOC_NUOC, (-4, 1, 0)))
    b.set(cong(GOC_NUOC, (-1, 1, 0)), "redstone_wire[east=side,west=side,north=none,south=none]")
    b.set(cong(GOC_NUOC, (-1, 0, 0)), "smooth_stone")
    b.fill(cong(GOC_NUOC, (-1, -1, 1)), cong(GOC_NUOC, (3, -1, 2)), "glass", mode="keep")
    b.fill(cong(GOC_NUOC, (-1, 0, 2)), cong(GOC_NUOC, (3, 0, 2)), "glass", mode="keep")
    for x in (-1, 3):
        b.set(cong(GOC_NUOC, (x, 0, 1)), "glass")
    # đồng hồ đo chu kỳ: mỗi xung dropper đẩy 1 món sang thùng
    for i, (tang, tre) in enumerate(DH):
        g = (44 + 8 * i, 0, 0)
        b.put(modun.cong_tac(), cong(g, (-1, 0, 0)), name=f"ct{i}")
        b.put(modun.dong_ho(tang, tre), g, name=f"dh{i}")
        b.dropper(cong(g, (2, 0, 0)), "east", [(s, "stick", 64) for s in range(9)])
        b.barrel(cong(g, (3, 0, 0)))
    return b


def thu_cong_cu(m, cham):
    """Phần của thu.py mà hai bài trên chưa đụng: người chơi giả đánh, thả đồ, cột "còn lại", chốt state, chiều Nether."""
    b = Build("cong-cu")
    b.put(modun.kho_loc(["cobblestone", None], tang=1))
    b.fill((8, -1, 0), (12, -1, 4), "netherrack")
    b.fill((8, 0, 0), (12, 2, 4), "glass", mode="hollow")
    b.set((8, 3, 0), "redstone_wire")  # không khai hướng nối: chot_state phải điền
    b.entity("zombie", (10, 0, 2), {"NoAI": True, "PersistenceRequired": True})
    ban = m.dat(b, (0, 130, 0), "nether")
    cham(not ban.so_khoi(), f"Nether: dán và so khối {ban.so_khoi()[:4]}")
    n = ban.chot_state()
    cham("north" in b.o[(8, 3, 0)][1], f"chot_state điền hướng nối cho dây ({n} ô): {b.get((8, 3, 0))}")
    ban.bot("Afk", (9, 0, 2), nhin=(10, 1, 2), tay="netherite_sword", lam=["attack interval 12"], bat_tu=True)
    ban.tha_do((0, 1, 0), "cobblestone", 20)
    ban.tha_do((0, 1, 0), "feather", 7)
    ban.sprint(600)
    d = ban.dem()
    cham(d.thuc_the.get("zombie", 0) == 0, f"người chơi giả cầm kiếm đã hạ zombie; rơi {dict(d.roi)}")
    cot = lambda u: sum(sum(d.o.get(o, {}).values()) for o in ((u, -3, 2), (u + 1, -3, 2), (u, -2, 1), (u, -3, 1)))
    cham(cot(3) >= 7 and d.kho["cobblestone"] == 45 - 4 + 20 and d.kho["feather"] == 7, f"cột còn lại nhận đồ lạ: cột 2 có {cot(3)}, kho {dict(d.kho)}")
    print(ban.chup((10, 0, 2), r=2))
    ban.don()
    cham(not ban.quet(), "don() xoá sạch máy")


def thu_xoay(m, cham):
    """put(rot=...) phải cho ra máy vẫn chạy: kho quay 180, cụm nén quay 90, bộ huỷ quay 270."""
    b = Build("xoay")
    kho = b.put(modun.kho_loc(["cobblestone"], tang=1, huy=False), (0, 0, 0), rot=180)
    nen = b.put(modun.nen_crafter(9), (8, 0, 0), rot=90)
    huy = b.put(modun.huy_tran(), (16, 0, 0), rot=270)
    b.hopper(nen((0, 1, 0)), "down", [(0, "iron_nugget", 18)])
    b.chest(nen((1, -1, 0)), "south")
    b.hopper(huy((-1, 0, 0)), "north", [(0, "dirt", 20)])  # quay 270 độ: cổng phía tây thành phía nam, hopper chĩa bắc
    ban = m.dat(b)
    cham(not ban.so_khoi(), f"xoay: so khối {ban.so_khoi()[:4]}")
    ban.tha_do(kho((0, 1, 0)), "cobblestone", 5)
    ban.sprint(600)
    d = ban.dem()
    ruong = sum(sum(d.o.get(kho((u, -3, 2)), {}).values()) for u in (1, 2))
    cham(ruong + sum(d.o.get(kho((1, -2, 1)), {}).values()) + sum(d.o.get(kho((1, -3, 1)), {}).values()) == 4, f"kho quay 180 lọc đúng (41 mẫu + 5 -> 4 qua): rương {ruong}")
    cham(d.o.get(nen((1, -1, 0)), {}).get("iron_ingot") == 2, "cụm nén quay 90 ra 2 phôi sắt")
    cham(d.kho.get("dirt", 0) == 0 and not d.roi, f"bộ huỷ quay 270 nuốt hết: còn {d.kho.get('dirt', 0)}, rơi {dict(d.roi)}")


def thu(ten_may):
    hong = []

    def cham(dk, ghi):
        print(("ĐẠT  " if dk else "HỎNG ") + ghi)
        if not dk:
            hong.append(ghi)

    b = may()
    cb = [c for c in b.check() if "cố ý" not in c]
    cham(not cb, f"kiểm tĩnh: {cb}")
    m = T.May(ten_may).san_sang("trong")
    ban = m.dat(b)
    khac = ban.so_khoi()
    cham(not khac, f"so khối: {len(b.o)} ô, {len(khac)} khác biệt {khac[:8]}")

    ns = ban.nang_suat(n=7200, khoi_dong=200)
    r = ns["moi_gio"].get("cobblestone", 0)
    cham(-6100 < r < -5900, f"huỷ tràn: {r} cobblestone/giờ (chu kỳ 12 tick = -6000; một hopper đưa được 9000); đồ rơi {ns['roi_moi_gio']}")
    ban.sprint(14000)
    d = ban.dem()
    con = d.kho.get("cobblestone", 0)
    cham(con == 0 and not d.roi, f"huỷ tràn xong: còn {con} cobblestone, đồ rơi {dict(d.roi)}")
    nghi = [ban.khoi(cong(GOC_HUY, p))[1] for p in ((2, 0, 1), (1, 0, 1), (1, 0, 0))]
    cham(all(p["powered"] == "false" for p in nghi), "huỷ tràn rỗng thì đồng hồ đứng (repeater, comparator tắt)")
    ban.nap(cong(GOC_HUY, (0, 0, 0)), [("dirt", 64)] * 9)  # dropper đầy ắp: đồng hồ vẫn phải chạy
    ban.sprint(7200)
    e = ban.dem()
    cham(e.kho.get("dirt", 0) == 0, f"huỷ tràn không kẹt khi dropper đầy: còn {e.kho.get('dirt', 0)} dirt")
    for goc, vao, ra, so in ((GOC_NEN9, "iron_nugget", "iron_ingot", 10), (GOC_NEN4, "quartz", "quartz_block", 10)):
        o = d.o.get(cong(goc, (1, -1, 0)), {})
        cham(o.get(ra) == so and d.kho.get(vao, 0) == 0, f"nén {vao} -> {ra}: thùng ra {dict(o)}, nguyên liệu còn {d.kho.get(vao, 0)}")

    for i in range(3):
        ban.bat((44 + 8 * i - 1, 1, 0))
    a = ban.dem()
    ban.sprint(1200)
    c = ban.dem()
    for i, ((tang, tre), ck) in enumerate(DH.items()):
        o = (44 + 8 * i + 3, 0, 0)
        chuyen = c.o.get(o, {}).get("stick", 0) - a.o.get(o, {}).get("stick", 0)
        do = (c.gt - a.gt) / chuyen if chuyen else 0
        cham(abs(do - ck) <= ck * .1, f"đồng hồ tang={tang} tre={tre}: {do:.1f} tick/xung (công thức {ck})")
    for i in range(3):
        ban.bat((44 + 8 * i - 1, 1, 0), False)
    time.sleep(1)
    a = ban.dem()
    ban.sprint(600)
    c = ban.dem()
    thung = [(44 + 8 * i + 3, 0, 0) for i in range(3)]
    cham(all(a.o.get(o) == c.o.get(o) for o in thung), f"tắt công tắc: đồng hồ đứng ({[dict(c.o.get(o, {})) for o in thung]})")

    can = cong(GOC_NUOC, (-4, 2, 0))
    nuoc = cong(GOC_NUOC, (1, 0, 1))
    ms = ban.mspt_tat_bat(can, giay=10, cho=3)
    cham(ms["tat"]["avg"] > 0 and ms["bat"]["avg"] > 0, f"mspt tắt {ms['tat']} | bật {ms['bat']}")
    thay = []
    m.r("tick freeze")
    try:
        for _ in range(4):
            thay.append(ban.khoi(nuoc)[0].split(":")[1])
            m.viec([["r", "tick step 36"], ["ngu", 2.6]])
    finally:
        m.r("tick unfreeze")
    cham("water" in thay and "air" in thay, f"dàn nước đổ/hút theo nhịp: {thay}")
    ban.bat(can, False)
    thu_cong_cu(m, cham)
    thu_xoay(m, cham)
    print("KẾT QUẢ:", "ĐẠT HẾT" if not hong else f"{len(hong)} mục hỏng")
    return ban, hong


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    sys.exit(1 if thu(sys.argv[1] if len(sys.argv) > 1 else "h1")[1] else 0)
