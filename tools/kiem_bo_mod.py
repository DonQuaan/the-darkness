"""Chặn phát hành khi bộ mod trong image không khớp: datapack trỏ tới công trình không ai có thì registry thiếu mục, server không lên.
  python -I tools/kiem_bo_mod.py     (phat_hanh.sh chuan-bi gọi; mã thoát khác 0 = sai)
Kiểm: server-mods/ đúng danh sách trong mods.lock.json; mọi công trình và bộ công trình mà structure_set của datapacks/ trỏ tới đều có thật.
"""
import io, json, pathlib, re, sys, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
MUC = re.compile(r"(?:^|/)data/([^/]+)/worldgen/(structure|structure_set)/(.+)\.json$")
co = {"structure": set(), "structure_set": set()}


def ghi(ten):
    m = MUC.search(ten)
    if m:
        co[m[2]].add(f"{m[1]}:{m[3]}")


def doc_zip(z):
    for n in z.namelist():
        ghi(n)
        if n.endswith(".jar"):  # jar lồng trong jar
            doc_zip(zipfile.ZipFile(io.BytesIO(z.read(n))))


loi = []
khoa = json.loads((ROOT / "mods.lock.json").read_text(encoding="utf-8"))
can = {f["filename"] for _, f in khoa["server"]} | {f"dq-{slug}.jar" for slug, *_ in khoa["datapack"]}
dang = {p.name for p in (ROOT / "server-mods").glob("*.jar")}
if can != dang:
    loi.append(f"server-mods/ khac mods.lock.json: thieu {sorted(can - dang)}, thua {sorted(dang - can)}")

game = sorted((ROOT / "bridge" / "lib").glob("server-*.jar"))
if not game:
    loi.append("thieu bridge/lib/server-*.jar (cong trinh cua Minecraft)")
for p in [*game, *(ROOT / "server-mods").glob("*.jar"), *(ROOT / "server-datapacks").glob("*.zip"),
          *(ROOT / "bridge" / "dist").glob("*.jar"), *ROOT.glob("mod/*/dist/*.jar")]:
    with zipfile.ZipFile(p) as z:
        doc_zip(z)
for p in (ROOT / "datapacks").rglob("*.json"):
    ghi(p.relative_to(ROOT).as_posix())

so = 0
for p in (ROOT / "datapacks").glob("*/data/*/worldgen/structure_set/**/*.json"):
    bo = json.loads(p.read_text(encoding="utf-8-sig"))
    tep = p.relative_to(ROOT).as_posix()
    for s in bo["structures"]:
        so += 1
        if s["structure"] not in co["structure"]:
            loi.append(f"{tep}: khong mod nao co cong trinh {s['structure']}")
    tranh = bo["placement"].get("exclusion_zone", {}).get("other_set")
    if tranh and tranh not in co["structure_set"]:
        loi.append(f"{tep}: khong co bo cong trinh {tranh}")

for dong in loi:
    print("HONG", dong)
print(f"kiem bo mod: {len(dang)} jar, {so} cong trinh trong datapacks, {len(loi)} loi")
sys.exit(bool(loi))
