#!/usr/bin/env python3
"""Máy quái thế giới thường: 16 tầng tối, cổng nước trapdoor, khe rơi chạy suốt, hố XP, kho lọc 48 rương đôi.
    python tools/litematic/may_quai.py                 # xuất ra/may-quai.{litematic,nbt,json}
    python tools/litematic/thu.py tinh tools/litematic/may_quai.py
Ý tưởng nền (tháp tối + nước đẩy + rơi chết) là thiết kế cộng đồng, xem minecraft.wiki/w/Tutorial:Mob_farm; hình khối ở đây tự dựng.

Chỗ treo nằm TRÊN tháp: mọi sàn cách hơn 32 khối nên con nào kẹt cũng tự biến mất; lỗ rơi là khe dài nên quái rời sàn là rơi luôn
(bản có kênh nước ở mỗi tầng chỉ được 10.000-15.000 món/giờ vì quái mất hàng chục giây trôi kênh).
Toạ độ trong file này: y = 0 là sàn sinh quái thấp nhất, khe rơi ở x = 0..1 chạy dọc theo z.
Vì sao cổng nước là trapdoor sắt ngập nước chứ không phải dispenser: dispenser bật/tắt theo số xung nên có hàng bị lệch nhịp vĩnh viễn
(đã đo khi dán); trapdoor theo đúng mức tín hiệu nên không thể lệch.
"""
import json
import sys
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
import modun
from build import Build

DA = "smooth_stone"
NUA = "smooth_stone_slab[type=bottom]"
KINH = "glass"
DAY4 = "redstone_wire[north=side,south=side,east=side,west=side,power=0]"

TANG = 16          # số sàn, cách nhau 4
DAI = 16           # sàn chạy z = -DAI .. DAI+1
ZS = list(range(-DAI, DAI + 2))
NGAN = {z for z in ZS if (z + DAI) % 3 == 2}   # hàng kính: chừa làn rộng 2 nên nhện (rộng 1,4) không sinh được
LAP = [z for z in ZS if z % 12 == 6 and abs(z) > 3]  # bộ lặp trên hàng dây dài
YC = 94            # tầng đồng hồ, chỗ treo máy
KHO_Y = -34        # tầng dây chuyền kho
SAN = KHO_Y - 5    # sàn đi lại quanh kho
NT, ND = 11, 14    # đồng hồ: chu kỳ 4+32*NT = 356 tick, xả 8*ND = 112 tick, còn lại khô
XP = list(range(11, DAI + 2))                  # đoạn khe có hố XP (7 ô cuối phía nam)
ZC = DAI + 2       # vách cuối phía nam của khe (cửa chém)
KHO = ["bone", "arrow", "gunpowder", "rotten_flesh", "redstone", None]
TEN_KHO = ["Xương", "Mũi tên", "Thuốc súng", "Thịt thối", "Đá đỏ", "Đồ khác"]
CAN_GAT = (-3, YC + 1, 1)
CHO_DUNG = (0, YC + 1, 2)
CAN_XP = (0, -23, ZC + 2)


def lap(b, p, vao):
    b.set(p, f"repeater[facing={vao},delay=1,locked=false,powered=false]", replace=True)
    b.set((p[0], p[1] - 1, p[2]), DA, giu=True)


def day(b, p, do=DA):
    b.set(p, DAY4, giu=True)
    b.set((p[0], p[1] - 1, p[2]), do, giu=True)


def bien(b, p, dong, rot=0, huong=None, **kw):
    b.sign(p, dong, huong=huong, rot=rot, glow=True, mau="white", loai="dark_oak", **kw)


def san(b, k):
    """Một tầng: hai dãy làn quái đổ vào khe giữa; mỗi làn một cổng nước ở đầu ngoài, dây nằm sau cổng."""
    y = 4 * k
    for x in range(-9, 11):
        for z in ZS:
            if x not in (0, 1):
                b.set((x, y - 1, z), DA)
    # (x cổng, cổng quay, x cột dây, chiều ra ngoài)
    for x, quay, vo, ra in ((-8, "west", -9, -1), (9, "east", 10, 1)):
        for z in ZS:
            for i in range(1, 8):
                b.set((x - ra * i, y, z), DA)
                if z in NGAN:
                    b.set((x - ra * i, y + 1, z), KINH)
            b.set((x, y, z), DA)
            b.set((x, y + 1, z), DA if z in NGAN else f"iron_trapdoor[facing={quay},half=bottom,open=false,powered=false,waterlogged=true]")
            b.set((x, y + 2, z), DA)
            b.set((vo, y, z), DA)
            b.set((vo, y + 1, z), DA)
            if z in LAP:
                lap(b, (vo, y + 2, z), "south" if z < 0 else "north")  # tín hiệu đi từ giữa ra hai đầu
            else:
                b.set((vo, y + 2, z), DAY4)
    for z in (-DAI - 1, ZC):
        b.fill((-9, y - 1, z), (10, y + 2, z), DA, mode="keep")


def xoan(b, goc_x, huong):
    """Dây đi xuống từ đồng hồ: vòng 2x3, mỗi 4 khối một bộ lặp. Ô thứ ba của vòng sát cột dây của tầng."""
    vao = "west" if huong > 0 else "east"
    for muc in range(YC, 1, -4):
        for i, (dx, z, y) in enumerate(((0, 0, muc), (2, 0, muc), (2, 1, muc - 1), (1, 1, muc - 2), (0, 1, muc - 3))):
            if muc == 2 and i >= 2:
                break
            day(b, (goc_x + dx * huong, y, z))
        lap(b, (goc_x + huong, muc, 0), vao)


def khe(b):
    """Đáy khe: thành kính, lửa trại hồn kết liễu con sống sót, hai dãy hopper dồn về giữa (4 đường ra)."""
    for y in range(-31, -1):
        for z in range(-DAI - 1, ZC + 1):
            b.set((-1, y, z), KINH, giu=True)
            b.set((2, y, z), KINH, giu=True)
        for x in (0, 1):
            b.set((x, y, -DAI - 1), KINH, giu=True)
            b.set((x, y, ZC), KINH, giu=True)
    for x in (0, 1):
        for z in ZS:
            b.set((x, -31, z), "soul_campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
            b.hopper((x, -32, z), "down" if z in (0, 1) else "south" if z < 0 else "north")


def ho_xp(b):
    """Gạt cần XP: màn nước đỉnh khe xoá đà rơi rồi piston đẩy sàn ra cách 22 khối, quái còn đúng 1 máu.
    Gạt tắt: không nước, sàn rút vào thành, quái rơi hết xuống hopper như thường."""
    for z in XP:
        for x, quay, xa in ((-1, "east", -2), (2, "west", 3)):
            b.set((xa, -24, z), f"sticky_piston[facing={quay},extended=false]")
            b.set((x, -24, z), DA, replace=True)
        b.set((0, -2, z), "dark_oak_wall_sign[facing=east,waterlogged=false]")  # biển đỡ nước mà quái vẫn lọt qua
        b.set((1, -2, z), "dark_oak_wall_sign[facing=west,waterlogged=false]")
    # vách ô kính chặn mép bắc: không có thì quái đi bộ rơi khỏi sàn XP (đo: mất hơn nửa)
    for x, noi in ((0, "west"), (1, "east")):
        for y in (-23, -22):
            b.set((x, y, XP[0] - 1), f"glass_pane[east={'true'},west={'true'},north=false,south=false,waterlogged=false]", replace=True)
    # cổng nước ở vách cuối. Đuốc nằm SAU cổng, không nằm dưới: trapdoor lúc mở để nước chảy xuống và cuốn mất đuốc.
    # Đuốc đứng cấp nguồn khối phía trên, khối đó mở cổng; gạt XP làm đuốc tắt thì cổng đóng và nước đổ vào khe.
    for x in (0, 1):
        b.set((x, -1, ZC), "iron_trapdoor[facing=south,half=bottom,open=true,powered=true,waterlogged=true]", replace=True)
        b.set((x, -2, ZC), DA, replace=True)
        b.set((x, -1, ZC + 1), DA)
        b.set((x, -3, ZC + 1), DA)
        b.set((x, -2, ZC + 1), "redstone_torch[lit=true]")
        lap(b, (x, -3, ZC + 2), "south")
    # dây XP ở y=-23: hai hàng cạnh piston, nối nhau sau lưng người đứng
    z2 = ZC + 4
    for x in range(-3, 5):
        day(b, (x, -23, z2))
    for x in (-3, 4):
        for z in range(XP[0], z2):
            day(b, (x, -23, z))
        lap(b, (x, -23, XP[-1] - 1), "south")
    # đưa tín hiệu lên đỉnh khe: thang đuốc (10 đuốc = giữ nguyên chiều)
    lap(b, (-4, -23, ZC + 2), "east")
    for y in range(-23, -2, 2):
        b.set((-5, y, ZC + 2), DA)
        if y < -3:
            b.set((-5, y + 1, ZC + 2), "redstone_torch[lit=" + ("false" if (y + 23) % 4 == 0 else "true") + "]")
    for p in ((-4, -3, ZC + 2), (-3, -3, ZC + 2)):
        day(b, p)
    for x in range(-3, 2):
        day(b, (x, -3, ZC + 3))
    # phòng chém: người đứng thấp hơn sàn quái nên quái không nhìn thấy (creeper không nổ, xương không bắn)
    for x in range(-1, 3):
        for z in (ZC + 1, ZC + 2):
            if (x, z) != (0, ZC + 2):
                b.set((x, -25, z), NUA)
            b.set((x, -21, z), NUA)
    for z in (ZC + 1, ZC + 2):
        for y in range(-24, -21):
            b.set((-2, y, z), KINH, giu=True)
            b.set((3, y, z), KINH, giu=True)
    for x in range(-2, 4):
        for y in range(-24, -21):
            b.set((x, y, ZC + 3), DA if (x, y) == CAN_XP[:2] else KINH, giu=True)
    for x in (0, 1):
        b.set((x, -23, ZC), "smooth_stone_slab[type=top]", replace=True)  # khe chém cao nửa khối
    b.set(CAN_XP, "lever[face=wall,facing=north,powered=false]")
    bien(b, (1, -23, ZC + 2), ["GẠT: CHẾ ĐỘ XP", "Chém qua khe", "Xong thì tắt", "để đồ rơi kho"], huong="north")
    for y in range(SAN + 1, -24):  # thang từ kho lên
        b.set((0, y, ZC + 2), "ladder[facing=north,waterlogged=false]")
        b.set((0, y, ZC + 3), DA, giu=True)


def kho(b):
    """Bốn kho lọc xoè bốn phía, mỗi kho một đường ra của khe (mỗi đường 9.000 món/giờ).
    Kho thấp hơn hàng hopper của khe 1 khối trống: nằm sát dưới thì dây chuyền bắc/nam hút trộm, đồ đi tắt qua bộ lọc (đã đo)."""
    y = KHO_Y
    for x in (0, 1):
        for z in (0, 1):
            b.hopper((x, y + 1, z), "down")
    # (đường ra -> cửa kho): bắc, nam, tây, đông
    b.hopper((1, y, 0), "north")
    for z in (-1, -2, -3, -4):
        b.hopper((1, y, z), "north")
    b.hopper((0, y, 1), "south")
    for z in (2, 3):
        b.hopper((0, y, z), "south")
    b.hopper((0, y, 0), "west")
    for x in (-1, -2, -3, -4):
        b.hopper((x, y, 0), "west")
    b.hopper((1, y, 1), "east")
    b.hopper((2, y, 1), "east")
    for goc, rot, mat in (((3, y, 1), 0, "south"), ((0, y, 4), 90, "west"), ((-5, y, 0), 180, "north"), ((1, y, -5), 270, "east")):
        doi = b.put(modun.kho_loc(KHO, tang=2), goc, rot=rot)
        xoay = {"south": 0, "west": 4, "north": 8, "east": 12}[mat]
        for i, ten in enumerate(TEN_KHO):
            bien(b, doi((1 + 2 * i, -2, 2)), [ten], rot=xoay)
    b.buoc.clear()  # mẫu lọc và lava đã đặt sẵn trong file


def dong_ho(b):
    """A: đồng hồ comparator; A trừ A trễ = xung xả; cần gạt trừ xung xả = mức "khô" nuôi cổng nước.
    Gạt tắt thì mức này bằng 0: cổng mở nước liên tục, không con nào sinh được (đó là trạng thái TẮT)."""
    X, Y, Z = -4, YC, -18
    b.put(modun.dong_ho(NT, 4), (X, Y, Z))
    modun._day(b, (X + 2, Y, Z), west="side", east="side", south="side")
    modun._so_sanh(b, (X + 3, Y, Z), "west", mode="subtract")
    n = ND // 2
    for i in range(1, n + 1):
        modun._lap(b, (X + 2, Y, Z + i), "north", 4)
        modun._lap(b, (X + 3, Y, Z + i), "south", 4)
    modun._day(b, (X + 2, Y, Z + n + 1), north="side", east="side")
    modun._day(b, (X + 3, Y, Z + n + 1), north="side", west="side")
    for i in range(-1, n + 2):
        for dx in (2, 3, 4):
            b.set((X + dx, Y - 1, Z + i), DA, giu=True)
    for i in range(NT + 2):
        for dx in (0, 1):
            b.set((X + dx, Y - 1, Z + i), DA, giu=True)
    day(b, (X + 4, Y, Z))  # xung xả đâm vào cạnh comparator tầng hai
    modun._so_sanh(b, (X + 5, Y, Z), "north", mode="subtract")
    b.set((X + 5, Y - 1, Z), DA, giu=True)
    # cần gạt tổng cạnh chỗ treo -> dây -> ngõ sau của đồng hồ và của comparator tầng hai.
    # Dây chạy ở cột X-2: sát cột X-1 là dây hồi của đồng hồ, chạm vào là đồng hồ đứng.
    cx, cy, cz = CAN_GAT
    b.set((cx, cy - 1, cz), "redstone_lamp[lit=false]")
    b.set(CAN_GAT, "lever[face=floor,facing=north,powered=false]")
    day(b, (X, Y, cz))
    day(b, (X - 1, Y, cz))
    for z in range(cz, Z - 1, -1):
        cao = {-1: 1, -2: 2, -3: 1}.get(z, 0)  # cầu vồng qua đường ra ở z=-2: khối đỡ chặn hai dây không nối chéo
        day(b, (X - 2, Y + cao, z))
    lap(b, (X - 2, Y, -8), "south")
    lap(b, (X - 1, Y, Z), "west")     # vào đồng hồ đủ 15: xung xả phải mạnh bằng tín hiệu nó triệt
    lap(b, (X - 2, Y, Z - 1), "south")
    for x in range(X - 2, X + 6):
        day(b, (x, Y, Z - 2))
    day(b, (X + 5, Y, Z - 1))
    # ra -> đỉnh hai vòng xoắn
    for z in range(Z + 1, -1):
        day(b, (1, Y, z))
    for x in range(-12, 14):
        day(b, (x, Y, -2))
    for x in (-12, 13):
        day(b, (x, Y, -1))
    for x, z, vao in ((1, Z + 1, "north"), (1, Z + 13, "north"), (-3, -2, "east"), (3, -2, "west"), (-9, -2, "east"), (10, -2, "west")):
        lap(b, (x, Y, z), vao)


def thang_nuoc(b):
    """Lên: cột bong bóng cát linh hồn. Xuống: nhảy vào giếng, đáy có nước. Cửa giữ nước bằng biển."""
    day_kho, dinh = SAN, YC + 1
    x = -14
    for bx, bz in ((-13, 7), (-13, 9), (-12, 6), (-12, 10)):  # khối đỡ dưới biển đứng (kho và chỗ treo)
        b.set((bx, day_kho, bz), DA)
        b.set((bx, dinh - 1, bz), DA)
    for z, len_ in ((7, True), (9, False)):
        for y in range(day_kho + 1, dinh + 2):
            for dx, dz in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                cua = dx == 1 and dz == 0 and (y in (day_kho + 1, day_kho + 2) or (y in (dinh, dinh + 1)))
                if not cua:
                    b.set((x + dx, y, z + dz), KINH, giu=True)
        if len_:
            b.set((x, day_kho, z), "soul_sand")
            for y in range(day_kho + 1, dinh + 1):
                b.set((x, y, z), "bubble_column[drag=false]")
            b.set((x + 1, day_kho + 1, z), "dark_oak_sign[rotation=4,waterlogged=false]")
            b.set((x + 1, day_kho + 2, z - 1), DA, replace=True)
            b.set((x + 1, day_kho + 2, z), "dark_oak_wall_sign[facing=south,waterlogged=false]")
            b.set((x + 1, dinh, z), "dark_oak_sign[rotation=4,waterlogged=false]")
        else:
            b.set((x, day_kho, z), DA)
            b.set((x, day_kho + 1, z), "water[level=0]")
            b.set((x + 1, day_kho + 1, z), "dark_oak_sign[rotation=4,waterlogged=false]")
    bien(b, (-12, day_kho + 1, 6), ["THANG LÊN", "Bước vào cột", "lên chỗ treo"], rot=12)
    bien(b, (-12, day_kho + 1, 10), ["Cửa ra giếng", "xuống"], rot=12)
    bien(b, (-12, dinh, 6), ["RA THANG LÊN"], rot=12)
    bien(b, (-12, dinh, 10), ["XUỐNG KHO", "Nhảy vào giếng", "đáy có nước"], rot=12)


def san_di(b):
    """Sàn đi lại bằng bậc nửa khối: không con nào sinh trên đó."""
    for x in range(-22, 20):
        for z in range(-22, ZC + 6):
            b.set((x, SAN, z), NUA, giu=True)
    for x in range(-13, 3):
        for z in range(3, 11):
            b.set((x, YC, z), NUA, giu=True)
    b.fill((-1, YC, 1), (2, YC, 2), DA, mode="keep")
    b.fill((-2, YC, 0), (2, YC, 2), NUA, mode="keep")
    for x in range(-2, 3):  # mái chỗ treo: chặn phantom
        for z in range(0, 5):
            b.set((x, YC + 4, z), NUA)
    bien(b, (1, YC + 1, 1), ["TREO MÁY Ở ĐÂY", "Đứng yên là đủ", "Gạt ở bên tay"], rot=0)
    b.set((-3, YC, 3), DA, replace=True)
    bien(b, (-3, YC + 1, 3), ["CẦN GẠT TỔNG", "Lên = chạy", "Xuống = tắt"], rot=0)


def noi_day(b):
    """Ghi sẵn hình nối của dây đúng như game tính: dán bằng Litematica không kích cập nhật thì dây vẫn đúng."""
    huong = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0)}
    truc = {"north": "ns", "south": "ns", "west": "we", "east": "we"}

    def ten(p):
        return b.o.get(p, ("minecraft:air", {}))[0][10:]

    def dac(p):  # khối đặc dẫn điện: chặn dây đi chéo
        return ten(p) in (DA, "redstone_lamp")

    moi = {}
    for p, (t, pr) in b.o.items():
        if t != "minecraft:redstone_wire":
            continue
        x, y, z = p
        noi = {}
        for h, (dx, _, dz) in huong.items():
            n = (x + dx, y, z + dz)
            tn = ten(n)
            if not dac((x, y + 1, z)) and ten((n[0], y + 1, n[2])) == "redstone_wire" and tn in (DA, KINH, "redstone_lamp"):
                noi[h] = "up" if tn != KINH else "side"
            elif (tn in ("redstone_wire", "comparator", "lever", "redstone_torch", "redstone_wall_torch")
                  or tn == "repeater" and truc[b.o[n][1]["facing"]] == truc[h]
                  or not dac(n) and ten((n[0], y - 1, n[2])) == "redstone_wire"):
                noi[h] = "side"
            else:
                noi[h] = "none"
        doc, ngang = noi["north"] == noi["south"] == "none", noi["west"] == noi["east"] == "none"
        for h in huong:
            if noi[h] == "none" and (doc if h in ("west", "east") else ngang):
                noi[h] = "side"
        moi[p] = (t, {**pr, **noi})
    b.o.update(moi)


def may():
    b = Build("may-quai", author="the-darkness", desc="Máy quái 16 tầng, kho lọc 48 rương đôi, hố XP")
    for k in range(TANG):
        san(b, k)
    top = 4 * TANG - 1
    for x in range(-9, 11):
        for z in range(-DAI - 1, ZC + 1):
            b.set((x, top, z), DA, giu=True)
            b.set((x, top + 1, z), NUA, giu=True)
    ho_xp(b)
    khe(b)
    xoan(b, -12, 1)
    xoan(b, 13, -1)
    dong_ho(b)
    kho(b)
    thang_nuoc(b)
    san_di(b)
    noi_day(b)
    return b


# số đo trên máy thử đủ mod, thế giới "that" (cùng hạt giống), giữa đại dương, một người treo, không tính Trăng Máu
NANG_SUAT = ("đặt thấp (đáy y=63): 16.200-17.300 món/giờ (4 lần đo 12.000-72.000 tick), phòng XP gần như vô dụng vì quái hang chiếm chỗ; "
             "đặt cao (đáy y=175): khoảng 13.200 món/giờ (18.000 tick), phòng XP cho cấp 0 lên 16 trong 5 phút (đo 6.000 tick)")
CACH_DUNG = ("Lên chỗ treo bằng thang bong bóng, đứng ở biển 'TREO MÁY Ở ĐÂY', gạt cần tổng bên cạnh LÊN. Đứng yên là đồ tự vào kho. "
             "Lấy đồ: nhảy xuống giếng cạnh thang, bốn kho xoè bốn phía. Lấy XP: leo thang ở đầu nam kho lên phòng chém, "
             "gạt cần XP, chém qua khe (kiếm Quét Ngang); xong gạt tắt để đồ rơi xuống kho (đồ trên sàn biến mất sau 5 phút). "
             "Tắt máy: gạt cần tổng XUỐNG (sàn ngập nước, không sinh quái).")


def xuat(ra=DAY / "ra"):
    b = may()
    lo, _ = b.bbox()

    def goc(p):
        return [a - c for a, c in zip(p, lo)]

    b.litematic(ra / "may-quai.litematic")
    b.structure(ra / "may-quai.nbt")
    (ra / "may-quai.json").write_text(json.dumps({
        "ten": "may-quai", "chieu": "overworld", "kichThuoc": list(b.size()), "choDung": goc(CHO_DUNG), "congTac": goc(CAN_GAT),
        "kho": "4 kho lọc x 6 loại (" + ", ".join(TEN_KHO) + ") x 2 rương đôi = 48 rương đôi; đầy thì tràn sang 'Đồ khác' rồi huỷ bằng lava",
        "yeuCauCho": "Giữa đại dương sâu, trong 128 khối quanh chỗ treo không có đất liền; góc nhỏ nhất của file ở y=63 (ngay trên mặt biển, "
                     "đỉnh tới y=200) hoặc y=175 nếu muốn phòng XP (đỉnh tới y=312); rộng 42 x 46, cao 138; cách căn cứ trên 200 khối; "
                     "một người treo, không dùng chunk loader. /place template chạy HAI lần (lần đầu dây và linh kiện rụng)",
        "nangSuat": NANG_SUAT, "msptThem": 2.4, "cachDung": CACH_DUNG}, ensure_ascii=False, indent=1), encoding="utf-8")
    return b


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    b = xuat()
    print(b.stats(), "lỗi tĩnh:", b.check()[:10])
    print("gốc (góc nhỏ nhất):", b.bbox()[0])
