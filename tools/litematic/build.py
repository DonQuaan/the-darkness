"""Dựng máy farm bằng Python rồi xuất .litematic (Litematica/BuildPrint) và structure .nbt (/place template).
Chỉ dùng thư viện chuẩn để chạy được cả ở máy này lẫn trong container máy thử. Cách dùng: HUONG-DAN.md."""
import collections
import gzip
import math
import string
import struct
import time
import unicodedata
from pathlib import Path

DV = 5141  # DataVersion của 26.4.1: ghi đúng thì game không datafix, tên khối/đồ phải là tên hiện hành
HUONG = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}
NGUOC = {"north": "south", "south": "north", "west": "east", "east": "west", "up": "down", "down": "up"}
PHAI = {"north": "east", "east": "south", "south": "west", "west": "north"}  # quay 90 độ theo chiều kim đồng hồ


class Loi(Exception):
    pass


# ---------------------------------------------------------------- NBT
class Byte(int): pass
class Short(int): pass
class Int(int): pass
class Long(int): pass
class Float(float): pass
class Double(float): pass
class ByteArray(list): pass
class IntArray(list): pass
class LongArray(list): pass


_SO = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}
_MANG = {7: (ByteArray, "b"), 11: (IntArray, "i"), 12: (LongArray, "q")}
_KIEU = {1: Byte, 2: Short, 3: Int, 4: Long, 5: Float, 6: Double}


def _the(v):
    """Mã tag của một giá trị Python. int thường = Int, float thường = Double, bool = Byte."""
    for lop, t in ((bool, 1), (Byte, 1), (Short, 2), (Long, 4), (int, 3), (Float, 5), (float, 6), (ByteArray, 7),
                   (str, 8), (IntArray, 11), (LongArray, 12), (dict, 10), (list, 9), (tuple, 9)):
        if isinstance(v, lop):
            return t
    raise Loi(f"không ghi được NBT kiểu {type(v).__name__}: {v!r}")


def _chuoi(s):
    # Java dùng "modified UTF-8": ký tự ngoài BMP tách thành cặp surrogate
    s = "".join(c if ord(c) < 0x10000 else chr(0xD800 + ((ord(c) - 0x10000) >> 10)) + chr(0xDC00 + ((ord(c) - 0x10000) & 0x3FF)) for c in s)
    b = s.encode("utf-8", "surrogatepass").replace(b"\0", b"\xc0\x80")
    return struct.pack(">H", len(b)) + b


def _ghi(ra, t, v):
    if t in _SO:
        ra.append(struct.pack(_SO[t], v))
    elif t in _MANG:
        ra.append(struct.pack(">i%d%s" % (len(v), _MANG[t][1]), len(v), *v))
    elif t == 8:
        ra.append(_chuoi(v))
    elif t == 9:
        cac = {_the(x) for x in v}
        if len(cac) > 1:
            raise Loi(f"list NBT phải cùng kiểu: {v!r}")
        e = cac.pop() if cac else 0
        ra.append(struct.pack(">bi", e, len(v)))
        for x in v:
            _ghi(ra, e, x)
    else:
        for k, x in v.items():
            tx = _the(x)
            ra.append(struct.pack(">b", tx) + _chuoi(k))
            _ghi(ra, tx, x)
        ra.append(b"\0")


def luu_nbt(duong, goc):
    ra = [b"\x0a\x00\x00"]
    _ghi(ra, 10, goc)
    Path(duong).parent.mkdir(parents=True, exist_ok=True)
    Path(duong).write_bytes(gzip.compress(b"".join(ra), mtime=0))


def doc_nbt(duong):
    """Đọc file NBT (gzip hay không), giữ kiểu để ghi lại y nguyên."""
    b = Path(duong).read_bytes()
    if b[:2] == b"\x1f\x8b":
        b = gzip.decompress(b)
    i = 0

    def lay(f):
        nonlocal i
        v = struct.unpack_from(f, b, i)
        i += struct.calcsize(f)
        return v

    def chu():
        nonlocal i
        n = lay(">H")[0]
        s = b[i:i + n].replace(b"\xc0\x80", b"\0").decode("utf-8", "surrogatepass")
        i += n
        return s.encode("utf-16", "surrogatepass").decode("utf-16")

    def gt(t):
        if t in _SO:
            return _KIEU[t](lay(_SO[t])[0])
        if t in _MANG:
            lop, f = _MANG[t]
            n = lay(">i")[0]
            return lop(lay(">%d%s" % (n, f)))
        if t == 8:
            return chu()
        if t == 9:
            e, n = lay(">bi")
            return [gt(e) for _ in range(n)]
        d = {}
        while True:
            k = lay(">b")[0]
            if k == 0:
                return d
            ten = chu()
            d[ten] = gt(k)

    t = lay(">b")[0]
    chu()
    return gt(t)


# ---------------------------------------------------------------- khối, vật phẩm
def day_du(ten):
    return ten if ":" in ten else "minecraft:" + ten


def ngan(ten):
    return ten.removeprefix("minecraft:")


def tach(state):
    """'hopper[facing=east]' -> ('minecraft:hopper', {'facing': 'east'})"""
    ten, _, duoi = state.strip().partition("[")
    props = {}
    for kv in duoi.rstrip("]").split(","):
        if kv.strip():
            k, _, v = kv.partition("=")
            props[k.strip()] = v.strip()
    return day_du(ten), props


def ghep(ten, props):
    return ngan(ten) + ("[" + ",".join(f"{k}={v}" for k, v in sorted(props.items())) + "]" if props else "")


def vat(ten, so=1, components=None, slot=None):
    """Một chồng đồ dạng NBT."""
    d = {} if slot is None else {"Slot": Byte(slot)}
    d.update(id=day_du(ten), count=Int(so))
    if components:
        d["components"] = components
    return d


def _ds_do(items):
    """items: (slot, id, số[, components]) hoặc dict đã có Slot."""
    ra = []
    for it in items:
        if isinstance(it, dict):
            ra.append(it)
        else:
            slot, ten, so, *c = it
            ra.append(vat(ten, so, c[0] if c else None, slot))
    return ra


def trade(mua, ban, mua2=None, toi_da=12, xp=1, he_so=0.05):
    """Một giao dịch dân làng; mua/ban = ('emerald', 1[, components])."""
    d = {"buy": vat(*mua), "sell": vat(*ban), "maxUses": Int(toi_da), "uses": Int(0), "xp": Int(xp),
         "priceMultiplier": Float(he_so), "rewardExp": Byte(1)}
    if mua2:
        d["buyB"] = vat(*mua2)
    return d


CO_DO = {"hopper": 5, "chest": 27, "trapped_chest": 27, "barrel": 27, "dropper": 9, "dispenser": 9, "crafter": 9,
         "furnace": 3, "blast_furnace": 3, "smoker": 3, "brewing_stand": 5}
# thứ không đỡ được dây/đuốc/linh kiện đặt lên (đủ dùng cho máy farm, không phải toàn bộ luật của game)
KHONG_DO = ("air", "water", "lava", "redstone_wire", "repeater", "comparator", "lever", "ladder", "chest", "iron_chain", "powder_snow")
DUOI_KHONG_DO = ("torch", "sign", "rail", "carpet", "pressure_plate", "button", "fence", "banner")


def _do_duoc(ten, props, tren=True):
    n = ngan(ten)
    if n in KHONG_DO or n.endswith(DUOI_KHONG_DO):
        return False
    if tren and ((n.endswith("_slab") and props.get("type") == "bottom") or (n.endswith("trapdoor") and props.get("half") == "bottom")):
        return False
    return True


# ---------------------------------------------------------------- xoay
def _xoay_pos(p, k):
    x, y, z = p
    for _ in range(k):
        x, z = -z, x
    return x, y, z


def _xoay_huong(h, k):
    for _ in range(k):
        h = PHAI.get(h, h)
    return h


def _xoay_state(ten, props, k):
    if not k:
        return dict(props)
    ra = {}
    for key, v in props.items():
        if key in PHAI:
            key = _xoay_huong(key, k)
        elif key == "facing":
            v = _xoay_huong(v, k)
        elif key == "axis" and k % 2:
            v = {"x": "z", "z": "x"}.get(v, v)
        elif key == "rotation":
            v = str((int(v) + 4 * k) % 16)
        elif key == "orientation":
            v = "_".join(_xoay_huong(a, k) for a in v.split("_"))
        elif key == "shape" and ten.endswith("rail"):
            a, b = v.split("_")
            if a == "ascending":
                v = "ascending_" + _xoay_huong(b, k)
            else:
                c = [_xoay_huong(a, k), _xoay_huong(b, k)]
                c.sort(key=("north", "south", "east", "west").index)
                v = "east_west" if set(c) == {"east", "west"} else "_".join(c)
        ra[key] = v
    return ra


# ---------------------------------------------------------------- Build
class Build:
    def __init__(self, name, author="", desc="", dv=DV):
        self.name, self.author, self.desc, self.dv = name, author, desc, dv
        self.o = {}      # (x,y,z) -> (tên đầy đủ, props)
        self.be = {}     # (x,y,z) -> NBT block entity (không có x,y,z)
        self.trong = {}  # (x,y,z) -> lý do phải để trống
        self.chu = {}    # (x,y,z) -> mô-đun đặt ô này (để báo va chạm)
        self.ent = []    # {"id", "pos": (x,y,z) thực, "yaw", "nbt"}
        self.buoc = []   # các bước làm tay

    # ---- khối
    def set(self, p, state, be=None, replace=False, giu=False):
        """state viết như /setblock. Ô đã có khối khác -> Loi (replace=True để đè, giu=True để giữ khối cũ)."""
        p = tuple(int(v) for v in p)
        ten, props = tach(state)
        if ten == "minecraft:air":
            return self.reserve(p, p)
        cu = self.o.get(p)
        if cu is not None:
            if cu == (ten, props) and (be is None or self.be.get(p) == be):
                return
            if giu:
                return
            if not replace:
                raise Loi(f"va chạm ở {p}: '{ghep(*cu)}' (của {self.chu.get(p, self.name)}) và '{state}' (của {self.name})")
        if p in self.trong:
            if giu:
                return
            raise Loi(f"ô {p} phải để trống ({self.trong[p]}), không đặt được '{state}'")
        self.o[p] = (ten, props)
        self.be.pop(p, None)
        if be is not None:
            self.be[p] = be

    def fill(self, p1, p2, state, mode=None):
        """mode: None = như set (va chạm thì Loi), 'keep' chỉ ô còn trống, 'replace' đè, 'hollow' chỉ vỏ hộp."""
        lo, hi = [min(a, b) for a, b in zip(p1, p2)], [max(a, b) for a, b in zip(p1, p2)]
        for x in range(lo[0], hi[0] + 1):
            for y in range(lo[1], hi[1] + 1):
                for z in range(lo[2], hi[2] + 1):
                    if mode == "hollow" and all(lo[i] < (x, y, z)[i] < hi[i] for i in range(3)):
                        continue
                    self.set((x, y, z), state, replace=mode == "replace", giu=mode == "keep")

    def get(self, p):
        b = self.o.get(tuple(p))
        return ghep(*b) if b else "air"

    def reserve(self, p1, p2, why="để trống"):
        """Vùng bắt buộc là không khí (đường quái rơi, chỗ đứng AFK...). Set vào sẽ Loi."""
        lo, hi = [min(a, b) for a, b in zip(p1, p2)], [max(a, b) for a, b in zip(p1, p2)]
        for x in range(lo[0], hi[0] + 1):
            for y in range(lo[1], hi[1] + 1):
                for z in range(lo[2], hi[2] + 1):
                    if (x, y, z) in self.o:
                        raise Loi(f"ô {(x, y, z)} phải trống ({why}) nhưng đã có '{self.get((x, y, z))}'")
                    self.trong[(x, y, z)] = why

    def put(self, module, at=(0, 0, 0), rot=0, name=None):
        """Chép mô-đun vào: xoay rot (0/90/180/270, theo chiều kim đồng hồ nhìn từ trên) quanh gốc (0,0,0) rồi dời tới at.
        Trả về hàm đổi toạ độ mô-đun -> toạ độ bản vẽ này."""
        if rot % 90:
            raise Loi("rot phải là bội của 90")
        k, ten_md = rot // 90 % 4, name or module.name

        def doi(p):
            return tuple(a + b for a, b in zip(_xoay_pos(p, k), at))

        for p, (ten, props) in module.o.items():
            q = doi(p)
            pr, be = _xoay_state(ten, props, k), module.be.get(p)
            cu = self.o.get(q)
            if cu is not None and (cu != (ten, pr) or self.be.get(q) != be):
                raise Loi(f"va chạm ở {q}: '{ghep(*cu)}' của {self.chu.get(q, self.name)} và '{ghep(ten, pr)}' của {ten_md}")
            if q in self.trong:
                raise Loi(f"{ten_md} đặt '{ngan(ten)}' vào {q} là ô phải trống ({self.trong[q]})")
            self.o[q] = (ten, pr)
            self.chu.setdefault(q, ten_md)
            if be is not None:
                self.be[q] = be
        for p, why in module.trong.items():
            self.reserve(doi(p), doi(p), f"{ten_md}: {why}")
        for e in module.ent:
            x, y, z = e["pos"]
            for _ in range(k):
                x, z = 1 - z, x
            self.ent.append({**e, "pos": (x + at[0], y + at[1], z + at[2]), "yaw": (e["yaw"] + rot) % 360})
        self.buoc += [b for b in module.buoc if b not in self.buoc]
        return doi

    # ---- đồ chứa
    def _chua(self, p, state, loai, items, them=None, **kw):
        nbt = {"id": "minecraft:" + loai, "Items": _ds_do(items), **(them or {})}
        self.set(p, state, be=nbt, **kw)

    def hopper(self, p, facing="down", items=(), locked=False, **kw):
        self._chua(p, f"hopper[facing={facing},enabled={'false' if locked else 'true'}]", "hopper", items, **kw)

    def filter(self, p, facing, item, keep=None, ms=64, lot="stick", **kw):
        """Hopper lọc: ô 0 chứa `keep` món mẫu, ô 1-4 mỗi ô 1 vật lót đã đổi tên (tên riêng nên không bao giờ chảy theo dây).
        ms = cỡ chồng tối đa của món lọc; keep mặc định đúng ngưỡng tín hiệu comparator 2 -> thêm 1 món là lên 3."""
        keep = keep or int(ms * (5 / 7 - 4 / 64) - 1e-9)  # 64 -> 41, 16 -> 10
        ten = {"minecraft:custom_name": "lót lọc"}
        self.hopper(p, facing, [(0, item, keep)] + [(i, lot, 1, ten) for i in range(1, 5)], **kw)

    def chest(self, p, facing="south", items=(), double_to=None, items2=(), trapped=False, **kw):
        """Rương; double_to = ô bên cạnh để thành rương đôi (tự tính type left/right)."""
        loai = "trapped_chest" if trapped else "chest"
        if double_to is None:
            return self._chua(p, f"{loai}[facing={facing},type=single]", loai, items, **kw)
        d = tuple(b - a for a, b in zip(p, double_to))
        if d == HUONG[PHAI[facing]]:
            t1, t2 = "left", "right"
        elif d == HUONG[NGUOC[PHAI[facing]]]:
            t1, t2 = "right", "left"
        else:
            raise Loi(f"rương đôi mặt {facing} phải ghép theo cạnh bên, không phải {p} -> {double_to}")
        self._chua(p, f"{loai}[facing={facing},type={t1}]", loai, items, **kw)
        self._chua(double_to, f"{loai}[facing={facing},type={t2}]", loai, items2, **kw)

    def barrel(self, p, facing="up", items=(), **kw):
        self._chua(p, f"barrel[facing={facing}]", "barrel", items, **kw)

    def dropper(self, p, facing="down", items=(), **kw):
        self._chua(p, f"dropper[facing={facing}]", "dropper", items, **kw)

    def dispenser(self, p, facing="down", items=(), **kw):
        self._chua(p, f"dispenser[facing={facing}]", "dispenser", items, **kw)

    def crafter(self, p, orientation="down_north", disabled=(), items=(), **kw):
        them = {"disabled_slots": IntArray(disabled), "triggered": Int(0), "crafting_ticks_remaining": Int(0)}
        self._chua(p, f"crafter[orientation={orientation}]", "crafter", items, them, **kw)

    # ---- biển, thực thể, ghi chú
    def sign(self, p, lines, huong=None, rot=0, glow=False, mau="black", loai="oak", **kw):
        """huong: biển gắn tường quay mặt về hướng đó; bỏ trống = biển đứng, rot 0..15 (0 = nhìn về nam)."""
        lines = [unicodedata.normalize("NFC", s) for s in lines]  # dấu tiếng Việt dạng dựng sẵn mới hiện đúng
        if len(lines) > 4 or any(len(s) > 15 for s in lines):
            raise Loi(f"biển tối đa 4 dòng, mỗi dòng 15 ký tự: {lines}")

        def mat(ds):
            return {"messages": ds, "color": mau, "has_glowing_text": Byte(glow)}

        nbt = {"id": "minecraft:sign", "is_waxed": Byte(1), "front_text": mat(lines + [""] * (4 - len(lines))), "back_text": mat([""] * 4)}
        state = f"{loai}_wall_sign[facing={huong}]" if huong else f"{loai}_sign[rotation={rot}]"
        self.set(p, state, be=nbt, **kw)

    def entity(self, ten, pos, nbt=None, rot=0):
        """pos nguyên = đứng giữa ô đó; pos thực = đúng toạ độ."""
        if all(isinstance(v, int) for v in pos):
            pos = (pos[0] + .5, pos[1], pos[2] + .5)
        self.ent.append({"id": day_du(ten), "pos": tuple(float(v) for v in pos), "yaw": float(rot), "nbt": dict(nbt or {})})

    def villager(self, pos, profession, level=2, biome="plains", offers=(), name=None, noai=False, rot=0, xp=None):
        """Dân làng có nghề. level >= 2 và có xp thì không mất nghề dù chưa có job block."""
        nbt = {"VillagerData": {"profession": day_du(profession), "level": Int(level), "type": day_du(biome)},
               "Xp": Int((0, 0, 10, 70, 150, 250)[level] if xp is None else xp), "PersistenceRequired": Byte(1)}
        if offers:
            nbt["Offers"] = {"Recipes": list(offers)}
        if name:
            nbt["CustomName"] = name
        if noai:
            nbt["NoAI"] = Byte(1)
        self.entity("villager", pos, nbt, rot)

    def step(self, text):
        """Bước người chơi phải làm tay (đổ nước, đưa dân làng vào...)."""
        if text not in self.buoc:
            self.buoc.append(text)

    # ---- xem, đếm, kiểm
    def bbox(self):
        ds = list(self.o) + list(self.trong) + [tuple(math.floor(v) for v in e["pos"]) for e in self.ent]
        if not ds:
            raise Loi("bản vẽ rỗng")
        return tuple(min(p[i] for p in ds) for i in range(3)), tuple(max(p[i] for p in ds) for i in range(3))

    def size(self):
        lo, hi = self.bbox()
        return tuple(h - l + 1 for l, h in zip(lo, hi))

    def stats(self):
        c = collections.Counter(ngan(t) for t, _ in self.o.values())
        return {"size": self.size(), "blocks": len(self.o), "hoppers": c["hopper"], "observers": c["observer"],
                "pistons": c["piston"] + c["sticky_piston"], "containers": sum(c[n] for n in CO_DO), "entities": len(self.ent)}

    def materials(self):
        """(khối cần mang theo, đồ phải bỏ vào đồ chứa, bước làm tay)"""
        khoi, do = collections.Counter(), collections.Counter()
        for p, (ten, pr) in self.o.items():
            n = ngan(ten)
            if n in ("water", "lava"):
                if pr.get("level", "0") == "0":
                    khoi[n + "_bucket"] += 1
                continue
            if n in ("piston_head", "moving_piston", "bubble_column", "fire") or pr.get("half") == "upper" or pr.get("part") == "head":
                continue
            if n.endswith("_cauldron"):
                khoi["cauldron"] += 1
                khoi[n[:-9] + "_bucket"] += 1
                continue
            n = {"redstone_wire": "redstone", "redstone_wall_torch": "redstone_torch", "wall_torch": "torch", "soul_wall_torch": "soul_torch"}.get(n, n)
            n = n.replace("_wall_sign", "_sign").replace("_wall_banner", "_banner")
            khoi[n] += 2 if pr.get("type") == "double" else 1
        for nbt in self.be.values():
            for it in nbt.get("Items", []):
                ten = ngan(it["id"])
                if "components" in it and "minecraft:custom_name" in it["components"]:
                    ten += " (đổi tên '%s')" % it["components"]["minecraft:custom_name"]
                do[ten] += int(it["count"])
        for e in self.ent:
            khoi["(thực thể) " + ngan(e["id"])] += 1
        return khoi, do, list(self.buoc)

    def check(self):
        """Kiểm tĩnh, trả danh sách cảnh báo. Không thay được thử trên server."""
        loi, biet = [], _danh_muc()
        lo, hi = self.bbox()

        def o(p):
            return self.o.get(p)

        for p, (ten, pr) in sorted(self.o.items()):
            n = ngan(ten)
            if biet:
                if ten not in biet[0]:
                    loi.append(f"{p}: không có khối '{n}' ở 26.4.1")
                    continue
                la = set(pr) - biet[0][ten]
                if la:
                    loi.append(f"{p}: '{n}' không có thuộc tính {sorted(la)} (có: {sorted(biet[0][ten])})")
            duoi = (p[0], p[1] - 1, p[2])
            mat = pr.get("face")
            tuong = n.endswith(("wall_torch", "wall_sign", "wall_banner")) or n == "ladder" or (mat == "wall")
            san = n in ("redstone_wire", "repeater", "comparator") or n.endswith(("rail", "pressure_plate", "carpet")) or mat == "floor" or (
                n.endswith(("torch", "sign")) and not tuong and not n.endswith("hanging_sign"))
            if san and not (o(duoi) and _do_duoc(*o(duoi))):
                loi.append(f"{p}: '{n}' không có khối đỡ bên dưới ({self.get(duoi)})")
            if tuong and "facing" in pr:
                d = HUONG[pr["facing"]]
                sau = (p[0] - d[0], p[1] - d[1], p[2] - d[2])
                if not (o(sau) and _do_duoc(*o(sau), tren=False)):
                    loi.append(f"{p}: '{n}' không có tường bám phía sau ({self.get(sau)})")
            if n.endswith("chest") and pr.get("type") in ("left", "right"):
                d = HUONG[PHAI[pr["facing"]] if pr["type"] == "left" else NGUOC[PHAI[pr["facing"]]]]
                kia = o((p[0] + d[0], p[1] + d[1], p[2] + d[2]))
                if not kia or kia[0] != ten or kia[1].get("facing") != pr["facing"] or kia[1].get("type") != NGUOC_RUONG[pr["type"]]:
                    loi.append(f"{p}: rương đôi thiếu nửa còn lại")
            if n.endswith("chest"):
                tren = o((p[0], p[1] + 1, p[2]))
                if tren and ngan(tren[0]) not in ("hopper", "chest", "trapped_chest") and _do_duoc(*tren) and not ngan(tren[0]).endswith(("glass", "slab", "stairs", "leaves")):
                    loi.append(f"{p}: rương bị '{ngan(tren[0])}' đè, không mở được")
            if n == "hopper":
                d = HUONG[pr.get("facing", "down")]
                dich = o((p[0] + d[0], p[1] + d[1], p[2] + d[2]))
                if not dich or (ngan(dich[0]) not in CO_DO and ngan(dich[0]) not in ("composter", "chiseled_bookshelf", "decorated_pot") and not ngan(dich[0]).endswith(("shulker_box", "comparator"))):
                    loi.append(f"{p}: hopper chĩa {pr.get('facing', 'down')} vào '{ngan(dich[0]) if dich else 'chỗ trống'}', đồ không đi đâu (bỏ qua nếu cố ý)")
            if n in ("water", "lava") and pr.get("level", "0") == "0":
                for h in ("north", "south", "east", "west", "down"):
                    q = tuple(a + b for a, b in zip(p, HUONG[h]))
                    if q not in self.o and any(not lo[i] <= q[i] <= hi[i] for i in range(3)):
                        loi.append(f"{p}: nguồn {n} hở ra ngoài máy ở phía {h}")
        for p, nbt in self.be.items():
            co = CO_DO.get(ngan(self.o[p][0]), 0)
            for it in nbt.get("Items", []):
                if not 0 <= it["Slot"] < co or not 1 <= it["count"] <= 99:
                    loi.append(f"{p}: ô {it['Slot']} số {it['count']} không hợp lệ cho đồ chứa {co} ô")
                if biet and it["id"] not in biet[1]:
                    loi.append(f"{p}: không có vật phẩm '{it['id']}'")
        for e in self.ent:
            p = tuple(math.floor(v) for v in e["pos"])
            for q in (p, (p[0], p[1] + 1, p[2])):
                b = o(q)
                if b and _do_duoc(*b) and not ngan(b[0]).endswith(("hopper", "slab", "trapdoor", "stairs", "soul_sand")):
                    loi.append(f"{ngan(e['id'])} ở {e['pos']} kẹt trong '{ngan(b[0])}' tại {q}")
        s = self.stats()
        if s["hoppers"] > 200:
            loi.append(f"ngân sách lag: {s['hoppers']} hopper")
        if s["entities"] > 40:
            loi.append(f"ngân sách lag: {s['entities']} thực thể")
        if (s["observers"] or any(t == "minecraft:repeater" for t, _ in self.o.values())) and not any(t == "minecraft:lever" for t, _ in self.o.values()):
            loi.append("máy có mạch/clock nhưng không có cần gạt tổng")
        return loi

    def slice(self, y=None, x=None, z=None, lo=None, hi=None):
        """Mặt cắt dạng chữ. y: nhìn từ trên (cột = x sang đông, hàng = z xuống nam). x hoặc z: nhìn ngang, hàng trên cùng là cao nhất."""
        blo, bhi = self.bbox()
        lo, hi = lo or blo, hi or bhi
        if y is None and x is None and z is None:
            return "\n".join(self.slice(y=v, lo=lo, hi=hi) for v in range(lo[1], hi[1] + 1))
        if y is not None:
            truc, gt, ngang, doc = "y", y, 0, 2
            hang = range(lo[2], hi[2] + 1)
        else:
            truc, gt, ngang, doc = ("x", x, 2, 1) if x is not None else ("z", z, 0, 1)
            hang = range(hi[1], lo[1] - 1, -1)
        chu = string.ascii_uppercase + string.ascii_lowercase + string.digits + "#%&*+=?@$!<>^~:;|/"
        giai, ra = {}, [f"-- {truc}={gt}  (cột {'xyz'[ngang]} {lo[ngang]}..{hi[ngang]}, hàng {'xyz'[doc]} {hang[0]}..{hang[-1]})"]
        for h in hang:
            dong = ""
            for c in range(lo[ngang], hi[ngang] + 1):
                p = [0, 0, 0]
                p["xyz".index(truc)], p[ngang], p[doc] = gt, c, h
                b = self.o.get(tuple(p))
                if not b:
                    dong += "."
                    continue
                key = ghep(*b)
                if key not in giai:
                    giai[key] = chu[len(giai) % len(chu)]
                dong += giai[key]
            ra.append(f"{h:>5} {dong}")
        ra.append("  " + "; ".join(f"{v}={k}" for k, v in giai.items()))
        return "\n".join(ra)

    # ---- xuất
    def _bang(self, p_goc):
        bang, chi = [{"Name": "minecraft:air"}], {}
        for p in sorted(self.o):
            ten, pr = self.o[p]
            key = (ten, tuple(sorted(pr.items())))
            if key not in chi:
                chi[key] = len(bang)
                bang.append({"Name": ten, **({"Properties": dict(pr)} if pr else {})})
        return bang, {p: chi[(t, tuple(sorted(pr.items())))] for p, (t, pr) in self.o.items()}

    def _nbt_ent(self, e, goc):
        pos = [Double(e["pos"][i] - goc[i]) for i in range(3)]
        return pos, {**e["nbt"], "id": e["id"], "Pos": pos, "Rotation": [Float(e["yaw"]), Float(0)]}

    def litematic(self, path):
        lo, _ = self.bbox()
        sx, sy, sz = self.size()
        bang, chi = self._bang(lo)
        bits = max(2, (len(bang) - 1).bit_length())
        dai = [0] * ((sx * sy * sz * bits + 63) // 64)  # luồng bit liên tục, một giá trị được vắt qua 2 long
        for p, v in chi.items():
            x, y, z = (p[i] - lo[i] for i in range(3))
            q = (y * sx * sz + z * sx + x) * bits
            a, o = q >> 6, q & 63
            dai[a] |= (v << o) & 0xFFFFFFFFFFFFFFFF
            if o + bits > 64:
                dai[a + 1] |= v >> (64 - o)
        xyz = lambda t: {k: Int(v) for k, v in zip("xyz", t)}
        te = [{**nbt, **xyz([p[i] - lo[i] for i in range(3)])} for p, nbt in sorted(self.be.items())]
        bay_gio = Long(int(time.time() * 1000))
        luu_nbt(path, {
            "Version": Int(7), "SubVersion": Int(1), "MinecraftDataVersion": Int(self.dv),
            "Metadata": {"Name": self.name, "Author": self.author, "Description": self.desc, "RegionCount": Int(1),
                         "TotalBlocks": Int(len(self.o)), "TotalVolume": Int(sx * sy * sz), "TimeCreated": bay_gio,
                         "TimeModified": bay_gio, "EnclosingSize": xyz((sx, sy, sz))},
            "Regions": {self.name: {
                "Position": xyz((0, 0, 0)), "Size": xyz((sx, sy, sz)), "BlockStatePalette": bang,
                "BlockStates": LongArray(v - (1 << 64) if v >> 63 else v for v in dai),
                "TileEntities": te, "Entities": [self._nbt_ent(e, lo)[1] for e in self.ent],
                "PendingBlockTicks": [], "PendingFluidTicks": []}}})
        return path

    def structure(self, path, khong_khi=True):
        """khong_khi=True: ghi cả ô trống để /place template dọn sạch thể tích của máy."""
        lo, _ = self.bbox()
        s = self.size()
        bang, chi = self._bang(lo)
        khoi = []
        ds = [(x, y, z) for y in range(lo[1], lo[1] + s[1]) for x in range(lo[0], lo[0] + s[0]) for z in range(lo[2], lo[2] + s[2])] if khong_khi else sorted(self.o)
        for p in ds:
            d = {"state": Int(chi.get(p, 0)), "pos": [Int(p[i] - lo[i]) for i in range(3)]}
            if p in self.be:
                d["nbt"] = self.be[p]
            khoi.append(d)
        ent = []
        for e in self.ent:
            pos, nbt = self._nbt_ent(e, lo)
            ent.append({"pos": pos, "blockPos": [Int(math.floor(v)) for v in pos], "nbt": nbt})
        # structure của 26.4 dùng khoá id/properties; .litematic (ở trên) vẫn Name/Properties đúng như Litematica ghi
        bang = [{("id" if k == "Name" else "properties"): v for k, v in m.items()} for m in bang]
        luu_nbt(path, {"DataVersion": Int(self.dv), "size": [Int(v) for v in s], "palette": bang, "blocks": khoi, "entities": ent})
        return path


NGUOC_RUONG = {"left": "right", "right": "left"}
_DM = []


def _danh_muc():
    """(khối -> tập thuộc tính, tập vật phẩm) của server thật, xuất từ máy thử ra khoi.txt.gz."""
    if not _DM:
        f = Path(__file__).with_name("khoi.txt.gz")
        if not f.exists():
            return None
        khoi, do = {}, set()
        for dong in gzip.decompress(f.read_bytes()).decode("utf-8").splitlines():
            loai, _, phan = dong.partition(" ")
            if loai == "B":
                ten, _, pr = phan.partition(" ")
                khoi[day_du(ten)] = set(filter(None, pr.split(",")))
            elif loai == "I":
                do.add(day_du(phan))
        _DM.append((khoi, do))
    return _DM[0]


def doc(path):
    """Đọc .litematic (một hay nhiều vùng) hoặc structure .nbt thành Build (toạ độ bắt đầu từ góc nhỏ nhất)."""
    t = doc_nbt(path)
    b = Build(Path(path).stem, dv=int(t.get("DataVersion", t.get("MinecraftDataVersion", DV))))

    def dat(p, khoi, nbt):
        ten = khoi.get("id") or khoi["Name"]
        if ten == "minecraft:air":
            return
        b.o[p] = (ten, dict(khoi.get("properties", khoi.get("Properties", {}))))
        if nbt:
            b.be[p] = {k: v for k, v in nbt.items() if k not in ("x", "y", "z")}

    def them_ent(nbt, pos):
        b.ent.append({"id": nbt["id"], "pos": tuple(float(v) for v in pos), "yaw": float(nbt.get("Rotation", [0])[0]),
                      "nbt": {k: v for k, v in nbt.items() if k not in ("id", "Pos", "Rotation", "UUID")}})

    if "Regions" in t:
        b.name, b.author, b.desc = (t["Metadata"].get(k, "") for k in ("Name", "Author", "Description"))
        for r in t["Regions"].values():
            s = [int(r["Size"][a]) for a in "xyz"]
            goc_p = [int(r["Position"][a]) for a in "xyz"]
            goc = [goc_p[i] + (s[i] + 1 if s[i] < 0 else 0) for i in range(3)]
            sx, sy, sz = map(abs, s)
            bang, dai = r["BlockStatePalette"], [v & 0xFFFFFFFFFFFFFFFF for v in r["BlockStates"]]
            bits = max(2, (len(bang) - 1).bit_length())
            te = {(int(e["x"]), int(e["y"]), int(e["z"])): e for e in r.get("TileEntities", [])}
            for i in range(sx * sy * sz):
                q = i * bits
                a, o = q >> 6, q & 63
                v = dai[a] >> o
                if o + bits > 64:
                    v |= dai[a + 1] << (64 - o)
                v &= (1 << bits) - 1
                if v:
                    r_p = (i % sx, i // (sx * sz), (i // sx) % sz)
                    dat(tuple(r_p[k] + goc[k] for k in range(3)), bang[v], te.get(r_p))
            for e in r.get("Entities", []):
                them_ent(e, [float(e["Pos"][i]) + goc_p[i] for i in range(3)])
    else:
        for k in t["blocks"]:
            dat(tuple(int(v) for v in k["pos"]), t["palette"][k["state"]], k.get("nbt"))
        for e in t.get("entities", []):
            them_ent(e["nbt"], e["pos"])
    return b
