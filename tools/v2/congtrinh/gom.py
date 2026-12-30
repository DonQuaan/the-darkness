"""Gom công trình 2.0 vào sinh thế giới của Miền Thắp Đêm.
  python -I -X utf8 tools/v2/congtrinh/gom.py [--ra <thư mục>]      mặc định mod/res

Đọc mod/res/dq2/congtrinh/*.json đã có khuôn trong mod/res/data/thapdem/structure, rồi ghi dưới <ra>:
  data/thapdem/worldgen/structure/<mã>.json          jigsaw, mọc ở thẻ quần xã của vùng
  data/thapdem/worldgen/template_pool/<mã>[/<n>].json
  data/thapdem/worldgen/structure_set/mien.json      MỘT bộ cho cả 13 vùng: mỗi chỗ đặt game bốc lần lượt tới khi một công trình hợp vùng thì dừng
  data/thapdem/tags/worldgen/biome/has_structure/<vùng>.json
  data/minecraft/tags/worldgen/biome/allows_surface_slime_spawns.json     các vùng có slime trên mặt đất (khai ở tools/v2/the_gioi/sinh_chieu.py)
Tên công trình KHÔNG ghi vào assets: jar này chỉ chạy ở server, máy người chơi không có tệp ngôn ngữ ấy; mọi chữ trong game lấy từ "ten" của dq2/congtrinh.
Chạy lại ra byte giống hệt. Công trình bỏ đi thì tệp do chính công cụ này sinh cho nó cũng bị xoá; tệp dáng khác để nguyên.
SALT, SPACING, SEPARATION, việc dùng chung một bộ và mã công trình là VĨNH VIỄN sau khi thế giới đã có người chơi: đổi thì đất cũ và đất mới lệch nhau."""
import argparse
import json
import pathlib
import sys

sys.dont_write_bytecode = True
GOC = pathlib.Path(__file__).resolve().parents[3]
sys.path.insert(0, str(GOC / "tools/litematic"))
from build import doc_nbt  # noqa: E402

CONG_TRINH = GOC / "mod/res/dq2/congtrinh"
KHUON = GOC / "mod/res/data/thapdem/structure"

VUNG = ("bai_trieu", "bien_sau", "long_dat", "nether", "nui_bang", "phe_tich", "rung_dam", "sa_mac", "san_chuong", "the_end", "bau_troi", "co_may", "nghia_dia")
# Một bộ chung chứ không phải mỗi vùng một bộ: game chỉ cho một bộ mọc nhiều nhất một công trình ở một chỗ đặt, còn 13 bộ cùng lưới thì mỗi bộ tự
# xét quần xã ở tâm công trình của mình, sát ranh hai vùng là hai ba công trình mọc chồng lên nhau (đo được khoảng 12 % chỗ đặt).
BO = "mien"
SALT, SPACING, SEPARATION = 20261230, 20, 8
XA_TAM = 116  # trần của game khi có san đất là 116
QUAN_XA = GOC / "mod/res/data/thapdem/worldgen/biome"
# Vùng có slime trên mặt đất. Biển sâu cũng khai slime nhưng để ngoài: ở đó chỉ có sàn công trình là đất, slime sẽ dồn hết lên sàn.
SLIME = ("bai_trieu", "bau_troi", "long_dat", "nether", "nghia_dia", "nui_bang", "rung_dam")
HUONG_Y = {"up": 1, "down": -1}


class LoiGom(Exception):
    pass


# ---------------------------------------------------------------- phần thuần
def do_cao_manh(ma, ds_jigsaw):
    """ds_jigsaw[i]: các ô nối của mảnh i, mỗi ô {"y", "huong", "name", "pool"}, toạ độ trong khuôn chưa xoay.
    Trả (đáy từng mảnh so với đáy mảnh 0, bậc sâu nhất của cây nối)."""
    day, bac, cho = {0: 0}, {0: 0}, [0]
    for i in cho:
        for cha in ds_jigsaw[i]:
            dau = f"thapdem:{ma}/"
            if not cha["pool"].startswith(dau):
                continue
            n = int(cha["pool"][len(dau):])
            if n in day or not 0 < n < len(ds_jigsaw):
                raise LoiGom(f"{ma}: ô nối ở mảnh {i} trỏ pool {cha['pool']} không hợp lệ")
            con = next((c for c in ds_jigsaw[n] if c["name"] == f"thapdem:{ma}/n{n}"), None)
            if con is None:
                raise LoiGom(f"{ma}: mảnh {n} thiếu ô nối n{n}")
            day[n] = day[i] + cha["y"] + HUONG_Y.get(cha["huong"].split("_")[0], 0) - con["y"]
            bac[n] = bac[i] + 1
            cho.append(n)
    if len(day) != len(ds_jigsaw):
        raise LoiGom(f"{ma}: {len(ds_jigsaw) - len(day)} mảnh không có ô nối nào trỏ tới, chạy lại lam.py")
    return [day[i] for i in range(len(ds_jigsaw))], max(bac.values())


def san_dat(chim, day_manh):
    """Game đắp và gọt đất theo đáy TỪNG mảnh. Chỉ nhờ nó khi đáy mọi mảnh đúng là mặt đất; công trình ăn sâu (chim) hay chồng mảnh theo chiều
    cao mà san thì thành hố hoặc gò đất quanh mảnh, nên để nguyên địa hình."""
    return "beard_thin" if chim == 0 and all(d == 0 for d in day_manh) else "none"


def cong_trinh(ma, vung, chim, day_manh, bac):
    # Mặc định của game là cho bậc thang, nửa khối, tường, đèn, rương ngậm luôn nước nằm sẵn ở ô đó, rồi nước ấy tràn ra phòng. Công trình ăn
    # xuống dưới mặt đất hay dưới mặt biển phải khô đúng như khuôn vẽ; chỗ nào muốn có nước thì khuôn đã đặt khối nước.
    return {"type": "minecraft:jigsaw", "biomes": f"#thapdem:has_structure/{vung}", "step": "surface_structures", "spawn_overrides": {},
            "terrain_adaptation": san_dat(chim, day_manh), "start_pool": f"thapdem:{ma}", "size": max(1, bac), "start_height": {"absolute": -chim},
            "project_start_to_heightmap": "WORLD_SURFACE_WG", "max_distance_from_center": XA_TAM, "use_expansion_hack": False,
            "liquid_settings": "ignore_waterlogging"}


def pool(khuon):
    return {"fallback": "minecraft:empty", "elements": [{"weight": 1, "element": {"element_type": "minecraft:single_pool_element",
            "location": khuon, "projection": "rigid", "processors": {"processors": []}}}]}


def bo(ds_ma):
    return {"structures": [{"structure": f"thapdem:{ma}", "weight": 1} for ma in sorted(ds_ma)],
            "placement": {"type": "minecraft:random_spread", "spacing": SPACING, "separation": SEPARATION, "salt": SALT}}


def chu_json(o):
    return (json.dumps(o, ensure_ascii=False, indent=1) + "\n").encode("utf-8")


def the_slime():
    """Thẻ của game gốc: ngoài thẻ này thì slime chỉ sinh dưới sâu, dù quần xã có khai tỉ lệ. Chỉ THÊM vùng của mình, giữ nguyên danh sách gốc."""
    for v in SLIME:
        if "slime" not in (QUAN_XA / f"{v}.json").read_text("utf-8"):
            raise LoiGom(f"{v}: quần xã không khai slime nữa, bỏ khỏi SLIME")
    return {"replace": False, "values": [f"thapdem:{v}" for v in SLIME]}


def cua_minh(nhom, ten, o):
    """Tệp này có đúng dáng do gom.py sinh không. Chỉ tệp như vậy mới được xoá."""
    try:
        if nhom == "structure":
            return o["type"] == "minecraft:jigsaw" and o["biomes"].startswith("#thapdem:has_structure/") and o["start_pool"] == f"thapdem:{ten}"
        if nhom == "structure_set":
            return o["placement"]["salt"] == SALT
        if nhom == "template_pool":
            return o["fallback"] == "minecraft:empty" and [e["element"]["location"] for e in o["elements"]] in ([f"thapdem:{ten}"], [f"thapdem:{ten}/0"])
        return ten in VUNG and o["values"] == [f"thapdem:{ten}"]
    except (KeyError, TypeError, AttributeError):
        return False


# ---------------------------------------------------------------- đọc
def khuon_cua(ma):
    """Danh sách (mã khuôn, tệp) theo thứ tự mảnh; rỗng khi chưa dựng."""
    mot = KHUON / f"{ma}.nbt"
    if mot.is_file():
        return [(f"thapdem:{ma}", mot)]
    nhieu = sorted((KHUON / ma).glob("*.nbt"), key=lambda f: int(f.stem))
    if [f.stem for f in nhieu] != [str(i) for i in range(len(nhieu))]:
        raise LoiGom(f"{ma}: khuôn nhiều mảnh phải đánh số liền từ 0, đang có {[f.name for f in nhieu]}")
    return [(f"thapdem:{ma}/{i}", f) for i, f in enumerate(nhieu)]


def jigsaw_trong(tep):
    t = doc_nbt(tep)
    ra = []
    for b in t["blocks"]:
        k = t["palette"][b["state"]]
        if k["id"] == "minecraft:jigsaw":
            ra.append({"y": int(b["pos"][1]), "huong": k["properties"]["orientation"], "name": b["nbt"]["name"], "pool": b["nbt"]["pool"]})
    return ra


def doc_tat():
    """(các công trình đã có khuôn, mã chưa có khuôn)."""
    co, chua = [], []
    for f in sorted(CONG_TRINH.glob("*.json")):
        try:
            o = json.loads(f.read_text("utf-8"))
            ma, vung, ten = o["ma"], o["vung"], o["ten"]
        except (ValueError, KeyError, TypeError) as e:
            raise LoiGom(f"{f.name}: đọc không được ({type(e).__name__}: {e})") from e
        if ma != f.stem or vung not in VUNG or not ten.strip():
            raise LoiGom(f"{f.name}: cần \"ma\" trùng tên tệp, \"vung\" là một trong 13 vùng, \"ten\" không rỗng")
        khuon = khuon_cua(ma)
        if not khuon:
            chua.append(ma)
            continue
        noi = [jigsaw_trong(t) for _, t in khuon]
        day, bac = do_cao_manh(ma, noi)
        co.append({"ma": ma, "vung": vung, "ten": ten.strip(), "chim": int(o.get("chim", 0)), "khuon": [k for k, _ in khuon], "day": day, "bac": bac})
    return co, chua


# ---------------------------------------------------------------- ghi
def ke_hoach(ds):
    """{nhóm: {tên: nội dung}} cho bốn nhóm tệp dữ liệu."""
    ra = {"structure": {}, "template_pool": {}, "structure_set": {}, "has_structure": {}}
    for c in ds:
        ma = c["ma"]
        ra["structure"][ma] = cong_trinh(ma, c["vung"], c["chim"], c["day"], c["bac"])
        ra["template_pool"][ma] = pool(c["khuon"][0])
        for n, k in enumerate(c["khuon"][1:], 1):
            ra["template_pool"][f"{ma}/{n}"] = pool(k)
        ra["has_structure"][c["vung"]] = {"values": [f"thapdem:{c['vung']}"]}
    ra["structure_set"][BO] = bo([c["ma"] for c in ds])
    return ra


def thu_muc(ra, nhom):
    g = ra / "data/thapdem"
    return g / "tags/worldgen/biome/has_structure" if nhom == "has_structure" else g / "worldgen" / nhom


def ghi_neu_khac(tep, noi_dung):
    if tep.is_file() and tep.read_bytes() == noi_dung:
        return 0
    tep.parent.mkdir(parents=True, exist_ok=True)
    tep.write_bytes(noi_dung)
    return 1


def don_thua(goc, nhom, giu):
    xoa = 0
    for f in sorted(goc.rglob("*.json")):
        ten = f.relative_to(goc).with_suffix("").as_posix()
        if ten in giu:
            continue
        try:
            o = json.loads(f.read_text("utf-8"))
        except ValueError:
            continue
        if cua_minh(nhom, ten, o):
            f.unlink()
            xoa += 1
            if f.parent != goc and not any(f.parent.iterdir()):
                f.parent.rmdir()
    return xoa


def gom(ra):
    ds, chua = doc_tat()
    if not ds:
        raise LoiGom("không có công trình nào đã dựng khuôn; không đụng gì tới đầu ra")
    moi = xoa = 0
    kh = ke_hoach(ds)
    for nhom, tep in kh.items():
        goc = thu_muc(ra, nhom)
        for ten, o in sorted(tep.items()):
            moi += ghi_neu_khac(goc / f"{ten}.json", chu_json(o))
        xoa += don_thua(goc, nhom, set(tep))
    moi += ghi_neu_khac(ra / "data/minecraft/tags/worldgen/biome/allows_surface_slime_spawns.json", chu_json(the_slime()))
    if chua:
        print(f"chưa có khuôn, để ngoài: {len(chua)} ({', '.join(chua[:8])}{'...' if len(chua) > 8 else ''})")
    san = sum(o["terrain_adaptation"] == "beard_thin" for o in kh["structure"].values())
    print(f"GOM: {len(ds)} công trình, {len(kh['has_structure'])} vùng, {len(kh['template_pool'])} pool, san đất {san}, giữ địa hình {len(ds) - san};"
          f" ghi {moi} tệp, xoá {xoa} tệp thừa -> {ra.as_posix()}")


def main():
    doi = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    doi.add_argument("--ra", type=pathlib.Path, default=GOC / "mod/res", help="thư mục gốc đầu ra (chứa data/ và assets/)")
    try:
        gom(doi.parse_args().ra.resolve())
    except LoiGom as e:
        print("LỖI:", e)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
