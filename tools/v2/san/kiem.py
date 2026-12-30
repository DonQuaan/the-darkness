"""Kiểm sân từ chính tệp đã ghi: hình, đối xứng, chất lỏng, ánh sáng, đường đi, tầm nhìn."""
import json
from collections import deque

from khung import BE, BEN, CAO, CUA, GOC, MANH, NUA, R, TRAN, _xoay_pos, _xoay_state, trong, vanh
from build import _danh_muc, doc_nbt

SANG = {"sea_lantern": 15, "ochre_froglight": 15, "verdant_froglight": 15, "pearlescent_froglight": 15, "shroomlight": 15,
        "end_rod": 14, "crying_obsidian": 10, "magma_block": 3}
XUYEN = ("air", "barrier", "orange_stained_glass", "water", "iron_bars", "end_rod")   # ánh sáng đi qua
RONG = ("air", "water")                                                               # thân người, quái đi qua
QUANH = ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
NGANG = ((1, 0), (-1, 0), (0, 1), (0, -1))


def doc_san(thu_muc):
    """Ghép chín mảnh thành {(x, y, z) tính từ góc: (tên ngắn, thuộc tính)}; kèm danh sách lỗi cỡ mảnh."""
    o, loi = {}, []
    for i in range(9):
        t = doc_nbt(thu_muc / f"{i}.nbt")
        if list(t["size"]) != [MANH, CAO, MANH]:
            loi.append(f"mảnh {i} cỡ {list(t['size'])}")
        if int(t["DataVersion"]) != 5141:
            loi.append(f"mảnh {i} DataVersion {t['DataVersion']}")
        bang = [(k["id"], dict(k.get("properties", {}))) for k in t["palette"]]
        for b in t["blocks"]:
            x, y, z = b["pos"]
            ten, pr = bang[b["state"]]
            if ten != "minecraft:air":
                o[x + MANH * (i % 3), int(y), z + MANH * (i // 3)] = (ten, pr)
    return o, loi


def ngan(k):
    return k[0].split(":", 1)[1] if k else "air"


def rong(n):
    return n in RONG or n.endswith("_banner")


def anh_sang(ten):
    """Ánh sáng khối; bậc thang tính như khối đặc nên số thật trong game chỉ có thể cao hơn."""
    sang, hang = {}, [[] for _ in range(16)]
    for p, n in ten.items():
        if n in SANG:
            sang[p] = SANG[n]
            hang[SANG[n]].append(p)
    for muc in range(15, 1, -1):
        for x, y, z in hang[muc]:
            if sang[x, y, z] != muc:
                continue
            for a, b, c in QUANH:
                q = (x + a, y + b, z + c)
                if not (-1 <= q[0] <= 2 * NUA + 1 and 0 <= q[1] < CAO and -1 <= q[2] <= 2 * NUA + 1) or sang.get(q, 0) >= muc - 1:
                    continue
                n = ten.get(q, "air")
                if n in XUYEN or n.endswith(("_banner", "_leaves")):
                    sang[q] = muc - 1
                    hang[muc - 1].append(q)
    return sang


def loang(ten, dau, nua, cao, cho=lambda p: True):
    """Mọi chỗ đứng tới được từ dau với thân rộng 2*nua+1, cao `cao` khối, bước lên 1, xuống tối đa 3."""
    nho = {}

    def dung(x, y, z):
        if (x, y, z) not in nho:
            o_chan = [(x + a, z + b) for a in range(-nua, nua + 1) for b in range(-nua, nua + 1)]
            nho[x, y, z] = thoang(x, y, z, cao) and any(
                not rong(ten.get((a, y - 1, b), "air")) and ten.get((a, y - 1, b)) not in ("barrier", "iron_bars") for a, b in o_chan)
        return nho[x, y, z]

    def thoang(x, y, z, cao):
        return all(rong(ten.get((x + a, y + h, z + b), "air")) for a in range(-nua, nua + 1) for b in range(-nua, nua + 1) for h in range(cao))

    if not dung(*dau):
        return set()
    da, hang = {dau}, deque([dau])
    while hang:
        x, y, z = hang.popleft()
        for a, b in NGANG:
            for h in (0, 1, -1, -2, -3):
                q = (x + a, y + h, z + b)
                # bước lên thì chỗ đang đứng phải đủ cao để nhảy, tụt xuống thì phải lọt qua mép
                if dung(*q) and (h == 0 or (thoang(x, y, z, cao + 1) if h > 0 else thoang(*q, cao - h))):
                    if q not in da and cho(q):
                        da.add(q)
                        hang.append(q)
                    break
    return da


def nhin_thay(ten, a, b):
    """Đường thẳng từ a tới b (toạ độ thực) không xuyên khối nào che mắt."""
    n = 400
    for i in range(n + 1):
        p = tuple(int((a[k] + (b[k] - a[k]) * i / n) // 1) for k in range(3))
        m = ten.get(p, "air")
        if not (rong(m) or m in ("barrier", "iron_bars", "end_rod")):
            return False
    return True


def kiem_san(thu_muc, muc):
    o, loi = doc_san(thu_muc)
    ten = {p: ngan(k) for p, k in o.items()}
    tam, cua, be = tuple(muc["tam"]), [tuple(p) for p in muc["cua"]], [tuple(p) for p in muc["be"]]
    biet = _danh_muc()
    for k, pr in {(k, tuple(sorted(pr.items()))) for k, pr in o.values()}:
        if biet and (k not in biet[0] or {a for a, _ in pr} - biet[0][k]):
            loi.append(f"khối lạ {k} {pr}")
        if not k.startswith("minecraft:"):
            loi.append(f"khối ngoài game gốc {k}")

    # hình: ô nào trong bát giác cũng có nền đá gốc và mặt sàn, ngoài vành 48 không có gì
    san = [(x, z) for x in range(2 * NUA + 1) for z in range(2 * NUA + 1) if trong(x - NUA, z - NUA, R)]
    cot = {}
    for (x, y, z), n in ten.items():
        cot.setdefault((x, z), {})[y] = n
        if not trong(x - NUA, z - NUA, 48):
            loi.append(f"khối ngoài vành 48 ở {(x, y, z)}")
            break
    thieu = [c for c in san if "bedrock" not in cot.get(c, {}).values() or cot[c].get(TRAN) != "barrier"]
    if len(san) != 6517 or thieu:
        loi.append(f"bát giác sai: {len(san)} ô, thiếu nền hoặc trần {thieu[:3]}")

    # đối xứng bốn phương, kể cả hướng khối
    lech = 0
    for (x, y, z), (k, pr) in o.items():
        a, _, c = _xoay_pos((x - NUA, y, z - NUA), 1)
        if o.get((a + NUA, y, c + NUA)) != (k, _xoay_state(k, pr, 1)):
            lech += 1
    if lech:
        loi.append(f"lệch đối xứng {lech} khối")

    # chất lỏng phải nằm yên: bốn bên và dưới là khối đặc hoặc cùng chất
    for (x, y, z), n in ten.items():
        if n == "water":
            for a, b, c in QUANH:
                m = ten.get((x + a, y + b, z + c), "air")
                if b != 1 and m != n and (rong(m) or m.endswith(("_stairs", "_leaves")) or m in ("iron_bars", "barrier", "end_rod")):
                    loi.append(f"{n} chảy được ở {(x, y, z)} sang {m}")
                    break

    # quái nổ được: không để dung nham trong sân, nước chỉ nằm dưới mặt sàn, phá hết khối phá được cũng không ra khoảng không
    if any(n == "lava" or n == "water" and y >= cua[0][1] for (_, y, _), n in ten.items()):
        loi.append("có dung nham, hoặc nước cao hơn mặt sàn: nổ vỡ thành là tràn khắp sân")
    thung = _no_thung(ten, tam)
    if thung:
        loi.append(f"nổ thủng tường hay sàn là lọt ra ngoài ở {thung}")

    # kín: bay tới đâu cũng không ra khỏi vành 47 hay chui khỏi hộp
    da, hang = {tam}, [tam]
    while hang:
        x, y, z = hang.pop()
        for a, b, c in QUANH:
            q = (x + a, y + b, z + c)
            if q not in da and rong(ten.get(q, "air")):
                if not 0 < q[1] < TRAN or not trong(q[0] - NUA, q[2] - NUA, 46):
                    loi.append(f"hở ở {q}")
                    hang.clear()
                    break
                da.add(q)
                hang.append(q)

    # ánh sáng ở mọi mặt đứng được, kể cả khán đài
    sang = anh_sang(ten)
    dung = [(x, y + 1, z) for (x, y, z), n in ten.items()
            if not rong(n) and n not in ("bedrock", "barrier", "iron_bars", "orange_stained_glass") and rong(ten.get((x, y + 1, z), "air"))
]
    toi = [p for p in dung if sang.get(p, 0) < 1]
    if toi:
        loi.append(f"{len(toi)} chỗ đứng tối, ví dụ {toi[:3]}")
    sang_san = min(sang.get(p, 0) for p in dung if trong(p[0] - NUA, p[2] - NUA, R))

    # đường đi
    di = loang(ten, tam, 0, 2)
    for p in cua + be:
        if p not in di:
            loi.append(f"từ tâm không tới được {p}")
    for p in cua:
        toi_duoc = loang(ten, p, 0, 2)
        if any(q not in toi_duoc for q in be + [tam]):
            loi.append(f"cửa {p} không tới được đủ bốn bệ")
    rieng = {p for p in di if trong(p[0] - NUA, p[2] - NUA, R)}
    kho = {(x, z) for x, y, z in rieng if ten.get((x, y - 1, z)) != "magma_block" and rong(ten.get((x, y, z), "air"))
           and ten.get((x, y, z)) != "water"}
    ti_le = len(kho) * 100 / len(san)
    if ti_le < 60:
        loi.append(f"chỉ {ti_le:.1f} % mặt sàn đi được")
    ket = _bi_ket(ten, tam, rieng)
    if ket:
        loi.append(f"{len(ket)} chỗ vào được mà không ra được, ví dụ {ket[:3]}")
    thoang = loang(ten, tam, 2, 6, lambda p: ten.get((p[0], p[1] - 1, p[2])) != "magma_block")
    for nua, cao in ((1, 3), (1, 8), (2, 6)):
        to = {p for p in loang(ten, tam, nua, cao) if trong(p[0] - NUA, p[2] - NUA, R)}
        ket = _bi_ket(ten, tam, to)
        if ket or any(p not in to for p in cua):
            loi.append(f"thân rộng {2 * nua + 1} cao {cao} bị kẹt ở {ket[:3]} hoặc không tới được đủ bốn cửa")
    for p in cua:
        if p not in thoang:
            loi.append(f"thân rộng 5 cao 6 không đi được từ {p} tới tâm")
    giua = [(x, z) for x, z in san if vanh(x - NUA, z - NUA) <= 11]
    if any(not rong(ten.get((x, tam[1] + h, z), "air")) for x, z in giua for h in range(9)):
        loi.append("lòng sân bán kính 11 có vật cản")

    # bệ nhìn thấy tâm: từ mắt người trên bệ tới mắt người đứng giữa sân
    for x, y, z in be:
        if not nhin_thay(ten, (x + .5, y + 1.62, z + .5), (tam[0] + .5, tam[1] + 1.62, tam[2] + .5)):
            loi.append(f"bệ {(x, y, z)} không nhìn thấy tâm")
    if len({tuple(p) for p in cua}) != 4 or len({tuple(p) for p in be}) != 4:
        loi.append("cửa hoặc bệ trùng nhau")
    if {(abs(x - NUA), abs(z - NUA)) for x, _, z in cua} - {CUA, CUA[::-1]} or {(abs(x - NUA), abs(z - NUA)) for x, _, z in be} != {BE}:
        loi.append("cửa hoặc bệ sai chỗ")
    so = {"khối": len(o), "đi được": f"{ti_le:.1f} %", "sáng thấp nhất": sang_san,
          "thân 5 tới được": f"{len({(x, z) for x, _, z in thoang}) * 100 / len(san):.0f} %"}
    return loi, so, ten, sang


def _no_thung(ten, tam):
    """Coi mọi khối ngoài BEN là đã bị nổ mất; trả về chỗ đầu tiên lọt ra ngoài sân, None nếu vỏ kín."""
    da, hang = {tam}, [tam]
    while hang:
        x, y, z = hang.pop()
        for a, b, c in QUANH:
            q = (x + a, y + b, z + c)
            if q in da or ten.get(q) in BEN:
                continue
            if not 0 <= q[1] < CAO or not trong(q[0] - NUA, q[2] - NUA, 47):
                return q
            da.add(q)
            hang.append(q)
    return None


def _bi_ket(ten, tam, rieng):
    """Chỗ đứng trong rieng không có đường về tâm: đi ngược các bước đã loang."""
    nguoc = {}
    for x, y, z in rieng:
        for a, b in NGANG:
            for h in (0, 1, -1, -2, -3):
                q = (x + a, y + h, z + b)
                if q in rieng:
                    nguoc.setdefault(q, []).append((x, y, z))
                    break
    ve, hang = {tam}, [tam]
    while hang:
        for q in nguoc.get(hang.pop(), ()):
            if q not in ve:
                ve.add(q)
                hang.append(q)
    return sorted(rieng - ve)


def doc_bang():
    return json.loads((GOC / "mod/res/dq2/bang/san.json").read_text(encoding="utf-8"))
