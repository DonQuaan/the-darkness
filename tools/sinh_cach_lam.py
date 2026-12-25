"""Sinh mod/res/assets/duongham/cachlam.json: món nào làm ra ở BÀN RÈN thì cần mẫu gì, đồ gốc gì, thêm gì.
JEI xếp vài chục công thức gắn hoa văn lên trước, công thức thật nằm ở trang cuối nên người chơi tưởng "không có công thức";
mod client đọc tệp này để ghi cách làm ngay dưới tên món (duongham.MeoDo).
Chạy lại sau khi đổi bộ mod: python -X utf8 tools/sinh_cach_lam.py   (--kiem: chỉ so, lệch thì thoát 1)
"""
import io, json, pathlib, re, sys, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
RA = ROOT / "mod" / "res" / "assets" / "duongham" / "cachlam.json"
ct, the = {}, {}


def nap(ten, doc):
    m = re.match(r"data/([^/]+)/recipes?/(.+)\.json$", ten)
    if m:
        try:
            ct[f"{m[1]}:{m[2]}"] = json.loads(doc())
        except ValueError:
            pass
    m = re.match(r"data/([^/]+)/tags/items?/(.+)\.json$", ten)
    if m:
        d = json.loads(doc())
        k = f"{m[1]}:{m[2]}"
        the[k] = ([] if d.get("replace") else the.get(k, [])) + [v if isinstance(v, str) else v["id"] for v in d.get("values", [])]


def quet(z, sau=0):
    for n in z.namelist():
        if n.endswith(".json"):
            nap(n, lambda: z.read(n).decode("utf-8-sig"))
        elif n.endswith(".jar") and sau < 3:
            quet(zipfile.ZipFile(io.BytesIO(z.read(n))), sau + 1)


def mo(x, thay=()):
    """Nguyên liệu (id, #thẻ, danh sách) -> danh sách id món."""
    if isinstance(x, list):
        return [i for y in x for i in mo(y, thay)]
    if isinstance(x, dict):
        x = x.get("item") or "#" + x["tag"]
    if not x.startswith("#"):
        return [x]
    if x in thay:
        return []
    return [i for y in the.get(x[1:], []) for i in mo(y, (*thay, x))]


for j in [*sorted((ROOT / "mod" / "lib").glob("server-*.jar")), *sorted((ROOT / "server-mods").glob("*.jar"))]:  # jar sau đè jar trước, như game
    quet(zipfile.ZipFile(j))
for p in sorted((ROOT / "datapacks").rglob("*.json")):
    nap(p.relative_to(ROOT / "datapacks").as_posix().split("/", 1)[1], lambda: p.read_text(encoding="utf-8-sig"))
ra = {}
for k, d in sorted(ct.items()):
    if d.get("type") != "minecraft:smithing_transform":
        continue
    if isinstance(d["result"], dict) and d["result"].get("components"):
        continue  # món "đội lốt" (katana của Fighting Styles là khoai tây độc đổi hình): mẹo theo id sẽ hiện nhầm lên món gốc
    kq = d["result"]["id"] if isinstance(d["result"], dict) else d["result"]
    # món của Minecraft đứng đầu: mod chỉ hiện tên món đầu danh sách (elytra thường, không phải elytra bướm)
    mau, goc, them = (sorted(set(mo(d.get(x, []))) - {kq}, key=lambda i: (not i.startswith("minecraft:"), i)) for x in ("template", "base", "addition"))
    if goc:  # chỉ còn chính nó làm đồ gốc thì là nâng cấp tại chỗ, không phải cách làm
        ra.setdefault(kq, []).append([mau, goc, them])
chu = json.dumps(ra, ensure_ascii=False, separators=(",", ":"), sort_keys=True)
if "--kiem" in sys.argv:
    sys.exit(0 if RA.is_file() and RA.read_text(encoding="utf-8") == chu else "cachlam.json lech voi bo mod: chay lai tools/sinh_cach_lam.py")
RA.write_text(chu, encoding="utf-8")
print(f"{len(ra)} mon lam o ban ren, {len(chu)} byte")
