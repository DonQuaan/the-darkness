"""Máy gỗ 26.4.1: 12 quầy chặt (đủ 12 loại thân cây) + tháp tre, chung một phòng kho.

Người chơi đứng xuống hố trước quầy, giữ Shift + chuột trái (rìu, tay chính) + chuột phải (mầm, tay phụ), không phải làm gì thêm.
Sồi đen, sồi nhạt chỉ giữ Shift + chuột trái: dropper nhả mầm cho mod trồng lại.
Mod Tree Harvester (Serilum) đổ cả cây và tự trồng lại mầm khi lá rơi ra mầm; chuột phải lo phần còn thiếu (nấm, đước, lá không ra mầm).
Cây mọc nhờ bột xương do dispenser bón, chỉ chạy khi có người chạm dây bẫy ở chỗ đứng.
Đước: tay rễ phía nam cắm qua tầm ngắm khoảng 7 trên 10 cây; cây nào trượt thì khối chớp cho trồng chồng cây nữa, rễ sau trúng là đổ cả hai.
Tre: mắt quan sát + piston theo hàng là thiết kế quen thuộc của cộng đồng (kiểu farm mía, ilmango và nhiều người khác).
Mầm ở tay phụ + bột xương từ dispenser là cách của các máy gỗ vạn năng (ianxofour, ncolyer); phần khối chớp, chỗ đứng thấp là tự nghĩ ra.

  python may_go.py        xuất ra/go.litematic, go.nbt, go.json (hướng nối dây chưa chốt theo game)
  python may_go.py h4     dán lên máy thử h4, chốt hướng nối dây rồi xuất
  python may_go.py h4 --nghi   thêm: dán mạch đang BẬT, gạt tắt, đọc lại trạng thái nghỉ vào may_go_nghi.json rồi xuất

Bản xuất ra ở trạng thái TẮT (quy ước mod dqmay: cần có điện = chạy): may() dựng mạch như lúc BẬT rồi phủ may_go_nghi.json.
Sửa mạch quầy, dây tổng hay tháp tre thì phải chạy lại --nghi.
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build import Build, Byte, Float, ghep, tach, trade  # noqa: E402
import modun  # noqa: E402

DE = "smooth_stone"
BUOC = 11   # bề ngang một quầy
BUS_Z = 9   # dây khoá tổng chạy phía sau người đứng
TRAN = 30   # khoảng trời phải trống cho cây (nấm Nether cao nhất khoảng 27)

# loại: (mầm, đất, vị trí trục mầm 2x2?, (tầng, trễ) đồng hồ -> chu kỳ bón = 4 + 8*tầng*trễ tick)
LOAI = {
    "oak": ("oak_sapling", "mud", False, (1, 1)),
    "spruce": ("spruce_sapling", "mud", False, (1, 2)),
    "birch": ("birch_sapling", "mud", False, (1, 1)),
    "jungle": ("jungle_sapling", "mud", False, (1, 2)),
    "acacia": ("acacia_sapling", "mud", False, (1, 2)),
    "cherry": ("cherry_sapling", "mud", False, (1, 2)),
    "poplar": ("poplar_sapling", "mud", False, (1, 2)),
    "dark_oak": ("dark_oak_sapling", "mud", True, (2, 3)),
    "pale_oak": ("pale_oak_sapling", "mud", True, (2, 3)),
    "mangrove": ("mangrove_propagule", "mud", False, (1, 2)),
    "crimson": ("crimson_fungus", "crimson_nylium", False, (1, 2)),
    "warped": ("warped_fungus", "warped_nylium", False, (1, 2)),
}
TEN = {"oak": "SỒI", "spruce": "VÂN SAM", "birch": "BẠCH DƯƠNG", "jungle": "RỪNG RẬM", "acacia": "KEO",
       "poplar": "DƯƠNG", "cherry": "ANH ĐÀO", "dark_oak": "SỒI ĐEN", "pale_oak": "SỒI NHẠT",
       "mangrove": "ĐƯỚC", "crimson": "NẤM ĐỎ", "warped": "NẤM XANH"}
HANG_A = ["oak", "spruce", "birch", "jungle", "acacia", "poplar"]          # quầy quay lưng ra lối đi phía nam
HANG_B = ["cherry", "dark_oak", "pale_oak", "crimson", "warped", "mangrove"]  # quầy đối diện (xoay 180); đước ở cuối vì có thêm kho riêng
CACH = 18      # gốc hàng B cách gốc hàng A (lối đi ở giữa)
X_KHO = 62     # cột phễu đưa đồ hàng A xuống kho
X_KHO_B = 39   # cột phễu đưa đồ hàng B xuống kho (khe giữa hai quầy)
X_TRE = 67     # mép tây của tháp tre
CAN = (-12, 1, BUS_Z)  # cần gạt tổng
# Gỗ của mod không có quầy chặt: hai thợ ở đầu tây lối đi đổi gỗ sồi lấy chúng (10 và 12 loại, đủ 22 loại khúc gỗ mod)
GO_MOD = ([f"biomesoplenty:{t}_log" for t in ("fir", "pine", "maple", "redwood", "mahogany", "jacaranda", "palm", "willow", "dead", "magic")],
          [f"biomesoplenty:{t}_log" for t in ("umbran", "empyreal", "origin_oak", "hellbark")]
          + [f"ecologics:{t}_log" for t in ("coconut", "maple", "walnut", "azalea", "flowering_azalea", "sappy_maple")] + ["blockus:white_oak_log", "blockus:legacy_log"])
THO_Z = 13  # góc thợ đổi gỗ: sàn trống, không có mạch nổi, không chắn lối từ cần gạt tới quầy
NGHI = Path(__file__).with_name("may_go_nghi.json")  # ô đổi khi gạt tắt: {"x,y,z": trạng thái | "air"}
TANG_TRE = 6   # tầng tre; mỗi tầng 2 luống đôi x 14 cây

def _day(b, p, **noi):
    st = {h: noi.get(h, "none") for h in ("north", "south", "east", "west")}
    b.set(p, "redstone_wire[" + ",".join(f"{k}={v}" for k, v in st.items()) + ",power=0]")


def _lap(b, p, vao, delay=1):
    b.set(p, f"repeater[facing={vao},delay={delay},locked=false,powered=false]")


def _bia(b, zd=3):
    """Khối sắt sau mầm: chuột phải đặt mầm tựa vào đây. Client giữ chuột trái vào một khối thì chuột phải bị khoá (isDestroying),
    nên lỡ một nhịp đặt mầm là quầy đứng mãi. Piston kéo khối ra khỏi tầm với khoảng 0,4 giây mỗi 1,7 giây: client thả chuột trái rồi đặt lại được.
    Đồng hồ riêng cùng nguồn với đồng hồ bón, nằm dưới sàn phía đông; đuốc nghỉ là sáng nên bình thường khối đứng đúng chỗ."""
    _day(b, (0, -1, 4), north="side", south="side", east="side", west="side")
    if zd == 4:
        _day(b, (0, -1, 5), north="side", south="side", east="side", west="side")
    b.set((0, -2, 4), DE)
    b.put(modun.dong_ho(2, 4), (1, -2, 4))  # dài hơn nữa là dây chạm dây khoá tổng ở z=9
    _day(b, (2, -2, 3), south="side", north="side")
    b.reserve((2, -2, 2), (2, -2, 2), "dây bậc thang")
    _day(b, (2, -3, 2), south="up", north="side")
    for z in range(1, -7, -1):
        _day(b, (2, -3, z), north="side", south="side")
    # đồng hồ đổi trạng thái -> mắt quan sát -> repeater kéo xung thành 6 tick (xung 2 tick quá ngắn, đuốc không kịp tắt) -> ba đuốc đảo dựng lên
    b.set((1, -3, -6), "observer[facing=east,powered=false]")
    _lap(b, (0, -3, -6), "east", 3)
    b.set((-1, -3, -6), DE)
    b.set((-2, -3, -6), "redstone_wall_torch[facing=west,lit=true]")
    b.set((-2, -2, -6), DE)
    b.set((-2, -1, -6), "redstone_torch[lit=false]")
    b.set((-2, 0, -6), DE)
    b.set((-2, 1, -6), "redstone_torch[lit=true]")
    _day(b, (-1, 1, -6), east="side", west="side")
    _day(b, (0, 1, -6), west="side", south="side")
    _day(b, (0, 1, -5), north="side", south="side")
    b.set((0, 0, -4), DE)
    b.set((0, 1, -4), DE)
    b.set((0, 1, -3), "sticky_piston[facing=south,extended=false]")
    b.set((0, 1, -2), "ancient_debris")
    b.reserve((0, 1, -1), (0, 1, -1), "chỗ khối sắt đẩy ra")


def quay(loai):
    """Một quầy. Gốc (0,0,0) = khối đất dưới mầm; người đứng ở (0,1,3) nhìn về bắc (-z)."""
    mam, dat, doi, (tang, tre) = LOAI[loai]
    nether = dat.endswith("nylium")
    # đước đứng lùi một ô: cỡ 7 trên 10 cây có rễ cắm qua tia ngắm thay vì 4 trên 10 (mô phỏng theo luật mọc rễ của game)
    zd = 4 if loai == "mangrove" else 3
    b = Build("quay-" + loai)
    goc = [(x, z) for x in ((0, 1) if doi else (0,)) for z in ((0, 1) if doi else (0,))]

    # sàn nước: nguồn ở hàng z=2 chảy về bắc tới hàng hopper z=-4. Mực nước = số ô chảy từ nguồn (vòng qua đảo).
    dao = {(-1, 0), (-3, 0), (-2, 1), (-2, -1), (0, -4)}  # đảo khô giữ đuốc, khối đỡ dây piston
    if nether:
        # cụm hồi nylium (dựng bên dưới) chiếm nửa đông; kính che kín nên không có đồ rơi xuống đó
        dao |= {(0, -1), (-1, -1), (1, 0)} | {(1, z) for z in (-1, -2, -3)} | {(x, z) for x in (2, 3, 4) for z in range(-3, 2)}
    else:
        dao |= {(-3, -1), (-1, -1)}  # đường bột xương
    can = dao | set(goc) | {(-2, 0)}
    muc = {(x, 2): 0 for x in range(-4, 5)}
    hang = list(muc)
    for x, z in hang:
        for o in ((x - 1, z), (x + 1, z), (x, z - 1), (x, z + 1)):
            if -4 <= o[0] <= 4 and -4 <= o[1] <= 2 and o not in can and o not in muc and muc[(x, z)] < 7:
                muc[o] = muc[(x, z)] + 1
                hang.append(o)
    for (x, z), n in muc.items():
        b.set((x, 0, z), f"water[level={n}]")
    for x in range(-5, 6):
        for z in (-5, 3):
            b.set((x, 0, z), "sea_lantern" if x in (-5, 5) else DE)
    for z in range(-4, 3):
        b.set((-5, 0, z), "sea_lantern" if z == -1 else DE)
        b.set((5, 0, z), "sea_lantern" if z == -1 else DE)
    # mặt đảo là hopper để đồ rơi lên đó không nằm chết
    b.hopper((-3, 0, 0), "down")
    b.hopper((-3, -1, 0), "west")
    if doi:
        b.set((-2, 0, 1), DE)  # trên nó là dropper mầm: đặt phễu thì mầm bị hút sạch
    else:
        b.hopper((-2, 0, 1), "down")
        b.hopper((-2, -1, 1), "west")
        b.hopper((-3, -1, 1), "west")
    for z in (1, 0, -1, -2, -3):  # vòng ra x=-4, tránh đường bột (phễu nằm dưới sẽ hút mất bột)
        b.hopper((-4, -1, z), "north")

    # đất, mầm
    for x, z in goc:
        b.set((x, 0, z), dat)
        if loai != "mangrove":
            b.set((x, 1, z), mam if nether else mam + "[stage=0]")
        else:
            b.set((x, 1, z), "mangrove_propagule[age=0,hanging=false,stage=0,waterlogged=false]")

    # hứng đồ: hàng hopper dưới cuối dòng nước. Đước ra khoảng 12.000 món/giờ (rễ, que, rêu), quá sức một phễu (9.000) nên chia hai ngả
    for x in range(-4, 5):
        b.hopper((x, -1, -4), "down" if x == 4 else "west" if loai == "mangrove" and x < 0 else "east")
    if loai == "mangrove":
        b.hopper((-5, -1, -4), "down")
    # ô nước ngay trước đất: dòng nước ép đồ vào thành đất rồi đứng yên ở đó, phải có phễu bên dưới
    if nether:
        b.hopper((0, -1, 1), "down")
        b.hopper((0, -2, 1), "north")
    else:
        for x, z in goc:
            if (x, z + 1) not in goc:
                b.hopper((x, -1, z + 1), "north")
    if nether:
        # nylium là khối đặc: xe phễu trên ray dưới nó mới hút được đồ nằm trên
        b.hopper((0, -2, 0), "north")
        for z in (-1, -2, -3):
            b.hopper((0, -2, z), "north")
        b.set((0, -1, 0), "rail[shape=north_south,waterlogged=false]")
        b.entity("hopper_minecart", (0.5, -1 + 0.0625, 0.5))
    else:
        cot = sorted({x for x, _ in goc})
        for x, z in goc:
            b.hopper((x, -1, z), "north")
        for x in cot:
            for z in (-1, -2, -3):
                b.hopper((x, -1, z), "north")

    if nether:
        # Thân cây che nylium thì nó có lúc hoá netherrack, nấm hết đặt được: phải bón cho nó thành nylium lại (lây từ khối mồi).
        # KHÔNG được bón khi đang là nylium: 1% số lần nó mọc nấm KHÁC loài, thứ không bao giờ lớn trên nylium này -> quầy
        # kẹt hẳn (đã gặp khi thử). Nên chỉ bón khi ô nấm nằm yên hơn 3 giây: người chơi đặt nấm lại trong 2 giây, còn trống
        # lâu hơn tức là đất hỏng. Mắt quan sát -> vòng so sánh tắt dần (15 mức, mỗi vòng 8 tick mất 2 mức) -> đuốc -> dispenser.
        for x, z in dao:
            if x > 0:
                b.set((x, 0, z), DE)
        b.set((1, 1, 0), "observer[facing=west,powered=false]")
        _lap(b, (2, 1, 0), "west", 4)
        _day(b, (3, 1, 0), west="side", north="side", east="side")
        for q, huong in (((3, 1, -1), "south"), ((3, 1, -2), "south"), ((4, 1, -2), "north"), ((4, 1, -1), "north")):
            b.set(q, f"comparator[facing={huong},mode=compare,powered=false]", be={"id": "minecraft:comparator", "OutputSignal": 0})
        _day(b, (3, 1, -3), south="side", east="side")
        _day(b, (4, 1, -3), south="side", west="side")
        _day(b, (4, 1, 0), north="side", west="side")
        b.set((2, 0, -3), "redstone_wall_torch[facing=west,lit=true]", replace=True)
        for q, noi in (((2, 0, -2), dict(north="side", south="side")), ((2, 0, -1), dict(north="side", west="side")),
                       ((1, 0, -1), dict(east="side", west="side"))):
            b.o.pop(q, None)
            _day(b, q, **noi)
        for q in ((1, 1, -1), (2, 1, 1)):  # chặn đồ rơi lăn vào cụm mạch
            b.set(q, DE)
        b.hopper((1, -1, 1), "west")
        b.dispenser((0, 0, -1), "south", [(i, "bone_meal", 64) for i in range(9)])
        b.hopper((-1, 0, -1), "east")  # hút bột từ đường cấp phía trên
        b.set((-1, -1, 1), dat)        # nylium mồi, nằm dưới nước nên không bao giờ hoá netherrack

    # dispenser bón + rương bột xương. Trên mầm phải trống (bán kính 2) nếu không cây không mọc mà vẫn tốn bột,
    # nên đường cấp bột nằm ngang tầm mầm, rương đứng cách 3 ô
    b.dispenser((-1, 1, 0), "east", [(0, "bone_meal", 64)])
    if nether:  # có kính che ngay trên phễu
        b.set((-1, 0, 0), DE)
        b.set((-2, 0, -1), DE)
        b.hopper((-1, 1, -1), "south")
        b.hopper((-2, 1, -1), "east")
        b.hopper((-3, 1, -1), "east")
    else:
        # phễu hở miệng dưới tán cây hút cả khúc gỗ, que rơi trúng: dispenser đầy rác rồi thôi bón.
        # Đường bột chạy trong sàn, miệng phễu nào cũng bị khối đặc che, dropper quay lên đẩy vào dispenser (đuốc bên cạnh kích)
        b.hopper((-3, 1, -1), "down")
        b.hopper((-3, 0, -1), "east")
        b.hopper((-2, 0, -1), "east")
        b.hopper((-1, 0, -1), "south")
        b.set((-2, 1, -1), DE)
        b.set((-1, 1, -1), DE)
        b.dropper((-1, 0, 0), "up", [(i, "bone_meal", 64) for i in range(9)])
    # kho bột: 4 rương đôi đặt trên một hàng phễu, đủ khoảng 4 giờ chặt; file đổ sẵn đầy rương gần cây nhất
    if not nether:
        b.set((-3, 2, -1), DE)
    for z in range(-5, -1):
        b.hopper((-3, 1, z), "south")
        day = [(i, "bone_meal", 64) for i in range(27)] if z == -2 else []
        b.chest((-3, 2, z), "south", day, double_to=(-4, 2, z), items2=day)
    # rương mầm cho tay phụ (mod Stack Refill tự lấy từ túi đồ khi hết chồng). Đước và nấm tốn 300-500 mầm/giờ, loại khác mod tự trồng lại
    nhieu = 27 if nether or loai == "mangrove" else 9
    day = [(i, mam, 64) for i in range(nhieu)]
    if not doi:
        b.chest((3, 1, zd), "south", day, double_to=(4, 1, zd), items2=day if nhieu == 27 else [])

    # Chỗ đứng thấp nửa khối (máy cắt đá, KHÔNG dùng phiến: mod thấy phiến sát rễ là coi cây thuộc nhà, không đổ):
    # mắt lúc ngồi ở y=1,83 nên nhìn ngang là tia ngắm đi trên ngọn mầm mà dưới mọi lớp lá (y >= 2).
    # Tia chạm lá thì sau khi vỡ lá, chuột phải trúng thân cây làm rìu lột vỏ, mod không coi gỗ lột vỏ là cây nữa.
    # Đứng nửa khối không đặt được tấm ép nên dò người bằng dây bẫy ngang bụng.
    # Người treo máy bị mob xô (đã gặp khi thử: trôi khỏi hố, quầy đứng 7 phút). Hố phải sâu hơn bước chân 0,6 ở cả bốn phía.
    if loai == "mangrove":
        # chậu hoa cao 0,375: thành hố hơn 0,625 là đủ, không cần thêm khối chắn làm vướng rễ
        b.set((0, 0, zd), "flower_pot", replace=True)
        # tán và rễ đước rộng, mọc lấp cả hố lẫn lối bước vào: giữ chỗ bằng khối ánh sáng (cây không mọc vào, người đi xuyên)
        for q in ((0, 3, zd), (0, 2, zd + 1), (0, 3, zd + 1), (0, 2, zd + 2), (0, 3, zd + 2)):
            b.set(q, "light[level=15,waterlogged=false]")
    else:
        b.set((0, 0, zd), "stonecutter[facing=south]", replace=True)
        b.set((0, 1, zd - 1), "stonecutter[facing=south]")  # trước: cao 1,56, tia ngắm 1,83 đi trên
        b.set((0, 1, zd + 1), "stonecutter[facing=south]")  # sau: từ lối đi bước lên được, từ hố thì không
        for x in (-1, 1):
            b.set((x, 2, zd), "glass" if nether else DE)    # hai bên: chặn đầu nên không bước lên được
    b.set((0, 4, zd), DE)  # che trời ngay trên đầu: phantom chỉ tìm người thấy trời (treo máy quá 3 đêm không ngủ).
    # Cao 4 vì lúc bước qua khối chắn sau hố đầu người lên tới 3,4
    b.set((0, 1, zd), "tripwire[attached=true,disarmed=false,east=true,north=false,powered=false,south=false,west=true]")
    for x, h in ((-1, "east"), (1, "west")):
        b.set((x, 1, zd), f"tripwire_hook[attached=true,facing={h},powered=false]")
        b.set((2 * x, 1, zd), DE)
    _day(b, (-2, 1, zd + 1), north="side", south="side")
    b.set((-2, 0, zd + 1), DE)
    _lap(b, (-1, 0, zd + 1), "west")
    b.set((0, 0, zd + 1), DE)
    b.set((0, 2, zd), "light[level=15,waterlogged=false]")  # giữ chỗ cho đầu khi đứng thẳng (không cản người, không cản tia ngắm)
    # đồng hồ so sánh: chỉ chạy khi có người chạm dây
    b.set((0, 0, zd + 2), "comparator[facing=north,mode=subtract,powered=false]", be={"id": "minecraft:comparator", "OutputSignal": 0})
    b.set((0, 0, zd + 3), DE)
    for i in range(1, tang + 1):
        _lap(b, (i, 0, zd + 3), "west", tre)
        _lap(b, (i, 0, zd + 2), "east", tre)
    _day(b, (tang + 1, 0, zd + 3), west="side", north="side")
    _day(b, (tang + 1, 0, zd + 2), west="side", south="side")

    # Dây chạy sâu dưới sàn (y=-3): dây nằm ngay dưới ô nước thì nước tràn xuống cuốn mất.
    # Đồng hồ -> đuốc dưới (đảo) -> đế đuốc trên -> đuốc trên (đảo lại) -> khối sau dispenser.
    b.set((-2, -2, 0), "redstone_torch[lit=true]")
    b.set((-2, -3, 0), DE)
    b.set((-2, 0, 0), "redstone_torch[lit=false]")
    b.set((-2, -1, 0), DE)
    b.set((-2, 1, 0), DE)
    _day(b, (0, -1, zd + 3), west="side")
    _day(b, (-1, -2, zd + 3), east="up", west="side")
    _day(b, (-2, -3, zd + 3), east="up", north="side")
    for z in range(zd + 2, 0, -1):
        _day(b, (-2, -3, z), north="side", south="side")
    b.reserve((-1, -1, zd + 3), (-1, -1, zd + 3), "dây bậc thang đi qua")
    b.reserve((-2, -2, zd + 3), (-2, -2, zd + 3), "dây bậc thang đi qua")

    # nhánh rẽ từ dây khoá tổng (dây chính ở giữa lối đi, dựng trong may()): có điện thì đuốc dưới tắt, dispenser đứng yên
    for z in range(1, BUS_Z):
        _day(b, (-5, -3, z), north="side", south="side")
    _day(b, (-5, -3, 0), south="side", east="side")
    _day(b, (-4, -3, 0), east="side", west="side")
    _lap(b, (-3, -3, 0), "west")

    _bia(b, zd)
    if doi:
        # 2x2 cần đủ 4 mầm: mắt quan sát thấy thân đổi thì dropper nhả mầm cho mod nhặt trong 2 giây
        for mat, sau, huong in (((2, 1, 0), (3, 1, 0), "west"), ((2, 1, 1), (3, 1, 1), "west"),
                                ((0, 1, -2), (0, 1, -3), None), ((1, 1, -1), (1, 1, -2), "south")):
            if huong is None:
                continue
            b.set(mat, f"observer[facing={huong},powered=false]")
            b.dropper(sau, "down", [(i, mam, 64) for i in range(9)])
        b.set((-1, 1, 1), "observer[facing=east,powered=false]")
        # dropper thứ tư đặt trên khối, không đặt ngay sau mắt: chỗ đó sát khối kích dispenser nên nhịp đồng hồ nào cũng nhả một mầm
        # (đo được: phí 1.385 mầm/giờ, cạn rương sau 2 giờ)
        b.set((-2, 1, 1), DE)
        b.dropper((-2, 2, 1), "up", [(i, mam, 64) for i in range(9)])
        # mắt quan sát bắn 2-3 lần mỗi cây nên dropper vơi nhanh: rương mầm đứng cách thân 3 ô tiếp cho từng cái
        du = [(i, mam, 64) for i in range(27)]
        for phieu, huong in (((4, 1, 0), "west"), ((4, 1, 1), "west"), ((-3, 2, 1), "east"), ((1, 1, -3), "south")):
            b.hopper(phieu, huong)
        b.chest((4, 2, 0), "west", du, double_to=(4, 2, 1), items2=du)
        b.chest((-3, 3, 1), "south", du)
        b.chest((1, 2, -3), "south", du)

    # biển gắn mặt trước hai bên hố đứng
    duoc = loai == "mangrove"
    b.set((-3, 1, zd), DE)
    phai = ["tay phụ: trống", "(máy tự trồng)"] if doi else ["tay phụ: nấm" if nether else "tay phụ: mầm", "rương bên này"]
    b.sign((2, 1, zd + 1), ["QUẦY " + TEN[loai], "tay chính: rìu"] + phai, huong="south", glow=True)
    # cây 2x2: chuột phải lỡ lột vỏ một thân thì hai thân ngoài tầm ngắm kẹt lại mãi, nên chỉ dùng chuột trái
    trai = (["ngắm góc trên", "PHẢI khối nâu", "Shift + 2 chuột"] if duoc else
            ["nhìn ngang vào", "khối nâu, giữ", "Shift+trái thôi"] if doi else
            ["nhìn ngang vào", "khối nâu, giữ", "Shift + 2 chuột"])
    b.sign((-3, 1, zd + 1), ["Xuống hố đứng,"] + trai, huong="south", glow=True)
    b.sign((-5, 1, 3), ["BỘT XƯƠNG", "4 rương đôi", "phía sau,", "đổ khi vơi"], glow=True)

    # nền đỡ nước, rồi đỡ mọi dây/ray còn hở chân
    for x in range(-5, 6):
        for z in range(-5, 4):
            if (x, -1, z) not in b.trong:
                b.set((x, -1, z), DE, giu=True)
    for p, (ten, _) in sorted(b.o.items()):
        if ten.endswith(("redstone_wire", "repeater", "comparator", "torch", "rail")):
            b.set((p[0], p[1] - 1, p[2]), DE, giu=True)
    if nether:
        # nấm khổng lồ đẻ hàng chục khối bướu mỗi cây, ngập đường phễu. Bọc kính quanh thân, chỉ chừa một cột phía nam
        # cho ít bướu mọc (mod cần có "lá" mới coi là cây); bướu rơi trong cột đó xuống nước.
        for x in range(-3, 4):
            for z in range(-3, 4):
                if x:
                    b.set((x, 2, z), "glass", giu=True)
                for y in range(3, TRAN + 1):
                    if (x, z) not in ((0, 0), (0, 1)) and (x, y, z) != (0, 3, 3):  # chừa chỗ cho đầu người lúc bước vào hố
                        b.set((x, y, z), "glass", giu=True)
    # khoảng trời cho cây: dán vào là dọn sạch, không ai được đặt gì ở đây
    for x in range(-5, 6):
        for y in range(3, TRAN + 1):
            for z in range(-5, 4):
                if (x, y, z) not in b.o:
                    b.reserve((x, y, z), (x, y, z), "cây mọc")
    return b


def tre():
    """Tháp tre: mỗi tầng 2 luống đôi (vách kính ở giữa), mắt quan sát -> piston, phễu dưới từng gốc.
    Gốc (0,0,0) = đầu tây luống 1, lớp đất tầng thấp nhất. Đồ ra ở hai cột phễu (6,-5,0) và (6,-5,8)."""
    b = Build("thap-tre")
    nua = "smooth_stone_slab[type=top,waterlogged=false]"
    for k in range(TANG_TRE):
        y0 = 5 * k
        for zc in (0, 8):
            for x in range(14):
                for s in (-1, 1):
                    mat = "south" if s < 0 else "north"  # quay vào cây
                    b.set((x, y0, zc + s), "mud")
                    b.set((x, y0 + 1, zc + s), "bamboo[age=0,leaves=none,stage=0]")
                    b.set((x, y0 + 1, zc + 2 * s), DE)
                    b.set((x, y0 + 2, zc + 2 * s), f"piston[facing={mat},extended=false]")
                    b.set((x, y0 + 3, zc + 2 * s), f"observer[facing={mat},powered=false]")
                    b.set((x, y0 + 2, zc + 3 * s), DE)
                    _day(b, (x, y0 + 3, zc + 3 * s), east="side", west="side")
                    # tre rơi nằm trên bùn: phễu dưới bùn hút được (bùn thấp hơn khối đầy)
                    b.hopper((x, y0 - 1, zc + s), mat if x == 6 else ("east" if x < 6 else "west"))
                if x != 6:
                    # vách kính giữa hai gốc: đoạn tre gãy không văng ra khỏi lớp bùn có phễu bên dưới
                    b.set((x, y0, zc), DE)
                    for y in range(1, 4):
                        b.set((x, y0 + y, zc), "glass")
            for r in range(-1, 4):
                b.hopper((6, y0 + r, zc), "down")
            for x in (-1, 14):
                for y in range(1, 4):
                    for z in (zc - 1, zc, zc + 1):
                        b.set((x, y0 + y, z), "glass")
            for x in (2, 9, 12):
                b.set((x, y0 + 4, zc), "sea_lantern")  # tre cần sáng từ 9 trở lên mới lớn
    for zc in (0, 8):
        for y in range(-5, -1):
            b.hopper((6, y, zc), "down")

    # tắt máy: cấp điện cho mọi dây piston (piston đẩy ra, chiếm chỗ tre mọc). Thang dây trên bậc nửa khối đi lên,
    # cứ 11 bậc chèn một repeater lùi ra phía bắc.
    x, z, dem = -4, -6, 0
    nhanh = {5 * k + 3 for k in range(TANG_TRE)}
    b.set((x, -4, z), DE)
    _day(b, (x, -3, z), south="side", east="up")
    for y in range(-2, 5 * (TANG_TRE - 1) + 4):
        x = -7 - x
        b.set((x, y - 1, z), nua)
        _day(b, (x, y, z), east="side", west="side")
        dem += 1
        if y in nhanh:  # rẽ nhánh cho tầng này: repeater -> dây x=-2 -> repeater vào từng luống
            _lap(b, (x, y, z + 1), "north")
            duong = [(v, y, z + 2) for v in range(x, -1)] + [(-2, y, v) for v in range(z + 3, 12)]
            for p in duong:
                b.set((p[0], p[1] - 1, p[2]), DE, giu=True)
                if p == (-2, y, 4):
                    _lap(b, p, "north")
                else:
                    _day(b, p, north="side", south="side")
            b.set((x, y - 1, z + 1), DE, giu=True)
            for zr in (-3, 3, 5, 11):
                b.set((-1, y - 1, zr), DE, giu=True)
                _lap(b, (-1, y, zr), "west")
        if dem == 11:
            dem = 0
            b.set((x, y - 1, z - 1), DE)
            b.set((x, y - 1, z - 2), DE)
            _lap(b, (x, y, z - 1), "south")
            _day(b, (x, y, z - 2), south="side")
            z -= 2
    return b


def _bien(b, p, dong, rot=0):
    b.set((p[0], p[1] - 1, p[2]), DE, giu=True)
    b.sign(p, dong, rot=rot, glow=True)


def ap_nghi(b):
    """Đổi các ô mạch từ lúc BẬT sang lúc nghỉ (đã đọc từ game)."""
    for k, v in json.loads(NGHI.read_text(encoding="utf-8")).items():
        p = tuple(int(x) for x in k.split(","))
        cu, be = b.o.pop(p, None), b.be.pop(p, None)
        b.trong.pop(p, None)
        if v == "air":
            b.reserve(p, p, "lúc nghỉ để trống")
        else:
            b.set(p, v, be=be if cu and cu[0] == tach(v)[0] else None)


def tho_doi_go(b):
    """Dân đứng yên, bất tử, im. Thẻ "dqmay." (mod tự thêm mã máy lúc đặt) nên không bế, không bắt đi được."""
    for i, go in enumerate(GO_MOD):
        x = -10 + 2 * i
        b.villager((x, 1, THO_Z), "fletcher", level=5, noai=True, rot=180, name=f"Thợ đổi gỗ {i + 1}",
                   offers=[trade(("oak_log", 16), (t, 16), toi_da=999999, xp=0, he_so=0.0) for t in go])
        b.ent[-1]["nbt"].update(Invulnerable=Byte(1), Silent=Byte(1), Tags=["dqmay.go"])
    for x, chu in ((-11, ["THỢ ĐỔI GỖ", "16 gỗ sồi =", "16 gỗ lạ, đổi", "mãi không hết"]),
                   (-9, ["THỢ 1", "linh sam, thông", "phong, cọ, liễu", "và 5 loại nữa"]),
                   (-7, ["THỢ 2", "dừa, óc chó", "sồi trắng", "và 9 loại nữa"])):
        _bien(b, (x, 1, THO_Z), chu, rot=8)


def _snbt(v):
    if isinstance(v, dict):
        return "{" + ",".join(f"{k}:{_snbt(x)}" for k, x in v.items()) + "}"
    if isinstance(v, (list, tuple)):
        return "[" + ",".join(map(_snbt, v)) + "]"
    if isinstance(v, str):
        return json.dumps(v, ensure_ascii=False)
    duoi = {"Byte": "b", "Float": "f"}.get(type(v).__name__, "")
    return f"{int(v) if duoi == 'b' else v}{duoi}"


def lenh_them_goc(m, id_may="m8"):
    """Thêm góc thợ đổi gỗ vào máy gỗ ĐÃ đặt (không gỡ máy): lệnh toạ độ tuyệt đối theo vi-tri.json, chạy lại không nhân đôi dân."""
    goc = json.loads(Path(__file__).with_name("vi-tri.json").read_text(encoding="utf-8"))["go"]["goc"]
    lo, _ = m.bbox()
    that = lambda p: [goc[i] + p[i] - lo[i] for i in range(3)]
    o = sorted(p for p, (ten, _) in m.o.items() if ten.endswith("_sign") and p[2] == THO_Z and -12 < p[0] < -6)
    x, z = [that(p)[0] for p in o], that(o[0])[2]
    vung = f"{min(x)} {z} {max(x)} {z}"
    ra = [f"forceload add {vung}", "kill @e[type=minecraft:villager,tag=dqmay.go]"]
    for p in o:
        st = ghep(*m.o[p])
        chu = {k: v for k, v in m.be[p].items() if k != "id"}
        ra.append(f"setblock {' '.join(map(str, that(p)))} {st}{_snbt(chu)} keep") # keep: ô đã có khối của người chơi thì không đè
    dan = [e for e in m.ent if "dqmay.go" in e["nbt"].get("Tags", ())]
    for i, e in enumerate(dan, 1):
        nbt = {k: v for k, v in e["nbt"].items() if k != "Offers"} | {"Rotation": [Float(e["yaw"]), Float(0)], "Tags": [f"dqmay.{id_may}", "dqmay.go", f"dqmay.go.{i}"]}
        cho = " ".join(f"{goc[k] + e['pos'][k] - lo[k]:.1f}" for k in range(3))
        ra.append(f"summon minecraft:villager {cho} {_snbt(nbt)}")
        # mỗi trao đổi một dòng: gộp vào summon thì quá dài cho đường lệnh (rcon khoảng 1.400 byte)
        for t in e["nbt"]["Offers"]["Recipes"]:
            ra.append(f"data modify entity @e[type=minecraft:villager,tag=dqmay.go.{i},limit=1] Offers.Recipes append value {_snbt(t)}")
    ra.append(f"forceload remove {vung}")
    assert max(len(d.encode()) for d in ra) <= 1400, "lệnh quá dài"
    Path(__file__).with_name("them-goc-go.txt").write_text("\n".join(ra) + "\n", encoding="utf-8", newline="\n")
    return ra


def may(nghi=True):
    b = Build("may-go", author="the-darkness", desc="12 quầy gỗ + tháp tre, chung phòng kho 57 rương đôi")
    # quầy
    for hang, ds in enumerate((HANG_A, HANG_B)):
        for i, loai in enumerate(ds):
            b.put(quay(loai), (BUOC * i, 0, CACH * hang), rot=180 * hang)

    # Mỗi hàng quầy một dây chuyền và một kho riêng: hai người chặt ở hai hàng không giành nhau sức phễu
    for x in range(-5, X_KHO):
        b.hopper((x, -2, -4), "east")
    for z in range(-4, 6):
        b.hopper((X_KHO, -2, z), "south")
    for y in range(-2, -6, -1):
        b.hopper((X_KHO, y, 6), "down", replace=True)
    for z in (6, 7, 8):
        b.hopper((X_KHO, -6, z), "south")
    for x in range(-5, BUOC * 5 + 0):
        b.hopper((x, -2, CACH + 4), "east" if x < X_KHO_B else "west" if x > X_KHO_B else "north")
    for z in range(13, CACH + 4):
        b.hopper((X_KHO_B, -2, z), "north")
    for y in range(-2, -6, -1):
        b.hopper((X_KHO_B, y, 12), "down", replace=True)
    for z in (10, 11, 12):
        b.hopper((X_KHO_B, -6, z), "north")
    # ngả thứ hai của quầy đước
    x_d = BUOC * 5 + 5
    for y in range(-2, -6, -1):
        b.hopper((x_d, y, CACH + 4), "down")
    for z in (20, 21, 22):
        b.hopper((x_d, -6, z), "north")

    # tháp tre, đổ về cùng đường
    doi = b.put(tre(), (X_TRE, 0, 0))
    # tre có kho lọc riêng (3 rương đôi + bộ huỷ) trong cùng phòng: bộ lọc gỗ chỉ nuốt 9.000 món/giờ, để dành cho gỗ
    x_cot = X_TRE + 6
    for z in range(0, 9):
        b.hopper((x_cot, -6, z), "south")
    for x in range(X_TRE + 4, x_cot + 1):
        b.hopper((x, -6, 9), "west")
    b.put(modun.kho_loc(["bamboo"], tang=3), (X_TRE + 3, -6, 9), rot=180)

    # kho gỗ: mỗi loại một cột lọc 3 rương đôi, cột cuối nhận đồ còn lại (mầm, que, táo...); tràn thì huỷ vào vạc lava
    ten = lambda t: t + ("_stem" if t in ("crimson", "warped") else "_log")
    b.put(modun.kho_loc([ten(t) for t in HANG_A] + [None], tang=3), (X_KHO, -6, 9), rot=180)
    b.put(modun.kho_loc([ten(t) for t in HANG_B] + ["mangrove_roots", None], tang=3), (X_KHO_B, -6, 9), rot=180)
    b.put(modun.kho_loc(["mangrove_log", "mangrove_roots", None], tang=3), (x_d, -6, 19), rot=180)
    b.buoc.clear()

    # dây khoá tổng giữa lối đi (y=-3) và cần gạt
    # repeater mỗi 11 ô; nhánh hàng A (x % 11 = 6) rẽ lên bắc, hàng B (x % 11 = 5) rẽ xuống nam
    for x in range(-7, X_TRE - 3):
        if x % BUOC == 3:
            _lap(b, (x, -3, BUS_Z), "west")
            continue
        noi = dict(east="side", west="side")
        if x % BUOC == 5 and x <= BUOC * 5 + 5:
            noi["south"] = "side"
        if (x % BUOC == 6 and x <= BUOC * 5 - 5) or x == X_TRE - 4:
            noi["north"] = "side"
        _day(b, (x, -3, BUS_Z), **noi)
    for z in range(BUS_Z - 1, -6, -1):
        if z in (BUS_Z - 1, -4):
            _lap(b, (X_TRE - 4, -3, z), "south")
        else:
            _day(b, (X_TRE - 4, -3, z), north="side", south="side")
    b.set((-12, 0, BUS_Z), DE)
    b.set(CAN, "lever[face=floor,facing=east,powered=true]")  # mạch dựng lúc BẬT, ap_nghi() đưa về TẮT
    b.set((-11, 0, BUS_Z), "redstone_wall_torch[facing=east,lit=false]")
    b.set((-11, 1, BUS_Z), "light_gray_carpet")  # đuốc nằm trong lỗ sâu 2 khối cạnh cần gạt: không đậy thì người rơi xuống là kẹt
    _day(b, (-11, -1, BUS_Z), east="side")
    _day(b, (-10, -2, BUS_Z), east="side", west="up")
    _day(b, (-9, -3, BUS_Z), east="side", west="up")
    _lap(b, (-8, -3, BUS_Z), "west")
    b.reserve((-10, -1, BUS_Z), (-10, -1, BUS_Z), "dây bậc thang")
    b.reserve((-9, -2, BUS_Z), (-9, -2, BUS_Z), "dây bậc thang")

    # Đèn hiệu Hồi máu: mod tính 0,025 điểm mệt mỗi khúc gỗ nên treo khoảng 40 phút là đói lả, độ khó Hard thì chết đói (đã gặp khi thử).
    # Hồi máu I (1 máu/50 tick) nhanh hơn chết đói (1 máu/80 tick). Cột sáng đi lên qua kính giữa lối đi.
    xd, zd = 15, BUS_Z
    for k in range(4):
        b.fill((xd - 4 + k, -11 + k, zd - 4 + k), (xd + 4 - k, -11 + k, zd + 4 - k), "iron_block")
    b.set((xd, -7, zd), "beacon", be={"id": "minecraft:beacon", "primary_effect": "minecraft:haste", "secondary_effect": "minecraft:regeneration"})
    b.set((xd, -4, zd), "glass")
    b.set((xd, 0, zd), "glass")
    b.reserve((xd, 1, zd), (xd, TRAN, zd), "cột sáng đèn hiệu")

    # linh kiện nằm chìm trong lối đi: trải thảm lên cho khỏi thụt chân
    for (x, y, z), (ten, _) in sorted(b.o.items()):
        if y == 0 and 4 <= z <= CACH - 4 and ten.endswith(("redstone_wire", "repeater", "comparator")):
            b.set((x, 1, z), "light_gray_carpet", giu=True)

    # đỡ dây còn hở, lối đi, thang xuống kho
    for p, (ten, _) in sorted(b.o.items()):
        if ten.endswith(("redstone_wire", "repeater", "comparator")):
            q = (p[0], p[1] - 1, p[2])
            if q not in b.trong:
                b.set(q, DE, giu=True)
    for x in range(-12, X_KHO + 1):
        for z in range(4, CACH - 3):
            if (x, 0, z) not in b.trong:
                b.set((x, 0, z), "sea_lantern" if x % 5 == 0 and z in (7, 11) else DE, giu=True)
    for y in range(-11, 1):
        b.set((29, y, 5), DE, replace=True)
        b.set((30, y, 5), "ladder[facing=east,waterlogged=false]", replace=True)
    for x in range(18, X_TRE + 5):
        for z in range(3, 7):
            b.set((x, -12, z), "sea_lantern" if x % 4 == 0 and z == 4 else DE, giu=True)
    for x in range(48, X_KHO + 1):  # lối vòng sang kho đước
        for z in range(14, 17):
            b.set((x, -12, z), "sea_lantern" if x % 4 == 0 and z == 15 else DE, giu=True)
    b.set((30, -12, 5), DE, giu=True)
    for x in range(-12, X_TRE + 15):
        for z in range(-12, CACH + 7):
            b.set((x, -12, z), "smooth_stone_slab[type=bottom,waterlogged=false]", giu=True)  # quái không sinh trên nửa khối
    _bien(b, (-12, 1, BUS_Z + 1), ["CÔNG TẮC TỔNG", "Đang gạt = BẬT", "Gạt lại = TẮT", ""], rot=4)
    _bien(b, (28, 1, 5), ["KHO GỖ + TRE", "xuống thang", "cạnh biển này", ""], rot=0)
    _bien(b, (X_KHO, 1, 8), ["THÁP TRE", "tự chạy, chỉ", "cần đứng gần", ""], rot=12)

    # rương rìu ở đầu lối đi
    phep = {"minecraft:enchantments": {"minecraft:efficiency": 5, "minecraft:unbreaking": 3}}
    b.chest((-12, 1, 7), "east", [(i, "diamond_axe", 1, phep) for i in (0, 1)])
    _bien(b, (-12, 1, 6), ["RÌU", "2 rìu kim cương", "dùng chung", "cất lại đây"], rot=4)

    # tán, rễ, dây của cây đước vươn quá mép nam: chừa 2 hàng trống trong hộp để gỡ máy thì dọn được
    for x in range(48, 64):
        for y in range(-1, TRAN + 1):
            for z in range(CACH + 6, CACH + 9):
                if (x, y, z) not in b.o:
                    b.reserve((x, y, z), (x, y, z), "cây đước mọc lấn")
    tho_doi_go(b)
    if nghi:
        ap_nghi(b)
    return b


def doc_nghi(host):
    """Dán mạch đang BẬT lên máy thử, gạt tắt bằng cần, đợi yên, ghi các ô mạch đổi trạng thái vào NGHI."""
    import thu
    m = may(nghi=False)
    ban = thu.May(host).san_sang("that").dat(m, (5000, 150, 5000))
    ban.bat(CAN, False)
    ban.sprint(400)
    that = ban.quet()
    that = {ban.v(q): v for q, v in that.items()}
    mach = {"powered", "power", "lit", "extended", "locked", "enabled", "triggered"}
    doi_cho = {"minecraft:piston_head", "minecraft:ancient_debris"}  # khối mà piston làm hiện ra, biến mất, đổi chỗ
    ra, la = {}, []
    for p in sorted(set(m.o) | set(that)):
        cu, moi = m.o.get(p), that.get(p)
        if cu and moi and cu[0] == moi[0]:
            pr = {**cu[1], **{k: v for k, v in moi[1].items() if k in mach and k in cu[1]}}
            if pr != cu[1]:
                ra[",".join(map(str, p))] = ghep(cu[0], pr)
        elif (cu and cu[0] in doi_cho) or (moi and moi[0] in doi_cho):
            ra[",".join(map(str, p))] = ghep(moi[0], moi[1]) if moi else "air"
        elif not any(v and v[0] == "minecraft:water" for v in (cu, moi)):
            la.append((p, cu and ghep(*cu), moi and ghep(moi[0], moi[1])))
    print(f"ô đổi lúc nghỉ: {len(ra)}; khác lạ (không ghi): {len(la)}", *la[:15], sep="\n  ")
    NGHI.write_text(json.dumps(ra, indent=0) + "\n", encoding="utf-8", newline="\n")
    ban.bo_bot()


# Số đo bằng client thật giữ phím (rìu netherite Hiệu suất V, đủ mod), khúc/giờ (số tick đo): dương 7220 (9000), anh đào 6240 (3600),
# sồi nhạt 6030 (9900), sồi đen 5820 (9900), đước 5570 (25300) kèm khoảng 8000 rễ, vân lam 5410 (8100), sồi 5360 (4500), đỏ thẫm 5180 (16200),
# rừng rậm 4630 (9000), vân sam 4020 (3600), keo 3990 (3600), bạch dương 3720 (4500); tre chạy kèm 5930 (111000).
# Số đo bằng client thật giữ phím (rìu netherite Hiệu suất V, đủ mod), khúc/giờ (số tick đo): dương 7220 (9000), anh đào 6240 (3600),
# sồi nhạt 6030 (9900), sồi đen 5820 (9900), đước 5570 (25300) kèm khoảng 8000 rễ, vân lam 5410 (8100), sồi 5360 (4500), đỏ thẫm 5180 (16200),
# rừng rậm 4630 (9000), vân sam 4020 (3600), keo 3990 (3600), bạch dương 3720 (4500); tre chạy kèm 5930 (111000).
NANG_SUAT = ("Một người chặt được khoảng 3.700 đến 7.200 khúc gỗ mỗi giờ tùy loại gỗ; tháp tre tự chạy thêm khoảng 5.900 tre mỗi giờ. "
             "Gỗ của mod (22 loại) thì đem gỗ sồi đổi ở thợ đổi gỗ, 16 đổi 16.")
CACH_DUNG = (
    "1) Cần gạt tổng ở đầu tây lối đi: đặt xong máy đang TẮT, gạt cần để chạy, gạt lại để tắt (quầy đứng, tre ngừng lớn). "
    "2) Chọn quầy, lấy mầm (nấm) ở rương cạnh hố đứng: một chồng để tay phụ, vài chồng nữa bỏ trong túi (mod Stack Refill tự lấy thêm; "
    "không có mod thì hết 64 mầm phải tự nạp). Tay chính cầm rìu: rương RÌU ở đầu lối đi có 2 rìu kim cương Hiệu suất V, Không vỡ III "
    "(theo công thức đào thì chặt nhanh bằng netherite, netherite chỉ bền hơn). "
    "3) Đi thẳng tới quầy, bước qua khối chắn là tụt xuống hố (ra thì nhảy lùi); nhìn ngang vào nửa trên khối nâu (ancient debris) phía sau mầm, tâm ngắm nằm TRÊN ngọn mầm. "
    "Quầy đước: đi tới sát mép trước của hố (xa hơn là không với tới), ngắm góc trên bên PHẢI của khối nâu để tâm không chạm cây mầm. "
    "4) Giữ Shift + chuột trái + chuột phải. RIÊNG sồi đen, sồi nhạt: tay phụ để trống, chỉ giữ Shift + chuột trái (chuột phải lỡ lột vỏ thân là cây kẹt). Quầy sồi đen, sồi nhạt đứng hẳn: chặt sạch cây dở, xem rương mầm còn không, rồi tự trồng lại 4 mầm. Muốn rảnh tay: Options > Controls đặt Sneak, Attack, Use thành Toggle, bấm mỗi phím một lần rồi để yên "
    "(F3+P để ra cửa sổ khác mà game không dừng). Rời hố là quầy tự dừng. "
    "Đói không chết: đèn hiệu dưới lối đi cho Hồi máu. "
    "5) Bột xương: 4 rương đôi sau quầy, file đổ sẵn 1 rương đôi, đầy cả 4 đủ khoảng 4 giờ (sồi, bạch dương bón nhanh gấp rưỡi nên hơn 2 giờ). "
    "Sồi đen, sồi nhạt còn tốn khoảng 1.000 mầm/giờ: 3 chỗ rương mầm quanh cây đổ sẵn đủ khoảng 6 giờ (ước tính), vơi thì đổ thêm. "
    "6) Rìu gần hỏng thì mod thôi đổ cây (không làm vỡ rìu): khoảng 6.000 khúc mỗi rìu kim cương, 8.000 khúc mỗi rìu netherite (ước tính theo độ bền), nên có Sửa chữa hoặc rìu dự phòng. "
    "7) Kho ở tầng dưới, xuống bằng thang giữa lối đi: hàng bắc, hàng nam mỗi hàng một kho, đước có thêm kho riêng, tre riêng; đầy thì đồ thừa rơi vào lava. "
    "Hai người chặt cùng lúc thì mỗi người một hàng. 8) Tháp tre ở đầu đông tự chạy khi có người trong tầm 96 khối. "
    "9) Muốn gỗ lạ (linh sam, phong, cọ, dừa, sồi trắng...): ở đầu tây lối đi có 2 thợ đổi gỗ, bấm chuột phải vào thợ, "
    "đưa 16 gỗ sồi lấy 16 gỗ lạ, đổi bao nhiêu lần cũng được.")
YEU_CAU = ("Thế giới thường, ngoài trời. Khoảng trống 94 x 43 x 39 (đông-tây x cao x bắc-nam), máy tự dọn khi dán. Đặt góc thấp nhất "
           "ngay trên mặt đất: kho ở sát đất, sàn quầy cao hơn 12 khối. Cả máy nằm trong tầm mô phỏng 6 chunk của một người đứng ở quầy. "
           "Không đặt ván, phiến, bậc thang, cửa, cửa sập sát cây hay rễ: mod tưởng cây dính vào nhà nên không đổ.")
CACH_DAN = ("Dán tay: chép go.nbt vào world/generated/thu/structure/, chạy /place template thu:go <x> <y> <z>, "
            "xoá hai xe phễu (/kill @e[type=minecraft:hopper_minecart,distance=..100]) rồi chạy lại đúng lệnh đó một lần nữa "
            "(lượt đầu dây redstone có thể rụng). Chép đè bản cũ cùng tên thì khởi động lại server trước, server nhớ mẫu cũ.")


def xuat(m, mspt=3.2):
    ra = Path(__file__).resolve().parent / "ra"
    ra.mkdir(exist_ok=True)
    m.litematic(ra / "go.litematic")
    m.structure(ra / "go.nbt")
    lo, _ = m.bbox()
    goc = lambda p: [a - b for a, b in zip(p, lo)]
    (ra / "go.json").write_text(json.dumps({
        "ten": "go", "chieu": "overworld", "kichThuoc": list(m.size()),
        "choDung": goc((0, 1, 7)), "congTac": goc((-12, 1, BUS_Z)), "kho": goc((X_KHO - 2, -11, 5)),
        "yeuCauCho": YEU_CAU, "nangSuat": NANG_SUAT, "msptThem": mspt, "cachDung": CACH_DUNG + " " + CACH_DAN,
    }, ensure_ascii=False, indent=1), encoding="utf-8")
    return ra


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    if "--nghi" in sys.argv:
        doc_nghi(sys.argv[1])
    m = may()
    if len(sys.argv) > 1 and "--nghi" not in sys.argv:
        import thu
        ban = thu.May(sys.argv[1]).san_sang().dat(m, (0, 70, 0))
        print("khác bản vẽ (trước khi chốt):", len(ban.so_khoi()))
        print("đã chốt hướng nối:", ban.chot_state())
    print(m.stats())
    print("đã xuất:", xuat(m))
    print("lệnh thêm góc thợ đổi gỗ tại chỗ:", len(lenh_them_goc(m)))
