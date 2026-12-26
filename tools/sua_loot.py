"""Sinh datapacks/sualoot: đổi bảng rơi đồ kiểu cũ của mod sang kiểu 26.4.1.

26.4.1 chỉ đọc `modifier` / `condition` / `type`; mod còn ghi `functions` / `conditions` / `function` thì game LẶNG LẼ
bỏ qua: phiến đứng rơi gấp đôi (nhân đồ), phiến đôi mất một, thưởng chỉ ra 1 món, đồ hiếm rơi 100%.
Bảng trong các datapack khác của mình (bonusloot chép bảng gốc của mod) thì sửa tại chỗ.
Chạy lại mỗi khi đổi bộ mod, và sau tools/loot.py:  python -I -X utf8 tools/sua_loot.py   (thêm --kiem để chỉ kiểm, không ghi)
      (DQ_MODS=thư mục mod, mặc định server-mods; DQ_DATAPACKS=thư mục datapack, mặc định datapacks: quét <đó>/*/data,
       sửa tại chỗ trong đó, lấy pack format ở <đó>/chinhmod/pack.mcmeta và ghi <đó>/sualoot)
"""
import glob, io, json, os, shutil, sys, zipfile

GOC = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODS = os.path.join(GOC, os.environ.get("DQ_MODS", "server-mods"))
DP = os.path.join(GOC, os.environ.get("DQ_DATAPACKS", "datapacks"))
RA = os.path.join(DP, "sualoot")
CU = {"functions", "conditions", "function"}
# Tham số riêng của mod không khai báo trong loại bảng nào -> bảng kiểu mới bị từ chối và server KHÔNG LÊN; sửa bằng mixin ở mod/canbang.
BO_QUA = {"data/farmingforblockheads/loot_table/gameplay/shipping_bin.json"}
VO_HAI = "minecraft:survives_explosion"  # bị bỏ qua cũng không sao: khối nổ thì vẫn rơi


def dieu_kien(o):
    if isinstance(o, list):
        ds = [dieu_kien(x) for x in o]
        return ds[0] if len(ds) == 1 else {"type": "minecraft:all_of", "terms": ds}
    if not isinstance(o, dict):
        return o
    r = {}
    for k, v in o.items():
        if k == "condition" and isinstance(v, str): r["type"] = v
        elif k == "block" and "blocks" not in o: r["blocks"] = v
        elif k == "properties": r["state"] = v
        elif k == "predicate" and "entity" in o: r[k] = {(a if ":" in a else "minecraft:" + a): b for a, b in v.items()}
        elif k in ("terms", "term"): r[k] = [dieu_kien(x) for x in v] if isinstance(v, list) else dieu_kien(v)
        else: r[k] = v
    return r


def doi(o):
    """Trả bản mới của một nút (bảng, pool, entry, modifier)."""
    if isinstance(o, list): return [doi(x) for x in o]
    if not isinstance(o, dict): return o
    r = {}
    for k, v in o.items():
        if k == "functions":
            if v and "modifier" not in o: r["modifier"] = doi(v if isinstance(v, list) else [v])
        elif k == "conditions":
            if v and "condition" not in o: r["condition"] = dieu_kien(v)
        elif k == "function" and isinstance(v, str): r["type"] = v if ":" in v else "minecraft:" + v
        elif k == "condition": r[k] = dieu_kien(v)
        elif k in ("pools", "entries", "children", "modifier"): r[k] = doi(v)
        elif isinstance(v, dict) and set(v) == {"min", "max"}: r[k] = {"type": "minecraft:uniform", **v}  # thiếu type là server không lên
        else: r[k] = v
    if r.get("type") == "minecraft:copy_components" and "components" in r: r["include"] = r.pop("components")
    return r


def dang_sua(o):
    """Có khoá cũ nào làm sai kết quả không (đã có khoá mới song song, hoặc chỉ survives_explosion, thì thôi)."""
    if isinstance(o, list): return any(map(dang_sua, o))
    if not isinstance(o, dict): return False
    if o.get("functions") and "modifier" not in o: return True
    c = o.get("conditions")
    if c and "condition" not in o:
        c = c if isinstance(c, list) else [c]
        if any((x.get("condition") or x.get("type")) != VO_HAI for x in c): return True
    return any(dang_sua(v) for k, v in o.items() if k in ("pools", "entries", "children", "modifier"))


def quet(z):
    for n in z.namelist():
        if n.endswith(".jar"): yield from quet(zipfile.ZipFile(io.BytesIO(z.read(n))))
        elif n.startswith("data/") and "/loot_table/" in n and n.endswith(".json"):
            d = json.loads(z.read(n).decode("utf-8-sig"), strict=False)
            goc = {k: v for k, v in d.items() if k != "conditions"}  # cấp bảng: điều kiện nạp của Forge, không phải của loot
            if dang_sua(goc): yield n, doi(goc)


def main():
    de = {os.path.relpath(p, DP).replace("\\", "/").split("/data/", 1)[1] for p in glob.glob(DP + "/*/data/**/*.json", recursive=True)
          if "sualoot" not in os.path.relpath(p, DP)}
    ra, dem, nha = {}, {}, 0
    for p in sorted(glob.glob(DP + "/*/data/*/loot_table/**/*.json", recursive=True)):
        if "sualoot" in os.path.relpath(p, DP): continue
        with open(p, encoding="utf-8") as f: d = json.load(f)
        if dang_sua(d):
            nha += 1
            if "--kiem" not in sys.argv:
                with open(p, "w", encoding="utf-8", newline="\n") as f: f.write(json.dumps(doi(d), ensure_ascii=False, indent=1) + "\n")
    for p in sorted(glob.glob(MODS + "/*.jar")):
        for n, d in quet(zipfile.ZipFile(p)):
            if n[5:] in de or n in BO_QUA: continue
            s = json.dumps(d, ensure_ascii=False, separators=(",", ":"))
            assert not any(f'"{k}":' in s for k in CU), n
            ra[n] = s; dem[os.path.basename(p)] = dem.get(os.path.basename(p), 0) + 1
    with open(os.path.join(DP, "chinhmod", "pack.mcmeta"), encoding="utf-8") as f: fm = json.load(f)["pack"]
    ra["pack.mcmeta"] = json.dumps({"pack": {**fm, "description": "Sua bang roi do kieu cu cua mod (tools/sua_loot.py sinh)"}})
    if "--kiem" in sys.argv:
        co = {os.path.relpath(p, RA).replace("\\", "/"): open(p, encoding="utf-8").read()
              for p in glob.glob(RA + "/**/*.*", recursive=True) if os.path.isfile(p)}
        lech = sorted(set(co.items()) ^ set(ra.items()))
        print(f"sualoot: {len(ra) - 1} bảng, lệch {len(lech)}; bảng kiểu cũ trong datapack khác: {nha}"); sys.exit(bool(lech or nha))
    shutil.rmtree(RA, ignore_errors=True)
    for n, s in ra.items():
        os.makedirs(os.path.dirname(os.path.join(RA, n)), exist_ok=True)
        with open(os.path.join(RA, n), "w", encoding="utf-8", newline="\n") as f: f.write(s)
    for k, c in sorted(dem.items(), key=lambda x: -x[1]): print(f"{c:5} {k}")
    print("tổng", len(ra) - 1, "· sửa tại chỗ trong datapack khác:", nha)


main()
