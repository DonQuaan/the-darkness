"""Dựng trọn bộ datapack cho một thư mục mod bất kỳ, không sửa datapacks/.
  python -I -X utf8 tools/dung_datapack.py --mods <thư mục jar> --ra <thư mục ra> [--day-du server-mods] [--nguon datapacks]
  --chi-soat    chỉ soát thư mục --ra có sẵn, không dựng
  --tran-cao    kèm cả datapack nâng trần xây (mặc định bỏ)
  --khong-sinh  không chạy các trình sinh (bonusloot, congtrinh, sualoot): chỉ dùng cho bài thử với datapack giả
Mã 0 khi cổng soát đạt. "Namespace vắng": id mod có trong --day-du mà không jar nào của --mods khai (dù jar khác còn thư mục cùng tên),
hoặc namespace không là id của ai mà chỉ --day-du có thư mục.
Một id của namespace vắng trong datapack làm server 26.4.1 không lên (tag {"required": false} thì được), nên gói viết tay
được tỉa theo luật dưới đây; gặp cấu trúc không có luật thì dừng và nêu đường dẫn chứ không đoán.
Giới hạn: cổng soát xét theo namespace, không theo từng id. Hai jar dùng chung một namespace (ví dụ hai jar Hopo cùng "hopo") mà chỉ gỡ
một thì không được hỗ trợ: tools/loot.py dừng ở bước sinh; đừng nới chỗ dừng đó khi chưa thêm kiểm từng id công trình.
Không soát bên trong tệp .nbt, và không soát chữ mô tả (sách hướng dẫn có thể còn nhắc mod vắng).
"""
import argparse, collections, importlib.util, json, os, pathlib, re, shutil, subprocess, sys

sys.stdout.reconfigure(encoding="utf-8")
sys.stderr.reconfigure(encoding="utf-8")
GOC = pathlib.Path(__file__).resolve().parent.parent
SINH = ("bonusloot", "congtrinh", "sualoot")
TUY_CHON = ("trancao",)  # đổi thế giới không quay lại được: ai muốn thì tự bật, xem datapacks/trancao/README.txt
ID = re.compile(r"#?([a-z0-9_.-]+):[a-z0-9_./-]+")
NHOM = ("alternatives", "group", "sequence")
DIEU_KIEN_NAP = "fabric:load_conditions"


class Dung(SystemExit):
    def __init__(self, loi):
        super().__init__(f"DỪNG: {loi}")


# ---------- namespace ----------

def nap_loot():
    """tools/loot.py giữ luật namespace dùng chung (chạy -I thì thư mục tools không nằm trong sys.path)."""
    spec = importlib.util.spec_from_file_location("loot", GOC / "tools" / "loot.py")
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


def namespace(mods, day_du):
    for thu_muc in (day_du, mods):
        if not any(thu_muc.glob("*.jar")):
            raise Dung(f"không có jar nào trong {thu_muc}")
    vang, _, tat_ca = nap_loot().namespace_vang(mods, day_du)
    return vang, tat_ca


def vang_mat(chuoi, vang):
    m = ID.fullmatch(chuoi)
    return bool(m) and m[1] in vang


def tham_chieu(o, duong="$"):
    """Mọi chuỗi (giá trị và khoá) trong một cây JSON: (đường dẫn, chuỗi)."""
    if isinstance(o, str):
        yield duong, o
    elif isinstance(o, list):
        for i, v in enumerate(o):
            yield from tham_chieu(v, f"{duong}[{i}]")
    elif isinstance(o, dict):
        for k, v in o.items():
            yield f"{duong}.<khoá>", k
            yield from tham_chieu(v, f"{duong}.{k}")


def phan_loai(rel):
    """'data/<ns>/<loại>/<tên>.json' -> (ns, loại, 'ns:tên'); tệp khác -> (None, None, None)."""
    p = rel.split("/")
    if len(p) < 4 or p[0] != "data" or not p[-1].endswith(".json"):
        return None, None, None
    sau = 2 if p[2] in ("worldgen", "tags") and len(p) > 4 else 1
    loai = "/".join(p[2:2 + sau])
    return p[1], loai, f"{p[1]}:{'/'.join(p[2 + sau:])[:-5]}"


def muc_tuy_chon(e):
    return isinstance(e, dict) and e.get("required") is False


def doc(p):
    try:
        return json.loads(p.read_bytes().decode("utf-8-sig"), strict=False)
    except ValueError as e:
        raise Dung(f"{p}: JSON hỏng ({e})")


def ghi(p, d):
    cu = p.read_bytes().decode("utf-8-sig").replace("\r\n", "\n")
    m = re.search(r"\n([ \t]+)\S", cu)
    s = json.dumps(d, ensure_ascii=False, indent=m[1] if m else None)
    p.write_bytes((s + ("\n" if cu.endswith("\n") else "")).encode("utf-8"))


# ---------- tỉa ----------

class Tia:
    def __init__(self, ra, goi_tay, vang):
        self.ra, self.goi, self.vang = ra, goi_tay, vang
        self.nhat_ky = []          # (loại việc, gói, tệp, việc, vì sao)
        self.da_bo = {}            # (loại, id) -> cha của thành tựu (None nếu không phải thành tựu)
        self.thuong_bo = set()     # (loại, id) phần thưởng của thành tựu đã bỏ

    def ghi_viec(self, loai, p, viec, vi_sao):
        r = p.relative_to(self.ra).as_posix().split("/", 1)
        self.nhat_ky.append((loai, r[0], r[1], viec, vi_sao))

    def cac_tep(self, duoi="*.json"):
        for g in self.goi:
            yield from sorted(p for p in (self.ra / g).rglob(duoi) if p.is_file())

    def khoa(self, p):
        _, loai, i = phan_loai(p.relative_to(self.ra).as_posix().split("/", 1)[1])
        return loai, i

    def con_cung_id(self, khoa):
        return any(self.khoa(p) == khoa for p in self.cac_tep())

    def bo_tep(self, p, loai_viec, vi_sao, d=None):
        khoa = self.khoa(p)
        cha = None
        if khoa[0] == "advancement":
            d = d if d is not None else doc(p)
            cha = d.get("parent")
            thuong = d.get("rewards", {})
            self.thuong_bo |= {("loot_table", x) for x in thuong.get("loot", [])}
            self.thuong_bo |= {("recipe", x) for x in thuong.get("recipes", [])}
        self.ghi_viec(loai_viec, p, "bỏ tệp", vi_sao)
        p.unlink()
        if khoa[1] and not self.con_cung_id(khoa):
            self.da_bo[khoa] = cha
        for d_ in p.parents:
            if d_.parent == self.ra or any(d_.iterdir()):
                break
            d_.rmdir()

    def bo_thu_muc_vang(self):
        for g in self.goi:
            data = self.ra / g / "data"
            for thu_muc in sorted(data.iterdir()) if data.is_dir() else []:
                if thu_muc.name not in self.vang:
                    continue
                for p in sorted(x for x in thu_muc.rglob("*") if x.is_file()):
                    self.bo_tep(p, "thu_muc_vang", f"nằm trong data/{thu_muc.name}/ của mod vắng")
                if thu_muc.exists():
                    shutil.rmtree(thu_muc)

    def xau(self, loai, i):
        """id của namespace vắng, hoặc id của tệp đã bị bỏ thuộc đúng loại đó."""
        return isinstance(i, str) and (vang_mat(i, self.vang) or (loai, i) in self.da_bo)

    def tia_tag(self, p, loai, d):
        giu = []
        for e in d.get("values", []):
            i = e if isinstance(e, str) else e.get("id")
            chuoi = i.removeprefix("#")
            bo = (loai[5:], chuoi) in self.da_bo and not i.startswith("#")
            if muc_tuy_chon(e) or not (bo or vang_mat(i, self.vang)):
                giu.append(e)
            elif bo and not vang_mat(i, self.vang):
                self.ghi_viec("muc_tag", p, f"bỏ mục {i}", "tệp được trỏ tới đã bị bỏ")
            else:
                self.ghi_viec("loi_nguon_tag", p, f"bỏ mục {i}", 'LỖI NGUỒN: mục tag của mod vắng phải viết {"id":..,"required":false}')
        d["values"] = giu

    def tia_entries(self, p, entries):
        giu = []
        for e in entries:
            kieu = e.get("type", "").removeprefix("minecraft:")
            ten = e.get("value", e.get("name"))
            if kieu in NHOM:
                e["children"] = self.tia_entries(p, e.get("children", []))
                if not e["children"]:
                    self.ghi_viec("entry_loot", p, f"bỏ nhóm {kieu}", "không còn mục con")
                    continue
            elif kieu in ("item", "tag", "loot_table") and isinstance(ten, str):
                if vang_mat(ten, self.vang) or (kieu == "loot_table" and self.xau("loot_table", ten)):
                    self.ghi_viec("entry_loot", p, f"bỏ mục {kieu} {ten}", "mod vắng hoặc bảng đã bỏ")
                    continue
            elif kieu == "loot_table" and isinstance(ten, dict):
                self.tia_pools(p, ten)
            giu.append(e)
        return giu

    def tia_pools(self, p, d):
        pools = []
        for pool in d.get("pools", []):
            truoc = pool.get("entries", [])
            if truoc:
                pool["entries"] = self.tia_entries(p, truoc)
                if not pool["entries"]:
                    self.ghi_viec("pool_loot", p, "bỏ pool", "không còn mục nào")
                    continue
            pools.append(pool)
        if "pools" in d:
            d["pools"] = pools

    def tia_cong_thuc(self, p, d):
        """Chỉ tỉa lựa chọn thay thế (danh sách id của MỘT nguyên liệu); còn id vắng ở chỗ khác thì bỏ cả công thức."""
        def lua_chon(ds):
            giu = [x for x in ds if not vang_mat(x, self.vang)]
            if giu and len(giu) < len(ds):
                self.ghi_viec("lua_chon", p, f"bỏ lựa chọn {sorted(set(ds) - set(giu))}", "mod vắng")
                return giu
            return ds

        def la_ds_id(v):
            return isinstance(v, list) and v and all(isinstance(x, str) for x in v)

        for k, v in d.items():
            if k == "ingredients" and isinstance(v, list):  # mỗi phần tử là một nguyên liệu bắt buộc
                d[k] = [lua_chon(x) if la_ds_id(x) else x for x in v]
            elif k in ("ingredient", "input", "material", "base", "addition", "template") and la_ds_id(v):
                d[k] = lua_chon(v)
            elif k == "key" and isinstance(v, dict):
                d[k] = {a: lua_chon(b) if la_ds_id(b) else b for a, b in v.items()}

    def tia_thanh_tuu(self, p, d):
        """Trả False nếu thành tựu đã bị bỏ."""
        bieu_tuong = d.get("display", {}).get("icon", {}).get("id", "")
        if vang_mat(bieu_tuong, self.vang):
            self.bo_tep(p, "thanh_tuu", f"biểu tượng {bieu_tuong} của mod vắng", d)
            return False
        hong = []
        for ten, tc in d.get("criteria", {}).items():
            dk = tc.get("conditions", {})
            ds = dk.get("items") if isinstance(dk.get("items"), list) else []
            for vi_ngu in [*ds, dk.get("item")]:
                if not isinstance(vi_ngu, dict) or "items" not in vi_ngu:
                    continue
                co = vi_ngu["items"]
                co = [co] if isinstance(co, str) else co
                giu = [x for x in co if not vang_mat(x, self.vang)]
                if len(giu) == len(co):
                    continue
                bo = [x for x in co if x not in giu]
                if not giu:
                    hong.append(ten)
                    break
                vi_ngu["items"] = giu
                self.ghi_viec("id_tieu_chi", p, f"tiêu chí {ten}: bỏ {', '.join(bo)}", "mod vắng")
        if hong:
            yeu_cau = d.get("requirements") or [[t] for t in d["criteria"]]
            moi = [[t for t in nhom if t not in hong] for nhom in yeu_cau]
            if not all(moi):
                self.bo_tep(p, "thanh_tuu", f"tiêu chí {', '.join(hong)} không thể đạt (mọi vật đều của mod vắng)", d)
                return False
            for t in hong:
                del d["criteria"][t]
                self.ghi_viec("tieu_chi", p, f"bỏ tiêu chí {t}", "không thể đạt, vẫn còn tiêu chí thay thế")
            d["requirements"] = moi
        cha = d.get("parent")
        while ("advancement", cha) in self.da_bo:
            ong = self.da_bo[("advancement", cha)]
            if ong is None:
                raise Dung(f"{p}: cha {cha} là gốc cây đã bị bỏ, không tự nối được")
            self.ghi_viec("noi_cha", p, f"cha {cha} -> {ong}", "cha đã bị bỏ")
            cha = d["parent"] = ong
        thuong = d.get("rewards", {})
        for k, loai in (("loot", "loot_table"), ("recipes", "recipe")):
            if k in thuong:
                giu = [x for x in thuong[k] if not self.xau(loai, x)]
                if len(giu) < len(thuong[k]):
                    self.ghi_viec("thuong", p, f"bỏ thưởng {sorted(set(thuong[k]) - set(giu))}", "mod vắng hoặc tệp đã bỏ")
                    thuong[k] = giu
        if vang_mat(thuong.get("function", ""), self.vang):
            self.ghi_viec("thuong", p, f"bỏ thưởng function {thuong.pop('function')}", "mod vắng")
        return True

    def con_hong(self, p, loai, d):
        """Id vắng (hoặc id tệp đã bỏ) còn lại sau khi tỉa."""
        if loai and loai.startswith("tags/"):
            d = [e for e in d.get("values", []) if not muc_tuy_chon(e)]
        ids_bo = {i for (l, i) in self.da_bo if l not in ("advancement", "recipe") and not l.startswith("tags/")}
        return [(j, s) for j, s in tham_chieu(d) if vang_mat(s, self.vang) or s in ids_bo]

    def mot_tep(self, p):
        d = doc(p)
        if isinstance(d, dict) and DIEU_KIEN_NAP in d:
            return
        _, loai, _ = phan_loai(p.relative_to(self.ra).as_posix().split("/", 1)[1])
        cu = json.dumps(d)
        if loai and loai.startswith("tags/"):
            self.tia_tag(p, loai, d)
        elif loai == "advancement":
            if not self.tia_thanh_tuu(p, d):
                return
        elif loai == "loot_table":
            self.tia_pools(p, d)
        elif loai == "recipe":
            self.tia_cong_thuc(p, d)
        hong = self.con_hong(p, loai, d)
        if hong:
            vi_sao = "còn trỏ tới " + ", ".join(sorted({s for _, s in hong}))
            if loai == "recipe":
                return self.bo_tep(p, "cong_thuc", vi_sao)
            if loai == "enchantment":
                return self.bo_tep(p, "phu_phep", vi_sao)
            raise Dung(f"{p} {hong[0][0]}: {hong[0][1]} không có luật tỉa cho cấu trúc này")
        if json.dumps(d) != cu:
            ghi(p, d)

    def thuong_mo_coi(self):
        """Bỏ bảng thưởng / công thức của thành tựu đã bỏ nếu không còn gì trỏ tới."""
        for p in list(self.cac_tep()):
            khoa = self.khoa(p)
            if khoa not in self.thuong_bo:
                continue
            i = khoa[1]
            khac = any(i in (s for _, s in tham_chieu(doc(q))) for q in self.ra.rglob("*.json") if q != p)
            trong_lenh = any(re.search(rf"(?<![a-z0-9_.:/-]){re.escape(i)}(?![a-z0-9_./-])", q.read_text("utf-8"))
                             for q in self.ra.rglob("*.mcfunction"))
            if not khac and not trong_lenh:
                self.bo_tep(p, "thuong_mo_coi", "phần thưởng của thành tựu đã bỏ, không còn gì trỏ tới")

    def chay(self):
        self.bo_thu_muc_vang()
        while True:
            truoc = len(self.nhat_ky)
            for p in list(self.cac_tep()):
                if p.exists():
                    self.mot_tep(p)
            self.thuong_mo_coi()
            if len(self.nhat_ky) == truoc:
                break
        for (loai, i) in sorted(self.da_bo):
            for q in sorted(self.ra.rglob("*.mcfunction")):
                for so, dong in enumerate(q.read_text("utf-8").splitlines(), 1):
                    if not dong.lstrip().startswith("#") and re.search(rf"(?<![a-z0-9_.:/-]){re.escape(i)}(?![a-z0-9_./-])", dong):
                        print(f"  cảnh báo: {q.relative_to(self.ra).as_posix()}:{so} gọi tệp đã bỏ ({loai} {i})")


# ---------- soát ----------

def soat(ra, vang, day_du):
    loi, canh_bao, la, co_goi = [], [], collections.defaultdict(set), set()
    mau = re.compile(r"(?<![a-z0-9_.-])#?(%s):[a-z0-9_./-]+" % "|".join(map(re.escape, sorted(vang, key=len, reverse=True)))) if vang else None
    tep = sorted(p for p in ra.rglob("*") if p.is_file())
    if not tep:
        raise Dung(f"không có gì để soát trong {ra}")
    for d in ra.glob("*/data/*"):
        if d.is_dir():
            co_goi.add(d.name)
            if d.name in vang and not any(p.suffix == ".json" for p in d.rglob("*.json")):
                loi.append(f"{d.relative_to(ra).as_posix()}/  thư mục namespace vắng {d.name}")
    for p in tep:
        rel = p.relative_to(ra).as_posix()
        trong = rel.split("/", 1)[-1]
        if p.suffix == ".mcfunction":
            for so, dong in enumerate(p.read_text("utf-8").splitlines(), 1):
                if mau and not dong.lstrip().startswith("#"):
                    canh_bao += [f"{rel}:{so} {m[0]}" for m in mau.finditer(dong)]
            ns = trong.split("/")[1] if trong.startswith("data/") else ""
            if ns in vang:
                loi.append(f"{rel}  nằm trong data/{ns}/ của mod vắng")
            continue
        if p.suffix not in (".json", ".mcmeta"):
            if trong.startswith("data/") and trong.split("/")[1] in vang:
                loi.append(f"{rel}  nằm trong data/{trong.split('/')[1]}/ của mod vắng")
            continue
        d = doc(p)
        if isinstance(d, dict) and DIEU_KIEN_NAP in d:
            continue
        ns, loai, _ = phan_loai(trong)
        if ns in vang:
            loi.append(f"{rel}  nằm trong data/{ns}/ của mod vắng")
        if loai and loai.startswith("tags/"):
            d = {"values": [e for e in d.get("values", []) if not muc_tuy_chon(e)]}
        for duong, s in tham_chieu(d):
            m = ID.fullmatch(s)
            if m:
                if m[1] in vang:
                    loi.append(f"{rel}  {duong}  {s}")
                elif m[1] not in day_du and m[1] != "minecraft":
                    la[m[1]].add(rel.split("/")[0])
    for c in canh_bao:
        print("  cảnh báo mcfunction:", c)
    ngoai = {k: sorted(v) for k, v in sorted(la.items()) if k not in co_goi}
    if ngoai:
        print("thông tin: namespace không jar nào và không gói nào định nghĩa (xem có gõ sai không):",
              ", ".join(f"{k} ({'/'.join(v)})" for k, v in ngoai.items()))
    for x in loi:
        print("  LỖI:", x)
    print(f"soát: {len(tep)} tệp, {len(loi)} lỗi, {len(canh_bao)} cảnh báo -> {'HỎNG' if loi else 'ĐẠT'}")
    return not loi


# ---------- dựng ----------

def trong(con, cha):
    c, m = os.path.normcase(os.path.realpath(con)), os.path.normcase(os.path.realpath(cha))
    return c == m or c.startswith(m + os.sep)


def chay_con(tep, tham_so, **moi_truong):
    sys.stdout.flush()
    subprocess.run([sys.executable, "-I", "-X", "utf8", str(GOC / "tools" / tep), *tham_so],
                   cwd=GOC, env=os.environ | moi_truong, check=True, timeout=900)


def dem(thu_muc):
    return {d.name: sum(p.is_file() for p in d.rglob("*")) for d in sorted(thu_muc.iterdir()) if d.is_dir()}


def main():
    a = argparse.ArgumentParser(allow_abbrev=False)
    a.add_argument("--mods", required=True)
    a.add_argument("--ra", required=True)
    a.add_argument("--day-du", default=str(GOC / "server-mods"))
    a.add_argument("--nguon", default=str(GOC / "datapacks"))
    a.add_argument("--chi-soat", action="store_true")
    a.add_argument("--khong-sinh", action="store_true")
    a.add_argument("--tran-cao", action="store_true")
    t = a.parse_args()
    mods, ra, nguon = (pathlib.Path(x).resolve() for x in (t.mods, t.ra, t.nguon))
    bo_du = pathlib.Path(t.day_du).resolve()
    vang, day_du = namespace(mods, bo_du)
    print(f"namespace vắng ({len(vang)}): {', '.join(sorted(vang)) or 'không'}")
    if t.chi_soat:
        return 0 if soat(ra, vang, day_du) else 1

    if trong(ra, GOC / "datapacks") or trong(ra, nguon):
        raise Dung(f"--ra không được nằm trong datapack nguồn: {ra}")
    if ra.exists() and (not ra.is_dir() or any(ra.iterdir())):
        raise Dung(f"--ra phải trống hoặc chưa có: {ra}")
    ra.mkdir(parents=True, exist_ok=True)
    thieu = ["--thieu-mod"] if vang else []
    if not t.khong_sinh:
        chay_con("loot.py", [str(ra / "bonusloot"), *thieu], DQ_MODS=str(mods), DQ_DAY_DU=str(bo_du))
        chay_con("congtrinh.py", [str(ra / "congtrinh"), *thieu], DQ_MODS=str(mods))
    goi_tay = [d.name for d in sorted(nguon.iterdir()) if d.is_dir() and d.name not in SINH and (t.tran_cao or d.name not in TUY_CHON)]
    for g in goi_tay:
        shutil.copytree(nguon / g, ra / g)
    tia = Tia(ra, goi_tay, vang)
    if vang:
        tia.chay()
    if not t.khong_sinh:
        chay_con("sua_loot.py", [], DQ_MODS=str(mods), DQ_DATAPACKS=str(ra))

    print(f"--- việc đã làm ({len(tia.nhat_ky)}) ---")
    for loai, goi, tep, viec, vi_sao in tia.nhat_ky:
        print(f"  [{loai}] {goi}/{tep}: {viec} ({vi_sao})")
    truoc, sau = dem(nguon), dem(ra)
    print("số tệp (nguồn -> ra):", ", ".join(f"{g} {truoc.get(g, 0)}->{sau.get(g, 0)}" for g in sorted(truoc | sau)))
    print("việc theo loại:", dict(sorted(collections.Counter(x[0] for x in tia.nhat_ky).items())) or "không")
    return 0 if soat(ra, vang, day_du) else 1


if __name__ == "__main__":
    sys.exit(main())
