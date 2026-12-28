"""Dàn dữ liệu cho The Darkness Nightfall Lib và canh cổng trước khi đóng jar (build.sh gọi).
  python -I -X utf8 mod-lib/kiem_du_lieu.py dan <nguồn datapacks> <thư mục dàn>        chép data/ của ba gói
  python -I -X utf8 mod-lib/kiem_du_lieu.py kiem <thư mục dàn>                         ba cổng: namespace, mod khác, đúng từng byte
  python -I -X utf8 mod-lib/kiem_du_lieu.py ds <thư mục dàn> <bản> <tệp ra>            danh sách id cho lệnh dqlib-tukiem
<thư mục dàn> là gốc nội dung jar (chứa data/). Cổng "đúng từng byte" luôn so với datapacks/ của kho, không so với <nguồn>.
"""
import contextlib, hashlib, importlib.util, io, json, pathlib, re, sys, zipfile

sys.stdout.reconfigure(encoding="utf-8")
sys.stderr.reconfigure(encoding="utf-8")
GOC = pathlib.Path(__file__).resolve().parent.parent
GOI = ("phuphep", "canbang", "mayfarm")
# data/weaponsexpanded của gói canbang sửa từ tệp của mod khác: không được vào jar
BO_QUA = {("canbang", "weaponsexpanded")}
# namespace của dữ liệu trong ba gói hôm nay; thêm một dòng ở đây là một quyết định có chủ ý
CHO_PHEP = {"dq", "minecraft", "canbang", "giap", "mayfarm"}
# id tự viết: mọi id được nhắc tới phải là một tệp trong jar; dq:phep.* là id modifier thuộc tính, không phải tệp
RIENG = CHO_PHEP - {"minecraft"}
KHONG_PHAI_TEP = ("dq:phep.",)
# id nằm bất cứ đâu trong chuỗi (SNBT, vật phẩm kèm component, lệnh); phần sau dấu : toàn số là khoá SNBT, không phải id
ID_TRONG = re.compile(r"(?<![A-Za-z0-9_.\-$])#?([a-z0-9_.-]+):(?![0-9.]+(?![a-z0-9_./-]))([a-z0-9_./-]+)")
# biến macro dính dấu : là đang ghép ra một id; macro chỉ nằm trong tên điểm số hay con số thì không
MACRO_TRONG_ID = re.compile(r"\$\([^)]*\):|:[a-z0-9_./-]*\$\(")
# jar của chính mình: trùng với nó không phải là chép của người khác
JAR_CUA_MINH = ("darkness-lib-", "the-darkness-")


def nap_dung_datapack():
    """tools/dung_datapack.py giữ luật id và cổng soát dùng chung (chạy -I thì tools/ không nằm trong sys.path)."""
    spec = importlib.util.spec_from_file_location("dung_datapack", GOC / "tools" / "dung_datapack.py")
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


def nguon_cua(nguon):
    """{đường dẫn trong jar: [tệp nguồn theo thứ tự gói]}."""
    ra = {}
    for g in GOI:
        data = nguon / g / "data"
        if not data.is_dir():
            sys.exit(f"thieu goi nguon: {data}")
        for p in sorted(x for x in data.rglob("*") if x.is_file()):
            if (g, p.relative_to(data).parts[0]) not in BO_QUA:
                ra.setdefault(p.relative_to(nguon / g).as_posix(), []).append(p)
    return ra


def gop_tag(rel, tep):
    """Hai gói cùng một tệp tag: game cộng dồn values khi nạp hai datapack, một jar chỉ giữ được một tệp nên phải cộng sẵn."""
    if rel.split("/")[2:3] != ["tags"] or not rel.endswith(".json"):
        sys.exit(f"trung duong dan giua cac goi va khong phai tag: {rel}")
    values = []
    for p in tep:
        d = json.loads(p.read_bytes().decode("utf-8-sig"))
        if set(d) - {"values", "replace"} or d.get("replace"):
            sys.exit(f"khong gop duoc tag {p}: co replace hoac khoa la")
        values += [v for v in d["values"] if v not in values]
    return {"values": values}


def dan(nguon, ra):
    for rel, tep in nguon_cua(nguon).items():
        dich = ra / rel
        dich.parent.mkdir(parents=True, exist_ok=True)
        if len(tep) == 1:
            dich.write_bytes(tep[0].read_bytes())
        else:
            dich.write_bytes((json.dumps(gop_tag(rel, tep), indent=1) + "\n").encode("utf-8"))
            print(f"gop tag {rel} tu {len(tep)} goi")


def tep_dan(ra):
    return {p.relative_to(ra).as_posix(): p for p in sorted((ra / "data").rglob("*")) if p.is_file()}


def cong_namespace(ra):
    return [f"{rel}: namespace ngoai danh sach cho phep {sorted(CHO_PHEP)}" for rel in tep_dan(ra) if rel.split("/")[1] not in CHO_PHEP]


def cong_mod_khac(ra):
    dd = nap_dung_datapack()
    loot = dd.nap_loot()
    if not any((GOC / "server-mods").glob("*.jar")):
        return ["khong co jar nao trong server-mods/: khong biet id cua mod khac nen khong soat duoc"]
    tat_ca = set()
    for thu_muc in (GOC / "server-mods", GOC / "client-mods"):
        ids, cay = loot.quet_ns(thu_muc)
        tat_ca |= ids | cay
    vang = tat_ca - CHO_PHEP
    loi = []
    # cổng soát của dung_datapack đọc bố cục <gói>/data/...: cha của thư mục dàn là gốc, thư mục dàn là "gói"
    with contextlib.redirect_stdout(io.StringIO()) as nhat:
        dat = dd.soat(ra.parent, vang, tat_ca)
    loi += [x.strip() for x in nhat.getvalue().splitlines() if x.strip().startswith(("LỖI:", "cảnh báo mcfunction:"))]
    if not dat and not loi:
        loi.append("soat cua tools/dung_datapack.py khong dat: " + nhat.getvalue().strip())
    return loi + soat_id(dd, ra) + trung_mod_khac(ra)


def soat_id(dd, ra):
    """Chặt hơn soát chung: id lạ hay id tự viết không có tệp, kể cả khi nằm giữa chuỗi hoặc trong mcfunction."""
    co = set()
    for rel in tep_dan(ra):
        phan = rel.split("/")
        for cat in (3, 4):  # <loại>/<tên> và <worldgen|tags>/<loại>/<tên>
            if len(phan) > cat:
                co.add(f"{phan[1]}:{'/'.join(phan[cat:]).rsplit('.', 1)[0]}")
    loi = []
    for rel, p in tep_dan(ra).items():
        if p.suffix == ".mcfunction":
            chuoi = []
            for so, dong in enumerate(p.read_bytes().decode("utf-8-sig").splitlines(), 1):
                if dong.lstrip().startswith("#"):
                    continue
                if dong.lstrip().startswith("$") and MACRO_TRONG_ID.search(dong):
                    loi.append(f"{rel}:{so}  macro o vi tri id: khong soat duoc")
                chuoi.append((f"dong {so}", dong))
        elif p.suffix == ".json":
            d = dd.doc(p)
            if isinstance(d, dict) and dd.DIEU_KIEN_NAP in d:
                loi.append(f"{rel}  co {dd.DIEU_KIEN_NAP}: khong soat duoc")
                continue
            loai = dd.phan_loai(rel)[1]
            if loai and loai.startswith("tags/"):
                d = [e for e in d.get("values", []) if not dd.muc_tuy_chon(e)]
            chuoi = dd.tham_chieu(d)
        else:
            loi.append(f"{rel}: loai tep khong soat duoc ben trong (chi nhan .json, .mcfunction)")
            continue
        for duong, s in chuoi:
            for m in ID_TRONG.finditer(s):
                i = f"{m[1]}:{m[2]}"
                if m[1] not in CHO_PHEP:
                    loi.append(f"{rel}  {duong}  {i} (namespace la)")
                elif m[1] in RIENG and i not in co and not i.startswith(KHONG_PHAI_TEP):
                    loi.append(f"{rel}  {duong}  {i} (id khong co tep trong jar)")
    return loi


def dau_vet(ten, b):
    """Các dấu vết nội dung của một tệp dữ liệu: từng byte (bỏ khác biệt xuống dòng), và JSON đã chuẩn hoá."""
    ra = [hashlib.sha256(b.replace(b"\r\n", b"\n").strip()).digest()]
    if ten.endswith(".json"):
        try:
            d = json.loads(b.decode("utf-8-sig"), strict=False)
        except ValueError:
            return ra  # JSON hỏng của mod khác: chỉ so được theo byte
        ra.append(hashlib.sha256(json.dumps(d, sort_keys=True).encode()).digest())
    return ra


def duyet_jar(z, ten_jar, can, loi):
    for n in z.namelist():
        if n.endswith(".jar"):
            with zipfile.ZipFile(io.BytesIO(z.read(n))) as long:
                duyet_jar(long, ten_jar, can, loi)
        elif "data/" in n and not n.startswith("assets/") and "/tags/" not in n and n.endswith((".json", ".mcfunction")):
            for v in dau_vet(n, z.read(n)):
                for rel in can.get(v, ()):
                    loi.setdefault(rel, f"{rel}: trung noi dung voi {ten_jar}!{n}")


def trung_mod_khac(ra):
    """Không tệp dữ liệu nào (trừ tags/) được trùng nội dung với tệp trong jar của mod khác, dù khác đường dẫn."""
    can = {}
    for rel, p in tep_dan(ra).items():
        if "/tags/" not in rel:
            for v in dau_vet(rel, p.read_bytes()):
                can.setdefault(v, set()).add(rel)
    loi = {}
    for thu_muc in (GOC / "server-mods", GOC / "client-mods"):
        for j in sorted(thu_muc.glob("*.jar")):
            if not j.name.startswith(JAR_CUA_MINH):
                with zipfile.ZipFile(j) as z:
                    duyet_jar(z, j.name, can, loi)
    return sorted(loi.values())


def cong_dung_byte(ra):
    nguon = nguon_cua(GOC / "datapacks")
    co = tep_dan(ra)
    loi = [f"{rel}: thieu trong jar" for rel in nguon if rel not in co]
    for rel, p in co.items():
        tep = nguon.get(rel)
        if not tep:
            loi.append(f"{rel}: khong co nguon trong datapacks/")
        elif len(tep) == 1:
            if p.read_bytes() != tep[0].read_bytes():
                loi.append(f"{rel}: khac tung byte voi {tep[0].relative_to(GOC).as_posix()}")
        elif json.loads(p.read_bytes()) != gop_tag(rel, tep):
            loi.append(f"{rel}: khac phep cong tag cua {len(tep)} goi")
    return loi


def kiem(ra):
    hong = False
    for ten, cong in (("b namespace", cong_namespace), ("c mod khac", cong_mod_khac), ("d dung byte", cong_dung_byte)):
        loi = cong(ra)
        for x in loi[:20]:
            print(f"CONG {ten}: {x}", file=sys.stderr)
        if loi:
            print(f"CONG {ten}: HONG {len(loi)} loi", file=sys.stderr)
            hong = True
    if not hong:
        print(f"kiem du lieu: {len(tep_dan(ra))} tep, ba cong DAT")
    return 1 if hong else 0


def ds(ra, ban, tep_ra):
    dd = nap_dung_datapack()
    nhom, tag = {}, {}
    for rel, p in tep_dan(ra).items():
        _, ns, *phan = rel.split("/")
        if p.suffix == ".mcfunction" and phan[0] == "function":
            nhom.setdefault("function", []).append(f"{ns}:{'/'.join(phan[1:])[:-len('.mcfunction')]}")
            continue
        _, loai, i = dd.phan_loai(rel)
        if not loai:
            sys.exit(f"khong phan loai duoc (lenh tu kiem se bo sot): {rel}")
        if loai.startswith("tags/"):
            # thành viên trực tiếp và bắt buộc: lệnh tự kiểm đòi từng id có mặt trong tag đã nạp
            values = dd.doc(p)["values"]
            thanh_vien = [e if isinstance(e, str) else e["id"] for e in values if not dd.muc_tuy_chon(e)]
            tag.setdefault(loai[len("tags/"):], {})[i] = [x for x in thanh_vien if not x.startswith("#")]
        else:
            nhom.setdefault(loai, []).append(i)
    # tệp đè lên game gốc: id vốn đã có sẵn, nên lệnh tự kiểm so nội dung đang nạp với sha256 này
    de = {rel: hashlib.sha256(p.read_bytes()).hexdigest() for rel, p in tep_dan(ra).items()
          if rel.startswith("data/minecraft/") and "/tags/" not in rel}
    tep_ra.write_bytes((json.dumps({"version": ban, "nhom": nhom, "tag": tag, "de": de}, indent=1, sort_keys=True) + "\n").encode("utf-8"))
    print("danh sach:", ", ".join(f"{k} {len(v)}" for k, v in sorted(nhom.items())), "+", sum(map(len, tag.values())), "tag")


def main(a):
    if len(a) == 3 and a[0] == "dan":
        dan(pathlib.Path(a[1]).resolve(), pathlib.Path(a[2]).resolve())
    elif len(a) == 2 and a[0] == "kiem":
        return kiem(pathlib.Path(a[1]).resolve())
    elif len(a) == 4 and a[0] == "ds":
        ds(pathlib.Path(a[1]).resolve(), a[2], pathlib.Path(a[3]).resolve())
    else:
        print(__doc__)
        return 2
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
