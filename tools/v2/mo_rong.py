"""Đồ nghề cho các gói mở rộng (mã gói mở đầu bằng mr-). Thiết kế nằm ở tools/v2/dulieu/mo_rong/, danh sách mã ở danh_muc.json cùng chỗ.
  python -I -X utf8 tools/v2/mo_rong.py hat <mã gói> [--de]    đổ đề bài của gói ra .ai-tmp/goi/<mã gói>/ (đã có tệp thì giữ nguyên, --de mới ghi đè):
       mr-boss-*, mr-quai-*   sua.json đúng khuôn ghi_du_lieu.py nhận, chỉ còn trường bộ máy đọc được; mr-boss-* thêm ghi-chu.json
       mr-ky-*                doi.json: chỗ điền chữ và số của chiêu sau khi đổi khuôn; rang-buoc.json: vai còn chỗ, cách né đã dùng của từng boss
       mr-dang-*, mr-doc-ban-*   de-bai.json: hình dáng, ý tưởng, món riêng của từng boss
  python -I -X utf8 tools/v2/mo_rong.py doi <mr-ky-NN>         đổi chiêu trong tệp boss từ khuôn tạm sang khuôn ký tên, áp doi.json, rồi kiểm tệp boss
  python -I -X utf8 tools/v2/mo_rong.py doi <mr-ky-NN> --kiem  chỉ soát đã đổi đủ chưa; dòng cuối 'DOI KHUON: DAT'
  python -I -X utf8 tools/v2/mo_rong.py soat-he <mr-he-...>    soát một hệ thống theo lối chung; dòng cuối 'SOAT HE: DAT'
  python -I -X utf8 tools/v2/mo_rong.py dem                    đếm so với đích mới; dòng cuối 'MO RONG: DAT'
sinh_goi_viec.py cũng đọc danh sách từ đây."""
import json, pathlib, re, subprocess, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
RES = GOC / "mod/res/dq2"
KHO = GOC / "tools/v2/dulieu/mo_rong"
TRUONG_BOSS = "ma ten danh_hieu hang vung he than kieu chi_so nhip rgb thanh mac trang_suc chieu cach_pha luat_san loi thuong ky_vat y_tuong noi_gap meo".split()
TRUONG_CHIEU = "ten modun ghep cach_tick chu_ky gd di st so bao rgb hieu_ung dau_hieu".split()
DICH = {"boss": 214, "quai": 520, "congtrinh": 420, "coche": 200}


def doc(f):
    return json.loads(pathlib.Path(f).read_text("utf-8"))


def danh_muc():
    return doc(KHO / "danh_muc.json")


def ma_mo_rong():
    """loại -> tập mã của phần mở rộng, để bộ sinh gói không tính chúng vào gói cũ."""
    d = danh_muc()
    return {"boss": set(d["boss"]), "quai": set(d["quai"]), "modun": {k["ma"] for k in d["khuon_ky"]}, "coche": set(d["he"]), "vukhi": {"doc_mr_" + b for b, o in d["boss"].items() if o["hang"] != "B"}}


def hat_boss(tep):
    return doc(KHO / "boss15" / f"{tep}.json")["boss"]


def hat_giong(ma):
    """Hạt giống đủ trường của một boss mở rộng; None là boss cũ."""
    o = danh_muc()["boss"].get(ma)
    return next(b for b in hat_boss(o["tep"]) if b["ma"] == ma) if o else None


def dep(o):
    """Cùng cách xuống dòng với ghi_du_lieu.py."""
    def di(x, cap):
        s = json.dumps(x, ensure_ascii=False)
        if not isinstance(x, (dict, list)) or not x or cap and len(s) + cap <= 170:
            return s
        t, dg = " " * (cap + 1), " " * cap
        if isinstance(x, dict):
            return "{\n" + ",\n".join(f"{t}{json.dumps(k, ensure_ascii=False)}: {di(v, cap + 1)}" for k, v in x.items()) + f"\n{dg}}}"
        return "[\n" + ",\n".join(t + di(v, cap + 1) for v in x) + f"\n{dg}]"
    return di(o, 0) + "\n"


def ghi(f, o):
    f.parent.mkdir(parents=True, exist_ok=True)
    tam = f.with_suffix(".tam")
    tam.write_text(dep(o), "utf-8", newline="\n")
    tam.replace(f)


def goi_viec(ma):
    g = next((g for g in doc(GOC / "tai-lieu/v2.0/nuoc-rut/goi-viec.json") if g["ma"] == ma), None)
    if g is None:
        sys.exit("khong co goi " + ma)
    return g


def cua_goi(g, loai):
    """Mã các tệp mod/res/dq2/<loại>/<mã>.json gói này ghi."""
    d = f"mod/res/dq2/{loai}/"
    return [t[len(d):-5] for t in g["tep_ghi"] if t.startswith(d) and t.endswith(".json")]


def de_bai_boss(ma):
    h = hat_giong(ma)
    f = RES / "boss" / f"{ma}.json"
    o = doc(f) if f.exists() else h
    ra = {k: o[k] for k in ("ma", "ten", "danh_hieu", "hang", "vung", "he", "than", "kieu", "chi_so", "rgb", "y_tuong", "ky_vat")}
    ra["chieu"] = [{k: c[k] for k in ("ten", "modun", "ghep", "gd", "dau_hieu") if k in c} for c in o["chieu"]]
    ra["mac"], ra["trang_suc"] = o.get("mac"), o.get("trang_suc")
    for k in ("dang", "giai_doan", "thiet_ke_15", "mon_rieng", "mon_thiet_ke", "huyen_thoai"):
        if h and h.get(k):
            ra[k] = h[k]
    return ra


def rang_buoc(ds):
    """Với mỗi boss của gói khuôn ký tên: luật B11 còn chỗ cho vai nào, cách né nào các chiêu khác đã dùng (chiêu ghép không tính, như bộ kiểm)."""
    ra = {}
    for b in dict.fromkeys(k["boss"] for k in ds):
        f, cua = RES / "boss" / f"{b}.json", [k for k in ds if k["boss"] == b]
        cho, ne = {"goi": 1, "khong": 2, "giu": 2}, {}
        for c in (doc(f) if f.exists() else hat_giong(b))["chieu"]:
            if c.get("ghep") or c.get("modun") in {k["ma"] for k in cua} or c["ten"] in {k["chieu"] for k in cua}:
                continue
            o = doc(RES / "modun" / f"{c['modun']}.json")
            if o["vai"] in cho:
                cho[o["vai"]] -= 1
            ne[o["ne"]] = ne.get(o["ne"], 0) + 1
        ra[b] = {"khuon": [k["ma"] for k in cua], "vai_con_cho": {**cho, "st": "không giới hạn"}, "ne_da_dung": ne}
    return ra


def hat(ma, de):
    g = goi_viec(ma)
    ra = {}
    if ma.startswith("mr-boss-"):
        ky = danh_muc()["khuon_ky"]
        ds = [hat_giong(m) for m in cua_goi(g, "boss")]
        ra["sua.json"] = {"boss": [{k: b[k] if k != "chieu" else [{x: c[x] for x in TRUONG_CHIEU if x in c} for c in b["chieu"]] for k in TRUONG_BOSS} for b in ds]}
        ra["ghi-chu.json"] = {b["ma"]: {"cho_khuon_ky_ten": {k["chieu"]: k["ma"] for k in ky if k["boss"] == b["ma"]}, "ghi_chu_chieu": {c["ten"]: c["ghi_chu"] for c in b["chieu"] if c.get("ghi_chu")},
                                        **{k: b[k] for k in ("khong_dien_duoc", "chieu_chuyen_cho", "khoang_tho", "ghi_chu") if b.get(k)}} for b in ds}
    elif ma.startswith("mr-quai-"):
        can = cua_goi(g, "quai")
        ra["sua.json"] = {"quai": [{k: v for k, v in q.items() if k != "nhap"} for q in doc(KHO / "quai_them.json")["quai"] if q["ma"] in can]}
    elif ma.startswith("mr-ky-"):
        ra["doi.json"] = {k["ma"]: {"ten": k["chieu"], "dau_hieu": next(c for c in hat_giong(k["boss"])["chieu"] if c["ten"] == k["chieu"])["dau_hieu"], "so": {}} for k in danh_muc()["khuon_ky"] if k["goi"] == ma}
        ra["rang-buoc.json"] = rang_buoc([k for k in danh_muc()["khuon_ky"] if k["goi"] == ma])
    elif ma.startswith("mr-doc-ban-"):
        ra["de-bai.json"] = [de_bai_boss(m[7:]) for m in cua_goi(g, "vukhi")]
    elif ma.startswith("mr-dang-") and cua_goi(g, "dang"):
        ra["de-bai.json"] = [de_bai_boss(m) for m in cua_goi(g, "dang")]
    else:
        sys.exit(f"goi {ma} khong co hat giong rieng; doc tai lieu neu trong doc_truoc")
    for ten, o in ra.items():
        f = GOC / ".ai-tmp/goi" / ma / ten
        if f.exists() and not de:
            print("giữ nguyên", f.relative_to(GOC).as_posix(), "(thêm --de để ghi đè)")
            continue
        ghi(f, o)
        print("đã đổ", f.relative_to(GOC).as_posix())
    return 0


def soat_doi(ds):
    """Các khuôn chưa nằm đúng một lần trong tệp boss của nó."""
    loi = []
    for k in ds:
        fb, fm = RES / "boss" / f"{k['boss']}.json", RES / "modun" / f"{k['ma']}.json"
        if not fb.exists() or not fm.exists():
            loi.append(f"{k['ma']}: chưa có " + ", ".join(f.relative_to(GOC).as_posix() for f in (fb, fm) if not f.exists()))
            continue
        if doc(fm).get("rieng") != k["boss"]:
            loi.append(f"{k['ma']}: \"rieng\" trong tệp khuôn phải là {k['boss']!r}")
        n = sum(c.get("modun") == k["ma"] for c in doc(fb)["chieu"])
        if n != 1:
            loi.append(f"{k['ma']}: boss {k['boss']} có {n} chiêu dùng khuôn này, phải đúng 1")
    return loi


def doi(ma, chi_kiem):
    ds = [k for k in danh_muc()["khuon_ky"] if k["goi"] == ma]
    if not ds:
        sys.exit("khong phai goi khuon ky ten: " + ma)
    if not chi_kiem:
        f = GOC / ".ai-tmp/goi" / ma / "doi.json"
        sua = doc(f) if f.exists() else {}
        if la := set(sua) - {k["ma"] for k in ds}:
            sys.exit("doi.json co khuon khong thuoc goi: " + ", ".join(sorted(la)))
        tep = {}
        for k in ds:
            fb = RES / "boss" / f"{k['boss']}.json"
            if not (RES / "modun" / f"{k['ma']}.json").exists():
                sys.exit(f"chua co mod/res/dq2/modun/{k['ma']}.json; chua doi gi")
            if not fb.exists():
                sys.exit(f"chua co {fb.relative_to(GOC).as_posix()}; chua doi gi")
            o = tep.setdefault(fb, doc(fb))
            tam = lambda c: c.get("ghep") or [c.get("modun")]
            c = [c for c in o["chieu"] if c.get("modun") == k["ma"]] or [c for c in o["chieu"] if c["ten"] == k["chieu"]] or [c for c in o["chieu"] if tam(c) == k["khuon_tam"]]
            if len(c) != 1:
                sys.exit(f"{k['boss']}: khong thay dung mot chieu {k['chieu']!r} ({'+'.join(k['khuon_tam'])}); chua doi gi")
            i = o["chieu"].index(c[0])
            cu = {x: v for x, v in c[0].items() if x not in ("modun", "ghep", "cach_tick", "so", "bao")} if c[0].get("modun") != k["ma"] else c[0]
            moi = {"ten": cu["ten"], "modun": k["ma"], **{x: v for x, v in cu.items() if x not in ("ten", "modun")}, "chu_ky": True, **sua.get(k["ma"], {})}
            if set(moi) - set(TRUONG_CHIEU):
                sys.exit(f"{k['ma']}: truong la {sorted(set(moi) - set(TRUONG_CHIEU))}")
            o["chieu"][i] = {x: v for x, v in moi.items() if v is not None}
        for fb, o in tep.items():
            ghi(fb, o)
            print("đã đổi", fb.relative_to(GOC).as_posix())
    loi = soat_doi(ds)
    for x in loi:
        print("LỖI", x)
    r = subprocess.run([sys.executable, "-I", "-X", "utf8", str(GOC / "tools/v2/kiem_noi_dung.py"), "--tep", *dict.fromkeys(f"mod/res/dq2/boss/{k['boss']}.json" for k in ds)]).returncode
    print("DOI KHUON: " + ("DAT" if not loi and not r else "HONG"))
    return 1 if loi or r else 0


def so_muc(chu):
    """Số mục đánh số dạng 1) 2) hoặc 1. 2. trong một đoạn của đề xuất."""
    return len(tach_muc(chu)[1])


def tach_muc(chu):
    """(lời dẫn, các mục) của đoạn đánh số. Dấu sau số theo đúng mục 1, để "Khung cho 60. 2) ..." không bị đọc nhầm thành mục 60."""
    if not (dau := re.search(r"(?:^|(?<=\s))1([.)])\s", chu)):
        return chu.strip(), []
    ra, truoc, tu = [], chu[:dau.start()].strip(), dau.end()
    for m in re.finditer(rf"(?<=\s)(\d+){re.escape(dau[1])}\s", chu):
        if m.start() >= tu and int(m[1]) == len(ra) + 2:
            ra.append(chu[tu:m.start()].strip())
            tu = m.end()
    return truoc, ra + [chu[tu:].strip()]


def hang_bang(chu, de_muc):
    """Số hàng của bảng nằm dưới một đề mục cấp hai."""
    m = re.search(rf"^## {re.escape(de_muc)}\s*$(.*?)(?=^## |\Z)", chu, re.M | re.S)
    return max(0, sum(d.startswith("|") for d in m[1].splitlines()) - 2) if m else 0


def soat_he(goi):
    """Lối chung của 50 gói hệ thống, phần máy soát được. Không thay người đọc."""
    g = goi_viec(goi)
    ma = next((m for m in cua_goi(g, "coche") if m.startswith("mr_")), None)
    if ma is None:
        sys.exit("khong phai goi he thong: " + goi)
    d, h, loi = danh_muc()["he"][ma], next(h for h in doc(KHO / "he_thong.json") if h["ma"] == ma), []
    src = GOC / "mod/src/dq2coche"
    tep = [f for f in [src / f"{d['lop']}.java", *sorted(src.glob(d["lop"] + "_*.java"))] if f.exists()]
    chu = {f: f.read_text("utf-8") for f in tep}
    tat = "\n".join(chu.values())
    if not (src / f"{d['lop']}.java").exists():
        loi.append(f"chưa có {d['lop']}.java")
    for f, x in chu.items():
        if (n := x.count("\n")) > 400:
            loi.append(f"{f.name}: {n} dòng, trần 400")
        if la := {m for m in re.findall(r"\bMr[A-Z]\w*", re.sub(r"^\s*(\*|//|/\*).*", "", x, flags=re.M)) if m != d["lop"] and not m.startswith(d["lop"] + "_")}:
            loi.append(f"{f.name}: nhắc lớp của gói khác: {', '.join(sorted(la))}")
    for mau, y in ((r"implements [\w, ]*\bCoChe\b", "lớp chính phải cài CoChe"), (r"\.trang\(", "chưa có trang"), (rf"LenhChoi\.dang\(\s*\"{d['lenh']}\"", f"chưa đăng ký lệnh /{d['lenh']}"), (r"\.tranGio\(", "chưa dùng trần mỗi giờ chơi (k.tranGio)"), (r"\.dongServer\(", "chưa dọn trạng thái khi đóng server (k.dongServer)")):
        if tep and not re.search(mau, tat):
            loi.append(y)
    f = RES / "coche" / f"{ma}.json"
    o = doc(f) if f.exists() else {}
    if not o:
        loi.append(f"chưa có mod/res/dq2/coche/{ma}.json")
    else:
        for k, v in (("cc", f"MR-{h['so']:03}"), ("ten", h["ten"]), ("lop", "dq2coche." + d["lop"]), ("loai", "luat_moi")):
            if o.get(k) != v:
                loi.append(f"coche/{ma}.json: {k} phải là {v!r}, đang là {o.get(k)!r}")
        if o.get("nhap") or not o.get("so") or not isinstance(o.get("cong_bo"), dict):
            loi.append(f"coche/{ma}.json: còn nháp, hoặc thiếu so, hoặc thiếu cong_bo (khoá hồ sơ, sổ cho hệ khác đọc; không có thì để {{}})")
    if not list((GOC / "mod/test/dq2" / goi).glob("Thu*.java")):
        loi.append(f"chưa có bài thử trong mod/test/dq2/{goi}/")
    f = GOC / "tai-lieu/v2.0/mo-rong/thu" / f"{ma}.md"
    t = f.read_text("utf-8") if f.exists() else ""
    for muc, can in (("Vòng lặp", so_muc(h["vong_lap"])), ("Phải sửa khi làm", so_muc(h["sua_khi_lam"])), ("Thử trong game", 8)):
        if (n := hang_bang(t, muc)) < can:
            loi.append(f"mo-rong/thu/{ma}.md: bảng dưới \"## {muc}\" có {n} hàng, cần {can}")
    for x in loi:
        print("LỖI", x)
    print(f"{len(tep)} tệp Java, {sum(x.count(chr(10)) for x in chu.values())} dòng")
    print("SOAT HE: " + ("DAT" if not loi else f"{len(loi)} loi"))
    return 1 if loi else 0


def dem():
    d, loi = danh_muc(), []
    for l, dich in DICH.items():
        xong = [f.stem for f in (RES / l).glob("*.json") if not doc(f).get("nhap")]
        print(f"{l:<10} {len(xong):>4}  đích {dich}")
        if len(xong) < dich:
            loi.append(f"{l}: {len(xong)} dưới đích {dich}")
    for l, can in ma_mo_rong().items():
        thieu = [m for m in sorted(can) if not (RES / l / f"{m}.json").exists()]
        print(f"mở rộng {l:<7} {len(can) - len(thieu):>4} trên {len(can)}")
        if thieu:
            loi.append(f"{l}: thiếu {len(thieu)}: {', '.join(thieu[:5])}...")
    dang = [m for g in d["dang"] for m in g["boss"]] + ["nui_bang_son_mau"]
    thieu = [m for m in dang if not (RES / "dang" / f"{m}.json").exists()]
    print(f"dáng khối       {len(dang) - len(thieu):>4} trên {len(dang)}")
    if thieu:
        loi.append(f"dáng: thiếu {len(thieu)}: {', '.join(thieu[:5])}...")
    thieu = [f"{m}_{i}" for m in d["mat_bang"] for i in range(1, 8) if not (RES / "congtrinh" / f"{m}_{i}.json").exists()]
    if thieu:
        loi.append(f"công trình: thiếu {len(thieu)}: {', '.join(thieu[:5])}...")
    loi += soat_doi(d["khuon_ky"])
    for x in loi[:60]:
        print("LỖI", x)
    print("MO RONG: " + ("DAT" if not loi else f"{len(loi)} loi"))
    return 1 if loi else 0


if __name__ == "__main__":
    a = [x for x in sys.argv[1:] if not x.startswith("--")]
    if a[:1] == ["hat"] and len(a) == 2:
        sys.exit(hat(a[1], "--de" in sys.argv))
    if a[:1] == ["doi"] and len(a) == 2:
        sys.exit(doi(a[1], "--kiem" in sys.argv))
    if a[:1] == ["soat-he"] and len(a) == 2:
        sys.exit(soat_he(a[1]))
    if a == ["dem"]:
        sys.exit(dem())
    sys.exit(__doc__)
