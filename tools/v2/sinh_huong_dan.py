"""Sinh trang hướng dẫn 2.0 (một tệp HTML tự đủ) từ mod/res/dq2.
  python -I -X utf8 tools/v2/sinh_huong_dan.py          ghi tai-lieu/v2.0/huong-dan/index.html
  python -I -X utf8 tools/v2/sinh_huong_dan.py --kiem   ghi rồi tự kiểm (mã trỏ tới, tính lặp lại, tài nguyên ngoài, tương phản)
Tệp còn "nhap" không lên trang. Cùng dữ liệu cho ra cùng tệp. Mã thoát 0 đạt, 1 có lỗi.
"""
import html, json, pathlib, re, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
RES = GOC / "mod/res/dq2"
RA = GOC / "tai-lieu/v2.0/huong-dan/index.html"
MAT_BANG = GOC / "tools/v2/dulieu/mat_bang.json"

VAI = {"hiep_si": "Hiệp Sĩ", "thiet_ve": "Thiết Vệ", "cuong_chien": "Cuồng Chiến", "thuong_ky": "Thương Kỵ",
       "anh_sat": "Ảnh Sát", "tien_thu": "Tiễn Thủ", "hoa_khi_su": "Hoả Khí Sư", "chu_su": "Chú Sư", "te_tu": "Tế Tư",
       "trong_tran": "Trống Trận", "ngu_linh_su": "Ngự Linh Sư", "phong_an_su": "Phong Ấn Sư"}
VUNG = {"bai_trieu": "Bãi Triều", "bien_sau": "Biển Sâu", "long_dat": "Lòng Đất", "nether": "Hoả Ngục",
        "nui_bang": "Núi Băng", "phe_tich": "Phế Tích", "rung_dam": "Rừng Đầm", "sa_mac": "Sa Mạc",
        "san_chuong": "Sân Chuông", "the_end": "Hư Vô", "bau_troi": "Bầu Trời", "co_may": "Cỗ Máy", "nghia_dia": "Nghĩa Địa"}
KIEU_BOSS = {"BO": "Đi bộ", "BAY": "Bay", "BOI": "Bơi"}
LOAI_QUAI = {"thu_dich": "Thù địch", "tinh_anh": "Tinh anh", "trung_lap": "Trung lập", "hien": "Hiền"}
DO_HIEM = {"thuong": "Hay gặp", "it": "Ít gặp", "hiem": "Hiếm"}
GIO = {"moi": "Mọi lúc", "ngay": "Ban ngày", "dem": "Ban đêm"}
KIEU_CT = {"san_boss": "Sân boss", "o_quai": "Ổ quái", "di_tich": "Di tích", "hiem": "Nơi hiếm", "lang": "Làng", "bia": "Bia đá"}
LOAI = ("bac", "vai", "vukhi", "congcu", "boss", "quai", "congtrinh", "coche", "modun", "net", "cachpha", "luatsan", "dong", "raid")
# màu nền và chữ; --kiem đo tương phản từng cặp chữ trên nền
MAU = {"nen": "#15100d", "the": "#221814", "chim": "#1b1310", "vien": "#4d382b", "chu": "#f5e9dc", "mo": "#cbb39b",
       "lua": "#ffa552", "sang": "#ffd08a"}
CAP_CHU = [("chu", "nen"), ("chu", "the"), ("chu", "chim"), ("mo", "nen"), ("mo", "the"), ("mo", "chim"),
           ("lua", "nen"), ("lua", "the"), ("sang", "the"), ("sang", "chim"), ("nen", "lua")]


# ---------- đọc dữ liệu ----------
def doc_tat_ca():
    """Trả (tất cả theo loại, lỗi đọc). Mỗi loại là {mã: món}, xếp theo mã."""
    du, loi = {}, []
    for loai in LOAI:
        du[loai] = {}
        for tep in sorted((RES / loai).glob("*.json"), key=lambda p: p.name):
            try:
                mon = json.loads(tep.read_text(encoding="utf-8"))
                du[loai][mon["ma"]] = mon
            except (ValueError, KeyError, OSError) as e:
                loi.append(f"{loai}/{tep.name}: không đọc được ({type(e).__name__})")
    for ten in ("he", "nguyenlieu"):
        du[ten] = json.loads((RES / f"bang/{ten}.json").read_text(encoding="utf-8"))["muc"]
    du["matbang"] = json.loads(MAT_BANG.read_text(encoding="utf-8"))
    return du, loi


def san(du, loai):
    """Các món đã xong (bỏ bản nháp)."""
    return [m for m in du[loai].values() if not m.get("nhap")]


def kiem_tro(du):
    """Mọi mã mà món sẽ lên trang trỏ tới đều phải có tệp. Trả (số mã đã soát, lỗi)."""
    loi, dem = [], [0]

    def co(noi, ma, kho):
        dem[0] += 1
        if ma not in kho:
            loi.append(f"{noi}: không có mã '{ma}'")

    for b in san(du, "boss"):
        n = "boss/" + b["ma"]
        co(n, b["vung"], VUNG)
        co(n, b["he"], du["he"])
        for c in b["chieu"]:
            for m in c.get("ghep") or [c.get("modun")]:
                co(n, m, du["modun"])
        for x in b["cach_pha"]:
            co(n, x["ma"], du["cachpha"])
        for x in b["luat_san"]:
            co(n, x["ma"], du["luatsan"])
        for k in b["thuong"]:
            co(n, k, du["nguyenlieu"])
    for q in san(du, "quai"):
        n = "quai/" + q["ma"]
        co(n, q["vung"], VUNG)
        co(n, q["he"], du["he"])
        for x in q["net"]:
            co(n, x["ma"], du["net"])
        for k in q.get("thuong", {}):
            co(n, k, du["nguyenlieu"])
    for loai in ("vukhi", "congcu"):
        for v in san(du, loai):
            n = f"{loai}/{v['ma']}"
            if loai == "vukhi":
                co(n, v["vai"], VAI)
            co(n, v["he"], du["he"])
            for x in v["dong"]:
                co(n, x["ma"], du["dong"])
            for khoa, ma in v["nguon"].items():
                if khoa == "lo_ren":
                    if ma:
                        co(n, ma, du["vukhi"] if loai == "vukhi" else du["congcu"])
                elif khoa == "congtrinh":
                    co(n, ma, du["matbang"] if ma in du["matbang"] else du["congtrinh"])
                else:
                    co(n, ma, du.get(khoa, {}))
    for c in san(du, "congtrinh"):
        n = "congtrinh/" + c["ma"]
        co(n, c["vung"], VUNG)
        co(n, c["mat_bang"], du["matbang"])
        for q in c["quai"]:
            co(n, q, du["quai"])
    for b in san(du, "bac"):
        for k in b["gia"]:
            co("bac/" + b["ma"], k, du["nguyenlieu"])
    return dem[0], loi


# ---------- dựng HTML ----------
def e(s):
    return html.escape(str(s), quote=True)


def so(x):
    return str(int(x)) if x == int(x) else str(x).replace(".", ",")


def p(chu, lop=""):
    return f'<p class="{lop}">{e(chu)}</p>' if lop else f"<p>{e(chu)}</p>"


def nhan(chu, lop=""):
    return f'<span class="nhan {lop}">{e(chu)}</span>'


def nhan_he(du, ma):
    h = du["he"][ma]
    return f'<span class="nhan"><i class="cham" style="background:#{e(h["rgb"])}" aria-hidden="true"></i>Hệ {e(h["ten"])}</span>'


def gia(du, d):
    return ", ".join(f"{so(n)} {du['nguyenlieu'][k]['ten']}" for k, n in d.items())


def ds(muc):
    return "<ul>" + "".join(f"<li>{x}</li>" for x in muc) + "</ul>" if muc else ""


def the(tom, than, thuoc="", lop="muc"):
    """Một thẻ mở ra được (details dùng được bằng bàn phím mà không cần JavaScript)."""
    return f'<details class="{lop}"{thuoc}><summary>{tom}</summary><div class="than">{than}</div></details>'


def ten_nguon(du, v):
    for khoa, ma in v["nguon"].items():
        if khoa == "lo_ren":
            if not ma:
                return "Rèn thẳng ở lò"
            truoc = du["vukhi"].get(ma) or du["congcu"].get(ma)
            return f"Rèn từ {truoc['ten']}" if truoc and not truoc.get("nhap") else "Rèn từ món bậc trước"
        if khoa == "congtrinh" and ma in du["matbang"]:
            return "Tìm trong công trình " + du["matbang"][ma]
        mon = du[khoa].get(ma)
        if not mon or mon.get("nhap"):
            return "Nơi kiếm đang được hoàn thiện"
        return {"boss": "Rơi từ boss ", "congtrinh": "Tìm trong công trình ", "raid": "Thưởng từ ",
                "coche": "Có được qua ", "quai": "Rơi từ "}[khoa] + mon["ten"]
    return ""


def than_vu_khi(du, v):
    chi_so = f"Sát thương {so(v['danh'])}, {so(v['toc'])} nhát mỗi giây" if "danh" in v else f"Tốc đào {so(v['toc_dao'])}, độ bền {so(v['ben'])}"
    dong = [f"<b>{e(du['dong'][d['ma']]['ten'])}.</b> {e(du['dong'][d['ma']]['mo_ta'])}" for d in v["dong"]]
    return (f'<p class="nhan-hang">{nhan_he(du, v["he"])}{nhan(chi_so)}</p>'
            + "".join(p(m) for m in v["mo_ta"]) + ds(dong) + p(ten_nguon(du, v), "mo"))


def nut_cay(du, mon, bac):
    """Một ô trong cây: bậc, tên món (nếu đã có) và giá của bậc."""
    dau = f'<span class="bac">Bậc {bac["so"]}</span> '
    gia_bac = p("Giá bậc " + bac["ten"] + ": " + gia(du, bac["gia"]), "mo") if bac["gia"] else p("Nhận ở Lò Rèn, lần đầu không tốn gì. Làm mất thì trả giá mới nhận lại được.", "mo")
    if mon is None:
        return the(dau + e(bac["ten"]), p("Món ở bậc này chưa ghi vào sổ rèn.", "mo") + gia_bac, lop="nut trong")
    return the(dau + e(mon["ten"]), than_vu_khi(du, mon) + gia_bac, f' id="{e(mon["ma"])}"', "nut")


def cay_vai(du, ma_vai, mon_cay, nhanh):
    bac = sorted(san(du, "bac"), key=lambda b: b["so"])
    o = {(m["bac"], m["nhanh"]): m for m in mon_cay}
    hang = lambda ds_bac, nh: "".join(f"<li>{nut_cay(du, o.get((b['so'], nh)), b)}</li>" for b in ds_bac)
    than = [b for b in bac if b["so"] <= 6]
    giua = [b for b in bac if 7 <= b["so"] <= 11]
    cot = "".join(f'<div class="cot"><h5>Nhánh {e(nhanh.get(k, k.upper()))}</h5><ol>{hang(giua, k)}</ol></div>' for k in ("a", "b"))
    return (f'<div class="cay" role="group" aria-label="Cây vũ khí {e(VAI[ma_vai])}"><ol>{hang(than, "")}</ol>'
            f'<div class="re">{cot}</div><ol class="hop">{hang([b for b in bac if b["so"] == 12], "hop")}</ol></div>')


def mot_minh(v):
    """Phần bù khi đi một mình, cùng câu với trang Vai trong game (TrangVai.dongMotMinh)."""
    m = v.get("mot_minh") or {}
    danh, chiu = int((m.get("gay", 1) - 1) * 100 + 0.5), int((1 - m.get("chiu", 1)) * 100 + 0.5)
    y = ([f"đánh mạnh hơn {danh} %"] if danh > 0 else []) + ([f"chịu đòn nhẹ hơn {chiu} %"] if chiu > 0 else [])
    return f"Đi một mình (không ai trong 48 khối) thì {' và '.join(y)}." if y else ""


def muc_vai(du):
    ra = []
    vu_khi = san(du, "vukhi")
    for ma, ten in VAI.items():
        v = du["vai"].get(ma)
        v = v if v and not v.get("nhap") else None
        cua = [x for x in vu_khi if x["vai"] == ma]
        doc = sorted((x for x in cua if x["loai"] == "doc"), key=lambda x: (x["bac"], x["ten"]))
        than = ""
        if v:
            than += p(v["y"]) + f'<p class="nhan-hang">{nhan("Tay phụ: " + v["tay_phu"])}</p>'
            than += f"<h4>Nội tại: {e(v['noi_tai']['ten'])}</h4>" + p(v["noi_tai"]["mo_ta"])
            than += p(mot_minh(v)) if mot_minh(v) else ""
            than += "<h4>Chiêu</h4>" + ds([f"<b>{e(c['ten'])}</b> (nhánh {e(v['nhanh'].get(c['nhanh'], 'chung'))}, hồi {so(round(c['hoi'] / 20, 1))} giây): {e(c['mo_ta'])}" for c in v["chieu"]])
            than += f"<h4>Tuyệt kỹ: {e(v['tuyet_ky']['ten'])}</h4>" + p(v["tuyet_ky"]["mo_ta"])
            than += "<h4>Lối dựng</h4>" + ds([f"<b>{e(x['ten'])}</b>: {e(x['do'])}. Hợp khi: {e(x['khi'])}" for x in v["loi_dung"]])
            than += "<h4>Mẹo</h4>" + ds([e(x) for x in v["meo"]])
        else:
            than += p("Phần kể về vai này đang được viết. Cây rèn và vũ khí đã xem được.", "mo")
        than += "<h4>Cây rèn</h4>" + cay_vai(du, ma, [x for x in cua if x["loai"] == "cay"], v["nhanh"] if v else {})
        if doc:
            than += "<h4>Vũ khí độc bản</h4>" + "".join(
                the(f'<span class="bac">Bậc {x["bac"]}</span> {e(x["ten"])}', than_vu_khi(du, x), f' id="{e(x["ma"])}"', "nut") for x in doc)
        ra.append(the(f'<span class="ten">{e(ten)}</span>' + (f' <span class="phu">{e(v["nhom"])}</span>' if v else ""), than, f' id="vai-{ma}"'))
    cu = san(du, "congcu")
    if cu:
        ra.append(the('<span class="ten">Công cụ</span> <span class="phu">đào, chặt, gặt</span>',
                      "".join(the(f'<span class="bac">Bậc {x["bac"]}</span> {e(x["ten"])}', than_vu_khi(du, x), f' id="{e(x["ma"])}"', "nut") for x in cu)))
    return "".join(ra)


def muc_boss(du):
    ra = []
    thu_tu = list(VUNG)
    for b in sorted(san(du, "boss"), key=lambda b: (thu_tu.index(b["vung"]), "BAS".index(b["hang"]), b["ten"])):
        chieu = []
        for c in b["chieu"]:
            ne = ", rồi ".join(du["modun"][m]["ne"] for m in (c.get("ghep") or [c.get("modun")]))
            chieu.append(f"<b>{e(c['ten'])}</b> (giai đoạn {c['gd']}). Dấu hiệu: {e(c['dau_hieu'])}. Cách né: {e(ne)}.")
        pha = [f"<b>{e(du['cachpha'][x['ma']]['ten'])}.</b> {e(x.get('loi') or du['cachpha'][x['ma']]['mo_ta'])}" for x in b["cach_pha"]]
        luat = [f"<b>{e(du['luatsan'][x['ma']]['ten'])}.</b> {e(du['luatsan'][x['ma']]['mo_ta'])}" for x in b["luat_san"]]
        if b["hang"] == "S" and len(luat) > 1:  # DlSanDoi: mục thứ hai thay mục đầu khi sang giai đoạn cuối
            luat[1] = "Sang giai đoạn cuối, sân đổi sang " + luat[1]
        than = (f'<p class="nhan-hang">{nhan_he(du, b["he"])}{nhan(KIEU_BOSS[b["kieu"]])}{nhan("Máu gốc " + so(b["chi_so"]["mau"]))}</p>'
                + p("Gặp ở: " + b["noi_gap"]) + p(b["meo"], "meo") + "<h4>Cách phá</h4>" + ds(pha)
                + "<h4>Chiêu</h4>" + ds(chieu) + ("<h4>Luật sân</h4>" + ds(luat) if luat else "")
                + p(f"Thưởng: {gia(du, b['thuong'])}. Kỷ vật: {b['ky_vat']}.", "mo"))
        tom = (f'<span class="hang h{b["hang"]}">{b["hang"]}</span> <span class="ten">{e(b["ten"])}</span> '
               f'<span class="phu">{e(b["danh_hieu"])} · {e(VUNG[b["vung"]])}</span>')
        pha_ma = " ".join(x["ma"] for x in b["cach_pha"])
        ra.append(the(tom, than, f' id="{e(b["ma"])}" data-vung="{b["vung"]}" data-hang="{b["hang"]}" data-pha="{e(pha_ma)}"'))
    return "".join(ra)


def muc_quai(du):
    ra = []
    thu_tu = list(VUNG)
    for q in sorted(san(du, "quai"), key=lambda q: (thu_tu.index(q["vung"]), q["ten"])):
        net = [f"<b>{e(du['net'][x['ma']]['ten'].capitalize())}.</b> {e(du['net'][x['ma']]['mo_ta'])}" for x in q["net"]]
        than = (f'<p class="nhan-hang">{nhan_he(du, q["he"])}{nhan(DO_HIEM[q["do_hiem"]])}{nhan(GIO[q["gio"]])}{nhan("Máu " + so(q["chi_so"]["mau"]))}</p>'
                + p("Gặp ở: " + q["noi_gap"]) + p("Điểm yếu: " + q["diem_yeu"], "meo") + ds(net)
                + p("Vật sưu tầm: " + ", ".join(q["chien_loi_pham"]), "mo"))
        tom = f'<span class="ten">{e(q["ten"])}</span> <span class="phu">{e(LOAI_QUAI[q["loai"]])} · {e(VUNG[q["vung"]])}</span>'
        ra.append(the(tom, than, f' id="{e(q["ma"])}" data-vung="{q["vung"]}" data-loai="{q["loai"]}" data-he="{q["he"]}"'))
    return "".join(ra)


def muc_cong_trinh(du):
    ra = []
    for c in sorted(san(du, "congtrinh"), key=lambda c: c["ma"]):
        cu_dan = [du["quai"][q]["ten"] for q in c["quai"] if not du["quai"][q].get("nhap")]
        than = p(c["viec"], "meo") + p(c["su"]) + (p("Hay gặp: " + ", ".join(cu_dan), "mo") if cu_dan else "")
        tom = f'<span class="ten">{e(c["ten"])}</span> <span class="phu">{e(KIEU_CT[c["kieu"]])} · {e(VUNG[c["vung"]])}</span>'
        ra.append(the(tom, than, f' id="{e(c["ma"])}" data-vung="{c["vung"]}" data-kieu="{c["kieu"]}"'))
    return "".join(ra)


def muc_co_che(du):
    ra = []
    for c in sorted(san(du, "coche"), key=lambda c: (c["nhom"], c["ten"])):
        tom = f'<span class="ten">{e(c["ten"])}</span> <span class="phu">{e(c["nhom"])}</span>'
        ra.append(the(tom, p(c["mo_ta"]) + p("Cách chơi: " + c["cach_choi"], "meo"), f' id="{e(c["ma"])}" data-nhom="{e(c["nhom"])}"'))
    return "".join(ra)


def can_them(b):
    """Điều kiện ngoài giá của một bậc; thiếu khoá thì coi là không đòi gì."""
    dk = b.get("dieu_kien") or {}
    can = []
    if dk.get("vat_chung"):
        can.append(f"{so(dk['vat_chung'])} Vật Chứng (không mất)")
    if dk.get("boss_hang"):
        can.append(f"đã hạ một boss hạng {dk['boss_hang']}" + ("" if dk["boss_hang"] == "S" else " trở lên"))
    if b["so"] == 12:
        can.append("qua trận thử lửa nếu trang Thử lửa đã mở")
    return ", ".join(can)


DUONG_DI = (
    "Gõ <b>/so</b> để mở Sổ Thắp Đêm. Người mới xem trang Bước đầu trước.",
    "Nhận vai: gõ <b>/vai</b> rồi tên vai.",
    "Sang Miền Thắp Đêm: gõ <b>/mien</b> hoặc vào từ trang Miền Thắp Đêm trong Sổ. Lối vào mở sau khi bạn hạ một boss bất kỳ, "
    "cách gọi ghi trong Sổ Tay Săn Boss.",
    "Gọi boss trong miền: tới sân có bốn bệ lửa đúng vùng rồi đốt đủ bốn. Mỗi lần ra một con của vùng ấy, ưu tiên con chưa từng ra.",
)


def muc_nhap_mon(du):
    hang = "".join(f"<li><b>Bậc {b['so']}, {e(b['ten'])}.</b> {e(b['mo_ta'])}"
                   + (f'<br><span class="mo">Giá: {e(gia(du, b["gia"]))}</span>' if b["gia"] else "")
                   + (f'<br><span class="mo">Cần: {e(can_them(b))}</span>' if can_them(b) else "") + "</li>"
                   for b in sorted(san(du, "bac"), key=lambda b: b["so"]))
    lieu = ds([f"<b>{e(x['ten'])}.</b> {e(x['nguon'])}" for x in du["nguyenlieu"].values()])
    khac = ds([f'<i class="cham" style="background:#{e(x["rgb"])}" aria-hidden="true"></i><b>{e(x["ten"])}</b> khắc {e(du["he"][x["khac"]]["ten"])}' for x in du["he"].values()])
    return (the('<span class="ten">Đi đâu, gõ gì</span>', ds(DUONG_DI), ' open')
            + the('<span class="ten">Mười hai bậc và giá rèn</span>', f'<ol class="tron">{hang}</ol>', ' open')
            + the('<span class="ten">Nguyên liệu kiếm ở đâu</span>', lieu)
            + the('<span class="ten">Tám hệ khắc nhau</span>', p("Đánh đúng hệ khắc thì đau hơn. Đổi vũ khí theo kẻ đang đứng trước mặt.") + khac))


def chon(ten, khoa, muc):
    opt = "".join(f'<option value="{e(k)}">{e(v)}</option>' for k, v in muc)
    return f'<label>{e(ten)}<select data-loc="{khoa}"><option value="">Tất cả</option>{opt}</select></label>'


CSS = """
*{box-sizing:border-box}
html{color-scheme:dark;-webkit-text-size-adjust:100%}
body{margin:0;background:var(--nen);color:var(--chu);font:1rem/1.6 system-ui,"Segoe UI",Roboto,sans-serif;overflow-wrap:anywhere}
.khung{max-width:68rem;margin:0 auto;padding:0 1rem}
header{background:radial-gradient(120% 140% at 50% 130%,#5a2a0c 0,var(--nen) 62%);padding:2.5rem 0 1.25rem;border-bottom:1px solid var(--vien)}
h1,h2,h5,.ten{font-family:"Palatino Linotype",Palatino,"Book Antiqua",Georgia,serif}
h1{font-size:clamp(1.8rem,6vw,3rem);line-height:1.15;margin:0 0 .4rem;color:var(--sang);text-wrap:balance}
h2{font-size:1.6rem;margin:1.75rem 0 .75rem;color:var(--lua)}
h4{margin:1.1rem 0 .35rem;color:var(--sang)}
h5{margin:0 0 .4rem;font-size:1rem;color:var(--lua)}
p{margin:.4rem 0;max-width:68ch}
ul,ol{margin:.35rem 0;padding-left:1.2rem}
li{margin:.25rem 0}
.mo,.phu{color:var(--mo)}
.phu{font-size:.875rem}
.meo{border-left:3px solid var(--lua);padding-left:.75rem}
label{display:flex;flex-direction:column;gap:.2rem;font-size:.875rem;color:var(--mo);flex:1 1 10rem}
input,select,nav button{font:inherit;color:var(--chu);background:var(--chim);border:1px solid var(--vien);border-radius:.5rem;min-height:2.75rem;padding:.5rem .75rem;max-width:100%}
header label{max-width:30rem;margin-top:1rem}
nav{display:flex;flex-wrap:wrap;gap:.4rem;padding:.75rem 0}
nav button{cursor:pointer}
nav button[aria-pressed=true]{background:var(--lua);border-color:var(--lua);color:var(--nen);font-weight:700}
nav button:hover{border-color:var(--sang)}
:focus-visible{outline:3px solid var(--sang);outline-offset:2px}
.loc{display:flex;flex-wrap:wrap;gap:.75rem;margin-bottom:.75rem}
details{background:var(--the);border:1px solid var(--vien);border-radius:.6rem;margin:.5rem 0;min-width:0}
details details{background:var(--chim)}
summary{cursor:pointer;padding:.65rem .85rem;min-height:2.75rem}
summary:hover{color:var(--sang)}
.than{padding:0 .85rem .85rem}
.ten{font-size:1.15rem;font-weight:700;margin-right:.35rem}
.nhan-hang{display:flex;flex-wrap:wrap;gap:.35rem;max-width:none}
.nhan{border:1px solid var(--vien);border-radius:99px;padding:.05rem .6rem;font-size:.8125rem;color:var(--mo)}
.cham{display:inline-block;width:.65rem;height:.65rem;border-radius:50%;margin-right:.35rem}
.hang{display:inline-block;min-width:1.6rem;text-align:center;border:1px solid var(--lua);border-radius:.35rem;color:var(--lua);font-weight:700}
.hS{background:var(--lua);color:var(--nen)}
.tron{list-style:none;padding-left:0}
.cay ol{list-style:none;margin:0;padding:0}
.cay li{margin:0;position:relative;padding-top:.75rem}
.cay li::before{content:"";position:absolute;top:0;left:1.1rem;height:.75rem;border-left:2px solid var(--lua)}
.cay>ol:first-child>li:first-child{padding-top:0}
.cay>ol:first-child>li:first-child::before{display:none}
.cay details{margin:0}
.re{display:grid;grid-template-columns:minmax(0,1fr) minmax(0,1fr);gap:.5rem;margin-top:.75rem;border-top:2px solid var(--lua);padding-top:.6rem}
.hop{margin-top:.1rem!important}
.nut summary{padding:.5rem .6rem}
.nut .than{padding:0 .6rem .6rem}
.trong summary{color:var(--mo)}
.bac{font-size:.75rem;color:var(--lua);margin-right:.35rem;white-space:nowrap}
.dem{color:var(--mo);font-size:.875rem}
footer{border-top:1px solid var(--vien);margin-top:2.5rem;padding:1rem 0 2rem;color:var(--mo);font-size:.875rem}
[hidden]{display:none!important}
@media (max-width:30rem){.re{gap:.3rem}.re summary,.re .than{padding-left:.4rem;padding-right:.4rem}.re ul{padding-left:.9rem}}
@media print{:root{--nen:#fff;--the:#fff;--chim:#fff;--chu:#000;--mo:#333;--lua:#7a3300;--sang:#5a2600;--vien:#999}nav,label,.loc{display:none}header{background:none}details{break-inside:avoid}}
"""

JS = """
(function(){
var bo=function(s){return s.toLowerCase().normalize("NFD").replace(/[\\u0300-\\u036f]/g,"").replace(/đ/g,"d").replace(/\\s+/g," ").trim()};
var phan=[].slice.call(document.querySelectorAll("main>section")),nut=[].slice.call(document.querySelectorAll("nav button")),
o=document.getElementById("tim"),dang=phan[0].id,mo=[];
phan.forEach(function(s){[].forEach.call(s.querySelectorAll(".muc"),function(m){m.tim=bo(m.textContent)})});
function ve(){
  var q=bo(o.value),tong=0;
  mo.forEach(function(d){d.open=false});mo=[];
  phan.forEach(function(s){
    var loc=[].slice.call(s.querySelectorAll("select")),n=0,ds=s.querySelectorAll(".muc");
    [].forEach.call(ds,function(m){
      var hop=!q||m.tim.indexOf(q)>=0;
      if(!q)loc.forEach(function(l){if(l.value&&(" "+m.getAttribute("data-"+l.dataset.loc)+" ").indexOf(" "+l.value+" ")<0)hop=false});
      m.hidden=!hop;if(hop)n++;
      if(q.length>1&&hop)[].forEach.call(m.querySelectorAll("details"),function(d){if(!d.open&&bo(d.textContent).indexOf(q)>=0){d.open=true;mo.push(d)}});
      if(q.length>1&&hop&&m.querySelector("details")&&!m.open){m.open=true;mo.push(m)}
    });
    var k=s.querySelector(".loc");if(k)k.hidden=!!q;
    s.querySelector(".dem").textContent=n+" mục";
    s.hidden=q?n===0:s.id!==dang;tong+=n;
  });
  document.getElementById("rong").hidden=!(q&&tong===0);
  nut.forEach(function(b){b.setAttribute("aria-pressed",String(!q&&b.dataset.phan===dang))});
}
function theoNeo(){
  var id=decodeURIComponent(location.hash.slice(1)),x=id&&document.getElementById(id);
  if(!x)return ve();
  var s=x.closest("main>section");if(!s)return ve();
  dang=s.id;o.value="";ve();
  for(var d=x;d&&d!==s;d=d.parentElement)if(d.tagName==="DETAILS")d.open=true;
  if(x!==s)x.scrollIntoView();
}
nut.forEach(function(b){b.addEventListener("click",function(){dang=b.dataset.phan;o.value="";history.replaceState(null,"","#"+dang);ve()})});
o.addEventListener("input",ve);
document.addEventListener("change",function(ev){if(ev.target.matches("select"))ve()});
window.addEventListener("hashchange",theoNeo);
document.documentElement.classList.add("co-js");
theoNeo();
})();
"""


def dung_trang(du):
    """Trả (chuỗi HTML, số mục từng phần)."""
    vung = list(VUNG.items())
    he = [(k, v["ten"]) for k, v in du["he"].items()]
    pha = [(m["ma"], m["ten"]) for m in du["cachpha"].values()]
    nhom = [(n, n) for n in sorted({c["nhom"] for c in san(du, "coche")})]
    phan = [
        ("nhap-mon", "Nhập môn", "", muc_nhap_mon(du)),
        ("vai", "Vai và vũ khí", "", muc_vai(du)),
        ("boss", "Boss", chon("Vùng", "vung", vung) + chon("Hạng", "hang", [(x, "Hạng " + x) for x in "BAS"]) + chon("Cách phá", "pha", pha), muc_boss(du)),
        ("quai", "Sổ quái", chon("Vùng", "vung", vung) + chon("Tính nết", "loai", LOAI_QUAI.items()) + chon("Hệ", "he", he), muc_quai(du)),
        ("cong-trinh", "Công trình", chon("Vùng", "vung", vung) + chon("Loại", "kieu", KIEU_CT.items()), muc_cong_trinh(du)),
        ("co-che", "Cơ chế", chon("Nhóm", "nhom", nhom), muc_co_che(du)),
    ]
    dem = {ma: len(re.findall(r'<details class="muc"', than)) for ma, _, _, than in phan}
    goc = ":root{" + "".join(f"--{k}:{v};" for k, v in MAU.items()) + "}"
    nav = "".join(f'<button type="button" data-phan="{ma}">{e(ten)}</button>' for ma, ten, _, _ in phan)
    than = "".join(
        f'<section id="{ma}" aria-labelledby="h-{ma}"><h2 id="h-{ma}">{e(ten)} <span class="dem" aria-live="polite">{dem[ma]} mục</span></h2>'
        + (f'<div class="loc">{loc}</div>' if loc else "") + nd + "</section>"
        for ma, ten, loc, nd in phan)
    trang = ('<!doctype html>\n<html lang="vi">\n<head>\n<meta charset="utf-8">\n'
             '<meta name="viewport" content="width=device-width,initial-scale=1">\n'
             '<title>Di Thư Người Thắp Đèn · The Darkness 2.0</title>\n'
             f"<style>{goc}{CSS}</style>\n</head>\n<body>\n"
             '<header><div class="khung"><h1>Di Thư Người Thắp Đèn</h1>'
             "<p>Hướng dẫn The Darkness 2.0: chọn một ngọn lửa, rèn nó qua mười hai bậc và đi hết đêm.</p>"
             '<label for="tim">Tìm vai, món, boss, quái (gõ không dấu cũng được)<input id="tim" type="search" autocomplete="off"></label></div></header>\n'
             f'<div class="khung"><nav aria-label="Các phần">{nav}</nav>\n<p id="rong" role="status" hidden>Không có mục nào khớp. Thử một từ ngắn hơn.</p>\n'
             f"<main>{than}</main>\n<footer>Trang này không phải sản phẩm của Mojang hay Microsoft.</footer></div>\n"
             f"<script>{JS}</script>\n</body>\n</html>\n")
    return trang, dem


# ---------- tự kiểm ----------
def do_sang(mau):
    kenh = [int(mau[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    r, g, b = [c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4 for c in kenh]
    return 0.2126 * r + 0.7152 * g + 0.0722 * b


def tuong_phan(a, b):
    x, y = sorted((do_sang(a), do_sang(b)), reverse=True)
    return (x + 0.05) / (y + 0.05)


def soat_trang(trang):
    loi = []
    if re.search(r'(src|href)\s*=\s*"(?!#)|url\(|@import|https?://', trang):
        loi.append("trang có tham chiếu tài nguyên ngoài")
    ma = re.findall(r' id="([^"]+)"', trang)
    trung = sorted({x for x in ma if ma.count(x) > 1})
    if trung:
        loi.append("id trùng: " + ", ".join(trung[:5]))
    thap = [f"{a}/{b} {tuong_phan(MAU[a], MAU[b]):.2f}" for a, b in CAP_CHU if tuong_phan(MAU[a], MAU[b]) < 4.5]
    if thap:
        loi.append("tương phản dưới 4,5: " + ", ".join(thap))
    return loi


def chinh():
    du, loi = doc_tat_ca()
    so_ma, loi_tro = kiem_tro(du)
    loi += loi_tro
    try:
        trang, dem = dung_trang(du)
    except KeyError as thieu:
        print("\n".join(loi[:40] + [f"không dựng được trang vì thiếu {thieu}"]))
        print(f"HUONG DAN: HONG ({len(loi) + 1} lỗi)")
        return 1
    RA.parent.mkdir(parents=True, exist_ok=True)
    RA.write_bytes(trang.encode("utf-8"))
    print(f"ghi {RA.relative_to(GOC).as_posix()} ({len(trang.encode('utf-8')) // 1024} KB)")
    if "--kiem" in sys.argv[1:]:
        for loai in ("bac", "vai", "vukhi", "congcu", "boss", "quai", "congtrinh", "coche"):
            print(f"  {loai}: {len(san(du, loai))} mục, ẩn {len(du[loai]) - len(san(du, loai))} bản nháp")
        print("  thẻ theo phần: " + ", ".join(f"{k} {v}" for k, v in dem.items()))
        print(f"  mã trỏ tới đã soát: {so_ma}")
        loi += soat_trang(trang)
        if dung_trang(doc_tat_ca()[0])[0] != trang:
            loi.append("dựng lại ra tệp khác (hoặc dữ liệu đang được sửa)")
    if loi:
        print("\n".join(loi[:40]))
        print(f"HUONG DAN: HONG ({len(loi)} lỗi)")
        return 1
    print("HUONG DAN: DAT")
    return 0


if __name__ == "__main__":
    sys.exit(chinh())
