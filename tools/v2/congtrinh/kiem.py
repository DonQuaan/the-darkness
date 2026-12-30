"""Cổng kiểm công trình 2.0.
  python -I -X utf8 tools/v2/congtrinh/kiem.py            mọi mặt bằng đã có JSON
  python -I -X utf8 tools/v2/congtrinh/kiem.py o01 d04    chỉ các mã này (mặt bằng, hoặc một công trình như o01_3)
  thêm --bang: in bảng D_cao, D_dang của các cặp gần nhau nhất.
Kiểm từng công trình: khuôn .nbt khớp mã nguồn và JSON; cỡ, số mảnh, ghép ô nối; chỉ khối game gốc, thuộc tính đúng tên; không quá 40 khối có dữ liệu;
không khối lơ lửng, khối cần đỡ thì có đỡ; đủ mốc cho kiểu việc; đi bộ được từ cửa tới mọi bệ, bia, rương.
Kiểm từng cặp: D_cao >= 0,35 VÀ D_dang >= 0,30 (khao-sat-3 mục 4.3). Dòng cuối ĐẠT hoặc KHÔNG ĐẠT; mã thoát 0 là đạt."""
import collections
import concurrent.futures
import gzip
import itertools
import json
import os
import pathlib
import re
import sys
import tempfile

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
from lam import CT, chon  # noqa: E402
from nen import (CANH_MANH, CO_DU_LIEU, DiBo, GOC, HUONG, KHI, NGANG, NGUOC, SO_BE, SO_MANH, Loi, cat, chim, cho_bam, cong, doc_nbt, dung_mot, giay_thoat, loai, loi_ma, nap_mat_bang,  # noqa: E402
                 ngan, tach, ten_tep)

D_CAO, D_DANG, LUOI = 0.35, 0.30, 24
KHONG_TINH = {"minecraft:air", "minecraft:cave_air", "minecraft:jigsaw", "minecraft:structure_block", "minecraft:water"}  # đúng danh sách của mẫu đo khac.py
KHOI_GAME = set(json.loads((GOC / "tools/v2/dulieu/so_game.json").read_text("utf-8"))["khoi"])
DUNG_SAI = {"true", "false"}
GIA_TRI = {"axis": {"x", "y", "z"}, "hinge": {"left", "right"}, "face": {"floor", "wall", "ceiling"}, "part": {"head", "foot"},
           **dict.fromkeys(("hanging", "lit", "open", "waterlogged", "powered", "persistent", "in_wall", "up", "signal_fire", "berries"), DUNG_SAI)}
QUAY_DOC = ("barrel", "dropper", "dispenser", "observer", "piston", "crafter", "shulker_box", "amethyst_cluster", "amethyst_bud", "lightning_rod", "end_rod", "command_block")
LUU_Y = "LƯU Ý "
CAN_BE = {"san_boss": 4, "di_tich": 4, "o_quai": 1, "hiem": 1}


# ---------------------------------------------------------------- hai số đo dáng
def ban_do_cao(o):
    """Ô cao nhất có khối, tính từ đáy, trên lưới vuông N x N đặt giữa hộp."""
    ds = [p for p, k in o.items() if k[0] not in KHONG_TINH]
    lo = [min(p[i] for p in o) for i in range(3)]
    co = [max(p[i] for p in o) - lo[i] + 1 for i in range(3)]
    n = max(co[0], co[2])
    h = np.zeros((n, n))
    ox, oz = (n - co[0]) // 2, (n - co[2]) // 2
    for x, y, z in ds:
        i, j = x - lo[0] + ox, z - lo[2] + oz
        h[i, j] = max(h[i, j], y - lo[1] + 1)
    return h


def chuan(h):
    """Co mặt bằng về 24 x 24 (giữ tỉ lệ hai cạnh) và chiều cao về 0..1: bỏ hết khác biệt chỉ do to nhỏ."""
    xs, ks = np.nonzero(h.any(1))[0], np.nonzero(h.any(0))[0]
    if not len(xs):
        return np.zeros((LUOI, LUOI))
    x0, x1, k0, k1, n = xs[0], xs[-1] + 1, ks[0], ks[-1] + 1, len(h)
    w, m = max(x1 - x0, k1 - k0), h.max()
    r = np.zeros((LUOI, LUOI))
    for i in range(LUOI):
        for j in range(LUOI):
            x, k = int((x0 + x1) / 2 + ((i + .5) / LUOI - .5) * w), int((k0 + k1) / 2 + ((j + .5) / LUOI - .5) * w)
            if 0 <= x < n and 0 <= k < n:
                r[i, j] = h[x, k] / m
    return r


def tam_huong(h):
    """Tám phép xoay và lật."""
    return np.stack([np.rot90(g, i) for g in (h, h.T) for i in range(4)])


def khac(a, b8):
    """1 là khác hẳn, 0 là trùng khít: nhỏ nhất trên tám hướng của tổng |a - b| chia tổng max(a, b)."""
    n = max(a.shape[0], b8.shape[1])
    if a.shape[0] != n:
        t = (n - a.shape[0]) // 2
        a = np.pad(a, ((t, n - a.shape[0] - t),) * 2)
    if b8.shape[1] != n:
        t = (n - b8.shape[1]) // 2
        b8 = np.pad(b8, ((0, 0), (t, n - b8.shape[1] - t), (t, n - b8.shape[1] - t)))
    return float((np.abs(a - b8).sum((1, 2)) / np.maximum(1e-9, np.maximum(a, b8).sum((1, 2)))).min())


# ---------------------------------------------------------------- đi bộ (DiBo ở nen.py)
def voi_toi(di, thay, p):
    """Đứng ở ô kề (kể cả chéo, chênh một khối) là bấm, mở được, miễn giữa người và p không bị khối đặc bịt kín."""
    da, hang = {p}, [p]
    while hang:
        q = hang.pop()
        if q in thay:
            return True
        for h in HUONG.values():
            t = cong(q, h)
            if t not in da and max(abs(t[i] - p[i]) for i in range(3)) <= 1 and di.l(t) not in ("dac", "dat"):
                da.add(t)
                hang.append(t)
    return False


def gia_tri_sai(khoi):
    """Thuộc tính có giá trị game không biết (game im lặng thay bằng mặc định) -> chữ báo, None nếu ổn."""
    n = ngan(khoi[0])
    for ten, v in khoi[1].items():
        if ten == "facing":
            duoc = {*NGANG, "up", "down"} if n.endswith(QUAY_DOC) else {*NGANG, "down"} if n == "hopper" else set(NGANG)
        elif ten == "half":
            duoc = {"top", "bottom"} if n.endswith(("_stairs", "trapdoor")) else {"upper", "lower"}
        elif ten == "type":
            duoc = {"top", "bottom", "double"} if n.endswith("_slab") else {"single", "left", "right"} if n.endswith("chest") else None
        elif ten in NGANG:
            duoc = {"none", "low", "tall"} if n.endswith("_wall") else None if n == "redstone_wire" else DUNG_SAI
        else:
            duoc = GIA_TRI.get(ten)
        if duoc and v not in duoc:
            return f"{n}[{ten}={v}], phải là {', '.join(sorted(duoc))}"
    return None


# ---------------------------------------------------------------- từng công trình
def doc_manh(tep):
    """Khuôn .nbt -> (cỡ, {ô: (khối, nbt)})."""
    d = doc_nbt(tep)
    bang = [(q["id"], dict(q.get("properties", {}))) for q in d["palette"]]
    return tuple(int(v) for v in d["size"]), {tuple(int(v) for v in b["pos"]): (bang[b["state"]], b.get("nbt")) for b in d["blocks"]}


def ghep_manh(ds):
    """Ghép các mảnh qua ô nối đúng cách game làm (không xoay), thay ô nối bằng final_state -> {ô: khối}. Ném Loi nếu có mảnh không nối được."""
    dat, cho = {0: (0, 0, 0)}, [0]
    for i in cho:
        for p, (k, be) in ds[i][1].items():
            if ngan(k[0]) != "jigsaw" or be["pool"] == "minecraft:empty":
                continue
            n = int(be["pool"].rsplit("/", 1)[1])
            truoc = k[1]["orientation"].split("_")[0]
            con = [q for q, (k2, b2) in ds[n][1].items() if ngan(k2[0]) == "jigsaw" and b2["name"] == be["target"] and k2[1]["orientation"].split("_")[0] == NGUOC[truoc]]
            if len(con) != 1:
                raise Loi(f"ô nối ở mảnh {i} {p} không tìm thấy đúng một đầu nối ở mảnh {n}")
            g = cong(cong(dat[i], p), HUONG[truoc])
            dat[n] = tuple(g[j] - con[0][j] for j in range(3))
            cho.append(n)
    if len(dat) != len(ds):
        raise Loi(f"chỉ nối được {len(dat)}/{len(ds)} mảnh")
    ra = {}
    for i, (_, o) in enumerate(ds):
        for p, (k, be) in o.items():
            q = cong(p, dat[i])
            if q in ra:
                raise Loi(f"mảnh {i} đè lên mảnh khác ở {q}")
            ra[q] = tach(be["final_state"]) if ngan(k[0]) == "jigsaw" else k
    return ra


def gon(ds, so=4):
    ds = [str(d) for d in ds]
    return "; ".join(ds[:so]) + (f"; và {len(ds) - so} chỗ nữa" if len(ds) > so else "")


def kiem_mot(ma, m):
    """-> (danh sách lỗi, bản đồ cao). Lỗi nào cũng nói chỗ và cách sửa; dòng bắt đầu bằng LUU_Y chỉ để biết, không tính là lỗi."""
    o = json.loads((CT / f"{ma}.json").read_text("utf-8"))
    k = dung_mot(m, ma, o)
    e = [f"{LUU_Y}don_vun() đã xoá {k.vun_quy}: nếu là chi tiết cố ý thì cho nó dính vào khối khác, hoặc gọi co_y_treo(...)"] if k.vun_quy else []
    lo, co = k.goc()
    tuong_doi = lambda p: tuple(p[i] - lo[i] for i in range(3))
    ds = cat(k, ma)
    tep = ten_tep(ma, len(ds))
    thieu = [f for f in tep if not f.exists()]
    if thieu:
        return [f"thiếu khuôn {thieu[0].relative_to(GOC).as_posix()}: chạy lam.py {ma}"], ban_do_cao(k.o)
    # tệp đang nằm trong mod phải đúng là thứ mã nguồn hiện giờ dựng ra
    with tempfile.TemporaryDirectory() as t:
        for i, (b, f) in enumerate(zip(ds, tep)):
            b.structure(pathlib.Path(t) / "m.nbt", khong_khi=False)
            if gzip.decompress((pathlib.Path(t) / "m.nbt").read_bytes()) != gzip.decompress(f.read_bytes()):
                e.append(f"{f.name} cũ hơn mã nguồn: chạy lại lam.py {ma}")
    if any(not x.startswith(LUU_Y) for x in e):
        return e, ban_do_cao(k.o)
    if o.get("kich_thuoc") != list(co) or o.get("moc") != k.moc_ra() or o.get("chim", 0) != chim(ds):
        e.append(f"moc, kich_thuoc hoặc chim trong JSON lệch khuôn: chạy lại lam.py {ma}")
    # từ đây chỉ dùng thứ đọc lại từ đĩa
    manh = [doc_manh(f) for f in tep]
    if len(manh) > SO_MANH:
        e.append(f"{len(manh)} mảnh, trần {SO_MANH}: thu nhỏ công trình")
    for (c, _), f in zip(manh, tep):
        if max(c) > CANH_MANH:
            e.append(f"{f.name} cỡ {c}, trần mỗi cạnh {CANH_MANH}")
    try:
        that = ghep_manh(manh)
    except Loi as loi:
        return e + [str(loi)], ban_do_cao(k.o)
    goc = [min(p[i] for p in that) for i in range(3)]
    that = {tuple(p[i] - goc[i] for i in range(3)): v for p, v in that.items()}
    if that != {tuong_doi(p): v for p, v in k.o.items()}:
        e.append("các mảnh ghép lại không ra đúng hình đã vẽ: đừng tự đặt ô jigsaw, để lam.py cắt")
    if not any(0 <= p[1] <= 3 for p in k.mocs["cua"]):
        e.append(f"không cửa nào ở mặt đất (y từ 0 tới 3 lúc vẽ), đang có {k.mocs['cua']}: người đi bộ bên ngoài không vào được")
    e += kiem_khoi(that, manh, k, lo) + kiem_viec(that, manh, o)
    return e, ban_do_cao(that)


def co_du_lieu(t):
    return ngan(t) in CO_DU_LIEU or ngan(t).endswith(("_sign", "_banner", "_skull", "_head", "_bed", "shulker_box", "_shelf", "copper_chest", "golem_statue"))


def du_lieu_mo_coi(manh):
    """Ô trong khuôn mang dữ liệu (rương, lò, biển...) mà khối ở đó không giữ được dữ liệu: đặt vào thế giới là game báo block entity sai khối."""
    return sorted({f"{ngan(kh[0])} ở {p}" for _, m in manh for p, (kh, be) in m.items() if be and not co_du_lieu(kh[0])})


def kiem_khoi(o, manh, k, lo):
    e = []
    if mo_coi := du_lieu_mo_coi(manh):
        e.append(f"dữ liệu nằm trên khối không giữ dữ liệu: {gon(mo_coi)}")
    la = sorted({t for t, _ in o.values() if not t.startswith("minecraft:") or ngan(t) not in KHOI_GAME})
    if la:
        e.append(f"khối không có trong game gốc: {gon(la)}")
    sai = sorted({s for s in map(gia_tri_sai, o.values()) if s})
    if sai:
        e.append(f"thuộc tính sai giá trị: {gon(sai)}")
    for b in cat_kiem(k):
        e.append(b)
    du_lieu = [p for p, (t, _) in o.items() if co_du_lieu(t)]
    so = len(set(du_lieu)) + sum(ngan(kh[0]) == "jigsaw" for _, m in manh for kh, _ in m.values())
    if so > SO_BE:
        e.append(f"{so} khối có dữ liệu (rương, biển, đầu, ô nối...), trần {SO_BE}: thay bớt bằng khối thường")
    xau = []
    for p, kh in o.items():
        q = cho_bam(p, kh)
        if q is not None and q[1] >= 0:
            do = o.get(q)
            tren = kh[1].get("hanging") == "true" or q[1] > p[1]
            # đỡ được: khối đặc; đèn treo thêm xích, hàng rào, tường; đèn đứng thêm tường thấp, cột rào; khối rơi thì chỉ cần không phải ô trống
            duoc = do is not None and (loai(do) == "dac" or loai(do) == "nua" and ngan(kh[0]) in ("snow",) or loai(do) == "cao" and (tren or ngan(kh[0]).endswith(("lantern", "torch", "_carpet")))
                                       or ngan(kh[0]) == "scaffolding" and ngan(do[0]) == "scaffolding")
            if not duoc:
                xau.append(f"{ngan(kh[0])} ở {p} thiếu khối đỡ tại {q}")
        elif q is not None:
            xau.append(f"{ngan(kh[0])} ở {p} nằm lớp dưới cùng, không gì đỡ")
        if ngan(kh[0]) in ("water", "lava") and kh[1].get("level", "0") == "0":
            # ô không ghi là đất đá nếu nằm từ mặt đất trở xuống, là trời nếu ở trên
            ho = [n for n in (*NGANG, "down") for q in [cong(p, HUONG[n])] if o.get(q) == KHI or q not in o and q[1] + lo[1] > 0]
            if ho:
                xau.append(f"{ngan(kh[0])} ở {p} sẽ chảy ra phía {ho[0]}")
    if xau:
        e.append(f"khối không đứng được: {gon(xau)}. Đặt khối đỡ, hoặc vẽ đồ mảnh SAU khi khoét và làm cũ")
    for cum in k.cum_roi():
        if not all(k.la_treo(p) for p in cum):
            e.append(f"{len(cum)} khối lơ lửng quanh {tuple(cum[0][i] - lo[i] for i in range(3))} ({ngan(k.o[cum[0]][0])}): nối xuống đất, gọi don_vun(), hoặc co_y_treo(...) nếu là chủ ý")
    return e


def cat_kiem(k):
    """Bộ kiểm tĩnh có sẵn của build.py: tên khối, tên thuộc tính, đuốc và thang có chỗ bám, rương mở được nắp."""
    loi = [s for s in k.b.check() if "không đi đâu" not in s and "không có khối đỡ bên dưới" not in s]
    return [f"build.check: {gon(loi)}"] if loi else []


def kiem_viec(o, manh, d):
    e, moc = [], {l: [tuple(p) for p in v] for l, v in d.get("moc", {}).items()}
    kieu, hang = d["kieu"], d["hang_ruong"]
    co = d["kich_thuoc"]
    if not moc.get("cua"):
        return ['chưa có mốc cửa: gọi moc("cua", ô ngưỡng cửa sát mép ngoài)']
    if len(moc.get("be", ())) < CAN_BE.get(kieu, 0):
        e.append(f'kiểu {kieu} cần ít nhất {CAN_BE[kieu]} mốc "be", đang có {len(moc.get("be", ()))}')
    if kieu == "bia" and not moc.get("bia"):
        e.append('kiểu bia cần mốc "bia"')
    elif kieu == "bia" and len(moc["bia"]) > (so_cau := len([c for c in re.split(r"(?<=[.!?…])\s+", d["su"].strip()) if c])):
        e.append(f'{len(moc["bia"])} mốc "bia" mà "su" chỉ có {so_cau} câu: mỗi tấm một câu, tấm thừa sẽ không hiện')
    # rương: bảng rơi đúng vùng, hạng cao nhất trùng hang_ruong
    ruong = [(be or {}).get("LootTable") for _, m in manh for (kh, be) in m.values() if ngan(kh[0]) in ("chest", "trapped_chest", "barrel")]
    mau = re.compile(rf"thapdem:chests/{d['vung']}/([1-4])")
    if any(not b or not mau.fullmatch(b) for b in ruong):
        e.append(f"rương có bảng rơi {[b for b in ruong if not b or not mau.fullmatch(b)][0]!r}: chỉ đặt rương bằng k.ruong(ô, hạng)")
    elif max([int(mau.fullmatch(b)[1]) for b in ruong], default=0) != hang:
        e.append(f"hang_ruong là {hang} nhưng rương tốt nhất trong khuôn hạng {max([int(mau.fullmatch(b)[1]) for b in ruong], default=0)}: sửa một trong hai cho khớp")
    if len(ruong) > 4 or len(ruong) != len(moc.get("ruong", ())):
        e.append(f"{len(ruong)} rương, {len(moc.get('ruong', ()))} mốc rương: cần 1 tới 4 rương, mỗi rương một mốc và không bị khối vẽ sau đè mất")
    for l in ("be", "bia", "cua"):
        for p in moc.get(l, ()):
            if o.get(p) != KHI or loai(o.get(cong(p, (0, -1, 0)), KHI)) not in ("dac", "nua", "cao"):
                e.append(f'mốc "{l}" ở {p} phải là ô không khí có khối đỡ bên dưới: khối vẽ sau đã đè lên, hoặc đặt mốc sai lớp')
    di = DiBo(o)
    for p in moc["cua"]:
        if min(p[0], p[2], co[0] - 1 - p[0], co[2] - 1 - p[2]) > 3:
            e.append(f"cửa ở {p} cách mép khuôn quá 3 khối: người ngoài không thấy lối vào")
        if di.dung(p) is None:
            e.append(f"không đứng được ở cửa {p}")
    thay = di.toi(moc["cua"])
    ve = di.ve(thay, di.loi_ra(thay, moc["cua"], co, d.get("chim", 0)))
    for l in ("be", "bia", "ruong"):
        for p in moc.get(l, ()):
            if not voi_toi(di, thay, p):
                gan = min(thay, key=lambda q: sum((a - b) ** 2 for a, b in zip(p, q)), default=None)
                e.append(f"không đi bộ được từ cửa tới {l} ở {p}, gần nhất tới được {gan}: thiếu bậc (chỉ nhảy lên 1 khối), thiếu trần cao 2, hoặc lối đi chưa khoet()")
            elif not voi_toi(di, ve, p):
                e.append(f"vào được {l} ở {p} nhưng không đi bộ trở ra cửa được: chỗ xuống cao hơn 1 khối, thêm bậc hoặc thang")
    if kieu == "hiem" and d.get("giay_thoat", 60) != giay_thoat(o, moc, co, d.get("chim", 0)):
        e.append(f'giay_thoat trong JSON là {d.get("giay_thoat", 60)}, tính lại ra {giay_thoat(o, moc, co, d.get("chim", 0))}: chạy lại lam.py')
    return e


# ---------------------------------------------------------------- chạy
def _viec(mb, ma):
    """Một công trình trong tiến trình riêng -> (danh sách lỗi, bản đồ cao hoặc None)."""
    try:
        return kiem_mot(ma, nap_mat_bang(mb))
    except Exception as x:  # một mặt bằng viết sai không được che kết quả của các mặt bằng khác
        return [loi_ma(x)], None


def main():
    doi = [a for a in sys.argv[1:] if not a.startswith("--")]
    try:
        ds = chon(doi or sorted({f.stem.split("_")[0] for f in CT.glob("*.json")}))
    except Loi as e:
        print("LỖI:", e)
        print("KHÔNG ĐẠT")
        return 1
    loi, viec, dang = [], [], {}
    for mb, cac in ds.items():
        if (not doi or mb in doi) and len(cac) != 7:
            loi.append(f"{mb}: có {len(cac)}/7 biến thể")
        try:
            nap_mat_bang(mb)
        except Exception as e:
            loi.append(f"{mb}: {loi_ma(e)}")
            continue
        viec += [(mb, ma) for ma in cac]
    if not viec and not loi:
        loi.append("không có công trình nào để kiểm trong mod/res/dq2/congtrinh")
    if len(viec) > 3:  # mỗi công trình khoảng ba giây, nên chia ra vài tiến trình
        with concurrent.futures.ProcessPoolExecutor(min(6, len(viec), max(1, (os.cpu_count() or 2) - 2))) as nhom:
            ra = list(nhom.map(_viec, *zip(*viec)))
    else:
        ra = [_viec(*v) for v in viec]
    for (_, ma), (e, h) in zip(viec, ra):
        loi += [f"{ma}: {x}" for x in e if not x.startswith(LUU_Y)]
        for x in e:
            if x.startswith(LUU_Y):
                print(f"{LUU_Y}{ma}: {x[len(LUU_Y):]}")
        if h is not None:
            c = chuan(h)
            dang[ma] = (h, tam_huong(h), c, tam_huong(c))
    cap = []
    for a, b in itertools.combinations(dang, 2):
        dc, dd = khac(dang[a][0], dang[b][1]), khac(dang[a][2], dang[b][3])
        cap.append((min(dc / D_CAO, dd / D_DANG), a, b, dc, dd))
        if dc < D_CAO or dd < D_DANG:
            vi = "hình thật quá giống" if dc < D_CAO else "chỉ khác cỡ, dáng vẫn một kiểu"
            loi.append(f"{a} và {b}: D_cao = {dc:.2f} (cần {D_CAO:.2f}), D_dang = {dd:.2f} (cần {D_DANG:.2f}): {vi}. Đổi tham số ĐỔI SƠ ĐỒ của {b}"
                       " (hình bao, chỗ thủng, số khối cao, khối cao nằm giữa hay ngoài rìa), đừng chỉ đổi cỡ hay đổi khối")
    cap.sort()
    if "--bang" in sys.argv:
        for _, a, b, dc, dd in cap[:25]:
            print(f"  {a:<8}{b:<8} D_cao {dc:.2f}  D_dang {dd:.2f}")
    if cap:
        print(f"{len(dang)} công trình, {len(cap)} cặp; gần nhau nhất: {cap[0][1]} và {cap[0][2]}, D_cao {cap[0][3]:.2f}, D_dang {cap[0][4]:.2f}")
    for x in loi:
        print("LỖI", x)
    print(f"KHÔNG ĐẠT: {len(loi)} lỗi" if loi else "ĐẠT")
    return 1 if loi else 0


if __name__ == "__main__":
    sys.exit(main())
