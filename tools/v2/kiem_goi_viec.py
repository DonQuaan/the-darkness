"""Soát goi-viec.json: khuôn, hai gói không ghi chung tệp, phụ thuộc không vòng, tệp phải đọc có thật, dự kiến đủ sàn, mọi tệp nháp đều có chủ.
  python -I -X utf8 tools/v2/kiem_goi_viec.py [--lich]     --lich: in thứ tự chạy và đường găng (giả định 30 phút mỗi gói)
"""
import collections, itertools, json, pathlib, re, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
G = json.loads((GOC / "tai-lieu/v2.0/nuoc-rut/goi-viec.json").read_text("utf-8"))
TR = {"ma": str, "ten": str, "dot": int, "cap": str, "phu_thuoc": list, "tep_ghi": list, "doc_truoc": list, "viec": str, "xong_khi": str, "da_xong": bool}
loi = []
for g in G:
    for k, t in TR.items():
        if not isinstance(g.get(k), t) or g[k] in ("", None):
            loi.append(f"{g.get('ma')}: trường {k} sai kiểu hoặc rỗng")
    if g["cap"] not in ("haiku", "sonnet", "opus"):
        loi.append(f"{g['ma']}: cap {g['cap']}")
    if not re.fullmatch(r"[a-z0-9-]{3,40}", g["ma"]):
        loi.append(f"mã {g['ma']!r}")
    if not g["tep_ghi"]:
        loi.append(f"{g['ma']}: không có tep_ghi")
    if len(g["viec"]) < 250:
        loi.append(f"{g['ma']}: viec quá ngắn ({len(g['viec'])})")
    for d in g["doc_truoc"]:
        if not (GOC / d).exists():
            ai = [x["ma"] for x in G if any(d == t or t.endswith(("/", "_", "-")) and d.startswith(t) for t in x["tep_ghi"])]
            if not ai:
                loi.append(f"{g['ma']}: doc_truoc không có thật và không gói nào viết: {d}")
            elif ai[0] != g["ma"] and not GOC.joinpath(d).exists():
                g.setdefault("_can", []).append(ai[0])
ma = {g["ma"]: g for g in G}
if len(ma) != len(G):
    loi.append("mã gói trùng")
la_tt = lambda t: t.endswith(("/", "_", "-"))
tat = sorted((t, g["ma"]) for g in G for t in g["tep_ghi"])
for (a, x), (b, y) in itertools.combinations(tat, 2):
    if a == b or la_tt(a) and b.startswith(a) or la_tt(b) and a.startswith(b):
        loi.append(f"tep_ghi chồng: {x}:{a} và {y}:{b}")
for g in G:
    for p in g["phu_thuoc"]:
        if p not in ma:
            loi.append(f"{g['ma']}: phụ thuộc {p} không có")
        elif ma[p]["dot"] >= g["dot"]:
            loi.append(f"{g['ma']} (đợt {g['dot']}) phụ thuộc {p} (đợt {ma[p]['dot']})")
xong, tang = {}, {}


def sau(m, duong=()):
    if m in duong:
        loi.append("vòng: " + " -> ".join(duong + (m,)))
        return 0
    if m not in tang:
        tang[m] = 1 + max((sau(p, duong + (m,)) for p in ma[m]["phu_thuoc"] if p in ma), default=0)
    return tang[m]


for m in ma:
    sau(m)


def to_tien(m, da=None):
    da = set() if da is None else da
    for p in ma[m]["phu_thuoc"]:
        if p in ma and p not in da:
            da.add(p)
            to_tien(p, da)
    return da


for g in G:
    for c in g.pop("_can", []):
        if c not in to_tien(g["ma"]):
            loi.append(f"{g['ma']}: đọc tệp của {c} nhưng không phụ thuộc gói đó")
# lệnh trong xong_khi: script phải có sẵn, hoặc do chính gói hay gói nó cần viết ra; mã gói và cờ phải đúng
CO_LENH = 0
for g in G:
    lenh = re.findall(r"`((?:bash|python) [^`]+)`", g["xong_khi"])
    if not lenh:
        loi.append(f"{g['ma']}: xong_khi không có lệnh chạy được")
    cua = [t for m in [g["ma"], *to_tien(g["ma"])] for t in ma[m]["tep_ghi"]]
    for l in lenh:
        for x in l.split("&&"):
            CO_LENH += 1
            f = re.search(r"(?:^|\s)((?:tools|mod)/[\w./-]+\.(?:py|sh))", x)
            if not f and "kiem_jar_cong_khai.py" in x:
                continue
            if not f:
                loi.append(f"{g['ma']}: không thấy script trong lệnh {x.strip()!r}")
                continue
            if not (GOC / f[1]).exists() and not any(f[1] == t or la_tt(t) and f[1].startswith(t) for t in cua):
                loi.append(f"{g['ma']}: chưa có {f[1]} và không gói nào nó cần viết ra")
            m = re.search(r"--goi (\S+)|(?:bien_dich_goi|chay_thu_goi)\.sh (\S+)", x)
            if m and "<" not in m[0] and (m[1] or m[2]) not in (g["ma"], "nen"):
                loi.append(f"{g['ma']}: lệnh chạy cho gói khác: {x.strip()}")
    # mô tả không được trỏ tới chữ viết tắt hay mục tài liệu không có trong tệp trích
    if re.search(r"\b(DX|KS)\d", g["viec"]):
        loi.append(f"{g['ma']}: viec còn chữ viết tắt DX/KS")
    t = GOC / g["doc_truoc"][0]
    if t.exists() and not 3000 < t.stat().st_size < 90000:
        loi.append(f"{g['ma']}: tệp trích {t.stat().st_size} byte, ngoài khoảng 3.000 tới 90.000")
    n_java = sum(t.endswith(".java") for t in g["tep_ghi"])
    if n_java > 6:
        loi.append(f"{g['ma']}: {n_java} lớp Java, quá to, tách ra")
chu = lambda d: [x for t, x in tat if d == t or la_tt(t) and d.startswith(t)]
for f in (GOC / "mod/res/dq2").rglob("*.json"):
    d = f.relative_to(GOC).as_posix()
    if json.loads(f.read_text("utf-8")).get("nhap") and not chu(d):
        loi.append(f"tệp nháp không gói nào nhận: {d}")
# dự kiến
dem = collections.Counter()
dem["Boss"] = len({t for g in G for t in g["tep_ghi"] if t.startswith("mod/res/dq2/boss/")})
dem["Quái"] = len({t for g in G for t in g["tep_ghi"] if t.startswith("mod/res/dq2/quai/") and t.endswith(".json")}) + 12 * sum(g["ma"].startswith("quai-moi-") for g in G)
dem["Vũ khí"] = 17 * sum(t.startswith("mod/res/dq2/vukhi/cay_") for g in G for t in g["tep_ghi"]) + 12 * sum(g["ma"].startswith("doc-ban-") for g in G)
dem["Công cụ"] = 12 * sum(g["ma"].startswith("cong-cu-") for g in G)
dem["Công trình"] = 7 * sum(bool(re.match(r"mod/res/dq2/congtrinh/[a-z]\d\d_$", t)) for g in G for t in g["tep_ghi"])
dem["Cơ chế"] = len({t for g in G for t in g["tep_ghi"] if t.startswith("mod/res/dq2/coche/")}) + 1
dem["Vai"] = len({t for g in G for t in g["tep_ghi"] if t.startswith("mod/res/dq2/vai/")})
dem["Bậc"] = 12 if chu("mod/res/dq2/bac/b01.json") else 0
dem["Thứ mới"] = dem["Boss"] + dem["Quái"] + dem["Vũ khí"] + dem["Công cụ"]
for k, san in {"Boss": 134, "Quái": 400, "Công trình": 267, "Cơ chế": 134, "Vai": 12, "Bậc": 12, "Thứ mới": 534}.items():
    print(f"{k:<11} dự kiến {dem[k]:>4}  sàn {san:>4}  {'đủ' if dem[k] >= san else 'THIẾU'}")
    if dem[k] < san:
        loi.append(f"dự kiến {k} thiếu")
print(CO_LENH, "lệnh nghiệm thu đã soát")
print("Vũ khí", dem["Vũ khí"], "| Công cụ", dem["Công cụ"])
print(len(G), "gói; đợt", dict(sorted(collections.Counter(g["dot"] for g in G).items())), "; cấp", dict(collections.Counter(g["cap"] for g in G)), "; chuỗi phụ thuộc dài nhất", max(tang.values()))
if "--lich" in sys.argv:
    for t in range(1, max(tang.values()) + 1):
        ds = [m for m in tang if tang[m] == t]
        print(f"lượt {t}: {len(ds)} gói: " + ", ".join(ds[:14]) + ("..." if len(ds) > 14 else ""))
for x in loi[:80]:
    print("LỖI", x)
print("GOI VIEC: " + ("DAT" if not loi else f"{len(loi)} loi"))
sys.exit(1 if loi else 0)
