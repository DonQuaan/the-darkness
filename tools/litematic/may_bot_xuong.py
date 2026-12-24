#!/usr/bin/env python3
"""Máy bột xương: nhiều mô-đun rêu "đẩy hàng" tự nuôi.
Ý tưởng farm rêu + đá tự sinh bị piston đẩy là của cộng đồng kỹ thuật (ilmango, @disharmonica_ "Chromoss"...); bố trí ở đây tự vẽ, không chép file của ai.
Toạ độ mô-đun: tâm sàn (0,0,0), x đông, y lên, z nam; mô-đun nằm trong z -6..5 và lặp theo z mỗi 12 khối.
3 dãy x 8 mô-đun. Xuất file (cần máy thử để chốt hướng dây): python tools/litematic/may_bot_xuong.py h5"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import modun
import thu
from build import Build

DE, KINH = "smooth_stone", "glass"
BUOC = 12              # bước lặp mô-đun theo chiều dài (chừa 2 hàng phía bắc cho mạch tự sửa pha nước)
TAY = (-3, -1, 1, 3)   # hàng piston đẩy từ tây
DONG_ = (-2, 0, 2)     # hàng piston đẩy từ đông


def day(b, p, huong):
    """Dây redstone nối sẵn các hướng trong `huong` ('ns', 'ew'...)."""
    ten = {"n": "north", "s": "south", "e": "east", "w": "west"}
    st = ",".join(f"{ten[h]}={'side' if h in huong else 'none'}" for h in "nesw")
    b.set(p, f"redstone_wire[{st},power=0]")


def lap(b, p, vao, tre=1):
    """Repeater: vao = phía tín hiệu đi vào."""
    b.set(p, f"repeater[facing={vao},delay={tre},locked=false,powered=false]")


def san(b, z0=0, tre_day=(2, 4)):
    """Một mô-đun: sàn rêu 7 hàng, 7 piston, 7 ô sinh đá, rêu mẹ + dispenser, dàn nước quét, 2 composter."""
    def p(x, y, z):
        return (x, y, z + z0)

    for z in range(-3, 4):
        tay = z in TAY
        for x in range(-4, 5):
            b.set(p(x, 0, z), "stone")
        for x in range(-6, 7):
            b.set(p(x, -1, z), DE, giu=True)
        g, c = (-5, 5) if tay else (5, -5)          # ô sinh đá và rương Ender chặn kiêm nguồn nước
        h = -6 if tay else 6                        # piston
        b.set(p(g, 0, z), "stone")
        b.set(p(c, 0, z), "ender_chest[facing=south,waterlogged=true]", be={"id": "minecraft:ender_chest"})  # rương thường ngậm nước không chảy về phía đông (đã thử)
        b.set(p(h, 0, z), f"piston[facing={'east' if tay else 'west'},extended=false]")
        b.set(p(c + (1 if c > 0 else -1), 0, z), DE)  # bịt phía ngoài: hở hố thì nước chỉ chảy ra đó, không vào ô sinh đá
        b.set(p(g, 1, z), "lava")
        b.set(p(g, 2, z), KINH)
        # vách giữ lava
        for x in (g - 1, g + 1):
            b.set(p(x, 1, z), KINH, giu=True)
        for x in (c - 1, c, c + 1):
            b.set(p(x, 1, z), KINH, giu=True)
    for z in (-4, 4):
        for x in (-5, 5):
            b.set(p(x, 0, z), DE, giu=True)
            b.set(p(x, 1, z), KINH, giu=True)
    # ĐẨY HÀNG: piston DUỖI 34 tick, RÚT 34 tick (sóng vuông), KHÔNG dùng xung ngắn. Lava có nhịp chờ 30 tick;
    # xung ngắn để hở khe giữa lúc rút và lúc nước tới, nạp lại chunk là lệch pha rơi vào khe, ô sinh đá ra đá cuội
    # kẹt vĩnh viễn (đã đo). Duỗi quá 30 tick thì mọi nhịp chờ cũ nổ lúc piston còn chiếm ô: không còn phụ thuộc pha.
    b.put(modun.dong_ho(*tre_day), p(-8, -4, -2))        # đầu vào "đang bật" đọc từ dây x=-9
    lap(b, p(-6, -4, -2), "west")
    b.set(p(-6, -5, -2), DE, giu=True)
    # TẮT -> giữ piston DUỖI (đầu piston chiếm ô sinh đá). Cắt đồng hồ giữa chừng làm xung ngắn, lava lọt vào khe
    # thành đá cuội (đã đo: 14 viên sau 6 lần tắt/bật). Đuốc dưới khối ra của đồng hồ: dây "đang bật" tắt thì đuốc sáng.
    for q, h in (((-9, -5, -4), "ew"), ((-8, -6, -4), "ew"), ((-7, -6, -4), "ws"), ((-7, -6, -3), "ns")):
        b.set(p(q[0], q[1] - 1, q[2]), DE, giu=True)
        day(b, p(*q), h)
    b.set(p(-7, -6, -2), DE)
    b.o.pop(p(-7, -5, -2), None)                         # đế của đồng hồ: khối phía trên không cần đế
    b.set(p(-7, -5, -2), "redstone_torch[lit=true]")
    for x, y, z, h in ((-5, -4, -2, "ws"), (-5, -4, -1, "nse"), (-5, -4, 0, "ns"), (-5, -4, 2, "ns"), (-5, -4, 3, "nw"), (-6, -4, 3, "ew"),
                       (-4, -4, -1, "ew"), (-3, -4, -1, "ew"), (-2, -4, -1, "ew"), (-1, -4, -1, "ew"), (1, -4, -1, "ew"),
                       (2, -4, -1, "ew"), (3, -4, -1, "ew"), (4, -4, -1, "ew"), (5, -4, -1, "ws"),
                       (5, -4, 0, "ns"), (5, -4, 1, "ns"), (5, -4, 2, "ns"), (5, -4, 3, "ne"), (6, -4, 3, "ew")):   # đoạn cuối phải chạy ngang mới chĩa vào khối
        day(b, p(x, y, z), h)
        b.set(p(x, y - 1, z), DE, giu=True)
    for q, vao in ((p(0, -4, -1), "west"), (p(-5, -4, 1), "north")):   # kéo xung dài 6 tick: xung 2 tick thì đuốc bỏ qua
        lap(b, q, vao)
        b.set((q[0], q[1] - 1, q[2]), DE, giu=True)
    for x in (-7, 7):                                    # tháp đuốc đưa xung lên (hai lần đảo = giữ nguyên)
        b.set(p(x, -4, 3), DE, giu=True)
        b.set(p(x, -3, 3), "redstone_torch[lit=true]")
        b.set(p(x, -2, 3), DE)
        b.set(p(x, -1, 3), "redstone_torch[lit=false]")
        for z in range(-3, 4):
            b.set(p(x, 0, z), DE, giu=True)
            day(b, p(x, 1, z), "ns" if -3 < z < 3 else "s" if z == -3 else "n")
    b.set(p(-7, 2, -3), DE)                              # khối đặc cắt đường chéo: dây đẩy không lọt lên dây xả nước
    # các đường dọc chạy hết chiều dài mô-đun: "đang bật" (x=-9, y=-4), nhịp xả (y=2) và nhịp bón (y=5) ở x=-10
    for x, y, nhanh in ((-10, -4, None), (-10, 2, -4), (-10, 5, -1)):
        for z in range(-4, BUOC - 4):
            b.set(p(x, y - 1, z), KINH if y > 0 else DE, giu=True)
            if z in (4, BUOC - 5):
                lap(b, p(x, y, z), "north")
            else:
                day(b, p(x, y, z), "nse" if z == nhanh else "ns")
    day(b, p(-9, -4, -2), "ew")                          # nhánh từ dây "đang bật" vào sau comparator đồng hồ
    b.set(p(-9, -5, -2), DE, giu=True)                   # dây x=-10 cách đồng hồ một ô, kề sát thì đồng hồ kẹt


    for x in range(-4, 5):
        b.set(p(x, 1, 5), KINH, giu=True)                # vách chặn nước của máng
    hut_nuoc(b, p)

    # tâm: rêu mẹ (y=3), dispenser bón (y=2) - treo cao để nước quét và đồ rơi đi qua bên dưới, không mắc lại.
    # Phía bắc: piston quét cỏ trên đầu rêu mẹ + observer kích dispenser. Phía nam: hopper tiếp bột từ đường y=6.
    b.dispenser(p(0, 2, 0), "up", [(i, "bone_meal", 64) for i in range(9)])  # nạp đầy: đủ hơn 1 giờ trong lúc đường cấp kịp đầy
    b.set(p(0, 3, 0), "moss_block")
    day_bot = [(i, "bone_meal", 64) for i in range(5)]  # ống cấp nạp sẵn: không thì hai mô-đun cuối dãy ngậm hết bột, mô-đun đầu dãy đói
    b.hopper(p(0, 2, 1), "north", day_bot)
    for y in range(3, 6):
        b.hopper(p(0, y, 1), "down", day_bot)
    b.set(p(0, 2, -1), DE)
    b.set(p(0, 3, -1), "observer[facing=up,powered=false]")
    b.set(p(0, 4, -1), "piston[facing=south,extended=false]")
    b.set(p(0, 5, -1), DE)
    for x in range(-9, 0):
        b.set(p(x, 4, -1), KINH)
        if x != -5:
            day(b, p(x, 5, -1), "ew")
    lap(b, p(-5, 5, -1), "west", 4)  # tiếp sức, kiêm kéo xung dài 8 tick: piston còn duỗi khi observer kích lần đầu nên mỗi nhịp chỉ tốn 1 bột

    # dàn nước quét: 7 dispenser ở mép bắc, nước chảy nam rơi xuống hàng hopper
    for x in range(-3, 4):
        b.dispenser(p(x, 1, -4), "south", [(4, "water_bucket", 1)])
        day(b, p(x, 2, -4), "ew")
        b.set(p(x, 0, -4), DE)
    for x in (-4, 4):
        b.set(p(x, 1, -4), KINH, giu=True)
    for x in range(-9, -3):
        b.set(p(x, 1, -4), KINH, giu=True)
        if x == -5:
            lap(b, p(x, 2, -4), "west")
        else:
            day(b, p(x, 2, -4), "ew")
    for x in (-4, 4):
        b.set(p(x, 0, -4), DE, giu=True)
        b.set(p(x, 0, 4), DE, giu=True)
        b.set(p(x, 1, 4), KINH, giu=True)

    # hứng đồ -> 2 composter -> đường bột chạy nam ở y=-2
    for x, huong in ((-3, "east"), (-2, "down"), (-1, "west"), (0, "east"), (1, "east"), (2, "down"), (3, "west")):
        b.hopper(p(x, 0, 4), huong)
    for x in (-2, 2):
        b.set(p(x, -1, 4), "composter[level=0]")
    for x, huong in ((-2, "east"), (-1, "east"), (0, "south"), (1, "west"), (2, "west")):
        b.hopper(p(x, -2, 4), huong)
    for z in range(-4, BUOC - 4):
        if z != 4:
            b.hopper(p(0, -2, z), "south")
    # đường cấp bột cho dispenser chạy bắc ở y=6
    for z in range(-4, BUOC - 4):
        b.hopper(p(0, 6, z), "north")


def hut_nuoc(b, p):
    """Đường HÚT nước riêng (dây x=+10) và mạch chỉ cho hút khi nước đang ở ngoài dispenser.
    Đổ và hút cùng một đường thì mất một xung (chunk nạp dở) là lệch pha mãi, sàn ngập. Ở đây: comparator đọc dispenser
    (còn xô nước = 2, xô rỗng = 1), qua một đoạn dây còn 1/0, chặn comparator trừ. Lệch pha tự hết sau một chu kỳ."""
    def day_(q, h):
        b.set(p(q[0], q[1] - 1, q[2]), DE, giu=True)
        day(b, p(*q), h)

    for z in range(-4, BUOC - 4):                       # dây đường hút chạy dọc
        b.set(p(10, 1, z), KINH, giu=True)
        if z in (0, 4):                                  # KHÔNG đặt repeater ở z=BUOC-5: đó là chỗ rẽ cấp mô-đun sau
            lap(b, p(10, 2, z), "north")
        else:
            day(b, p(10, 2, z), "nsw" if z == BUOC - 5 else "ns")
    # đọc dispenser cuối đông (3,1,-4)
    b.set(p(3, 0, -5), DE, giu=True)
    b.set(p(3, 1, -5), "comparator[facing=south,mode=compare,powered=false]", be={"id": "minecraft:comparator", "OutputSignal": 2})
    day_((3, 1, -6), "es")                               # dây thứ nhất = 2 hoặc 1
    day_((4, 1, -6), "ew")                               # dây thứ hai = 1 hoặc 0: chỗ phân biệt còn nước / hết nước
    b.set(p(5, 0, -6), DE, giu=True)
    lap(b, p(5, 1, -6), "west")
    b.set(p(6, 0, -6), DE, giu=True)
    lap(b, p(6, 1, -6), "west")
    b.set(p(7, 1, -6), DE)                               # repeater cấp nguồn mạnh -> dây trên nóc (cạnh comparator trừ) sáng
    day(b, p(7, 2, -6), "s")
    b.set(p(4, 2, -6), DE)                               # cắt đường chéo giữa hai dây
    # xung hút -> repeater -> comparator trừ -> dây dispenser
    day_((9, 2, -5), "we")
    b.set(p(8, 1, -5), DE, giu=True)
    lap(b, p(8, 2, -5), "east")
    b.set(p(7, 1, -5), DE, giu=True)
    b.set(p(7, 2, -5), "comparator[facing=east,mode=subtract,powered=false]", be={"id": "minecraft:comparator", "OutputSignal": 0})
    day_((6, 2, -5), "ew")
    day_((5, 2, -5), "ew")
    day_((4, 2, -5), "es")
    day_((4, 2, -4), "nw")


def dau(b, tre_day=(2, 4), xa=16, giu_nuoc=10):
    """Đầu dãy (z < -4): nguồn tổng, đồng hồ bón, chuỗi trễ xả nước.
    Bón mỗi 4 chu kỳ đẩy (272 tick); nước đổ sau 8*xa tick và hút lại sau thêm 8*giu_nuoc tick."""
    # tín hiệu "đang bật" cho đồng hồ đẩy của các mô-đun: bước xuống từ đường nguồn y=-3 (z=-15) rồi chạy nam ở y=-4
    b.set((-10, -4, -15), DE, giu=True)               # đặt sẵn dây ở đầu bậc kẻo đường nguồn đặt repeater vào đó
    day(b, (-10, -3, -15), "ews")
    for z in range(-14, -4):
        b.set((-10, -5, z), DE, giu=True)
        if z == -8:
            lap(b, (-10, -4, z), "north")
        else:
            day(b, (-10, -4, z), "ns")
    # dây nguồn leo lên đồng hồ bón ở y=5 (hai repeater tiếp sức, không có thì tín hiệu tắt giữa bậc thang)
    lap(b, (-11, 0, -10), "west")
    b.set((-6, -1, -10), DE)
    day(b, (-6, 0, -10), "wn")
    for i in range(1, 6):
        y, z = i, -10 - i
        b.set((-6, y - 1, z), DE, giu=True)
        day(b, (-6, y, z), "ns" if i < 5 else "sw")
    for x in (-7, -8, -9):
        b.set((x, 4, -15), DE)
        if x == -7:
            lap(b, (x, 5, -15), "east")
        else:
            day(b, (x, 5, -15), "es" if x == -9 else "ew")
    b.set((-9, 4, -14), DE)
    day(b, (-9, 5, -14), "ns")
    b.set((-9, 4, -13), DE, giu=True)
    lap(b, (-9, 5, -13), "north")
    # nguồn tổng đi lên từ đường y=-3 tại x=-12; repeater ngay chân dốc vì dãy đông ở xa cần gạt
    b.set((-12, -4, -15), DE, giu=True)               # đầu bậc: đặt sẵn dây kẻo đường nguồn đi qua đặt repeater vào đó
    day(b, (-12, -3, -15), "ews")
    b.set((-12, -4, -14), DE)
    lap(b, (-12, -3, -14), "north")
    for y, z in ((-3, -13), (-2, -12), (-1, -11)):
        b.set((-12, y - 1, z), DE, giu=True)
        day(b, (-12, y, z), "ns")
    # ĐỒNG HỒ BÓN = đồng hồ ngắn 68 tick + 3 đèn đồng chia 8. KHÔNG dùng vòng repeater dài: tắt rồi bật nhanh vài lần
    # thì vòng dài giữ 3 xung đuổi nhau mãi, bón và xả gấp ba, năng suất âm (đã đo). Đèn đồng chỉ đếm, không nhân xung.
    b.put(modun.dong_ho(*tre_day), (-9, 5, -12), rot=90)
    for x in (-8, -6, -4):
        b.set((x, 5, -11), "waxed_copper_bulb[lit=false,powered=false]")
    for x in (-7, -5, -3):
        b.set((x, 4, -11), DE, giu=True)
        b.set((x, 5, -11), "comparator[facing=west,mode=compare,powered=false]", be={"id": "minecraft:comparator", "OutputSignal": 0})
    b.set((-2, 5, -11), "observer[facing=west,powered=false]")  # nhìn comparator cuối: đổi trạng thái mỗi 272 tick
    for q, h in (((-1, 5, -11), "ws"), ((-1, 5, -10), "ns"), ((-1, 5, -9), "nw"), ((-2, 5, -9), "ew"), ((-3, 5, -9), "ew"),
                 ((-4, 5, -9), "ew"), ((-6, 5, -9), "ew"), ((-7, 5, -9), "ew"), ((-8, 5, -9), "ew"), ((-9, 5, -9), "ew")):
        b.set((q[0], q[1] - 1, q[2]), DE, giu=True)
        day(b, q, h)
    b.set((-5, 4, -9), DE, giu=True)
    lap(b, (-5, 5, -9), "east")
    # TẮT -> ghim đồng hồ ngắn ở mức BẬT (đuốc dưới khối ra) như đồng hồ đẩy: bật lại luôn bắt đầu từ một trạng thái.
    for q, h in (((-7, 3, -13), "ew"), ((-8, 3, -13), "ew"), ((-9, 3, -13), "es"), ((-9, 3, -12), "ns")):
        b.set((q[0], q[1] - 1, q[2]), DE, giu=True)
        day(b, q, h)
    b.set((-9, 3, -11), DE)
    for z in (-13, -12):                              # cắt đường chéo xuống dây đổ nước ở x=-10, y=2
        b.set((-10, 3, z), DE)
    b.o.pop((-9, 4, -11), None)
    b.set((-9, 4, -11), "redstone_torch[lit=true]")
    b.set((-10, 4, -9), DE)
    day(b, (-10, 5, -9), "esw")
    for z in range(-8, -4):
        b.set((-10, 4, z), DE)
        if z == -6:
            lap(b, (-10, 5, z), "north")                 # tiếp sức: thiếu thì xung tắt trước khi tới nhánh bón của mô-đun đầu
        else:
            day(b, (-10, 5, z), "ns")
    # bậc thang xuống chuỗi trễ xả nước
    for x, y in ((-11, 4), (-12, 3), (-13, 2)):
        b.set((x, y - 1, -9), DE)
        day(b, (x, y, -9), "ew" if x > -13 else "en")
    z = -9
    for chang in (xa, giu_nuoc):
        for _ in range(chang):
            z -= 1
            b.set((-13, 1, z), DE)
            lap(b, (-13, 2, z), "south", 4)
        z -= 1
        b.set((-13, 1, z), DE)
        if chang == xa:                                  # nhánh ĐỔ nước sang đường x=-10
            day(b, (-13, 2, z), "sne")
            b.set((-12, 1, z), DE)
            lap(b, (-12, 2, z), "west")
            b.set((-11, 1, z), DE)
            day(b, (-11, 2, z), "ew")
    # cuối chuỗi là nhịp HÚT: đi riêng sang đông (x=+10) rồi chạy nam vào các mô-đun
    duong_day(b, [(-13, z), (10, z), (10, -5)], 2)
    # khoá đầu vào chuỗi xả khi công tắc TẮT: xung lạc lúc dán không tới dispenser, không làm lệch pha đổ/hút nước
    for x in range(-14, -6):
        b.set((x, -1, -10), DE, giu=True)
        if x != -11:
            day(b, (x, 0, -10), "nwe" if x == -12 else "we")
    b.set((-15, 0, -10), DE)
    b.set((-15, 1, -10), "redstone_torch[lit=true]")
    b.set((-15, 2, -10), DE)
    b.set((-14, 1, -10), DE)
    b.set((-14, 2, -10), "repeater[facing=west,delay=1,locked=false,powered=true]")
    # đường dọc đưa nhịp ĐỔ xuống các mô-đun
    mot = -9 - xa - 1
    for k in range(mot, -4):
        b.set((-10, 1, k), DE, giu=True)
        if k != mot and (-5 - k) % 8 == 4:
            lap(b, (-10, 2, k), "north")
        else:
            day(b, (-10, 2, k), "sw" if k == mot else "ns")
    return mot


COT_B = 32          # dãy thứ hai lệch sang đông
SO_MD = 8           # mô-đun mỗi dãy
COTS = ((0, 1), (COT_B, -1), (2 * COT_B, -1))  # (trục dãy, phía đặt thang): 3 dãy x 8 = 24 mô-đun
ZE = BUOC * (SO_MD - 1) + 8  # hàng thang đẩy bột (cuối dãy phía nam)
ZK = ZE + 6         # cửa vào kho
CAU_HINH = dict(tre_day=(2, 4), xa=16, giu_nuoc=10)  # đẩy 68 tick, bón 272 tick, nước ngoài 128..208
CAN_GAT = (16, -8, ZK + 4)
DUNG = (16, 1, 36)


def thang(b, x0, ze, dong):
    """Thang dropper đưa bột từ đường y=-2 lên đường cấp y=6. x0 = trục dãy; dong=+1: thang đặt phía đông trục."""
    r = "east" if dong > 0 else "west"
    b.hopper((x0, -3, ze), r)                       # rút từ đường bột; thang đầy thì bột tự đi tiếp vào kho
    for y in range(-3, 6):
        b.dropper((x0 + dong, y, ze), "up")
    b.hopper((x0 + dong, 6, ze), "west" if dong > 0 else "east")
    # tháp đuốc kích lần lượt các dropper
    t = x0 + 2 * dong
    b.set((t, -3, ze), DE)
    b.set((t, -4, ze), DE, giu=True)
    mang = False                                    # khối dưới cùng đang tắt khi dán
    for y in range(-2, 5, 2):
        sang = not mang
        b.set((t, y, ze), f"redstone_torch[lit={'true' if sang else 'false'}]")
        b.set((t, y + 1, ze), DE)
        mang = sang
    # đồng hồ 28 tick (2.571 món/giờ, hơn mức 8 mô-đun tiêu 2.232): thang chậm vừa đủ để bột dư chảy thẳng vào kho.
    # Thang chạy hết cỡ thì đường cấp y=6 (chứa 31.000) nuốt trọn hơn 10 giờ đầu, kho trống trơn (đã đo).
    b.put(modun.dong_ho(1, 3), (x0 + 5 * dong, -3, ze), rot=180 if dong > 0 else 0)
    lap(b, (x0 + 3 * dong, -3, ze), "east" if dong > 0 else "west")
    b.set((x0 + 3 * dong, -4, ze), DE, giu=True)


def duong_day(b, diem, y, lap_moi=6):
    """Dây nguồn ngang ở độ cao y qua các điểm gấp khúc, tự chèn repeater trên đoạn thẳng."""
    o = []
    for (x1, z1), (x2, z2) in zip(diem, diem[1:]):
        dx, dz = (x2 > x1) - (x2 < x1), (z2 > z1) - (z2 < z1)
        x, z = x1, z1
        while (x, z) != (x2, z2):
            o.append((x, z, dx, dz))
            x, z = x + dx, z + dz
    o.append((*diem[-1], o[-1][2], o[-1][3]))
    nguon = {(1, 0): "west", (-1, 0): "east", (0, 1): "north", (0, -1): "south"}
    dem = 0
    for i, (x, z, dx, dz) in enumerate(o):
        b.set((x, y - 1, z), DE, giu=True)
        ke = [o[j] for j in (i - 1, i + 1) if 0 <= j < len(o)]
        thang_ = len(ke) == 2 and all((a[2], a[3]) == (dx, dz) for a in ke)
        dem += 1
        if thang_ and dem >= lap_moi and (x, y, z) not in b.o:
            lap(b, (x, y, z), nguon[(dx, dz)])
            dem = 0
        else:
            h = "".join(sorted({("e" if a[0] > x else "w" if a[0] < x else "s" if a[1] > z else "n") for a in ke}))
            if (x, y, z) not in b.o:
                day(b, (x, y, z), h if len(h) > 1 else {"e": "ew", "w": "ew", "n": "ns", "s": "ns"}[h])


def may():
    b = Build("bot-xuong", author="the-darkness", desc="Máy bột xương rêu: 24 mô-đun")
    ze, zk = ZE, ZK
    for x0, dong in COTS:
        def o(p, x0=x0):
            return (p[0] + x0, p[1], p[2])
        phu = Build("day")
        dau(phu, **CAU_HINH)
        for i in range(SO_MD):
            san(phu, BUOC * i, CAU_HINH["tre_day"])
        z_cuoi = BUOC * SO_MD - 5
        for z in range(BUOC * (SO_MD - 1) + 1, BUOC * SO_MD):   # dây "đang bật" dừng ở mô-đun cuối, khỏi vướng dây thang
            phu.o.pop((-10, -4, z), None)
            phu.o.pop((-10, -5, z), None)
        b.put(phu, (x0, 0, 0))
        for z in range(z_cuoi + 1, zk):
            b.hopper(o((0, -2, z)), "south")
        for z in range(z_cuoi + 1, ze + 1):
            b.hopper(o((0, 6, z)), "north")
        thang(b, x0, ze, dong)
        b.put(modun.kho_loc(["bone_meal"] * 3, tang=5), o((0, -2, zk)))
    # đường cấp bột cho máy gỗ: rút ở dãy tây, xuống thùng đặt cạnh kho
    zt = ze + 2
    b.hopper((0, -3, zt), "west")
    b.hopper((-1, -3, zt), "west")
    for z in range(zt, zk + 2):
        b.hopper((-2, -3, z), "south")
    b.hopper((-2, -3, zk + 2), "down")
    for y in range(-4, -9, -1):
        b.hopper((-2, y, zk + 2), "down")
    b.barrel((-2, -9, zk + 2), "south")
    b.sign((-2, -9, zk + 3), ["BỘT CHO", "MÁY GỖ", "lấy trong", "thùng này"], rot=0)

    # nguồn tổng: cần gạt ở bàn điều khiển -> bậc thang lên y=-3 -> chạy giữa hai dãy
    X, zg = CAN_GAT[0], CAN_GAT[2]
    b.set((X, -9, zg), DE)
    b.set((X, -10, zg), DE)
    b.set((X, -8, zg), "lever[face=floor,facing=north,powered=false]")
    b.set((X + 1, -9, zg), "redstone_lamp[lit=false]")
    for i in range(7):
        b.set((X, -10 + i, zg - 1 - i), DE, giu=True)
        day(b, (X, -9 + i, zg - 1 - i), "ns")
    b.set((X, -10, zg - 1), DE, giu=True)
    duong_day(b, [(X, zg - 8), (X, -15), (-12, -15)], -3)
    duong_day(b, [(X, -15), (2 * COT_B - 10, -15)], -3)
    duong_day(b, [(X, ze), (6, ze)], -3)
    duong_day(b, [(X, ze), (COT_B - 6, ze)], -3)
    # dãy 3: chạy phía bắc thang dãy 2. Rẽ ở z=ze-2 vì ở đó đường chính là dây; ze-3 rơi đúng repeater nên nhánh chết (đã đo)
    assert b.o[(X, -3, ze - 2)][0].endswith("redstone_wire")
    duong_day(b, [(X, ze - 2), (2 * COT_B - 6, ze - 2), (2 * COT_B - 6, ze)], -3, 3)  # chỗ rẽ chỉ còn mức 4: tiếp sức dày

    # chỗ đứng treo máy + thang leo
    zd = DUNG[2]
    b.fill((14, 0, zd - 2), (18, 0, zd + 2), KINH)
    for y in range(-10, 1):
        b.set((18, y, zd + 3), DE, giu=True)
        if y > -10:
            b.set((18, y, zd + 4), "ladder[facing=south]")
    b.set((18, -10, zd + 4), DE)
    b.sign((14, 1, zd - 2), ["ĐỨNG ĐÂY", "để máy chạy", "Tắt: cần gạt", "ở cạnh kho"], rot=0)

    # lối đi trước kho và biển
    for x in range(-3, 2 * COT_B + 12):
        for z in (zg - 1, zg, zg + 1):
            b.set((x, -10, z), DE, giu=True)
    b.sign((X - 1, -9, zg), ["MÁY BỘT XƯƠNG", "Gạt cần: BẬT", "Đèn sáng: chạy", ""], rot=0)
    b.sign((X + 2, -9, zg), ["Đứng ở bệ kính", "giữa máy (leo", "thang phía nam)", "mới ra bột"], rot=0)
    b.sign((X - 3, -9, zg), ["Kho: 3 dãy,", "mỗi dãy 15", "rương đôi", "đầy thì tự huỷ"], rot=0)
    for x in (4, COT_B + 4, 2 * COT_B + 4):
        b.sign((x, -9, zg - 1), ["KHO BỘT XƯƠNG", "15 rương đôi", "đầy thì đồ thừa", "tự huỷ"], rot=0)
    for x in range(-2, 2 * COT_B + 12, 8):
        b.set((x, -9, zg + 1), "torch", giu=True)
    soi_sang(b)
    return b


def soi_sang(b):
    """Cắm đuốc lên mọi mặt đá còn tối để quái không sinh trong máy (đuốc thường không chạm mạch đá đỏ)."""
    trong_san = lambda x, y, z: -5 <= y <= 5 and -5 <= z <= BUOC * SO_MD - 5 and any(x0 - 6 <= x <= x0 + 6 for x0, _ in COTS)
    cho = [(x, y + 1, z) for (x, y, z), (n, _) in b.o.items() if n == "minecraft:" + DE
           and (x, y + 1, z) not in b.o and (x, y + 2, z) not in b.o and not trong_san(x, y + 1, z)]
    duoc = []
    for p in sorted(cho):
        if all(abs(p[0] - q[0]) + abs(p[1] - q[1]) + abs(p[2] - q[2]) > 9 for q in duoc):
            b.set(p, "torch")
            duoc.append(p)


def xuat(ten_may):
    """Dán lên máy thử, chốt hướng dây thật rồi ghi ra/bot-xuong.{litematic,nbt,json}."""
    b = may()
    ban = thu.May(ten_may).san_sang().dat(b)
    ban.chot_state()
    ra = Path(__file__).resolve().parent / "ra"
    ra.mkdir(exist_ok=True)
    b.litematic(ra / "bot-xuong.litematic")
    b.structure(ra / "bot-xuong.nbt")
    lo = b.bbox()[0]
    goc = lambda p: [p[i] - lo[i] for i in range(3)]
    sx, sy, sz = b.size()
    tin = {
        "ten": "bot-xuong", "chieu": "overworld", "kichThuoc": [sx, sy, sz],
        "choDung": goc(DUNG), "congTac": goc(CAN_GAT), "kho": goc((COT_B + 1, -9, ZK + 2)),
        "yeuCauCho": f"Thế giới thường, quần xã nào cũng được. Vùng {sx} x {sy} x {sz} (đông-tây x cao x bắc-nam), máy tự dọn "
                     "khi dán. Đặt góc thấp nhất ngay trên mặt đất bằng (lối đi trước kho nằm ở lớp đó). Cả máy nằm trong tầm "
                     "mô phỏng 6 chunk của người đứng ở bệ. Đất tự nhiên dưới máy không được đốt đèn sẵn: ban đêm có thể sinh quái.",
        "nangSuat": "Đo trên máy thử (tick sprint): 8.600-9.160 bột xương ròng/giờ (nhiều đợt 8.000 tick); người chơi giả đứng ở "
                    "bệ, không forceload: 8.590-8.630. Khoảng 1.450/giờ trong số đó dồn vào đường cấp bột (đầy sau khoảng 65 giờ, "
                    "ước tính), nên lúc đầu rương và thùng nhận khoảng 7.200/giờ (đo 7.170-7.190). Thùng cho máy gỗ được cấp "
                    "trước, đầy rồi mới vào kho dãy tây.",
        "msptThem": 5.1,
        "cachDung": "1) Dán xong máy đang TẮT. 2) Gạt cần cạnh kho (đèn sáng là chạy). 3) Leo thang phía nam bệ kính giữa máy và đứng "
                    "đó; rời khỏi tầm mô phỏng thì máy đứng, quay lại tự chạy tiếp. 4) Lấy bột ở 3 kho (mỗi kho 15 rương đôi); thùng "
                    "'BỘT CHO MÁY GỖ' ở đầu tây. Đầy thì đồ thừa rơi vào lava. 5) Tắt: gạt lại cần. Không phải nạp gì. Thấy đá cuội "
                    "trên sàn rêu thì đập bỏ (hiếm, do nạp chunk dở dang). Dán tay: chép bot-xuong.nbt vào "
                    "world/generated/thu/structure/, chạy /place template thu:bot-xuong <x> <y> <z>, rồi chạy lại đúng lệnh đó một lần "
                    "nữa (lượt đầu dây redstone có thể rụng), cuối cùng /kill @e[type=item,distance=..200].",
    }
    (ra / "bot-xuong.json").write_text(json.dumps(tin, ensure_ascii=False, indent=1), encoding="utf-8")
    print(tin["kichThuoc"], tin["choDung"], tin["congTac"], tin["kho"], "| khác bản vẽ:", len(ban.so_khoi()))


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    xuat(sys.argv[1] if len(sys.argv) > 1 else "h5")
