"""Mô-đun dùng chung cho các máy farm. Mỗi hàm trả về một Build có gốc (0,0,0); ghép bằng b.put(m, at, rot).
put() trả hàm đổi toạ độ mô-đun -> toạ độ máy, dùng nó để nối dây/hopper vào đúng cổng ghi trong docstring.
Kho, lọc, nén lấy hình học từ máy XP piglin đã chạy thật (Raw-Master/_inbox/farm-xp-26.4/nguon/kho.py)."""
from build import Build, Loi

DE = "smooth_stone"  # khối đỡ linh kiện


def _day(b, p, power=0, **noi):
    """Dây redstone; noi: north='side'|'up'."""
    st = {h: noi.get(h, "none") for h in ("north", "south", "east", "west")}
    b.set(p, "redstone_wire[" + ",".join(f"{k}={v}" for k, v in st.items()) + f",power={power}]")


def _lap(b, p, vao, delay=1):
    """Repeater: vao = hướng tín hiệu đi VÀO (đúng nghĩa thuộc tính facing của game), ra phía ngược lại."""
    b.set(p, f"repeater[facing={vao},delay={delay},locked=false,powered=false]")


def _so_sanh(b, p, vao, ra_tin=0, mode="compare"):
    b.set(p, f"comparator[facing={vao},mode={mode},powered={'true' if ra_tin else 'false'}]", be={"id": "minecraft:comparator", "OutputSignal": ra_tin})


def cong_tac():
    """Công tắc tổng: đèn redstone ở (0,0,0), cần gạt đặt trên đèn (0,1,0). Đèn sáng = máy BẬT; mặc định TẮT.
    Cổng ra: chính khối đèn là khối được cấp nguồn mạnh -> đặt dây, repeater hay comparator sát 4 cạnh hoặc dưới đèn để đọc.
    Muốn "tắt = khoá" (khoá hopper, dừng clock) thì cho tín hiệu này đi qua đuốc đảo, hoặc dùng đèn làm nguồn của dong_ho()."""
    b = Build("cong-tac")
    b.set((0, 0, 0), "redstone_lamp[lit=false]")
    b.set((0, 1, 0), "lever[face=floor,facing=north,powered=false]")
    return b


def dong_ho(tang=1, tre=1):
    """Đồng hồ bật/tắt được: chỉ chạy khi phía TÂY của comparator ở (0,0,0) có nguồn (đặt đèn cong_tac ở (-1,0,0)).
    Tắt nguồn là đứng hẳn, không tốn cập nhật. Cổng ra: khối (1,0,0) nhấp nháy; dây/repeater sát nó (bắc, đông, trên) nhận xung.
    Chu kỳ = 4 + 8*tang*tre tick game (tre 1..4; tang = số repeater mỗi nhánh): (1,1)=12, (1,4)=36, (3,4)=100."""
    b = Build("dong-ho")
    b.fill((0, -1, 0), (1, -1, tang + 1), DE)
    _so_sanh(b, (0, 0, 0), "west", mode="subtract")
    b.set((1, 0, 0), DE)
    for i in range(1, tang + 1):
        _lap(b, (1, 0, i), "north", tre)  # nhánh đi ra
        _lap(b, (0, 0, i), "south", tre)  # nhánh quay về, đâm vào cạnh comparator
    _day(b, (1, 0, tang + 1), north="side", west="side")
    _day(b, (0, 0, tang + 1), north="side", east="side")
    return b


def huy_tran():
    """Huỷ đồ tràn, không tốn gì khi rỗng: hopper đẩy vào dropper (0,0,0) từ phía tây (hoặc bắc/trên), dropper nhả thẳng vào vạc lava.
    Đồng hồ comparator trừ chỉ chạy khi dropper còn đồ. Nuốt 6.000 món/giờ (chu kỳ 12 tick), THẤP hơn một hopper (9.000):
    làn nào thừa nhiều hơn thế thì chia làn. Bản 8 tick đã thử bỏ: dropper đầy (tín hiệu > 13) là đồng hồ kẹt vĩnh viễn.
    Vạc phải sát ngay dưới dropper: chừa một ô hở thì đồ văng lên miệng vạc, không cháy."""
    b = Build("huy-tran")
    b.dropper((0, 0, 0), "down")
    b.set((0, -1, 0), "lava_cauldron")
    b.set((0, -2, 0), DE)
    for p in ((1, -1, 0), (2, -1, 0), (2, -1, 1), (1, -1, 1), (2, -1, 2), (1, -1, 2), (0, -1, 2), (0, -1, 1)):
        b.set(p, DE, giu=True)
    _so_sanh(b, (1, 0, 0), "west", mode="subtract")
    b.set((2, 0, 0), DE)
    _lap(b, (2, 0, 1), "north")
    _day(b, (2, 0, 2), north="side", west="side")
    _day(b, (1, 0, 2), north="side", east="side", west="side")
    _lap(b, (1, 0, 1), "south")  # cạnh comparator nhận đủ 15 >= mọi mức đầy của dropper, nên không bao giờ kẹt
    _day(b, (0, 0, 2), north="side", east="side")
    _day(b, (0, 0, 1), north="side", south="side")
    b.step("Đổ 1 xô lava vào vạc của bộ huỷ đồ tràn")
    return b


def _cot_loc(b, u, item, ms):
    """Một làn lọc dưới hopper chính (u,0,0): hopper lọc (u,-1,0), hopper đáy (u,-2,0) bị đuốc khoá."""
    b.filter((u, -1, 0), "north", item, ms=ms)
    b.hopper((u, -2, 0), "south", locked=True)
    _so_sanh(b, (u, -1, -1), "south", 2)
    for p in ((u, -2, -1), (u, -2, -2), (u, -2, -3), (u, -3, -4), (u, -4, -3), (u, -3, -2)):
        b.set(p, DE)
    _day(b, (u, -1, -2), 2, north="side", south="side")
    _day(b, (u, -1, -3), 1, north="side", south="side")
    _day(b, (u, -2, -4), 0, north="side", south="up")
    _lap(b, (u, -3, -3), "north")
    b.set((u, -3, -1), "redstone_wall_torch[facing=south,lit=true]")


def kho_loc(loai, tang=5, huy=True):
    """Kho cột + bộ lọc nhiều loại. loai = danh sách id vật phẩm (hoặc (id, cỡ_chồng) cho món xếp 16);
    None ở CUỐI = cột "còn lại" không lọc. 5 loại x 5 tầng = 25 rương đôi.
    Cổng vào: hopper (0,0,0) - cho đồ rơi từ trên, hoặc chĩa hopper vào nó. Dây chuyền chạy sang đông (+x), rương quay mặt về nam.
    Chiếm x 0..2n+3, y -(2+tang)..0, z -4..2. Đồ không khớp hay cột đầy thì trôi tới bộ huỷ (huy=False: hopper cuối để hở)."""
    n = len(loai)
    if None in loai[:-1]:
        raise Loi("cột None (nhận tất cả) phải đứng cuối")
    b = Build("kho-loc")
    for x in range(2 * n + 1):
        b.hopper((x, 0, 0), "east")
    for i, item in enumerate(loai):
        u = 1 + 2 * i
        if item is None:
            b.hopper((u, -1, 0), "down")
            b.hopper((u, -2, 0), "south")
        else:
            ten, ms = item if isinstance(item, tuple) else (item, 64)
            _cot_loc(b, u, ten, ms)
        b.hopper((u, -2, 1), "down")
        for y in range(-3, -3 - tang, -1):
            b.hopper((u, y, 1), "south")
            b.chest((u, y, 2), "south", double_to=(u + 1, y, 2))
    if huy:
        b.put(huy_tran(), (2 * n + 1, 0, 0))
    b.step("Nạp mẫu lọc: mỗi hopper lọc đủ số mẫu ở ô 1 + 4 vật lót đã đổi tên ở 4 ô còn lại")
    return b


def nen_crafter(so_o=9, ra="down"):
    """Nén bằng crafter: cho nguyên liệu vào từ hopper đặt ở (0,1,0) chĩa xuống;
    đủ so_o ô thì tự chế (9 = khối 3x3, 4 = 2x2), crafter nhả thành phẩm sang đông vào hopper (1,0,0) chĩa `ra`.
    KHÔNG đặt hopper ngay dưới crafter: nó hút mất nguyên liệu trước khi kịp đủ ô.
    Composter đầy (tín hiệu 8) làm ngưỡng cho comparator trừ. Chiếm x -2..1, y -1..0, z -2..2."""
    if so_o not in (9, 4):
        raise Loi("so_o là 9 hoặc 4")
    b = Build("nen")
    b.crafter((0, 0, 0), "east_up", disabled=() if so_o == 9 else (2, 5, 6, 7, 8))  # ô khoá cũng tính vào tín hiệu nên ngưỡng vẫn là 8
    b.hopper((1, 0, 0), ra)
    _so_sanh(b, (-1, 0, 0), "east", mode="subtract")
    _so_sanh(b, (-1, 0, -1), "north", 8)
    b.set((-1, 0, -2), "composter[level=8]")
    for x, z in ((-1, 0), (-1, -1), (-2, 0), (-2, 1), (-2, 2), (-1, 2), (0, 2), (0, 1)):
        b.set((x, -1, z), DE)
    _day(b, (-2, 0, 0), east="side", south="side")
    _lap(b, (-2, 0, 1), "north")
    _day(b, (-2, 0, 2), east="side", north="side")
    _day(b, (-1, 0, 2), east="side", west="side")
    _day(b, (0, 0, 2), west="side", north="side")
    _day(b, (0, 0, 1), north="side", south="side")
    b.step("Làm đầy composter của cụm nén (bỏ đồ ủ tới khi có chấm trắng)")
    return b


def xa_nuoc(cot, huong="south"):
    """Dàn nước: `cot` dispenser có xô nước ở (0..cot-1, 0, 0) quay `huong`, dây redstone nằm trên nóc.
    Cổng vào: dây ở (-1,1,0) hoặc bất kỳ nguồn nào đẩy vào đầu dây (0,1,0). Xung lẻ đổ nước, xung chẵn hút lại
    -> nối với dong_ho() là xả theo nhịp. Một dây tối đa 15 cột."""
    if not 1 <= cot <= 15:
        raise Loi("một dây redstone chỉ tới được 15 cột")
    b = Build("xa-nuoc")
    ca = "south" if huong in ("north", "south", "up", "down") else "west"
    for i in range(cot):
        p = (i, 0, 0) if ca == "south" else (0, 0, i)
        b.dispenser(p, huong, [(4, "water_bucket", 1)])
        noi = {"west": "side", "east": "side"} if ca == "south" else {"north": "side", "south": "side"}
        _day(b, (p[0], 1, p[2]), **noi)
    b.step("Kiểm từng dispenser có 1 xô nước")
    return b
