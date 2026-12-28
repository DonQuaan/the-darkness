"""Tìm mã bảng rơi đồ được gọi mà không bảng nào có (rương công trình lỗi, thùng trống, quái không rơi gì).
  python -I -X utf8 tools/kiem_loot_thieu.py [--mods server-mods] [--datapacks datapacks] [--chi-tiet]
Bảng CÓ THẬT: data/<ns>/loot_table/ trong jar của game (mod/lib/server-*.jar), mọi jar mod (cả jar lồng) và mọi gói trong datapacks/,
kể cả lớp overlay khớp format của bản game.
Chỗ GỌI: công trình .nbt (rương, lồng quái, trial spawner, vault, thực thể, khối lệnh), JSON (processor list, trial spawner, bảng lồng
nhau, set_loot_table, phần thưởng advancement) và lệnh loot / LootTable trong .mcfunction.
Không thấy: lời gọi nằm trong mã Java, và thư mục kiểu cũ (structures/, functions/, loot_tables/) vì game không đọc.
Không mở jar có tên chứa «subtle».
Mã thoát 1 khi còn mã thiếu ngoài CHO_QUA.
"""
import argparse, collections, gzip, io, json, pathlib, re, struct, sys, zipfile

GOC = pathlib.Path(__file__).resolve().parent.parent
FORMAT = 129  # data pack format của 26.4.1

# Mã được gọi mà không có bảng, chấp nhận được: ghi lý do cho từng mã (hoặc mẫu regex).
CHO_QUA = {
    r"minecraft:empty": "bảng rỗng của game, dùng để không rơi gì",
    r"minecraft:none": "mod viết để chỉ «không rơi gì»",
    r"ddd:trial_spawner/none": "mod viết để chỉ «không thưởng»",
}
# Khoá JSON/NBT mà giá trị chuỗi là mã bảng rơi đồ
KHOA = {"LootTable", "loot_table", "DeathLootTable", "items_to_drop_when_ominous", "override_loot_table_to_display"}
# Tệp không có một trong các chuỗi này thì không thể gọi bảng nào: khỏi phân tích (quét nhanh hơn nhiều)
DAU_HIEU = (b"oot", b"items_to_drop", b"Command")
MA = re.compile(r"^#?([a-z0-9_.-]+:)?[a-z0-9_./-]+$")
_CHON = r"(?:@\w(?:\[[^\]]*\])?|[^\s\[]+)"
LENH_LOOT = re.compile(
    r"(?:^\$?\s*|\brun\s+)loot\s+(?:give\s+" + _CHON + r"|insert(?:\s+\S+){3}|spawn(?:\s+\S+){3}|replace\s+(?:entity\s+" + _CHON +
    r"|block(?:\s+\S+){3})\s+[a-z0-9_.]+(?:\s+\d+)?)\s+(?:loot|fish)\s+([a-z0-9_.:/-]+)")
SNBT = re.compile(r"""\b(?:LootTable|loot_table|DeathLootTable)["']?\s*[:=]\s*["']([a-z0-9_.:/-]+)["']""")


# ---------- NBT ----------

def doc_nbt(data):
    if data[:2] == b"\x1f\x8b":
        data = gzip.decompress(data)
    p = 0

    def lay(n):
        nonlocal p
        p += n
        return data[p - n:p]

    def so(f):
        return struct.unpack(">" + f, lay(struct.calcsize(f)))[0]

    def chu():
        return lay(so("H")).decode("utf-8", "replace")

    def gia_tri(loai):
        if loai in (1, 2, 3, 4, 5, 6):
            return so("bhiqfd"[loai - 1])
        if loai == 7:
            return lay(so("i"))
        if loai == 8:
            return chu()
        if loai == 9:
            t, n = so("b"), so("i")
            return [gia_tri(t) for _ in range(n)]
        if loai == 10:
            d = {}
            while (t := so("b")) != 0:
                k = chu()
                d[k] = gia_tri(t)
            return d
        if loai in (11, 12):
            n = so("i")
            return lay(n * (4 if loai == 11 else 8))
        raise ValueError(f"loai NBT la: {loai}")

    loai = so("b")
    chu()
    return gia_tri(loai)


# ---------- Gom lời gọi ----------

def lenh(dong, goi):
    for mau in (LENH_LOOT, SNBT):
        for m in mau.finditer(dong):
            if not dong.startswith("$(", m.end(1)):  # mã ghép từ tham số macro thì không biết được
                goi(m[1])


def di(o, goi):
    """Đi khắp một cây JSON/NBT, gọi goi(mã) cho mọi chỗ trỏ tới bảng rơi đồ."""
    if isinstance(o, list):
        for x in o:
            di(x, goi)
        return
    if not isinstance(o, dict):
        return
    loai = o.get("type") or o.get("function")
    loai = loai.removeprefix("minecraft:") if isinstance(loai, str) else ""
    for k, v in o.items():
        if k in KHOA and isinstance(v, str):
            goi(v)
        elif k == "loot_tables_to_eject" and isinstance(v, list):
            for x in v:
                if isinstance(x, dict) and isinstance(x.get("data"), str):
                    goi(x["data"])
        elif k == "rewards" and isinstance(v, dict) and isinstance(v.get("loot"), list):
            for x in v["loot"]:
                if isinstance(x, str):
                    goi(x)
        elif k == "Command" and isinstance(v, str):
            lenh(v.lstrip("/"), goi)
        di(v, goi)
    if loai == "loot_table":  # mục bảng lồng trong bảng
        for k in ("value", "name"):
            if isinstance(o.get(k), str):
                goi(o[k])
    elif loai == "set_loot_table" and isinstance(o.get("name"), str):
        goi(o["name"])


# ---------- Nguồn ----------

def khop(e):
    """Lớp overlay có áp cho FORMAT không."""
    def so(x):
        return x if isinstance(x, int) else x[0]
    if "min_format" in e:
        return so(e["min_format"]) <= FORMAT <= so(e["max_format"])
    f = e.get("formats")
    if isinstance(f, int):
        return f == FORMAT
    if isinstance(f, list):
        return f[0] <= FORMAT <= f[-1]
    return bool(f) and f["min_inclusive"] <= FORMAT <= f["max_inclusive"]


class Quet:
    def __init__(self):
        self.co = set()                                # bảng có thật
        self.goi = collections.defaultdict(collections.Counter)  # mã -> {nguồn: số lần}
        self.hong = []                                 # tệp không đọc được
        self.so_tep = collections.Counter()

    def nguon(self, ten_nguon, ds, doc):
        """ds: tên tệp trong một jar/zip/thư mục; doc(tên) -> bytes."""
        lop = [""]
        if "pack.mcmeta" in ds:
            try:
                meta = json.loads(doc("pack.mcmeta").decode("utf-8-sig"), strict=False)
                lop += [e["directory"] + "/" for e in meta.get("overlays", {}).get("entries", []) if khop(e)]
            except (ValueError, KeyError, TypeError) as e:
                self.hong.append(f"{ten_nguon}: pack.mcmeta ({e})")
        for n in ds:
            goc = next((n[len(x):] for x in reversed(lop) if n.startswith(x + "data/")), None)
            if goc is None:
                continue
            phan = goc.split("/", 3)
            if len(phan) < 4:
                continue
            _, ns, loai, con = phan
            if loai == "loot_table" and con.endswith(".json"):
                self.co.add(f"{ns}:{con[:-5]}")

            def ghi(ma, noi=f"{ten_nguon}:{ns}/{loai}/{con}"):
                if "$(" in ma or not MA.match(ma):
                    return
                the = ma.startswith("#")
                ma = ma.lstrip("#")
                ma = ma if ":" in ma else "minecraft:" + ma
                self.goi[("#" if the else "") + ma][noi] += 1

            try:
                if loai == "structure" and con.endswith(".nbt"):
                    self.so_tep["nbt"] += 1
                    data = doc(n)
                    data = gzip.decompress(data) if data[:2] == b"\x1f\x8b" else data
                    if any(x in data for x in DAU_HIEU):
                        di(doc_nbt(data), ghi)
                elif con.endswith(".json") and loai != "tags":
                    self.so_tep["json"] += 1
                    data = doc(n)
                    if any(x in data for x in DAU_HIEU):
                        di(json.loads(data.decode("utf-8-sig"), strict=False), ghi)
                elif loai == "function" and con.endswith(".mcfunction"):
                    self.so_tep["mcfunction"] += 1
                    for dong in doc(n).decode("utf-8-sig", "replace").replace("\\\r\n", "").replace("\\\n", "").splitlines():
                        if not dong.lstrip().startswith("#"):
                            lenh(dong.strip(), ghi)
                elif loai == "tags" and con.startswith("loot_table/") and con.endswith(".json"):
                    self.co.add(f"#{ns}:{con[len('loot_table/'):-5]}")
            except (ValueError, struct.error, OSError, EOFError, RecursionError) as e:
                self.hong.append(f"{ten_nguon}: {n} ({type(e).__name__}: {str(e)[:80]})")

    def jar(self, ten, z):
        ds = z.namelist()
        self.nguon(ten, [n for n in ds if not n.endswith("/")], z.read)
        for n in ds:
            if n.endswith(".jar") and "subtle" not in n.lower():
                self.jar(f"{ten}!{n.rsplit('/', 1)[-1]}", zipfile.ZipFile(io.BytesIO(z.read(n))))


def quet(mods, datapacks, game):
    q = Quet()
    for p in [*game, *sorted(mods.glob("*.jar"))]:
        if "subtle" in p.name.lower():
            continue
        with zipfile.ZipFile(p) as z:
            q.jar(p.name, z)
    for d in sorted(datapacks.iterdir()):
        if d.is_dir():
            ds = [t.relative_to(d).as_posix() for t in d.rglob("*") if t.is_file()]
            q.nguon(f"datapacks/{d.name}", ds, lambda n, d=d: (d / n).read_bytes())
        elif d.suffix == ".zip" and "subtle" not in d.name.lower():
            with zipfile.ZipFile(d) as z:
                q.jar(f"datapacks/{d.name}", z)
    return q


def thieu(q):
    """{mã: Counter nguồn} những mã được gọi mà không có, chưa được cho qua."""
    return {ma: v for ma, v in sorted(q.goi.items()) if ma not in q.co and not any(re.fullmatch(m, ma) for m in CHO_QUA)}


def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    a.add_argument("--mods", default=str(GOC / "server-mods"))
    a.add_argument("--datapacks", default=str(GOC / "datapacks"))
    a.add_argument("--chi-tiet", action="store_true", help="in mọi tệp gọi tới từng mã thiếu")
    t = a.parse_args()
    game = sorted((GOC / "mod" / "lib").glob("server-*.jar"))
    mods = pathlib.Path(t.mods)
    if not game or not any(mods.glob("*.jar")):
        sys.exit(f"thieu mod/lib/server-*.jar hoac jar trong {mods}")
    q = quet(mods, pathlib.Path(t.datapacks), game)
    con = thieu(q)
    theo = collections.defaultdict(list)
    for ma, v in con.items():
        theo[min(v).split(":", 1)[0]].append((ma, v))
    for nguon, ds in sorted(theo.items()):
        print(f"{nguon}: {len(ds)} mã thiếu")
        for ma, v in ds:
            noi = sorted(v)
            print(f"  {ma}  ({sum(v.values())} lần, {len(noi)} tệp; vd {noi[0].split(':', 1)[1]})")
            if t.chi_tiet:
                print(*(f"      {x} x{v[x]}" for x in noi), sep="\n")
    qua = sorted(ma for ma in q.goi if ma not in q.co and ma not in con)
    for x in q.hong:
        print("KHÔNG ĐỌC ĐƯỢC", x)
    print(f"đọc {q.so_tep['nbt']} nbt, {q.so_tep['json']} json, {q.so_tep['mcfunction']} mcfunction; {len(q.co)} bảng, {len(q.goi)} mã được gọi; "
          f"thiếu {len(con)} mã ({sum(sum(v.values()) for v in con.values())} lần); cho qua {len(qua)}: {', '.join(qua)}")
    sys.exit(1 if con else 0)


if __name__ == "__main__":
    main()
