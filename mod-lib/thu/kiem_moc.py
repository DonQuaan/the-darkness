"""Soát móc mixin của Lib (đọc chú thích trong lớp đã biên dịch) với jar game trên máy này, không chạy game: khai báo ở fabric.mod.json, lớp đích, mô tả phương thức, điểm @At phải có đúng
số lần, chữ ký hàm xử lý phải khớp, và cấu hình phải ở dạng không làm sập game (required false, require 0).
  python -I -X utf8 kiem_moc.py <goc chứa dqlib.mixins.json và fabric.mod.json> <thư mục lớp đã biên dịch> <jar game>...
Mã thoát: 0 đạt, 1 lệch, 2 gọi sai. Cần javap trong PATH.
"""
import json, pathlib, re, subprocess, sys

SO_LAN = 1


class Lech(Exception):
    pass


def javap(jar, lop, them=("-s", "-c")):
    r = subprocess.run(["javap", "-p", *them, "-classpath", str(jar), lop], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if r.returncode or "class " not in r.stdout:
        raise Lech(f"khong co lop {lop} trong {jar.name}: {(r.stderr or r.stdout).strip()[:200]}")
    return r.stdout


def phuong_thuc(van):
    """[(tên, mô tả, là static, [dòng lệnh])] của mọi phương thức trong đầu ra javap -p -s -c."""
    ra, dau = [], None
    for d in van.splitlines():
        if re.match(r"^  \S.*;$", d):
            dau, m = d, re.search(r"([\w$<>]+)\(", d)
            ten = m.group(1) if m else None
        elif dau and d.startswith("    descriptor: ("):
            if ten:
                ra.append((ten, d.split(": ", 1)[1], " static " in dau, []))
            else:
                dau = None
        elif dau and ra and re.match(r"^\s+\d+: ", d):
            ra[-1][3].append(d)
    return ra


def chu_thich(dong):
    """[(tên, {khoá: giá trị})] từ các dòng của một mục *Annotations trong javap -v; khoá @At lồng thành danh sách như vậy.
    Dạng nào không nhận ra (hai @At, chú thích lồng không trong mảng...) thì báo lệch, không bỏ qua.
    """
    it = iter(d.strip() for d in dong)

    def doc(ten):
        khoa = {}
        for d in it:
            if d in (")", ")]"):
                return ten, khoa
            if m := re.fullmatch(r"(\w+)=\[@([\w.$]+)\(", d):
                khoa[m.group(1)] = [doc(m.group(2))]
            elif (m := re.fullmatch(r"(\w+)=(.*)", d)) and not m.group(2).endswith("("):
                khoa[m.group(1)] = m.group(2)
            else:
                break
        raise Lech(f"chu thich {ten} co dang ngoai pham vi soat")

    ra = []
    for d in it:
        if re.match(r"\d+: #\d+\(", d):
            dau = next(it)
            ra.append(doc(dau[:-1]) if dau.endswith("(") else (dau, {}))
    return ra


def doc_lop(thu_muc, lop):
    """(chú thích của lớp, [(tên, mô tả, là static, chú thích phương thức, {số tham số: chú thích})], số trường)."""
    van = javap(thu_muc, lop, ("-v",))
    than = van[van.index("\n{\n") + 3 :]
    than, duoi = than[: than.rindex("\n}\n")], than[than.rindex("\n}\n") + 3 :]
    phan_lop = re.findall(r"^Runtime\w*Annotations:\n((?:  .*\n?)+)", duoi, flags=re.M)
    cua_lop = [c for p in phan_lop for c in chu_thich(p.splitlines())]
    ham, truong = [], 0
    for khoi in re.split(r"\n\s*\n", than):
        dong = khoi.strip("\n").splitlines()
        if "(" not in dong[0]:
            truong += 1
            continue
        ten = re.search(r"([\w$.<>]+)\(", dong[0]).group(1)
        muc, cua_ham, tham_so, so = None, [], {}, None
        nhom = {}
        for d in dong[1:]:
            if re.match(r"^    \S", d):
                muc, so = d.strip().rstrip(":"), None
            elif muc and muc.endswith("ParameterAnnotations") and (m := re.match(r"^\s+parameter (\d+):$", d)):
                so = int(m.group(1))
            elif muc and muc.endswith("Annotations"):
                nhom.setdefault((muc, so), []).append(d)
        for (muc, so), ds in nhom.items():
            if so is None:
                cua_ham += chu_thich(ds)
            else:
                tham_so.setdefault(so, []).extend(chu_thich(ds))
        mo_ta = re.search(r"^    descriptor: (\S+)", khoi, flags=re.M).group(1)
        co = re.search(r"^    flags: .*", khoi, flags=re.M).group(0)
        ham.append((ten, mo_ta, "ACC_STATIC" in co, cua_ham, tham_so))
    return cua_lop, ham, truong


def chi_co(ds, ten, khoa, o_dau):
    """Đúng một chú thích tên đơn `ten` với đúng bộ khoá `khoa`; trả {khoá: giá trị}."""
    if len(ds) != 1 or ds[0][0].rsplit(".", 1)[-1] != ten:
        raise Lech(f"{o_dau}: mong dung 1 @{ten}, co {[c[0].rsplit('.', 1)[-1] for c in ds]}")
    if set(ds[0][1]) != khoa:
        raise Lech(f"{o_dau}: @{ten} mong dung cac khoa {sorted(khoa)}, co {sorted(ds[0][1])}")
    return ds[0][1]


def chuoi(v, mau=r'"([^"]+)"'):
    m = re.fullmatch(mau, v)
    if not m:
        raise Lech(f"gia tri chu thich ngoai pham vi soat: {v}")
    return m.group(1)


def kieu_mo_ta(mo_ta):
    """(danh sách tên đơn tham số, tên đơn kiểu trả) của một mô tả chỉ gồm kiểu đối tượng."""
    m = re.fullmatch(r"\(((?:L[^;]+;)*)\)L([^;]+);", mo_ta)
    if not m:
        raise Lech(f"mo ta ngoai pham vi soat (chi ho tro kieu doi tuong): {mo_ta}")
    don_ten = lambda t: re.split(r"[/$]", t)[-1]
    return [don_ten(t) for t in re.findall(r"L([^;]+);", m.group(1))], don_ten(m.group(2))


def soat(goc, lop_dich, jars):
    khai_bao = json.loads((goc / "fabric.mod.json").read_text(encoding="utf-8")).get("mixins", [])
    co_tep = sorted(f.name for f in goc.glob("*.mixins.json"))
    if not all(isinstance(x, str) for x in khai_bao) or sorted(khai_bao) != co_tep:
        raise Lech(f'fabric.mod.json "mixins" = {khai_bao} khong khop cac tep *.mixins.json {co_tep}: Fabric se khong nap moc')
    cau_hinh = json.loads((goc / "dqlib.mixins.json").read_text(encoding="utf-8"))
    if cau_hinh.get("required") is not False or cau_hinh.get("injectors", {}).get("defaultRequire") != 0:
        raise Lech("dqlib.mixins.json phai co required=false va defaultRequire=0 (moc hong khong duoc lam sap game)")
    lop_mixin = [x for k in ("mixins", "client", "server") for x in cau_hinh.get(k, [])]
    if not lop_mixin:
        raise Lech("dqlib.mixins.json khong liet ke lop nao")
    for ten in lop_mixin:
        cua_lop, ham, truong = doc_lop(lop_dich, f"{cau_hinh['package']}.{ten}")
        lop = chuoi(chi_co(cua_lop, "Mixin", {"targets"}, ten)["targets"], r'\["([^"]+)"\]')
        xu_ly = [h for h in ham if h[0] != f"{cau_hinh['package']}.{ten}"]
        if truong or len(xu_ly) != 1 or not xu_ly[0][0].startswith("dqlib$"):
            raise Lech(f"{ten}: mong khong co truong va dung 1 ham xu ly dqlib$..., co {truong} truong, ham {[h[0] for h in xu_ly]}")
        ten_xl, mo_xl, tinh, cua_ham, cua_tham = xu_ly[0]
        wrap = chi_co(cua_ham, "WrapOperation", {"method", "at", "require"}, ten_xl)
        if wrap["require"] != "0":
            raise Lech(f"{ten_xl}: require phai bang 0")
        at = chi_co(wrap["at"], "At", {"value", "target"}, ten_xl)
        if chuoi(at["value"]) != "INVOKE":
            raise Lech(f"{ten_xl}: @At value phai la INVOKE")
        chon = chuoi(wrap["method"], r'\["([^"]+)"\]')
        dich = chuoi(at["target"])
        if "(" not in chon:
            raise Lech("method phai ghi du mo ta, khong chi ten")
        ten_pt, mo_ta = chon[: chon.index("(")], chon[chon.index("(") :]
        chu, ten_goi, mo_goi = re.fullmatch(r"L([^;]+);([\w$<>]+)(\(.*)", dich).groups()

        kieu_mo_ta(mo_goi)
        tham_pt, _ = kieu_mo_ta(mo_ta)
        khoa = "Lnet/minecraft/resources/ResourceKey;"
        tham_goi, tra_goi = mo_goi[1:].split(")")
        mong = f"(L{chu};{tham_goi}Lcom/llamalad7/mixinextras/injector/wrapoperation/Operation;{khoa}){tra_goi}"
        if mo_xl != mong:
            raise Lech(f"chu ky {ten_xl} lech: mong {mong}, co {mo_xl}")
        cuoi = len(tham_goi.split(";")) + 1
        if set(cua_tham) != {cuoi}:
            raise Lech(f"{ten_xl}: chi tham so cuoi duoc co chu thich, co o {sorted(cua_tham)}")
        local = chi_co(cua_tham[cuoi], "Local", {"argsOnly"}, ten_xl)
        if local["argsOnly"] != "true" or tham_pt.count("ResourceKey") != 1:
            raise Lech("@Local(argsOnly = true) ResourceKey chi dung khi phuong thuc dich co dung 1 tham so ResourceKey")

        than = [p for p in phuong_thuc(javap(lop_dich, f"{cau_hinh['package']}.{ten}")) if p[0] == ten_xl]
        goi = [m.group(1) for d in than[0][3] if (m := re.search(r"\binvoke\w+\s.*// (?:Interface)?Method (\S+?):", d))] if than else []
        if goi.count("dqlib/SuaLoot.giaiMa") != 1 or any(g.endswith("/Operation.call") for g in goi):
            raise Lech(f"{ten_xl}: phai goi dung 1 lan dqlib/SuaLoot.giaiMa va khong tu goi Operation.call, dang goi {goi}")

        for jar in jars:
            thay = [p for p in phuong_thuc(javap(jar, lop)) if p[0] == ten_pt and p[1] == mo_ta]
            if len(thay) != 1:
                raise Lech(f"{jar.name}: {lop} co {len(thay)} phuong thuc {ten_pt}{mo_ta}, mong 1")
            if thay[0][2] != tinh:
                raise Lech(f"{jar.name}: static cua ham xu ly khong khop phuong thuc dich")
            mau = re.compile(r"^\s+(\d+): invoke\w+\s.*// (?:Interface)?Method " + re.escape(f"{chu}.{ten_goi}:{mo_goi}") + r"$")
            cho = [m.group(1) for d in thay[0][3] if (m := mau.match(d))]
            if len(cho) != SO_LAN:
                raise Lech(f"{jar.name}: loi goi {dich} xuat hien {len(cho)} lan trong {ten_pt}, mong {SO_LAN}")
            print(f"moc DAT: {jar.name} {lop}.{ten_pt} static={thay[0][2]}, {chu.split('/')[-1]}.{ten_goi} o offset {cho}")


if __name__ == "__main__":
    if len(sys.argv) < 4:
        print(__doc__, file=sys.stderr)
        sys.exit(2)
    try:
        soat(pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), [pathlib.Path(a) for a in sys.argv[3:]])
    except (Lech, OSError) as e:
        print(f"moc HONG: {e}", file=sys.stderr)
        sys.exit(1)
