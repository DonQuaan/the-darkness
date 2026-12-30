"""Kiểm nội dung 2.0 ở mod/res/dq2: khuôn dữ liệu, sàn chất lượng, khoảng khác biệt, tên trùng, tham chiếu. In bảng đếm hai cột (mới thật, biến thể).
  python -I -X utf8 tools/v2/kiem_noi_dung.py                 kiểm hết; tệp còn "nhap": true chỉ báo lỗi khuôn, không báo lỗi chất lượng
  python -I -X utf8 tools/v2/kiem_noi_dung.py --goi <mã gói>  chỉ xét tệp gói ấy ghi (theo goi-viec.json); còn nháp là LỖI
  python -I -X utf8 tools/v2/kiem_noi_dung.py --tep <tiền tố đường dẫn>...   như trên, tự nêu tệp
  python -I -X utf8 tools/v2/kiem_noi_dung.py --chot          trước khi phát hành: còn nháp, thiếu lớp, chưa đủ sàn đều là LỖI
  thêm --dem: chỉ in bảng đếm. Mã thoát 0 = đạt, 1 = có lỗi, 2 = gọi sai.
"""
import argparse, collections, itertools, json, math, pathlib, re, sys, unicodedata

GOC = pathlib.Path(__file__).resolve().parents[2]
RES, SRC, DATA = GOC / "mod/res/dq2", GOC / "mod/src", GOC / "mod/res/data/thapdem"
GAME = json.loads((GOC / "tools/v2/dulieu/so_game.json").read_text("utf-8"))
MON, KHOI, HAT, HIEU_UNG, THAN = (set(GAME[k]) for k in ("mon", "khoi", "hat", "hieu_ung", "than"))
VUNG = set("bai_trieu bien_sau long_dat nether nui_bang phe_tich rung_dam sa_mac san_chuong the_end bau_troi co_may nghia_dia".split())
TAM_HE = set("tro suong loi trieu gai huyet tich quang".split())
VAI = "hiep_si thiet_ve tien_thu chu_su te_tu cuong_chien anh_sat thuong_ky trong_tran hoa_khi_su ngu_linh_su phong_an_su".split()
CAM_THAN = {"mannequin", "wither", "ender_dragon", "slime", "magma_cube", "sulfur_cube", "creaking", "warden", "armor_stand"}
CAM_CAP = [{"dung_yen", "tia_xoay"}, {"dung_yen", "vung"}, {"bom_gan", "chiu_chung"}, {"mat_den", "quay_mat"}]
SAN_BOSS = {"B": (5, 4, 0), "A": (6, 5, 1), "S": (7, 6, 2)}
SAN = [("boss", "Boss", 134), ("quai", "Quái", 400), ("vukhi", "Vũ khí", 0), ("congcu", "Công cụ", 0), ("congtrinh", "Công trình", 267), ("coche", "Cơ chế", 134), ("bac", "Bậc", 12), ("vai", "Vai", 12)]
MAT_BANG = json.loads((GOC / "tools/v2/dulieu/mat_bang.json").read_text("utf-8"))
SAN_MOI = 534  # boss + quái + vũ khí + công cụ, trong đó boss ít nhất 134

ap = argparse.ArgumentParser()
ap.add_argument("--goi")
ap.add_argument("--tep", nargs="*")
ap.add_argument("--chot", action="store_true")
ap.add_argument("--dem", action="store_true")
A = ap.parse_args()
PHAM_VI = None
if A.goi:
    ds = json.loads((GOC / "tai-lieu/v2.0/nuoc-rut/goi-viec.json").read_text("utf-8"))
    g = next((x for x in ds if x["ma"] == A.goi), None)
    if not g:
        print("khong co goi", A.goi)
        sys.exit(2)
    PHAM_VI = g["tep_ghi"]
elif A.tep:
    PHAM_VI = A.tep

loi, canh = collections.defaultdict(list), []
kho = collections.defaultdict(dict)
for f in sorted(RES.glob("*/*.json")):
    ten = f"{f.parent.name}/{f.stem}"
    try:
        o = json.loads(f.read_text("utf-8"))
        if o.get("ma") != f.stem and f.parent.name != "dangky":
            loi[ten].append(f"ma trong tệp là {o.get('ma')!r}, phải trùng tên tệp")
        kho[f.parent.name][f.stem] = o
    except ValueError as e:
        loi[ten].append(f"JSON hỏng: {e}")


def thuoc(ten):
    if PHAM_VI is None:
        return True
    d = f"mod/res/dq2/{ten}.json"
    return any(d == p or p.endswith(("/", "_", "-")) and d.startswith(p) for p in PHAM_VI)


def xet(ten, o):
    """Có xét chất lượng không: tệp còn nháp chỉ xét khi được gọi đích danh hoặc lúc chốt."""
    return not o.get("nhap") or A.chot or (PHAM_VI is not None and thuoc(ten))


def bo_dau(s):
    s = unicodedata.normalize("NFD", s.lower().replace("đ", "d"))
    return re.sub(r"\s+", " ", re.sub(r"[^a-z0-9 ]", " ", "".join(c for c in s if not unicodedata.combining(c)))).strip()


def can(e, o, *truong):
    thieu = [t for t in truong if o.get(t) in (None, "") and not (t in ("nhanh", "hinh") and t in o)]
    if thieu:
        e.append("thiếu trường: " + ", ".join(thieu))
    return not thieu


def trong(e, o, k, tap):
    if o.get(k) not in tap:
        e.append(f"{k} = {o.get(k)!r} không có trong danh sách ({', '.join(sorted(map(str, tap))[:8])}...)")


def khoang(e, o, k, tu, den):
    v = o.get(k)
    if not isinstance(v, (int, float)) or isinstance(v, bool) or not tu <= v <= den:
        e.append(f"{k} = {v!r}, phải là số trong [{tu}; {den}]")


def tham_so(e, loai, x):
    """x: {ma, so}; kiểm mã khuôn và khoảng tham số."""
    k = kho[loai].get(x.get("ma"))
    if not k:
        e.append(f"không có {loai} {x.get('ma')!r}")
        return None
    for t, v in (x.get("so") or {}).items():
        s = k["so"].get(t)
        if not s:
            e.append(f"{loai} {k['ma']} không có tham số {t!r} (có: {', '.join(k['so'])})")
        elif not s["tu"] <= v <= s["den"]:
            e.append(f"{loai} {k['ma']}.{t} = {v}, phải trong [{s['tu']}; {s['den']}]")
    return k


def lop(e, o, bat_buoc):
    l = o.get("lop")
    if l and bat_buoc and not (SRC / (l.replace(".", "/") + ".java")).exists():
        e.append(f"chưa có lớp {l}")


def nl(e, o):
    for k, v in (o or {}).items():
        if k not in kho["bang"]["nguyenlieu"]["muc"]:
            e.append(f"không có nguyên liệu {k!r}")
        elif not isinstance(v, int) or v < 0:
            e.append(f"nguyên liệu {k} = {v!r}")


def chu_dep(e, o, ds):
    for k in ds:
        v = o.get(k)
        for s in v if isinstance(v, list) else [v]:
            if isinstance(s, str) and re.search(r"\bDQ\b|\bAI\b|TODO|lorem", s):
                e.append(f"{k} có chữ cấm: {s[:40]}")


def mac(e, o):
    for cho, m in (o.get("mac") or {}).items():
        trong(e, {"cho": cho}, "cho", {"HEAD", "CHEST", "LEGS", "FEET", "MAINHAND", "OFFHAND"})
        if m.get("mon") not in MON:
            e.append(f"mac.{cho}: không có món {m.get('mon')!r}")
        if "nhuom" in m and not re.fullmatch(r"[0-9A-Fa-f]{6}", m["nhuom"]):
            e.append(f"mac.{cho}: màu {m['nhuom']!r}")


# ---------- khuôn dời boss ----------
def hang_ma(lop, ten):
    """Một hằng số trong mã khuôn chiêu, đọc thẳng để khỏi chép tay rồi lệch."""
    m = re.search(rf"\b{ten} = ([\d.]+)", (SRC / f"dqboss/{lop}.java").read_text("utf-8"))
    if not m:
        raise SystemExit(f"khong thay hang {ten} trong dqboss/{lop}.java")
    return float(m[1]) if "." in m[1] else int(m[1])


def doi_lau(ma, p, bao):
    """Khuôn còn dời (hoặc giữ chỗ) boss tới tick thứ mấy kể từ lúc nó mở; None là khuôn không dời boss. Theo công thức trong tệp Java của khuôn."""
    lan = int(p.get("lan", 1))
    if ma == "lao":  # Mau.lao: mỗi lượt báo, lao, nghỉ 6 tick
        di = math.ceil(p["dai"] / p["toc"])
        return (lan - 1) * (bao + di + 6) + bao + di
    if ma == "bo_nhao":
        bo = max(4, hang_ma("MdBoNhao", "PHAN_XA") + math.ceil((p["ban_kinh"] + 0.2) / hang_ma("MdBoNhao", "DI_BO")) - hang_ma("MdBoNhao", "KHOA"))
        return lan * (hang_ma("MdBoNhao", "LEN") + bao + bo + 1)
    if ma == "hien_sau_lung":
        hien = hang_ma("MdHienSauLung", "HIEN")
        return (lan - 1) * (hien + bao + hang_ma("MdHienSauLung", "NGHI")) + hien + bao + 1
    if ma == "lan_troi":
        khoa = hang_ma("MdLanTroi", "KHOA")
        duoi = max(int(p["dan"]), bao - khoa)
        return (lan - 1) * (duoi + khoa + hang_ma("MdLanTroi", "NGHI")) + duoi + khoa + 1
    if ma == "do_khien":  # áp sát người bị nhắm ở mọi nhát; lấy trần: cả lúc chờ khiên muộn và lúc boss khựng
        return int(p["nhat"]) * (bao + hang_ma("MdDoKhien", "CHO") + hang_ma("MdDoKhien", "KHUNG") + hang_ma("MdDoKhien", "NGHI"))
    if ma == "phan_than":  # con thật đứng trong vòng tới khi bóng tan
        return max(bao, hang_ma("MdPhanThan", "QUAY_IT_NHAT")) + int(p["lau"])
    return None


def hai_nua_cung_doi(x):
    """Chiêu ghép mà nửa sau mở (cach_tick) khi nửa trước còn đang dời boss, cả hai cùng kéo boss đi."""
    g = x.get("ghep") or []
    if len(g) != 2 or any(m not in kho["modun"] for m in g):
        return None
    cach = x.get("cach_tick", 30)
    if not isinstance(cach, (int, float)):  # mã đọc bằng getAsDouble: chữ lạ làm boss không nạp được
        return f"B12: chiêu {x.get('ten')!r}: cach_tick = {cach!r}, phải là số"
    cach = max(1, min(200, math.floor(cach + 0.5)))  # làm tròn và kẹp như DlChieu.ghep
    xong = []
    for m in g:
        k = kho["modun"][m]
        # chiêu ghép chạy tham số mặc định của khuôn (DlChieu.luotGhep bỏ "so")
        xong.append(doi_lau(m, {t: s["mac"] for t, s in k["so"].items()}, max(k["bao"], x.get("bao", 0))))
    if None in xong or cach >= xong[0]:
        return None
    return f"B12: chiêu {x.get('ten')!r}: {g[0]} và {g[1]} cùng dời boss; cach_tick {cach} phải từ {xong[0]} trở lên, hoặc đổi một khuôn"


# cỡ lớn nhất game cho phép theo thân (sanitizeScale của lớp sinh vật); khai lớn hơn thì trong game vẫn bị kẹp
KEP_CO = {"happy_ghast": 1, "shulker": 3}
# thân có nhiều chỗ ngồi: mỗi khối trang sức một chỗ, khối dư dồn hết vào chỗ cuối nên lệch một bên
CHO_DEO = {"happy_ghast": 4}


def khong_do_noi(o):
    """Boss đòn thường là phép (khiên không chặn, trúng là xoá số đếm) thì do_khien_dung chỉ còn trông vào chiêu do_khien."""
    pha = next((x for x in o["cach_pha"] if x["ma"] == "do_khien_dung"), None)
    khai = kho["cachpha"].get("do_khien_dung")
    if not pha or not khai or not o["chi_so"].get("chem_phep"):
        return None
    so = (pha.get("so") or {}).get("so", khai["so"]["so"]["mac"])
    mac_dinh = kho["modun"]["do_khien"]["so"]["nhat"]["mac"]
    nhat = [(c.get("so") or {}).get("nhat", mac_dinh) for c in o["chieu"] if "do_khien" in (c.get("ghep") or [c.get("modun")])]
    if max(nhat, default=0) >= so:
        return None
    return f"B7: đòn thường là phép nên do_khien_dung.so = {so:g} cần một chiêu do_khien có nhat từ {so:g} trở lên, đang là {max(nhat, default=0):g}"


# ---------- boss ----------
def cac_md(b):
    ra = []
    for c in b["chieu"]:
        ra += c.get("ghep") or [c.get("modun")]
    return ra


def kiem_boss(ma, o, ky):
    e = []
    if not can(e, o, "ten", "danh_hieu", "hang", "vung", "he", "than", "kieu", "chi_so", "nhip", "rgb", "thanh", "chieu", "cach_pha", "luat_san", "loi", "thuong", "ky_vat", "y_tuong", "noi_gap", "meo"):
        return e
    trong(e, o, "hang", set("SAB")); trong(e, o, "vung", VUNG); trong(e, o, "he", TAM_HE); trong(e, o, "than", THAN - CAM_THAN); trong(e, o, "kieu", {"BO", "BAY", "BOI"})
    trong(e, o, "thanh", {"PINK", "BLUE", "RED", "GREEN", "YELLOW", "PURPLE", "WHITE"})
    if e:
        return e
    c = o["chi_so"]
    khoang(e, c, "mau", 200, 2500); khoang(e, c, "giap", 0, 20); khoang(e, c, "chem", 4, 18); khoang(e, c, "toc_do", .18, .4); khoang(e, c, "co", .5, 4); khoang(e, c, "so_gd", 2, 4); khoang(e, c, "nghi", 24, 100)
    if GAME["than"][o["than"]]["danh"] < 0 and not c.get("chem_phep"):
        e.append(f"thân {o['than']} không có sát thương gốc: chi_so.chem_phep phải là true")
    mac(e, o); nl(e, o["thuong"]); chu_dep(e, o, ("ten", "danh_hieu", "y_tuong", "meo", "noi_gap"))
    for t in o.get("trang_suc", []):
        if t["khoi"] not in KHOI:
            e.append(f"trang_suc: không có khối {t['khoi']!r}")
    n = "" if xet(f"boss/{ma}", o) else None
    ne, vai, ds, chu_ky, tung = collections.Counter(), collections.Counter(), [], 0, set()
    for i, x in enumerate(o["chieu"]):
        t = f"chiêu {x.get('ten')!r}: "
        if x.get("ten") in tung:
            e.append(t + "trùng tên trong cùng boss")
        tung.add(x.get("ten"))
        khoang(e, x, "st", 0, 24); khoang(e, x, "gd", 1, c["so_gd"])
        if h := x.get("hieu_ung"):
            if h.split(":")[0] not in HIEU_UNG:
                e.append(t + f"không có hiệu ứng {h!r}")
        for m in x.get("ghep") or [x.get("modun")]:
            k = kho["modun"].get(m)
            if not k:
                if m == "ky_" + ma and o["hang"] == "S":
                    if n is not None:
                        e.append(t + f"chưa có khuôn ký tên mod/res/dq2/modun/{m}.json")
                    chu_ky += 1
                    ne["riêng " + m] += 1
                else:
                    e.append(t + f"không có khuôn {m!r}")
                continue
            if o["kieu"] not in k["kieu"]:
                e.append(t + f"khuôn {m} không hợp boss kiểu {o['kieu']}")
            if k.get("rieng") and k["rieng"] != ma:
                e.append(t + f"khuôn {m} là chữ ký của {k['rieng']}")
            if n is not None:
                lop(e, k, A.chot)
        if x.get("ghep"):
            if x.get("so"):
                e.append(t + "chiêu ghép không nhận so")
            if len(x["ghep"]) != 2:
                e.append(t + "ghep phải đúng hai khuôn")
            ky[frozenset(x["ghep"])].append(ma)
            chu_ky += 1
        elif x.get("modun") in kho["modun"]:
            tham_so(e, "modun", {"ma": x["modun"], "so": x.get("so")})
            k = kho["modun"][x["modun"]]
            ne[k["ne"]] += 1
            vai[k["vai"]] += 1
            ds.append(x["modun"])
            chu_ky += k.get("rieng") == ma
    for loai, truong in (("cachpha", "cach_pha"), ("luatsan", "luat_san")):
        for x in o[truong]:
            if (k := tham_so(e, loai, x)) and n is not None:
                lop(e, k, A.chot)
    if n is None:
        return e
    it, itne, ky_can = SAN_BOSS[o["hang"]]
    if len(o["chieu"]) < it:
        e.append(f"B1: {len(o['chieu'])} chiêu, hạng {o['hang']} cần {it}")
    if len(ne) < itne:
        e.append(f"B2: {len(ne)} cách né khác nhau, cần {itne}")
    if ne and max(ne.values()) > 2:
        e.append(f"B3: quá 2 chiêu cùng cách né {ne.most_common(1)[0][0]!r}")
    if chu_ky < ky_can:
        e.append(f"B4: {chu_ky} chiêu ký tên, cần {ky_can}")
    if len(set(ds)) < len(ds):
        e.append("một khuôn dùng hai lần")
    if len(o["cach_pha"]) < (2 if o["hang"] == "S" else 1):
        e.append("B7: hạng S cần 2 cách phá, hạng khác cần 1")
    if o["hang"] != "B" and all(x["ma"] == "khong_luat" for x in o["luat_san"]):
        e.append("B8: hạng A, S phải có luật sân")
    for cap in CAM_CAP:
        if cap <= set(cac_md(o)):
            e.append(f"B9: cặp cấm {sorted(cap)}")
    if vai["goi"] > 1 or vai["khong"] > 2 or vai["giu"] > 2:
        e.append(f"B11: vai trò chiêu {dict(vai)} (tối đa goi 1, khong 2, giu 2)")
    if o["kieu"] == "BAY" and o["chieu"][1].get("modun") != "bo_nhao":
        e.append("B12: boss bay phải có bo_nhao ở vị trí chiêu thứ hai")
    for x in o["chieu"]:
        if x.get("di") is True and "bo_nhao" in (x.get("ghep") or [x.get("modun")]):
            e.append(f"B12: chiêu {x.get('ten')!r}: bo_nhao phải để di false vì boss tự dời theo đường bổ")
        if x.get("di") is True and "phan_than" in (x.get("ghep") or [x.get("modun")]):
            e.append(f"B12: chiêu {x.get('ten')!r}: phan_than phải để di false vì con thật mà bước đi thì lộ ngay")
        if loi_doi := hai_nua_cung_doi(x):
            e.append(loi_doi)
    if o["hang"] != "S" and len(o["luat_san"]) > 1:
        e.append(f"B8: hạng {o['hang']} chỉ được khai một luật sân (DlSanDoi chỉ đổi sang mục thứ hai ở hạng S), đang có {len(o['luat_san'])}")
    for x in o["chieu"]:
        if o["kieu"] == "BAY" and x.get("di") is True and "bom_gan" in (x.get("ghep") or [x.get("modun")]):
            e.append(f"B12: chiêu {x.get('ten')!r}: boss bay dùng bom_gan phải để di false, không thì người mang bom một mình không chạy tới trả được")
    if o["than"] in KEP_CO and c["co"] > KEP_CO[o["than"]]:
        e.append(f"co = {c['co']}: game kẹp cỡ thân {o['than']} ở {KEP_CO[o['than']]}, trang sức và tầm đặt theo cỡ lớn hơn sẽ lệch chỗ")
    if len(o.get("trang_suc", [])) > CHO_DEO.get(o["than"], 99):
        e.append(f"trang_suc: thân {o['than']} chỉ có {CHO_DEO[o['than']]} chỗ đeo, đang có {len(o['trang_suc'])} khối")
    if loi_do := khong_do_noi(o):
        e.append(loi_do)
    l = o["loi"]
    if len(l["ra_mat"]) < 3 or len(l["doi_pha"]) < (c["so_gd"] - 1) or len(l["thua"]) < 2:
        e.append(f"lời: cần ra_mat ≥ 3, doi_pha ≥ {c['so_gd'] - 1}, thua ≥ 2; đang {len(l['ra_mat'])}, {len(l['doi_pha'])}, {len(l['thua'])}")
    if any(len(s) > 130 for x in l.values() for s in x):
        e.append("một câu lời dài quá 130 ký tự")
    if any(len(x.get("dau_hieu", "")) < 12 for x in o["chieu"]):
        e.append("mỗi chiêu phải có dau_hieu tả điều nhìn thấy trước đòn")
    if not any(x.get("so") for x in o["chieu"]):
        e.append("chưa chỉnh tham số chiêu nào (so đều rỗng): boss chưa có nhịp riêng")
    return e


def D(a, b):
    ma, mb = set(cac_md(a)), set(cac_md(b))
    pa, pb = {x["ma"] for x in a["cach_pha"]}, {x["ma"] for x in b["cach_pha"]}
    la, lb = {x["ma"] for x in a["luat_san"]}, {x["ma"] for x in b["luat_san"]}
    return (.20 * (a["than"] != b["than"]) + .35 * (1 - len(ma & mb) / len(ma | mb)) + .15 * (pa != pb) + .15 * (la != lb)
            + .05 * (abs(a["chi_so"]["nghi"] - b["chi_so"]["nghi"]) >= 16) + .10 * (a["he"] != b["he"]))


# ---------- quái ----------
def bo_quai(o):
    return o["than"], frozenset(x["ma"] for x in o["net"]), o["he"]


def kiem_quai(ma, o):
    e = []
    if not can(e, o, "ten", "loai", "vung", "he", "than", "chi_so", "net", "do_hiem", "gio", "y_tuong", "diem_yeu", "noi_gap", "chien_loi_pham"):
        return e
    if not ma.startswith("q_"):
        e.append("mã quái phải bắt đầu bằng q_")
    trong(e, o, "loai", {"thu_dich", "hien", "tinh_anh", "trung_lap"}); trong(e, o, "vung", VUNG); trong(e, o, "he", TAM_HE); trong(e, o, "do_hiem", {"thuong", "it", "hiem"}); trong(e, o, "gio", {"moi", "ngay", "dem"})
    trong(e, o, "than", THAN - {"mannequin", "wither", "ender_dragon", "armor_stand", "warden", "player"})
    c = o["chi_so"]
    khoang(e, c, "mau", 4, 160); khoang(e, c, "danh", 0, 16); khoang(e, c, "toc", .6, 1.6); khoang(e, c, "co", .4, 2.4)
    if o["than"] in THAN and GAME["than"][o["than"]]["danh"] < 0 and c.get("danh", 0) > 0 and not c.get("danh_phep"):
        e.append(f"thân {o['than']} không có sát thương gốc: chi_so.danh_phep phải là true")
    if not 1 <= len(o["net"]) <= 3:
        e.append("cần 1 tới 3 nết")
    for x in o["net"]:
        if (k := tham_so(e, "net", x)) and xet(f"quai/{ma}", o):
            lop(e, k, A.chot)
    mac(e, o); nl(e, o.get("thuong")); chu_dep(e, o, ("ten", "y_tuong", "diem_yeu", "noi_gap"))
    if xet(f"quai/{ma}", o):
        if len(o["y_tuong"]) < 40 or len(o["diem_yeu"]) < 12:
            e.append("y_tuong ≥ 40 ký tự, diem_yeu ≥ 12 ký tự")
        if not any(x.get("so") for x in o["net"]):
            e.append("chưa chỉnh tham số nết nào")
    return e


# ---------- vũ khí, công cụ ----------
NGUON = {"boss": "boss", "congtrinh": None, "coche": "coche", "raid": "raid", "lo_ren": None, "quai": "quai"}


def kiem_mon(loai, ma, o):
    e = []
    if not can(e, o, "ten", "loai", "bac", "he", "nen", "hinh", "dong", "mo_ta", "nguon"):
        return e
    khoang(e, o, "bac", 1, 12); trong(e, o, "he", TAM_HE); trong(e, o, "nen", MON)
    if o["hinh"] and not re.fullmatch(r"[a-z0-9_]+:[a-z0-9_/.-]+", o["hinh"]):
        e.append(f"hinh {o['hinh']!r} không đúng dạng không_gian:mã")
    for x in o["dong"]:
        k = tham_so(e, "dong", x)
        if k:
            lop(e, k, A.chot)
            if k["loai"] != ("vukhi" if loai == "vukhi" else "congcu"):
                e.append(f"dòng {k['ma']} là của {k['loai']}")
    if loai == "vukhi":
        trong(e, o, "loai", {"cay", "doc"}); trong(e, o, "vai", set(VAI)); trong(e, o, "nhanh", {"", "a", "b", "hop"})
        khoang(e, o, "danh", 0, 60); khoang(e, o, "toc", .3, 4); khoang(e, o, "tam", -1, 3); khoang(e, o, "giap", 0, 8)
        if not ma.startswith(o["loai"] + "_"):
            e.append("mã vũ khí bắt đầu bằng cay_ hoặc doc_ theo loai")
        if o["loai"] == "doc" and not 1 <= len(o["dong"]) <= 3:
            e.append("vũ khí độc bản cần 1 tới 3 dòng")
    else:
        khoang(e, o, "toc_dao", 0, 16); khoang(e, o, "ben", 0, 8000)
        if not o["dong"]:
            e.append("công cụ phải có ít nhất 1 dòng")
    for k, v in o["nguon"].items():
        if k not in NGUON:
            e.append(f"nguon lạ {k!r}")
        elif NGUON[k] and v not in kho[NGUON[k]]:
            e.append(f"nguon: không có {k} {v!r}")
        elif k == "lo_ren" and v and v not in kho["vukhi"] and (A.chot or PHAM_VI):
            e.append(f"nguon.lo_ren: chưa có {v!r}")
        elif k == "congtrinh" and v not in MAT_BANG and v not in kho["congtrinh"]:
            e.append(f"nguon.congtrinh: {v!r} không phải mã mặt bằng hay mã công trình")
    chu_dep(e, o, ("ten", "mo_ta"))
    if any(len(s) > 110 for s in o["mo_ta"]):
        e.append("một dòng mo_ta dài quá 110 ký tự")
    return e


# ---------- vai, cơ chế, bậc, công trình, khuôn ----------
def kiem_vai(ma, o):
    e = []
    if not can(e, o, "ten", "lop", "y", "gay", "chiu", "nhanh", "noi_tai", "chieu", "tuyet_ky", "vach", "loi_dung", "meo"):
        return e
    trong(e, o, "ma", set(VAI)); khoang(e, o, "gay", .5, 1.55); khoang(e, o, "chiu", .5, 1.3)
    if xet(f"vai/{ma}", o):
        lop(e, o, True)
        if {c["nhanh"] for c in o["chieu"]} < {"a", "b"}:
            e.append("cần chiêu cho cả hai nhánh a, b")
        if len(o["loi_dung"]) < 3 or len(o["meo"]) < 3:
            e.append("cần 3 loi_dung và 3 meo cho trang hướng dẫn")
        cay = [x for x in kho["vukhi"].values() if x.get("vai") == ma and x["loai"] == "cay"]
        if A.chot and len(cay) < 17:
            e.append(f"cây vũ khí mới có {len(cay)}/17 món")
    return e


def kiem_coche(ma, o):
    e = []
    if not can(e, o, "ten", "cc", "nhom", "loai", "mo_ta"):
        return e
    trong(e, o, "loai", {"luat_moi", "du_lieu"})
    if len(ma) > 26:
        e.append("mã dài quá 26 ký tự")
    if xet(f"coche/{ma}", o):
        if "trong_he" in o:
            if not o.get("tep") or not (GOC / o["tep"]).exists():
                e.append(f"trong_he: 'tep' phải trỏ tới tệp Java làm cơ chế này, đang là {o.get('tep')!r}")
        elif "lop" in o:
            lop(e, o, True)
        else:
            e.append("cần lop hoặc trong_he")
        if len(o.get("cach_choi", "")) < 40:
            e.append("cach_choi phải nói người chơi làm gì, từ 40 ký tự")
        chu_dep(e, o, ("ten", "mo_ta", "cach_choi"))
    return e


def kiem_congtrinh(ma, o):
    e = []
    if not can(e, o, "ten", "mat_bang", "bien_the", "vung", "kieu", "tham_so", "hang_ruong", "viec", "su"):
        return e
    trong(e, o, "vung", VUNG); trong(e, o, "kieu", {"san_boss", "o_quai", "di_tich", "hiem", "lang", "bia"}); khoang(e, o, "hang_ruong", 0, 4)
    if ma != f"{o['mat_bang']}_{o['bien_the']}":
        e.append("mã phải là <mặt bằng>_<biến thể>")
    for q in o.get("quai", []):
        if q not in kho["quai"]:
            e.append(f"không có quái {q!r}")
    for b in [o["boss"]] if o.get("boss") else []:
        if b not in kho["boss"]:
            e.append(f"không có boss {b!r}")
    if xet(f"congtrinh/{ma}", o):
        if not list(DATA.glob(f"structure/{ma}.nbt")) and not list(DATA.glob(f"structure/{ma}/*.nbt")):
            e.append(f"chưa có khuôn mod/res/data/thapdem/structure/{ma}.nbt")
        if len(o["su"]) < 60 or len(o["viec"]) < 40:
            e.append("su ≥ 60 ký tự, viec ≥ 40 ký tự")
        chu_dep(e, o, ("ten", "viec", "su"))
    return e


def kiem_khuon(loai, ma, o):
    e = []
    can(e, o, "ten", "lop", "mo_ta")
    for t, s in o.get("so", {}).items():
        if not s["tu"] <= s["mac"] <= s["den"]:
            e.append(f"tham số {t}: mac phải nằm trong [tu; den]")
    if loai == "modun":
        can(e, o, "ne", "vai", "kieu")
        khoang(e, o, "bao", 20, 90)
        if not isinstance(o.get("ngat", False), bool):
            e.append(f"ngat = {o['ngat']!r}, phải là true hoặc false")
    if A.chot or PHAM_VI is not None:
        lop(e, o, True)
    return e


ky = collections.defaultdict(list)
for ma, o in kho["boss"].items():
    loi[f"boss/{ma}"] += kiem_boss(ma, o, ky)
for ma, o in kho["quai"].items():
    loi[f"quai/{ma}"] += kiem_quai(ma, o)
for l in ("vukhi", "congcu"):
    for ma, o in kho[l].items():
        loi[f"{l}/{ma}"] += kiem_mon(l, ma, o)
for l, f in (("vai", kiem_vai), ("coche", kiem_coche), ("congtrinh", kiem_congtrinh)):
    for ma, o in kho[l].items():
        loi[f"{l}/{ma}"] += f(ma, o)
for l in ("modun", "net", "cachpha", "luatsan", "dong"):
    for ma, o in kho[l].items():
        loi[f"{l}/{ma}"] += kiem_khuon(l, ma, o)
for ma, o in kho["bac"].items():
    khoang(loi[f"bac/{ma}"], o, "so", 1, 12)
    nl(loi[f"bac/{ma}"], o.get("gia"))
    if xet(f"bac/{ma}", o) and o["so"] > 1 and not o.get("gia"):
        loi[f"bac/{ma}"].append("chưa có gia")
for ma, o in kho["raid"].items():
    can(loi[f"raid/{ma}"], o, "ten", "kieu", "mo_ta")

# ---------- luật giữa các mục ----------
hong = {t for t, e in loi.items() if any("thiếu trường" in x for x in e)}
ten_ai = collections.defaultdict(list)
for l in ("boss", "quai", "vukhi", "congcu", "congtrinh", "vai"):
    for ma, o in kho[l].items():
        ten_ai[bo_dau(o.get("ten", ma))].append(f"{l}/{ma}")
for ten, ds in ten_ai.items():
    if len(ds) > 1:
        for t in ds:
            loi[t].append(f"tên trùng với {', '.join(x for x in ds if x != t)}")
for cap, ds in ky.items():
    if len(ds) > 1:
        for ma in ds:
            loi[f"boss/{ma}"].append(f"B4: cặp ghép {sorted(cap)} đã có ở {', '.join(x for x in ds if x != ma)}")
gan_nhap = 0
bs = {m: o for m, o in kho["boss"].items() if f"boss/{m}" not in hong}
for (a, x), (b, y) in itertools.combinations(bs.items(), 2):
    d, san = D(x, y), .55 if x["vung"] == y["vung"] else .40 if x["hang"] == y["hang"] else .30
    if d < san - 1e-9:
        gan_nhap += 1
        for p, q in ((a, b), (b, a)):
            if xet(f"boss/{p}", bs[p]):
                loi[f"boss/{p}"].append(f"quá giống boss {q}: D = {d:.2f} < {san} (đổi khuôn chiêu, cách phá, luật sân hoặc thân)")
bo, vung_than = collections.defaultdict(list), collections.defaultdict(list)
for ma, o in kho["quai"].items():
    if f"quai/{ma}" not in hong:
        bo[bo_quai(o)].append(ma)
        vung_than[o["vung"], o["than"], frozenset(x["ma"] for x in o["net"])].append(ma)
for k, ds in vung_than.items():
    if len(ds) > 1:
        for ma in ds:
            if xet(f"quai/{ma}", kho["quai"][ma]):
                loi[f"quai/{ma}"].append(f"Q1: cùng vùng, cùng thân, cùng bộ nết với {', '.join(x for x in ds if x != ma)}")
bo_mon = collections.defaultdict(list)
for l in ("vukhi", "congcu"):
    for ma, o in kho[l].items():
        if f"{l}/{ma}" not in hong and o["dong"]:
            bo_mon[l, "" if l == "vukhi" else o["nen"].split("_")[-1], frozenset(x["ma"] for x in o["dong"])].append(ma)
for (l, _, k), ds in bo_mon.items():
    ds2 = [m for m in ds if not m.startswith("cay_")]
    for ma in ds2 if len(ds2) > 1 else []:
        loi[f"{l}/{ma}"].append(f"V1: bộ dòng {sorted(k)} trùng với {', '.join(x for x in ds2 if x != ma)}")

# ---------- bảng đếm ----------
def moi_that(l):
    ds = {m: o for m, o in kho[l].items() if f"{l}/{m}" not in hong}
    if l == "quai":
        return sum(1 for v in bo.values() if v)
    if l == "vukhi":  # mới thật: độc bản, và mốc I, VII (hai nhánh), XII của mỗi cây
        return sum(1 for o in ds.values() if o["loai"] == "doc" or o["bac"] in (1, 7, 12))
    if l == "congtrinh":
        return len({o["mat_bang"] for o in ds.values()})
    if l == "coche":
        return sum(1 for o in ds.values() if o["loai"] == "luat_moi")
    return len(ds)


print(f"{'loại':<12}{'tổng':>6}{'mới thật':>10}{'biến thể':>10}{'còn nháp':>10}{'sàn':>6}  kết quả")
tong = tong_moi = nhap_moi = 0
thieu_san = []
for l, ten, san in SAN:
    n, m = len(kho[l]), moi_that(l)
    nh = sum(1 for o in kho[l].values() if o.get("nhap"))
    if l in ("boss", "quai", "vukhi", "congcu"):
        tong, tong_moi, nhap_moi = tong + n, tong_moi + m, nhap_moi + nh
    dat = n - nh >= san
    if not dat:
        thieu_san.append(ten)
    print(f"{ten:<12}{n:>6}{m:>10}{n - m:>10}{nh:>10}{san or '-':>6}  {'đạt' if dat else 'thiếu ' + str(san - n + nh)}")
print(f"{'Thứ mới':<12}{tong:>6}{tong_moi:>10}{tong - tong_moi:>10}{nhap_moi:>10}{SAN_MOI:>6}  {'đạt' if tong - nhap_moi >= SAN_MOI else 'thiếu ' + str(SAN_MOI - tong + nhap_moi)}   (boss + quái + vũ khí + công cụ)")
if tong - nhap_moi < SAN_MOI:
    thieu_san.append("Thứ mới")
print("khuôn: " + ", ".join(f"{l} {len(kho[l])}" for l in ("modun", "net", "cachpha", "luatsan", "dong", "raid")) + f" | cặp boss còn quá giống (kể cả nháp): {gan_nhap}")
if A.dem:
    sys.exit(0)

if PHAM_VI is not None:
    co = [t for l in kho for t in (f"{l}/{m}" for m in kho[l]) if thuoc(t)]
    if not co:
        loi["gói"].append("không có tệp dữ liệu nào thuộc phạm vi: " + ", ".join(PHAM_VI))
    for t in co:
        if kho[t.split("/")[0]][t.split("/")[1]].get("nhap"):
            loi[t].append('còn "nhap": true: làm xong thì xoá dòng này')
    print("xét", len(co), "tệp trong phạm vi")
elif A.chot:
    for l in kho:
        nh = [m for m, o in kho[l].items() if o.get("nhap")]
        if nh:
            loi[l].append(f"còn {len(nh)} tệp nháp: {', '.join(nh[:6])}...")
    if thieu_san:
        loi["sàn"].append("chưa đủ sàn: " + ", ".join(thieu_san))
so = 0
for t in sorted(loi):
    if loi[t] and (t in ("gói",) or thuoc(t)):
        for x in loi[t]:
            so += 1
            if so <= 200:
                print(f"LỖI {t}: {x}")
print("ĐẠT" if not so else f"{so} lỗi")
sys.exit(1 if so else 0)
