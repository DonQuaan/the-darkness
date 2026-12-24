#!/usr/bin/env python3
"""Máy dump cát / cát đỏ / sỏi: 57.600 món/giờ, 30 rương đôi, không hopper, không thực thể đồ rơi.
    python tools/litematic/may_cat.py            # ghi datapack datapacks/mayfarm + ra/cat.{litematic,nbt,json}
    python tools/litematic/may_cat.py h3         # thêm: dán lên máy thử và chấm ĐẠT/HỎNG
Vì sao không dùng duper qua cổng End: bản gốc vẫn ở lại Overworld, bản nhân ra luôn hiện ở chiều kia (End),
một file dán ở Overworld không gom được nó. Máy này tạo đồ bằng /loot (đặc quyền quản trị), nhìn vẫn như cái máy:
đồng hồ = command block lặp chỉ chạy khi gạt cần; bụi cát đổ trong ống kính; đồ nạp thẳng vào rương đúng loại."""
import json
import sys
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
from build import Build, Byte

GOI = DAY.parent.parent / "datapacks" / "mayfarm"
NHIP, ME = 80, 64  # mỗi NHIP tick một mẻ ME món -> 64 * 72000/80 = 57.600/giờ
# (mã, vật phẩm, tên biển, khối trụ, nửa phiến đầu dãy)
LOAI = (("cat", "sand", "CÁT", "cut_sandstone", "smooth_sandstone_slab"),
        ("do", "red_sand", "CÁT ĐỎ", "cut_red_sandstone", "smooth_red_sandstone_slab"),
        ("soi", "gravel", "SỎI", "stone_bricks", "stone_brick_slab"))
MOC = (7, 0, -1)     # ô đặt marker: mọi lệnh tính toạ độ ^ từ đây nên xoay máy vẫn đúng (đừng lật gương)
HIEN = (7, 10, -1)   # khối mẫu trên đỉnh ống: nó là "loại đang chọn" (mỗi máy tự nhớ, khởi động lại không mất)
GAT, LAP = (15, 1, 1), (15, 1, -1)
RONG, CAO = 4, 5     # mỗi loại: 2 rương đôi ngang x 5 tầng


def cho(p):
    """Toạ độ bản vẽ -> toạ độ cục bộ so với marker."""
    return " ".join(f"^{a - b}" if a != b else "^" for a, b in zip(p, MOC))


def nua_ruong(i):
    return [(1 + 5 * i + x, y, 0) for y in range(CAO) for x in range(RONG)]


def goi_marker(ham):
    return f"execute as @e[type=marker,tag=mf_cat,distance=..12,sort=nearest,limit=1] at @s rotated as @s run function mayfarm:cat/{ham}"


def datapack():
    """Trả {đường dẫn trong gói: nội dung}."""
    ra = {}
    chay = ["# Chạy mỗi tick khi cần gạt bật; @s = marker của máy", "scoreboard players add @s mf_cat 1",
            f"execute if score @s mf_cat matches {NHIP}.. run function mayfarm:cat/me"]
    me = ["scoreboard players set @s mf_cat 0"]
    for i, (ma, vat, *_) in enumerate(LOAI):
        chay.append(f'execute if block {cho(HIEN)} minecraft:{vat} run particle minecraft:falling_dust{{block_state:"minecraft:{vat}"}} {cho((7, 7, -1))} 0.15 1.2 0.15 0 2')
        me.append(f"execute if block {cho(HIEN)} minecraft:{vat} run function mayfarm:cat/nap_{ma}")
        nap = [f"# Nạp một mẻ vào nửa rương đầu tiên còn nhận được; đầy hết thì mẻ bị huỷ (đó là đồ thừa)",
               "scoreboard players set #xong mf_cat 0"]
        for p in nua_ruong(i):
            dem = f"execute if score #xong mf_cat matches 0 store result score {{}} mf_cat if items block {cho(p)} container.* minecraft:{vat}"
            nap += [dem.format("#a"),
                    f"execute if score #xong mf_cat matches 0 run loot insert {cho(p)} loot mayfarm:cat/{ma}",
                    dem.format("#b"),
                    "execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1"]
        nap.append(f"execute if score #xong mf_cat matches 1 run playsound minecraft:block.{'gravel' if ma == 'soi' else 'sand'}.fall block @a {cho((7, 6, -1))} 0.6 0.8")
        ra[f"data/mayfarm/function/cat/nap_{ma}.mcfunction"] = "\n".join(nap) + "\n"
        ra[f"data/mayfarm/function/cat/chon_{ma}.mcfunction"] = "".join(
            f"setblock {cho((HIEN[0] + k, *HIEN[1:]))} minecraft:{vat}\n" for k in (0, 1))
        ra[f"data/mayfarm/loot_table/cat/{ma}.json"] = json.dumps({"pools": [{"rolls": 1, "entries": [
            {"type": "minecraft:item", "name": f"minecraft:{vat}", "modifier": [{"type": "minecraft:set_count", "count": ME}]}]}]}, indent=1) + "\n"
    ra["data/mayfarm/function/cat/chay.mcfunction"] = "\n".join(chay) + "\n"
    ra["data/mayfarm/function/cat/me.mcfunction"] = "\n".join(me) + "\n"
    return ra


def ghi_datapack():
    mc = GOI / "pack.mcmeta"  # gói dùng chung với máy khác: có rồi thì không đè
    if not mc.exists():
        mc.parent.mkdir(parents=True, exist_ok=True)
        mc.write_text(json.dumps({"pack": {"description": "May farm DQ", "min_format": [129, 0], "max_format": [129, 0]}}, indent=1) + "\n", encoding="utf-8")
    for ten, chu in datapack().items():
        f = GOI / ten
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_bytes(chu.encode("utf-8"))


def lenh(b, p, khoi, cau):
    b.set(p, f"{khoi}[facing=south,conditional=false]", be={"id": "minecraft:command_block", "Command": cau, "auto": Byte(0),
                                                            "powered": Byte(0), "conditionMet": Byte(0), "TrackOutput": Byte(0)})


def may():
    b = Build("cat", author="the-darkness", desc="Máy dump cát, cát đỏ, sỏi 57.600/giờ")
    b.fill((-1, -1, -2), (16, -1, 3), "smooth_stone")
    for i, (ma, vat, ten, tru, phien) in enumerate(LOAI):
        x0 = 1 + 5 * i
        for x in (x0, x0 + 2):
            for y in range(CAO):  # quay mặt nam: nửa "left" có bạn ở phía tây
                b.chest((x + 1, y, 0), "south", double_to=(x, y, 0))
        for x in range(x0, x0 + RONG):
            b.set((x, CAO, 0), f"{phien}[type=bottom]")  # phiến nửa: rương tầng trên vẫn mở được
        b.sign((x0 + 1, CAO, 1), ["", ten, "10 rương đôi"], huong="south")
        # nút chọn loại nằm trên trụ bên trái mỗi dãy
        lenh(b, (x0 - 1, 1, 0), "command_block", goi_marker(f"chon_{ma}"))
        b.set((x0 - 1, 1, 1), "stone_button[face=wall,facing=south,powered=false]")
        b.sign((x0 - 1, 2, 1), ["Bấm nút dưới", "để lấy", ten], huong="south")
    for x, tru in zip((0, 5, 10, 15), ("cut_sandstone", "cut_red_sandstone", "stone_bricks", "stone_bricks")):
        b.fill((x, 0, 0), (x, CAO, 0), tru, mode="keep")
        if x != 15:
            b.set((x, CAO + 1, 0), "lantern[hanging=false]")
    # công tắc tổng: đèn + cần gạt ở mặt trước trụ phải
    b.set((15, 1, 0), "redstone_lamp[lit=false]", replace=True)
    b.set(GAT, "lever[face=wall,facing=south,powered=false]")
    b.be.pop((15, 2, 0), None)
    b.o.pop((15, 2, 0))
    lenh(b, (15, 2, 0), "command_block", "scoreboard objectives add mf_cat dummy")  # sườn lên của cần gạt: tạo bảng đếm
    lenh(b, LAP, "repeating_command_block", goi_marker("chay"))
    b.sign((15, 2, 1), ["CẦN GẠT DƯỚI", "BẬT / TẮT", "57.600/giờ"], huong="south")
    b.sign((15, 0, 1), ["Đứng cách máy", "dưới 80 khối", "máy mới chạy"], huong="south")
    # ống kính đổ cát: phễu, kính 4 phía, lưới sàng, khối mẫu trên đỉnh
    for y in range(CAO, 9):
        for p in ((6, y, -1), (9, y, -1), (7, y, -2), (8, y, -2)):
            b.set(p, "glass")
        if y > CAO:
            b.set((7, y, 0), "glass")
            b.set((8, y, 0), "glass")
    for x in (7, 8):
        b.set((x, CAO, -1), "cauldron")
        b.set((x, 9, -1), "waxed_copper_grate")
        b.set((x, 10, -1), "sand")
    b.reserve((7, 6, -1), (8, 8, -1), "ống cát đổ")
    b.entity("marker", MOC, {"Tags": ["mf_cat"]})
    return b


THONG_TIN = {
    "ten": "cat", "chieu": "overworld (chiều nào cũng chạy)", "kho": "30 rương đôi: 10 cát, 10 cát đỏ, 10 sỏi (34.560 món mỗi loại)",
    "yeuCauCho": "Chỗ trống 18 x 12 x 6, mặt trước quay về nam (xoay được, KHÔNG lật gương). Máy chỉ chạy khi có người trong tầm mô phỏng (6 chunk). "
                 "Server phải có datapack datapacks/mayfarm và gamerule command_blocks_work=true; dán bằng lệnh /place template (cần quyền quản trị vì có command block).",
    "nangSuat": "57.600 món/giờ (64 món mỗi 4 giây) của loại đang chọn", "msptThem": 0.2,  # máy thử h3: 1,0 ms lúc tắt, 1,18-1,20 ms lúc bật (2 lượt, 20 giây mỗi lượt)

    "cachDung": "1) Gạt cần ở trụ bên phải: máy chạy, gạt lại: tắt. 2) Bấm nút trên trụ bên trái mỗi dãy để đổi Cát / Cát đỏ / Sỏi (khối mẫu trên đỉnh ống đổi theo). "
                "3) Lấy đồ ở rương của dãy đó. Dãy đầy thì phần dư tự huỷ. "
               "Dán một lần là đủ. Máy đứng im sau khi ai đó /kill mọi thực thể (mất marker) thì dán lại.",
}


def xuat():
    ghi_datapack()
    b = may()
    ra = DAY / "ra"
    b.litematic(ra / "cat.litematic")
    b.structure(ra / "cat.nbt")
    lo, _ = b.bbox()
    tu_goc = lambda p: [a - c for a, c in zip(p, lo)]
    tt = {**THONG_TIN, "kichThuoc": list(b.size()), "choDung": tu_goc((7, 0, 3)), "congTac": tu_goc(GAT)}
    (ra / "cat.json").write_text(json.dumps(tt, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
    return b


# ---------------------------------------------------------------- thử trên máy thử
def thu(ten_may):
    import time
    import thu as T
    hong = []

    def cham(dk, ghi):
        print(("ĐẠT  " if dk else "HỎNG ") + ghi)
        if not dk:
            hong.append(ghi)

    b = may()
    m = T.May(ten_may).san_sang("trong")
    for ten in datapack():
        m.sh(f"mkdir -p /data/world/datapacks/mayfarm/{ten.rsplit('/', 1)[0]}", 60)
        m.day(GOI / ten, f"/data/world/datapacks/mayfarm/{ten}")
    m.day(GOI / "pack.mcmeta", "/data/world/datapacks/mayfarm/pack.mcmeta")
    m.r("reload")
    time.sleep(8)
    ds = m.r("datapack list enabled")
    cham("mayfarm" in ds, "datapack mayfarm đang bật")
    ban = m.dat(b)
    khac = ban.so_khoi()
    cham(not khac, f"so khối: {len(b.o)} ô, {len(khac)} khác {khac[:6]}")
    ruong = [nua_ruong(i) for i in range(3)]

    def dem():
        d = ban.dem()
        return [sum(d.o.get(p, {}).get(LOAI[i][1], 0) for p in ruong[i]) for i in range(3)], d

    ban.sprint(400)
    a, d = dem()
    cham(a == [0, 0, 0], f"TẮT 400 tick: {a}")
    ban.gat(GAT)
    ban.sprint(8000)
    ban.gat(GAT)
    a, d = dem()
    cham(abs(a[0] - 6400) <= 64 and a[1:] == [0, 0], f"BẬT 8000 tick, chọn cát: {a} (chờ 6400)")
    cham(not d.roi, f"đồ rơi: {dict(d.roi)}")
    ban.sprint(400)
    cham(dem()[0] == a, "gạt TẮT: đứng yên")
    for i in (1, 2):
        x = 5 * i
        ban.gat((x, 1, 1))
        time.sleep(1)
        cham(ban.khoi(HIEN)[0].endswith(LOAI[i][1]), f"nút dãy {LOAI[i][2]}: khối mẫu {ban.khoi(HIEN)[0]}")
        ban.gat(GAT)
        ban.sprint(4000)
        ban.gat(GAT)
        a, _ = dem()
        cham(abs(a[i] - 3200) <= 64, f"chọn {LOAI[i][2]} 4000 tick: {a} (cột {i} chờ 3200)")
    ban.gat((0, 1, 1))
    time.sleep(1)
    cham(ban.khoi(HIEN)[0].endswith("sand") and "red" not in ban.khoi(HIEN)[0], "nút CÁT đổi về cát")
    # kho đầy: chạy đủ lâu (34.560 / 64 * 80 = 43.200 tick + dư), mẻ thừa phải biến mất
    ban.gat(GAT)
    ban.sprint(48000)
    a, d = dem()
    cham(a[0] == 34560 and not d.roi and d.kho.get("sand") == 34560, f"đầy kho cát: {a[0]}/34560, đồ rơi {dict(d.roi)}")
    # người chơi lấy bớt giữa dãy, có đồ lạ ở một ô: máy nạp lại đúng chỗ trống
    p = " ".join(map(str, ban.w(ruong[0][5])))
    q = " ".join(map(str, ban.w(ruong[0][0])))
    m.r(f"item replace block {p} container.3 with minecraft:air", f"item replace block {q} container.0 with minecraft:dirt 1")
    ban.sprint(400)
    c, d = dem()
    cham(c[0] == 34560 - 64, f"lấy 1 chồng + nhét đất vào 1 ô: {c[0]} (chờ {34560 - 64})")
    return ban, hong


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    b = xuat()
    print("kích thước", b.size(), "| kiểm tĩnh:", b.check())
    if len(sys.argv) > 1:
        ban, hong = thu(sys.argv[1])
        print("KẾT QUẢ:", "ĐẠT HẾT" if not hong else f"{len(hong)} mục hỏng")
        sys.exit(1 if hong else 0)
