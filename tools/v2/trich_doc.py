"""Trích đúng phần tài liệu một gói cần vào MỘT tệp tai-lieu/v2.0/nuoc-rut/doc/<mã gói>.md, để người làm gói đọc một lần là đủ. sinh_goi_viec.py gọi.
Khoá trích (chuỗi trong danh sách docs của gói):
  "KS1:1.1,4"     các mục theo số của khảo sát 1..4 (cũng dùng cho DX1..DX7: đề xuất)
  "DX2:370-408"   từ dòng tới dòng
  "@khuon:modun,cachpha"   bảng khuôn (dong:vukhi, dong:congcu để lọc)
  "@md:x,y"       dòng gốc của khuôn chiêu trong đề xuất 1 và khảo sát 1
  "@cc:mã,..."    dòng của cơ chế trong đề xuất 6 và bản nháp
  "@nhap:boss/mã,..."      bản nháp đang có (gọn), kèm hạt giống của boss
  "@matbang", "@tenquai:<vùng>", "@quaivung:<vùng>,..."   danh sách mã và tên
  "@bossgon:mã,..."        tóm tắt boss để làm độc bản
Khác các dạng trên là đường dẫn tệp phải đọc.
"""
import collections, functools, json, pathlib, re, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
RES = GOC / "mod/res/dq2"
NR = "tai-lieu/v2.0/nuoc-rut/"
DX = "tai-lieu/v2.0/de-xuat/"
TEP = {"DX1": DX + "1-quy-mo-noi-dung.md", "DX2": DX + "2-vai-tro-vu-khi-do-kho.md", "DX3": DX + "3-muoi-tieu-chi-giu-chan.md", "DX5": DX + "5-cong-trinh-va-the-gioi.md", "DX6": DX + "6-hai-tram-co-che.md", "DX7": DX + "7-ten-goi-va-huong-dan.md",
       "KS1": NR + "khao-sat-1-khung-boss.md", "KS2": NR + "khao-sat-2-quy-uoc-nen.md", "KS3": NR + "khao-sat-3-the-gioi.md", "KS4": NR + "khao-sat-4-chien-dau-vat-pham.md", "KT": NR + "KIEN-TRUC.md"}
TEN = lambda k: {"D": "đề xuất ", "K": "khảo sát "}[k[0]] + k[2] if k != "KT" else "kiến trúc"
sys.path.insert(0, str(GOC / "tools/v2"))
import luat_khuon  # noqa: E402
LUAT = {"modun": luat_khuon.MD, "cachpha": luat_khuon.CP, "luatsan": luat_khuon.LS}
MAT_BANG = {}  # sinh_goi_viec.py điền
MO_RONG = {}  # loại -> mã của phần mở rộng, sinh_goi_viec.py điền; không liệt kê chúng vào phần trích của gói cũ
la_mo_rong = lambda loai, ma: ma in MO_RONG.get(loai, ())
la_trich = lambda d: d.startswith("@") or re.match(r"(DX|KS)\d:|KT:", d) is not None


@functools.cache
def dong(k):
    return (GOC / TEP[k]).read_text("utf-8").splitlines()


@functools.cache
def muc(k):
    """số mục -> (dòng đầu, dòng cuối) tính cả mục con."""
    ds, ma = [], False
    for i, s in enumerate(dong(k)):
        if s.startswith("```"):
            ma = not ma
        m = None if ma else re.match(r"(#+) (?:(\d+(?:\.\d+)*)\.?(?=\s)|(Phụ lục [A-Z]))?", s)
        if m:
            ds.append((i, len(m[1]), m[2] or m[3]))
    ra = {}
    for j, (i, cap, so) in enumerate(ds):
        if so:
            ra.setdefault(so, (i, next((x for x, c, _ in ds[j + 1:] if c <= cap), len(dong(k)))))
    return ra


def lay_muc(k, ds):
    ra, co = [], []
    for so in ds:
        if so not in muc(k):
            raise SystemExit(f"{TEP[k]} không có mục {so}")
        if any(so != x and so.startswith(x + ".") for x in ds) or so in co:
            continue
        co.append(so)
        a, b = muc(k)[so]
        ra += dong(k)[a:b] + [""]
    return ra


def gon(o):
    return json.dumps({k: v for k, v in o.items() if k not in ("nhap",)}, ensure_ascii=False, separators=(", ", ": "))


def js(loai, ma):
    return json.loads((RES / loai / f"{ma}.json").read_text("utf-8"))


def khuon(loai):
    loai, _, loc = loai.partition(":")
    ten = {"modun": "Khuôn chiêu", "cachpha": "Cách phá", "luatsan": "Luật sân", "net": "Nết quái", "dong": "Dòng"}[loai]
    md = loai == "modun"
    ra = [f"### {ten} (dq2/{loai}): mã, tên, việc nó làm, tham số từ..mặc định..tới", "", "| mã | tên |" + (" cách né | vai | kiểu | báo | st |" if md else "") + " làm gì | tham số |", "|---|---|" + ("---|" * 5 if md else "") + "---|---|"]
    for f in sorted((RES / loai).glob("*.json")):
        o = json.loads(f.read_text("utf-8"))
        if o.get("rieng") or la_mo_rong(loai, f.stem) or loc and o.get("loai") != loc:
            continue
        lam = LUAT[loai].get(o["ma"], o["mo_ta"]) if loai in LUAT else o["mo_ta"]
        if md and len(lam) > 300:  # người viết boss chỉ cần biết người chơi gặp gì, không cần từng con số
            lam = o["mo_ta"] + " " + lam[:lam.find(". ", 220) + 1]
        so = ", ".join(f"{t} {v['tu']:g}..{v['mac']:g}..{v['den']:g}" for t, v in o["so"].items())
        ra.append(f"| `{o['ma']}` | {o['ten']} |" + (f" {o['ne']} | {o['vai']} | {' '.join(o['kieu'])} | {o['bao']} | {o['st']:g} |" if md else "") + f" {lam} | {so or '-'} |")
    return ra + [""]


@functools.cache
def hat_giong():
    ra = {}
    for f in (GOC / NR / "hat-giong").glob("*.json"):
        for o in json.loads(f.read_text("utf-8")):
            ra[o["ma"]] = o
    return ra


def camel(x):
    a = x.split("_")
    return a[0] + "".join(y.capitalize() for y in a[1:])


def trich(d):
    if d.startswith("@"):
        k, _, ds = d[1:].partition(":")
        if k == "khuon":
            return sum((khuon(x) for x in ds.split(",")), [])
        if k == "matbang":
            return ["### Mã mặt bằng công trình", "", ", ".join(f"`{m}` {t}" for m, t in MAT_BANG.items()), ""]
        ds = ds.split(",")
        if k == "tenquai":  # loài đã có của vùng (một hay nhiều vùng), và mọi tên đã dùng
            tat = [(l, o) for l in ("quai", "boss") for f in sorted((RES / l).glob("*.json")) if "_x_" not in f.stem and not la_mo_rong(l, f.stem) for o in [json.loads(f.read_text("utf-8"))]]
            return ["### Loài đã có của vùng", ""] + [f"- {o['ten']} ({o['vung'] + ', ' if len(ds) > 1 else ''}{o['than']}, {' + '.join(n['ma'] for n in o['net'])}, hệ {o['he']}): {o['y_tuong']}" for v in ds for l, o in tat if l == "quai" and o["vung"] == v] + ["", "### Mọi tên đã dùng, không đặt trùng", "", ", ".join(o["ten"] for _, o in tat), ""]
        if k == "quaivung":
            ra = ["### Loài của từng vùng (dùng cho trường quai)", ""]
            for v in ds:
                ra.append(f"- {v}: " + ", ".join(f"`{f.stem}`" for f in sorted((RES / "quai").glob(f"q_{v}_*.json")) if "_x_" not in f.stem and not la_mo_rong("quai", f.stem) and json.loads(f.read_text("utf-8"))["loai"] in ("thu_dich", "tinh_anh")))
            return ra + [""]
        if k == "md":
            ra = ["### Dòng gốc của khuôn trong hai bản thiết kế (đề xuất 1 phụ lục A: cột cuối là cách đổi khi trận có một người; khảo sát 1 mục 2.3: chỗ lấy mã cũ)", ""]
            for x in ds:
                ra += [s for s in dong("DX1")[1226:1275] + dong("KS1") if f"`{camel(x)}`" in s and s.startswith("|")]
            return ra + ["", "Tệp khai đang có:", ""] + [f"- `mod/res/dq2/modun/{x}.json`: `{gon(js('modun', x))}`" for x in ds] + [""]
        if k == "cc":
            ra = ["### Dòng của từng cơ chế trong đề xuất 6 (mã, tên, ý, thuộc hệ, phụ thuộc, công, tải...) và bản nháp", ""]
            for x in ds:
                o = js("coche", x)
                ra += [next((s for s in dong("DX6") if s.startswith(f"| {o['cc']} |")), f"| {o['cc']} | không có trong đề xuất 6 |"), f"- nháp `coche/{x}.json`: `{gon(o)}`", ""]
            return ra
        if k == "nhap":
            ra = ["### Bản nháp hiện có (mỗi dòng một tệp, viết gọn) và ý gốc", ""]
            for x in ds:
                loai, ma = x.split("/")
                if not (RES / loai / f"{ma}.json").exists():
                    ra += [f"- `{x}.json`: chưa có, viết mới", ""]
                    continue
                ra.append(f"- `{x}.json`: `{gon(js(loai, ma))}`")
                if loai == "boss" and ma in hat_giong():
                    h = hat_giong()[ma]
                    ra.append("  - ý gốc: " + json.dumps({t: h[t] for t in ("chieu_goi_y", "cach_pha", "than_phu", "nhip") if t in h}, ensure_ascii=False, separators=(", ", ": ")))
                ra.append("")
            return ra
        if k == "bossgon":
            return ["### Boss nguồn", ""] + [f"- `{o['ma']}` (hạng {o['hang']}, hệ {o['he']}): {o['ten']}, {o['danh_hieu']}. Kỷ vật: {o['ky_vat']}. {o['y_tuong']}" for o in (js("boss", x) for x in ds)] + [""]
        raise SystemExit("khoá trích lạ " + d)
    k, _, ds = d.partition(":")
    if m := re.fullmatch(r"(\d+)-(\d+)", ds):
        a, b = int(m[1]), int(m[2])
        return [f"### Trích {TEN(k)}, dòng {a} tới {b}", ""] + ["#" + s if s.startswith("#") else s for s in dong(k)[a - 1:b]] + [""]
    return [f"### Trích {TEN(k)}, mục {ds}", ""] + ["#" + s if s.startswith("#") else s for s in lay_muc(k, ds.split(","))]


def cac_muc_kt(viec):
    """Số mục KIEN-TRUC được nêu trong lời mô tả."""
    ra = []
    for m in re.finditer(r"KIEN-TRUC(?:\.md)?(?: mục)? ((?:\d+(?:\.\d+)?(?:-\d+)?(?:, | và | tới )?)+)", viec):
        chu = m[1]
        for x in re.finditer(r"(\d+(?:\.\d+)?)(?:(?:-| tới )(\d+))?", chu):
            ra += [str(i) for i in range(int(x[1]), int(x[2]) + 1)] if x[2] and "." not in x[1] else [x[1]]
    return ra


def viet(ma, ten, viec, docs):
    """Ghi tệp trích, trả danh sách doc_truoc mới: tệp trích trước, rồi các tệp thật."""
    kt = cac_muc_kt(viec)
    ds = ["0"] + (["3"] if any(d.endswith(".java") for d in docs) else []) + [x for x in kt if x != "0"]
    if any(x.startswith("4.") for x in ds):
        ds.append("4.0")
    ds = sorted(set(ds), key=lambda x: [int(y) for y in x.split(".")])
    s = [f"# Tài liệu đã trích cho gói `{ma}`: {ten}", "", "Máy ghép từ KIEN-TRUC.md, các bản khảo sát và đề xuất; đừng sửa tay. Khi mâu thuẫn: KIEN-TRUC thắng, và lời trong \"viec\" của gói thắng phần trích. Số dòng, số mục trong \"viec\" chỉ tới các đoạn dưới đây, không phải mở tệp gốc.", ""]
    s += lay_muc("KT", ds)
    for d in docs:
        if la_trich(d):
            s += trich(d)
    p = GOC / NR / "doc" / f"{ma}.md"
    p.parent.mkdir(exist_ok=True)
    p.write_text("\n".join(s).rstrip() + "\n", "utf-8", newline="\n")
    return [f"{NR}doc/{ma}.md"] + [d for d in docs if not la_trich(d)]


def ten_goi_ten(viec):
    """DX2 -> đề xuất 2, KS1 -> khảo sát 1: người làm gói không biết chữ viết tắt."""
    return re.sub(r"\bKS(\d)\b", r"khảo sát \1", re.sub(r"\bDX(\d)\b", r"đề xuất \1", viec))
