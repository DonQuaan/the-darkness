#!/usr/bin/env python3
"""Máy ngọc lục bảo: nông trại bí tự động + kho bí + 2 nông dân đặt sẵn mua 1 bí lấy 1 ngọc.
    python tools/litematic/may_ngoc.py            # kiểm tĩnh, ghi ra/ngoc.{litematic,nbt,json}
    python tools/litematic/may_ngoc.py h1         # thêm: dán lên máy thử và chấm ĐẠT/HỎNG (--do: đo 72.000 tick + mspt)
Nguồn ý tưởng: farm bí/dưa observer + piston của cộng đồng (minecraft.wiki/w/Tutorial:Pumpkin_and_melon_farming,
thiết kế "observer nhìn gốc"); bố cục gốc xen kẽ ô quả tham khảo video của JC Playz. Bố cục, mạch tắt và kho là của dự án.
Vì sao giá 1 bí = 1 ngọc: đúng bằng giá dân làng đã chữa zombie trong vanilla (6 bí, giảm sâu nhất còn 1)."""
import json
import sys
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
import modun
from build import Build, Byte, trade

SO_HANG = 4                                  # hàng gốc bí; mỗi hàng 14 gốc
HANG = tuple(4 * i for i in range(SO_HANG))  # z của từng hàng, từng cặp chung một rãnh nước ở giữa
NUOC = tuple(z + 2 for z in HANG[::2])
Y = 10                                       # lớp đất trồng; phễu gom Y-1, gốc Y+1, piston/observer Y+2, dây Y+3
DAI = 16                                     # nửa hàng: ô 1 đặt repeater, ô 2,4..16 ra quả (piston), ô 3,5..15 gốc (observer)
ZK = 2                                       # z của dãy phễu kho (rương mặt nam ở ZK+2)
DA, KINH = "smooth_stone", "glass"


def nong_trai(b, z_kho=ZK):
    """Tầng trồng bí. Sống lưng x=0 (dây tắt máy ở trên, phễu gom ở dưới), hai nửa hàng toả sang đông và tây."""
    z1 = HANG[-1] + 1
    for z in range(-1, z1 + 1):
        nuoc, canh = z in NUOC, any(abs(z - h) == 1 for h in HANG)
        for x in range(-DAI, DAI + 1):
            if x == 0:
                b.set((0, Y, z), DA)
            elif nuoc:
                b.set((x, Y, z), "water[level=0]")
                b.set((x, Y - 1, z), DA, giu=True)
            elif canh:
                b.set((x, Y, z), "farmland[moisture=7]")
                b.set((x, Y + 1, z), "white_carpet")  # chặn quả mọc lệch sang đất bên
            elif z not in HANG:
                b.set((x, Y, z), "sea_lantern" if x % 6 == 3 else DA)  # dải giữa hai cặp hàng: đèn chống quái
    for z in HANG:
        b.set((0, Y + 1, z), DA)
        b.set((0, Y + 2, z), DA)
        for s, ve_giua in ((1, "west"), (-1, "east")):
            b.set((s, Y, z), DA)
            b.set((s, Y + 2, z), DA)
            modun._lap(b, (s, Y + 3, z), ve_giua)  # chỉ cho tín hiệu TẮT đi ra hàng, không cho xung observer dội ngược
            for d in range(2, DAI + 1):
                x = s * d
                noi = {"east": "side", "west": "side"}
                if d % 2:  # gốc: bí ngô đã lớn sẵn, observer nhìn xuống
                    b.set((x, Y, z), "farmland[moisture=7]")
                    b.set((x, Y + 1, z), "pumpkin_stem[age=7]")
                    b.set((x, Y + 2, z), "observer[facing=down,powered=false]")
                else:      # ô quả: bùn (phễu hút xuyên được), piston đập từ trên xuống
                    b.set((x, Y, z), "mud")
                    b.set((x, Y + 2, z), "piston[facing=down,extended=false]")
                modun._day(b, (x, Y + 3, z), **noi)
    for z in range(HANG[-1] + 1):  # dây sống lưng: có điện = mọi piston duỗi = máy TẮT
        b.set((0, Y + 2, z), DA, giu=True)
        noi = {h: "side" for h, co in (("north", z > 0), ("south", z < HANG[-1]), ("east", z in HANG), ("west", z in HANG)) if co}
        modun._day(b, (0, Y + 3, z), **noi)
    # phễu gom: dưới mọi ô của hàng, chảy về x=0 rồi theo sống lưng tới dãy phễu kho
    for z in HANG:
        for d in range(1, DAI + 1):
            b.hopper((d, Y - 1, z), "west")
            b.hopper((-d, Y - 1, z), "east")
    for z in range(HANG[-1] + 1):
        b.hopper((0, Y - 1, z), "down" if z == z_kho else "south" if z < z_kho else "north")


# ---------------------------------------------------------------- cả máy: cửa hàng dưới đất, nông trại trên đầu
KHO_Y = 8                                    # dãy phễu kho; rương đôi nằm y 1..5, mặt quay nam
CAN = (-2, 2, 7)                             # cần gạt tổng (đặt trên đèn)
CHO = (3, 1, 5)                              # chỗ đứng: trước rương cột 1, ngay quầy nông dân
NONG_DAN = ((2, 1, 8), (5, 1, 8))
NAM_CUA = 11                                 # tường nam của cửa hàng, có cửa
RONG, BAC, NAM = DAI + 1, -3, HANG[-1] + 2   # tường nhà kính x=±RONG, z=-2..NAM; cửa hàng lùi thêm tới BAC


def gia_bi():
    """Giao dịch cố định: 1 bí ngô = 1 ngọc, không tăng giá, không bao giờ hết lượt."""
    return trade(("pumpkin", 1), ("emerald", 1), toi_da=1_000_000, xp=0, he_so=0.0)


def cong_tac_thap(b):
    """Cần gạt -> đèn -> tháp đuốc 7 tầng lên tới dây sống lưng. Số đuốc lẻ nên TẮT = đuốc trên sáng = piston duỗi hết."""
    x, _, z = CAN
    b.put(modun.cong_tac(), (x, 1, z))
    b.set((x, 1, z - 1), "redstone_wall_torch[facing=north,lit=true]")
    for y in range(2, Y + 4):
        if y % 2 == 0:
            b.set((x, y, z - 1), DA)
        else:  # y = 3, 7, 11 tắt; 5, 9, 13 sáng (cần đang tắt)
            b.set((x, y, z - 1), f"redstone_torch[lit={'true' if y % 4 == 1 else 'false'}]")
    b.set((-1, Y + 2, z - 1), DA)
    modun._day(b, (-1, Y + 3, z - 1), 15, east="side", west="side")


def may():
    b = Build("ngoc", author="the-darkness", desc="Nông trại bí + 2 nông dân mua bí: 1 bí = 1 ngọc")
    nong_trai(b)
    b.o[(0, Y + 3, CAN[2] - 1)][1]["west"] = "side"      # sống lưng nhận dây từ tháp công tắc
    b.put(modun.kho_loc(["pumpkin"] * 5, tang=5), (0, KHO_Y, ZK))
    b.buoc.clear()                                       # mẫu lọc và lava đã có sẵn trong file
    cong_tac_thap(b)

    for i, p in enumerate(NONG_DAN):
        b.villager(p, "farmer", level=5, noai=True, rot=180, name="Nông dân thu bí", offers=[gia_bi()])
        b.ent[-1]["nbt"]["Invulnerable"] = Byte(1)       # không chết, không bị zombie biến đổi
        x, y, z = p
        for q in ((x - 1, y, z), (x + 1, y, z), (x, y, z + 1)):
            b.fill(q, (q[0], q[1] + 1, q[2]), KINH, mode="keep")
    b.fill((1, 1, 7), (6, 1, 7), "stripped_oak_log[axis=x]", mode="keep")  # quầy cao 1 khối: nhìn và bấm qua được

    # nền (kín cả chân máy vì dán sẽ dọn sạch thể tích), trần cửa hàng kiêm đáy rãnh nước
    for x in range(-RONG, RONG + 1):
        for z in range(BAC, NAM + 1):
            b.set((x, 0, z), "sea_lantern" if x % 6 == 0 and z % 6 == 0 else DA, giu=True)
    b.fill((-RONG, Y - 1, -2), (RONG, Y - 1, NAM), DA, mode="keep")
    # nhà kính quanh nông trại: quái không vào được, gốc bí vẫn đủ sáng
    for x in range(-RONG, RONG + 1):
        for z in range(-2, NAM + 1):
            vien = abs(x) == RONG or z in (-2, NAM)
            if vien:
                b.fill((x, Y, z), (x, Y + 4, z), KINH, mode="keep")
            b.set((x, Y + 5, z), "sea_lantern" if x % 7 == 0 and z % 5 == 1 else KINH)
    for x in (-RONG, RONG):
        for z in (-2, NAM):
            b.fill((x, 1, z), (x, Y - 2, z), "oak_log[axis=y]")
    # cửa hàng: tường kính viền gỗ, cửa sắt + nút bấm (cửa gỗ thì zombie phá được ở độ khó Hard)
    cx, cz = (-5, 14), (BAC, NAM_CUA)
    for x in range(cx[0], cx[1] + 1):
        for z in range(cz[0], cz[1] + 1):
            if x in cx or z in cz:
                goc = x in cx and z in cz
                for y in range(1, Y - 1):
                    if (x, z) == (3, cz[1]) and y < 3:
                        b.set((x, y, z), f"iron_door[facing=north,half={'lower' if y == 1 else 'upper'},hinge=left,open=false,powered=false]")
                    else:
                        b.set((x, y, z), "oak_log[axis=y]" if goc or y == Y - 2 else KINH, giu=True)
    b.o[(4, 2, cz[1])] = ("minecraft:oak_log", {"axis": "y"})  # nút gắn lên kính thì không mở được cửa
    b.set((4, 2, cz[1] + 1), "stone_button[face=wall,facing=south,powered=false]")
    b.set((4, 2, cz[1] - 1), "stone_button[face=wall,facing=north,powered=false]")
    for x, z in ((-4, 0), (-4, 10), (13, 10), (13, 6)):
        b.set((x, 1, z), "lantern[hanging=false]")

    b.sign((2, 1, cz[1] + 1), ["MÁY NGỌC", "Bí tự động", "Cửa: bấm nút", "1 bí = 1 ngọc"], huong="south")
    b.sign((-3, 1, 7), ["CÔNG TẮC", "Gạt cần: BẬT", "Gạt lại: TẮT"], rot=12)
    b.sign((3, 1, 6), ["Đứng ở đây", "Chuột phải", "nông dân", "để bán bí"], huong="north")
    b.sign((5, 1, 6), ["Lấy bí: rương", "sau lưng bạn,", "tầng dưới, tây", "Shift+chuột"], huong="north")
    return b


# ---------------------------------------------------------------- tệp ra và bài thử
RA = DAY / "ra"
THONG_TIN = {
    "ten": "ngoc", "tenHien": "Máy ngọc lục bảo", "chieu": "overworld",
    "kho": "25 rương đôi lọc bí (86.400 bí), đầy thì bí thừa rơi vào lava",
    "yeuCauCho": "Chỗ trống 35 x 16 x 18 trên mặt đất phẳng (dán sẽ dọn sạch thể tích), overworld, biome nào cũng được. "
                 "Máy chỉ chạy khi có người trong tầm mô phỏng (6 chunk) và random_tick_speed mặc định 3.",
    "nangSuat": "khoảng 490 bí = 490 ngọc/giờ (đo 4 lần 72.000 tick: 463, 498, 485, 527)", "msptThem": 0.2,
    "cachDung": "1) Bấm nút vào cửa sắt, gạt cần cạnh tường tây: máy chạy. 2) Đứng trước quầy, mở rương sau lưng (tầng dưới, phía tây), shift+chuột lấy bí. "
                "3) Chuột phải nông dân, chọn giao dịch bí, shift+chuột ô ngọc: 1 bí = 1 ngọc, không hết lượt. 4) Gạt lại cần để tắt.",
}


def xuat(b):
    RA.mkdir(exist_ok=True)
    b.litematic(RA / "ngoc.litematic")
    b.structure(RA / "ngoc.nbt")
    lo, _ = b.bbox()
    tt = {**THONG_TIN, "kichThuoc": list(b.size()),
          "choDung": [a - c for a, c in zip(CHO, lo)], "congTac": [a - c for a, c in zip(CAN, lo)]}
    (RA / "ngoc.json").write_text(json.dumps(tt, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")


def thu(ten_may, do=False):
    import thu as T
    hong = []

    def cham(dk, ghi):
        print(("ĐẠT  " if dk else "HỎNG ") + ghi, flush=True)
        if not dk:
            hong.append(ghi)

    b = may()
    cham(not b.check(), f"kiểm tĩnh {b.stats()}")
    m = T.May(ten_may).san_sang("trong")
    ban = m.dat(b)
    khac = ban.so_khoi()
    cham(not khac, f"so khối: {len(b.o)} ô, {len(khac)} khác biệt {khac[:12]}")

    def bi(d):  # bí trong toàn máy, trừ 205 bí mẫu của bộ lọc
        return d.kho.get("pumpkin", 0) - 5 * 41

    def ruong(d):
        return {(x, y): sum(d.o.get((x, y, ZK + 2), {}).values()) for x in range(1, 11) for y in range(1, 6)
                if d.o.get((x, y, ZK + 2))}

    def dung_cho():
        ban.bo_bot()
        ban.bot("Dung", (CHO[0], CHO[1], CHO[2]), che_do="survival", bat_tu=True)

    dung_cho()
    ban.sprint(6000)
    d = ban.dem()
    cham(bi(d) == 0 and not d.roi, f"công tắc TẮT (mặc định): 6.000 tick ra {bi(d)} bí, rơi {dict(d.roi)}")
    cham(ban.khoi((2, Y + 2, 0))[1].get("extended") == "true", "tắt: piston đang duỗi che ô quả")
    moi = ban.gat(CAN)
    cham(moi is True, f"bot gạt cần BẬT: powered={moi}")
    m.viec([["ngu", 1]])
    cham(ban.khoi((2, Y + 2, 0))[1].get("extended") == "false" and ban.khoi((-16, Y + 2, HANG[-1]))[1].get("extended") == "false",
         "bật: piston hai đầu xa đã rút")

    for v, p in enumerate(NONG_DAN):
        x, y, z = ban.w(p)
        sel = f"@e[type=villager,limit=1,sort=nearest,x={x},y={y},z={z},distance=..2]"
        ban.may.r(f"player Dung look at {x + .5} {y + 1.5} {z + .5}", "player Dung use once")
        m.viec([["ngu", 1]])
        tra = m.r(f"data get entity {sel} Offers", f"data get entity {sel} VillagerData", f"data get entity {sel} Pos")
        cham("pumpkin" in tra[0] and "emerald" in tra[0] and "farmer" in tra[1], f"nông dân {v + 1}: {tra[0].split('data:')[-1].strip()[:220]}")

    for ten, dz in (("ngoài", 1), ("trong", -1)):  # nút đá chỉ giữ 1 giây nên bấm và soi trong cùng một đợt lệnh
        (bx, by, bz), (cx, cy, cz) = ban.w((4, 2, NAM_CUA + dz)), ban.w((3, 1, NAM_CUA))
        px, py, pz = ban.w((4.5, 1, NAM_CUA + 2.0 * dz + .5))
        ra = m.viec([["rr", [f"setblock {bx - 0} {by - 2} {bz + dz} barrier", "player Cua kill",
                             f"player Cua spawn at {px} {py} {pz} facing 0 0 in minecraft:overworld in creative"]], ["ngu", 1.5],
                     ["r", f"player Cua look at {bx + .5} {by + .5} {bz + .5 - .4 * dz}"], ["ngu", .6], ["r", "player Cua use once"], ["ngu", .15],
                     ["r", f"execute if block {cx} {cy} {cz} iron_door[open=true]"], ["ngu", 1.5],
                     ["r", f"execute if block {cx} {cy} {cz} iron_door[open=false]"], ["rr", ["player Cua kill"]]])
        cham("passed" in ra[6] and "passed" in ra[8], f"nút {ten}: cửa sắt mở rồi tự đóng ({ra[6].strip()} / {ra[8].strip()})")

    def nham(dich, tam, loai):
        x, y, z = ban.w((CHO[0] + .5, CHO[1], CHO[2] + .5))
        m.r(f"player Dung look at {' '.join(map(str, ban.w(dich)))}")
        m.viec([["ngu", .3]])
        return m.r(f"script run query(player('Dung'), 'trace', {tam}, '{loai}')")

    ra = nham((2.5, 2.4, 8.5), 3, "entities")
    cham("Villager" in ra or "Nông dân" in ra, f"từ chỗ đứng với tới nông dân (tầm 3): {ra.strip()[:80]}")
    ra = nham((2.5, 1.5, ZK + 3.0), 4.5, "blocks")
    cham("chest" in ra, f"từ chỗ đứng mở được rương bí: {ra.strip()[:80]}")

    lo, hi = ban.lo, ban.hi
    ra = m.r(f"script run c = 0; volume({lo[0]},{lo[1] + 1},{lo[2]},{hi[0]},{hi[1] - 1},{hi[2]}, "
             "if(air(_) && block_light(_) == 0 && solid(pos_offset(_, 'down')), c += 1)); c")
    cham(ra.split("=")[1].strip().startswith("0"), f"không còn ô tối cho quái sinh trong máy: {ra.strip()[:60]}")

    ban.nap((0, Y - 1, HANG[1]), [("dirt", 32)])
    ban.sprint(1200)
    n = 72000 if do else 18000
    a = ban.dem()
    sp = ban.sprint(n)
    d = ban.dem()
    t = d.gt - a.gt
    moi_gio = round((bi(d) - bi(a)) * 72000 / t)
    cham(moi_gio >= 400, f"sản lượng: {moi_gio} bí/giờ vào kho ({bi(d) - bi(a)} bí trong {t} tick); sprint: {sp['log']}")
    cham(sum(d.roi.values()) <= 5, f"đồ rơi còn nằm ngoài: {dict(d.roi)}")
    phieu = sum(sum(c.values()) for (x, y, z), c in d.o.items() if y == Y - 1)
    cham(phieu <= 10, f"bí còn dọc phễu gom (không kẹt): {phieu}")
    print("     rương có bí (x, y): số =", ruong(d))
    cham(d.kho.get("dirt", 0) == 0, f"đất lẫn vào phễu gom đã bị huỷ, còn {d.kho.get('dirt', 0)}")

    ban.gat(CAN)
    ban.sprint(1200)
    a = ban.dem()
    ban.sprint(6000)
    d = ban.dem()
    cham(bi(d) == bi(a), f"gạt TẮT giữa chừng: 6.000 tick ra thêm {bi(d) - bi(a)} bí")
    ban.gat(CAN)

    # chunk bỏ nạp: bỏ người chơi và forceload, đợi, rồi quay lại
    ban.bo_bot()
    D = "execute in minecraft:overworld run "
    m.r(D + "forceload remove all")
    m.viec([["ngu", 40]])
    x, y, z = ban.w(CHO)
    chua = "passed" not in m.r(D + f"execute if loaded {x} {y} {z}")
    m.r(D + f"forceload add {ban.lo[0] - 16} {ban.lo[2] - 16} {ban.hi[0] + 16} {ban.hi[2] + 16}")
    m.viec([["cho_nap", "minecraft:overworld", [[ban.lo[0], 100, ban.lo[2]], [ban.hi[0], 100, ban.hi[2]]]]])
    dung_cho()
    a = ban.dem()
    ban.sprint(18000)
    d = ban.dem()
    v = round((bi(d) - bi(a)) * 72000 / (d.gt - a.gt))
    cham(v >= 350, f"sau khi chunk bỏ nạp (đã bỏ nạp thật: {chua}) rồi nạp lại: {v} bí/giờ (15 phút game)")

    # khởi động lại server. entry.sh tự thoát sau 3 lần dừng liên tiếp nên tắt nó trước rồi bật lại bằng đúng môi trường cũ
    m.r("save-all flush")
    ra = m.sh("P=$(pgrep -f /opt/entry.sh | head -1); mapfile -d '' -t E < /proc/$P/environ; pkill -9 -f /opt/entry.sh; pkill -9 mc-monitor; "
              "rcon-cli --password thu stop; for i in $(seq 1 90); do pgrep java >/dev/null || break; sleep 2; done; "
              "env -i \"${E[@]}\" setsid nohup /opt/entry.sh > /data/ra.log 2>&1 < /dev/null & sv.sh doi")
    print("     khởi động lại:", ra.strip())
    m.r("script load thu", f"execute in minecraft:overworld run forceload add {ban.lo[0] - 16} {ban.lo[2] - 16} {ban.hi[0] + 16} {ban.hi[2] + 16}")
    m.viec([["cho_nap", "minecraft:overworld", [[ban.lo[0], 100, ban.lo[2]], [ban.hi[0], 100, ban.hi[2]]]]])
    ban.bots = []
    dung_cho()
    cham(ban.khoi(CAN)[1].get("powered") == "true" and ban.khoi((2, Y + 2, 0))[0] == "minecraft:piston", "khởi động lại: cần vẫn bật, máy còn nguyên")
    a = ban.dem()
    ban.sprint(18000)
    d = ban.dem()
    v = round((bi(d) - bi(a)) * 72000 / (d.gt - a.gt))
    cham(v >= 350, f"sau khởi động lại: {v} bí/giờ; dân làng còn {d.thuc_the.get('minecraft:villager', d.thuc_the.get('villager', 0))}")

    # kho đầy hẳn: nhồi kín 50 rương, máy phải chạy tiếp và đốt phần thừa, không kẹt phễu
    lenh = []
    for x in range(1, 11):
        for yy in range(1, 6):
            px, py, pz = ban.w((x, yy, ZK + 2))
            lenh += [f"item replace block {px} {py} {pz} container.{s} with pumpkin 64" for s in range(27)]
    for x in range(1, 11, 2):  # cả phễu trong cột lẫn phễu lọc: kho không còn chỗ nào nhận nữa
        for q in [(x, KHO_Y - 2, ZK)] + [(x, yy, ZK + 1) for yy in range(KHO_Y - 2, KHO_Y - 8, -1)] + [(x, KHO_Y - 1, ZK)]:
            px, py, pz = ban.w(q)
            o = range(1) if q[1] == KHO_Y - 1 else range(5)
            lenh += [f"item replace block {px} {py} {pz} container.{s} with pumpkin 64" for s in o]
    for i in range(0, len(lenh), 270):
        m.r(*[D + c for c in lenh[i:i + 270]])
    ban.sprint(6000)
    a = ban.dem()
    ban.sprint(18000)
    d = ban.dem()
    phieu = sum(sum(c.values()) for (x, y, z), c in d.o.items() if y == Y - 1 or (y == KHO_Y and z == ZK))
    du = d.o.get((11, KHO_Y, ZK), {})
    cham(phieu <= 40 and sum(d.roi.values()) <= 5 and bi(d) - bi(a) <= 20 and sum(du.values()) <= 64,
         f"kho đầy hẳn: phễu gom + phễu trên còn {phieu} bí, rơi {dict(d.roi)}, tổng {bi(a)} -> {bi(d)} (phần mới bị đốt), dropper huỷ giữ {dict(du)}")

    if do:
        r = ban.mspt_tat_bat(CAN, giay=30, cho=10)
        print("     mspt tắt/bật:", r)
    print("\nHỎNG:", hong if hong else "không có")
    return ban, b, hong


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    xuat(may())
    if len(sys.argv) > 1:
        ban, b, _ = thu(sys.argv[1], "--do" in sys.argv)
        b2 = may()
        ban.b = b2
        print("chốt hướng dây theo thế giới:", ban.chot_state())  # .litematic soi khớp khối thật
        xuat(b2)
    else:
        print(may().stats())
