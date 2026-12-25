#!/usr/bin/env python3
"""Chạy thử máy farm trên máy thử Cloudflare (tools/maythu.sh, h1..h7). Gọi từ máy này. Cách dùng: HUONG-DAN.md.
Cùng một file chạy hai nơi: ở máy này là thư viện/CLI; trong container (tham số __trong__) là tay gửi RCON."""
import base64
import collections
import hashlib
import json
import os
import re
import shutil
import socket
import struct
import subprocess
import sys
import tempfile
import time
import uuid
from pathlib import Path

DAY = Path(__file__).resolve().parent
MOI_TRUONG = "/tmp/thu"  # thư mục làm việc trong container
DONG = {"powered", "power", "lit", "enabled", "triggered", "extended", "locked", "crafting", "age"}  # thuộc tính tự đổi khi chạy
NOI = ("north", "south", "east", "west", "up", "down", "shape")

# App scarpet: quét khối/thực thể một lần cho nhanh (execute if block từng ô quá chậm)
THU_SC = """__config() -> {'scope' -> 'global'};
_ghi(ten, v) -> (delete_file(ten, 'text'); write_file(ten, 'text', encode_json(v)); length(v));
quet(x1, y1, z1, x2, y2, z2) -> (
  o = [];
  volume(x1, y1, z1, x2, y2, z2,
    if(!air(_), d = block_data(_); o += [_x, _y, _z, str(_), block_state(_), if(d, parse_nbt(d), null)])
  );
  _ghi('quet', o)
);
thuc_the(x1, y1, z1, x2, y2, z2) -> (
  o = [];
  for(entity_selector(str('@e[type=!player,x=%d,y=%d,z=%d,dx=%d,dy=%d,dz=%d]', x1, y1, z1, x2 - x1, y2 - y1, z2 - z1)),
    t = query(_, 'type'); o += [t, pos(_), if(t == 'item', query(_, 'item'), null)]
  );
  _ghi('tt', o)
);
"""


# ================================================================ phần chạy TRONG container
class _Rcon:
    def __init__(self):
        self.s = socket.create_connection(("127.0.0.1", 25575), timeout=300)
        self._gui(1, 3, "thu")
        self._nhan()

    def _gui(self, i, t, chu):
        p = struct.pack("<ii", i, t) + chu.encode() + b"\0\0"
        self.s.sendall(struct.pack("<i", len(p)) + p)

    def _doc(self, n):
        d = b""
        while len(d) < n:
            c = self.s.recv(n - len(d))
            if not c:
                raise EOFError("mất RCON (server sập?)")
            d += c
        return d

    def _nhan(self):
        d = self._doc(struct.unpack("<i", self._doc(4))[0])
        return struct.unpack("<i", d[:4])[0], d[8:-2]

    def __call__(self, lenh):
        self._gui(5, 2, lenh)
        _, d = self._nhan()
        if len(d) >= 4000:  # trả lời bị cắt gói: gửi thêm một lệnh làm mốc kết thúc
            self._gui(6, 2, "time query gametime")
            while True:
                i, e = self._nhan()
                if i == 6:
                    break
                d += e
        return re.sub("\u00a7.", "", d.decode("utf-8", "replace"))


def _va_lop(b):
    """Đổi lời gọi isRequiredOnClient() thành hằng false trong ComponentKey (Cardinal Components); bỏ lời gọi disconnect() trong VersionHandshake (Clutter's Bestiary)."""
    n = struct.unpack(">H", b[8:10])[0]
    i, k, utf, ref, nat = 10, 1, {}, {}, {}
    while k < n:
        t = b[i]
        i += 1
        if t == 1:
            dai = struct.unpack(">H", b[i:i + 2])[0]
            utf[k] = b[i + 2:i + 2 + dai]
            i += 2 + dai
        elif t in (7, 8, 16, 19, 20):
            i += 2
        elif t == 15:
            i += 3
        elif t == 12:
            nat[k] = struct.unpack(">H", b[i:i + 2])[0]
            i += 4
        elif t in (9, 10, 11):
            ref[k] = struct.unpack(">H", b[i + 2:i + 4])[0]
            i += 4
        elif t in (3, 4, 17, 18):
            i += 4
        elif t in (5, 6):
            i += 8
            k += 1
        k += 1
    dem = 0
    for so, nt in ref.items():
        if utf.get(nat.get(nt)) == b"isRequiredOnClient":
            mau = b"\xb9" + struct.pack(">H", so) + b"\x01\x00"
            dem += b.count(mau)
            b = b.replace(mau, b"\x57\x03\x00\x00\x00")  # pop; iconst_0; nop...
        if utf.get(nat.get(nt)) == b"disconnect":
            mau = b"\xb8" + struct.pack(">H", so)
            dem += b.count(mau)
            b = b.replace(mau, b"\x58\x00\x00")  # pop2; nop; nop
    return b, dem


def _va_jar(data):
    import io
    import zipfile
    z = zipfile.ZipFile(io.BytesIO(data))
    doi, dem = {}, 0
    for n in z.namelist():
        ham = _va_lop if n.endswith("/ComponentKey.class") and "ladysnake" in n or n.endswith("clutterbestiary/network/VersionHandshake.class") else _va_jar if n.startswith("META-INF/jars/") and n.endswith(".jar") else None
        if ham:
            b, d = ham(z.read(n))
            if d:
                doi[n], dem = b, dem + d
    if not doi:
        return data, 0
    ra = io.BytesIO()
    with zipfile.ZipFile(ra, "w") as w:
        for i in z.infolist():
            w.writestr(i, doi.get(i.filename) or z.read(i.filename))
    return ra.getvalue(), dem


def va_mod():
    """Vài mod (Nycto, StrawberryLib...) đá người chơi giả vì "client thiếu mod". CHỈ sửa bản jar trong máy thử."""
    for f in Path("/mods").glob("*.jar"):
        moi, k = _va_jar(f.read_bytes())
        if k:
            f.write_bytes(moi)
            print("vá", f.name, k)


def _lam(rc, v):
    loai, *a = v
    if loai == "r":
        return rc(a[0])
    if loai == "rr":
        return [rc(c) for c in a[0]]
    if loai == "ngu":
        time.sleep(a[0])
        return None
    if loai == "tep":
        return Path(a[0]).read_text(encoding="utf-8")
    if loai == "cho_nap":  # đợi mọi chunk đã nạp
        dim, cac = a
        for _ in range(600):
            cac = [p for p in cac if "passed" not in rc(f"execute in {dim} if loaded {p[0]} {p[1]} {p[2]}")]
            if not cac:
                return True
            time.sleep(.2)
        raise TimeoutError(f"chunk chưa nạp: {cac[:4]}")
    if loai == "sprint":
        t0 = time.time()
        tra = rc(f"tick sprint {a[0]}")
        if "sprinting" not in tra:
            raise RuntimeError(tra)
        while "is sprinting" in rc("tick query"):
            time.sleep(.3)
        log = [d for d in Path("/data/logs/latest.log").read_text(encoding="utf-8", errors="replace").splitlines() if "Sprint completed" in d]
        return {"giay": round(time.time() - t0, 1), "log": log[-1].split(": ", 1)[1] if log else ""}
    if loai == "mspt":
        mau = []
        for _ in range(max(1, round(a[0] / 5))):
            time.sleep(5)  # tick query lấy 100 tick gần nhất = 5 giây
            mau.append(rc("tick query"))
        return mau
    raise ValueError(loai)


def trong_may(ma):
    """Chạy tệp việc đúng MỘT lần dù phía ngoài gọi lại vì rớt mạng."""
    goc = Path(MOI_TRUONG) / "viec"
    tep, ra, khoa = goc / f"{ma}.json", goc / f"{ma}.ra", goc / f"{ma}.khoa"
    try:
        os.close(os.open(khoa, os.O_CREAT | os.O_EXCL))
        try:
            rc = _Rcon()
            kq = {"ok": [_lam(rc, v) for v in json.loads(tep.read_text(encoding="utf-8"))]}
        except Exception as e:  # trả lỗi về phía gọi thay vì chết im
            kq = {"loi": f"{type(e).__name__}: {e}"}
        ra.with_suffix(".tam").write_text(json.dumps(kq), encoding="utf-8")
        ra.with_suffix(".tam").rename(ra)
    except FileExistsError:
        for _ in range(3600):
            if ra.exists():
                break
            time.sleep(.5)
    print("@@KQ@@" + base64.b64encode(ra.read_bytes()).decode())


# ================================================================ phía máy này
def _bash():
    """Git Bash; 'bash' trần trên Windows có thể là WSL (System32)."""
    if os.name != "nt":
        return "bash"
    git = shutil.which("git")
    for p in ([Path(git).parents[1] / "bin" / "bash.exe"] if git else []) + [Path(r"C:\Program Files\Git\bin\bash.exe")]:
        if p.exists():
            return str(p)
    raise RuntimeError("không tìm thấy Git Bash")


class Dem:
    def __init__(self, kho, o, roi, thuc_the, gt):
        self.kho, self.o, self.roi, self.thuc_the, self.gt = kho, o, roi, thuc_the, gt

    def __repr__(self):
        return f"Dem(gt={self.gt}, kho={dict(self.kho)}, roi={dict(self.roi)}, thuc_the={dict(self.thuc_the)})"


class May:
    def __init__(self, ten="h1", im=False):
        self.ten, self.im = ten, im
        self.sh_tep = DAY.parent / "maythu.sh"

    def noi(self, *a):
        if not self.im:
            print(f"[{self.ten}]", *a, flush=True)

    # ---- đường truyền
    def _maythu(self, viec, *a, han=600, dat=None, lan=5):
        """Gọi maythu.sh, thử lại khi mạng chập chờn. dat(ra) -> True nếu trả lời trọn vẹn."""
        ra = ""
        for i in range(lan):
            try:
                p = subprocess.run([_bash(), self.sh_tep.as_posix(), viec, self.ten, *a], capture_output=True, timeout=han + 90, check=False)
                ra = p.stdout.decode("utf-8", "replace")
                if p.returncode == 0 and (dat is None or dat(ra)):
                    return ra
                ra += p.stderr.decode("utf-8", "replace")
            except subprocess.TimeoutExpired:
                ra = "quá hạn"
            if "máy chưa bật" in ra and viec in ("chay", "day"):
                raise RuntimeError(f"{self.ten} chưa bật: gọi san_sang()")
            self.noi(f"{viec} lỗi, thử lại {i + 1}: {ra.strip()[-200:]}")
            time.sleep(2 + 3 * i)
        raise RuntimeError(f"maythu.sh {viec} thất bại: {ra[-500:]}")

    def day(self, tu, den):
        self._maythu("day", Path(tu).resolve().as_posix(), den, dat=lambda r: "da gui" in r)

    def day_chu(self, chu, den):
        with tempfile.TemporaryDirectory() as d:
            f = Path(d) / "tep"
            f.write_bytes(chu.encode("utf-8"))
            self.day(f, den)

    def lay(self, tu, den):
        self._maythu("lay", tu, Path(den).resolve().as_posix())

    def sh(self, lenh, giay=600):
        """Lệnh bash trong container. Lệnh phải chạy lại được (có thể bị gửi lại khi rớt mạng)."""
        if len(lenh) > 6000:
            tep = f"{MOI_TRUONG}/lenh-{hashlib.sha1(lenh.encode()).hexdigest()[:10]}.sh"
            self.day_chu(lenh, tep)
            goi = f"bash {tep}"
        else:  # base64 để Git Bash không xé dấu nháy
            goi = f"echo {base64.b64encode(lenh.encode()).decode()} | base64 -d | bash"
        ra = self._maythu("chay", goi, str(giay), han=giay, dat=lambda r: re.search(r"\[ma \d+\]\s*$", r))
        return re.sub(r"\n\[ma \d+\]\s*$", "", ra)

    def viec(self, ds, giay=600):
        """Chạy danh sách việc trong container trên một kết nối RCON; trả kết quả theo thứ tự."""
        ma = uuid.uuid4().hex[:12]
        tho = json.dumps(ds)
        tep = f"{MOI_TRUONG}/viec/{ma}.json"
        lenh = f"python3 {MOI_TRUONG}/thu.py __trong__ {ma}"
        if len(tho) > 3500:
            self.day_chu(tho, tep)
        else:
            lenh = f"mkdir -p {MOI_TRUONG}/viec; echo {base64.b64encode(tho.encode()).decode()} | base64 -d > {tep}; {lenh}"
        ra = self.sh(lenh, giay)
        m = re.search(r"@@KQ@@(\S+)", ra)
        if not m:
            raise RuntimeError("việc trong container hỏng: " + ra[-800:])
        kq = json.loads(base64.b64decode(m[1]))
        if "loi" in kq:
            raise RuntimeError(kq["loi"])
        return kq["ok"]

    def r(self, *lenh):
        """Gửi lệnh server, trả một chuỗi (một lệnh) hoặc danh sách."""
        ra = self.viec([["rr", list(lenh)]])[0]
        return ra[0] if len(lenh) == 1 else ra

    def log_loi(self, n=20):
        return self.sh(f"sv.sh loi {n}")

    # ---- bật server
    def san_sang(self, the_gioi="trong", ram="5G", moi=False):
        """Bật container và server (the_gioi: trong | phang | that). Đang chạy đúng loại thì giữ nguyên trừ khi moi=True."""
        if '"chay":true' not in self._maythu("xem", dat=lambda r: '"chay"' in r):
            self._maythu("bat", "standard-3", dat=lambda r: '"chay":true' in r)
            self.noi("đã bật container")
        for i in range(10):
            try:
                self.sh(f"mkdir -p {MOI_TRUONG}/viec", 60)
                break
            except RuntimeError:
                if i == 9:
                    raise
                time.sleep(5)
        self.day(DAY.parent / "maythu" / "sv.sh", "/usr/local/bin/sv.sh")
        self.day(__file__, f"{MOI_TRUONG}/thu.py")
        dang = self.sh(f"chmod +x /usr/local/bin/sv.sh; [ \"$(cat {MOI_TRUONG}/the_gioi 2>/dev/null)\" = {the_gioi} ] && timeout 20 rcon-cli --password thu list", 60)
        if moi or "players online" not in dang:
            self.noi(f"bật server thế giới '{the_gioi}' ...")
            ra = self.sh(f"rm -f {MOI_TRUONG}/the_gioi; python3 {MOI_TRUONG}/thu.py __va__ && sv.sh bat {the_gioi} {ram} && echo {the_gioi} > {MOI_TRUONG}/the_gioi", 420)
            if "Done (" not in ra:
                raise RuntimeError("server không lên:\n" + ra)
        self.day_chu(THU_SC, "/data/world/scripts/thu.sc")
        ra = self.r("script load thu", "gamerule max_block_modifications 10000000")
        if "loaded" not in ra[0]:
            raise RuntimeError("không nạp được app scarpet: " + ra[0])
        self.noi("sẵn sàng")
        return self

    # ---- thế giới
    def quet(self, dim, lo, hi):
        """{(x,y,z): (tên đầy đủ, props, nbt block entity)} cho mọi ô khác air trong hộp (toạ độ thế giới)."""
        hop = ",".join(str(v) for v in (*lo, *hi))
        ra = self.viec([["r", f"execute in {_dim(dim)} run script in thu run quet({hop})"], ["tep", "/data/world/scripts/thu.data/quet.txt"]])
        if not ra[0].lstrip().startswith("="):
            raise RuntimeError("quét hỏng (chunk đã forceload chưa?): " + ra[0])
        return {(x, y, z): (t if ":" in t else "minecraft:" + t, {k: str(v) for k, v in (s or {}).items()}, n) for x, y, z, t, s, n in json.loads(ra[1])}

    def chup(self, p, r=3, dim="overworld"):
        """Ảnh chữ các khối quanh điểm p (toạ độ thế giới), kèm đồ trong đồ chứa và trạng thái. Dùng gỡ lỗi."""
        lo, hi = tuple(int(v) - r for v in p), tuple(int(v) + r for v in p)
        return _anh(self.quet(dim, lo, hi), lo, hi)

    def dat(self, b, goc=(0, 100, 0), dim="overworld", don=True, mot_minh=True):
        """Dán Build lên server bằng /place template, góc nhỏ nhất ở `goc`. don=True: dọn sạch chỗ trước.
        mot_minh=True: thôi giữ mọi chunk cũ và bỏ người chơi giả cũ để máy trước không làm nhiễu số đo;
        mot_minh=False khi muốn nhiều máy chạy cùng lúc."""
        ten = re.sub(r"[^a-z0-9_]+", "_", b.name.lower()).strip("_") or "may"
        with tempfile.TemporaryDirectory() as d:
            f = b.structure(Path(d) / "s.nbt")
            ten = f"{ten}_{hashlib.sha1(f.read_bytes()).hexdigest()[:8]}"  # server nhớ template theo tên nên tên phải đổi theo nội dung
            self.day(f, f"/data/world/generated/thu/structure/{ten}.nbt")
        ban = Ban(self, b, tuple(goc), dim)
        lo, hi, D = ban.lo, ban.hi, _dim(dim)
        dau = []
        if mot_minh:
            dau = [["rr", ["kill @a"] + [f"execute in {_dim(d)} run forceload remove all" for d in ("overworld", "nether", "end")]]]
        viec = dau + [["r", f"execute in {D} run forceload add {x} {z} {min(x + 255, hi[0] + 16)} {min(z + 255, hi[2] + 16)}"]
                for x in range(lo[0] - 16, hi[0] + 17, 256) for z in range(lo[2] - 16, hi[2] + 17, 256)]
        viec.append(["cho_nap", D, [[x, lo[1], z] for x in _moc(lo[0] - 2, hi[0] + 2) for z in _moc(lo[2] - 2, hi[2] + 2)]])
        diet = f"execute in {D} run kill @e[type=!player,x={lo[0] - 8},y={lo[1] - 8},z={lo[2] - 8},dx={hi[0] - lo[0] + 16},dy={hi[1] - lo[1] + 16},dz={hi[2] - lo[2] + 16}]"
        if don:
            y1, y2 = max(-64, lo[1] - 2), min(319, hi[1] + 2)
            viec += [["r", f"execute in {D} run fill {x} {y1} {z} {min(x + 31, hi[0] + 2)} {y2} {min(z + 31, hi[2] + 2)} air"]
                     for x in range(lo[0] - 2, hi[0] + 3, 32) for z in range(lo[2] - 2, hi[2] + 3, 32)]
            viec += [["ngu", .2], ["r", diet]]
        dan = ["r", f"execute in {D} run place template thu:{ten} {lo[0]} {lo[1]} {lo[2]}"]
        # Dán HAI lượt: lượt đầu game đặt dây/linh kiện trước khối đỡ có block entity (hopper, dispenser...) nên chúng rụng.
        viec += [dan, ["ngu", .2], ["r", diet], dan, ["ngu", 1]]
        tra = self.viec(viec)[-2]
        if "Loaded" not in tra and "Generated" not in tra:
            raise RuntimeError("place template thất bại: " + tra)
        self.noi(f"đã dán {b.name} tại {lo}..{hi} ({dim})")
        return ban


def _dim(dim):
    return dim if ":" in dim else "minecraft:" + {"nether": "the_nether", "end": "the_end"}.get(dim, dim)


def _moc(a, b):
    """Toạ độ đại diện cho mỗi chunk trong đoạn [a, b]."""
    return sorted({max(a, c * 16) for c in range(a >> 4, (b >> 4) + 1)})


def _anh(o, lo, hi):
    from build import Build
    b = Build("chup")
    ghi = []
    for p, (ten, pr, nbt) in sorted(o.items()):
        b.o[p] = (ten, pr)
        if nbt and nbt.get("Items"):
            ghi.append(f"  {p} {ten[10:]}: " + ", ".join(f"{i['id'].replace('minecraft:', '')}x{i['count']}@{i['Slot']}" for i in nbt["Items"]))
        if nbt and nbt.get("OutputSignal"):
            ghi.append(f"  {p} comparator ra {nbt['OutputSignal']}")
    return b.slice(lo=lo, hi=hi) + ("\n" + "\n".join(ghi) if ghi else "")


class Ban:
    """Một bản máy đã dán. Mọi toạ độ truyền vào đều là toạ độ trong BẢN VẼ."""

    def __init__(self, may, b, goc, dim):
        self.may, self.b, self.dim = may, b, dim
        self.goc_ve, hi_ve = b.bbox()
        self.lo = goc
        self.hi = tuple(g + h - l for g, l, h in zip(goc, self.goc_ve, hi_ve))
        self.bots = []

    def w(self, p):
        """Toạ độ bản vẽ -> thế giới (nguyên hay thực đều được)."""
        return tuple(v - l + g for v, l, g in zip(p, self.goc_ve, self.lo))

    def v(self, p):
        return tuple(v - g + l for v, l, g in zip(p, self.goc_ve, self.lo))

    def _r(self, *lenh):
        D = _dim(self.dim)
        return self.may.r(*[f"execute in {D} run {c}" for c in lenh])

    def quet(self, le=0):
        return self.may.quet(self.dim, tuple(v - le for v in self.lo), tuple(v + le for v in self.hi))

    def chup(self, p, r=3):
        """Ảnh chữ quanh ô p của bản vẽ."""
        return self.may.chup(self.w(p), r, self.dim)

    # ---- so khối
    def so_khoi(self, bo_qua=()):
        """So từng ô giữa bản vẽ và thế giới. Trả danh sách khác biệt (rỗng = khớp 100%)."""
        that, bo, loi = self.quet(), DONG | set(bo_qua), []
        for p, (ten, pr) in sorted(self.b.o.items()):
            t = that.get(self.w(p))
            if not t or t[0] != ten:
                loi.append(f"{p}: cần {ten[10:]}, thấy {t[0].replace('minecraft:', '') if t else 'air'}")
                continue
            khac = {k: (v, t[1].get(k)) for k, v in pr.items() if k not in bo and t[1].get(k) != v
                    and not (k == "open" and ten.endswith("barrel")) and not (k == "level" and ten.endswith("cauldron"))}
            if khac:
                loi.append(f"{p}: {ten.replace('minecraft:', '')} sai " + ", ".join(f"{k} cần {a} thấy {c}" for k, (a, c) in khac.items()))
        for q, (ten, pr, _) in sorted(that.items()):
            p = self.v(q)
            chay = ten in ("minecraft:water", "minecraft:lava") and pr.get("level") != "0"
            if p not in self.b.o and not chay and ten not in ("minecraft:piston_head", "minecraft:moving_piston", "minecraft:bubble_column"):
                loi.append(f"{p}: thừa {ten.replace('minecraft:', '')}")
        return loi

    def chot_state(self):
        """Chép hướng nối thật (dây, hàng rào, ray, bậc thang...) từ thế giới vào bản vẽ để file .litematic khớp 100% khi soi."""
        that, n = self.quet(), 0
        for p, (ten, pr) in list(self.b.o.items()):
            t = that.get(self.w(p))
            if t and t[0] == ten and ten.endswith(("redstone_wire", "fence", "pane", "bars", "wall", "rail", "stairs")):
                moi = {**pr, **{k: v for k, v in t[1].items() if k in NOI}}
                n += moi != pr
                self.b.o[p] = (ten, moi)
        return n

    # ---- đồ
    def nap(self, p, items):
        """Bỏ đồ vào đồ chứa ở ô p: items = [(id, số)] (vào các ô 0,1,2...) hoặc [(ô, id, số)]."""
        x, y, z = self.w(p)
        ds = [it if len(it) == 3 else (i, *it) for i, it in enumerate(items)]
        ra = self._r(*[f"item replace block {x} {y} {z} container.{s} with {t} {n}" for s, t, n in ds])
        ra = [ra] if isinstance(ra, str) else ra
        hong = [r for r in ra if "Replaced" not in r]
        if hong:
            raise RuntimeError(f"nạp đồ vào {p} hỏng: {hong[0]}")

    def tha_do(self, p, ten, so=1):
        """Thả đồ rơi vào ô p (để thử đường nước/hopper hút)."""
        x, y, z = self.w((p[0] + .5, p[1] + .5, p[2] + .5))
        ra = self._r(f"summon item {x} {y} {z} {{Item:{{id:\"{ten}\",count:{so}}}}}")
        if "Summoned" not in ra:
            raise RuntimeError(ra)

    def dem(self, le=4):
        """Đếm đồ trong mọi đồ chứa của máy (kể cả hopper dọc đường), đồ rơi và thực thể trong vùng máy + lề."""
        D = _dim(self.dim)
        a, c = tuple(v - le for v in self.lo), tuple(v + le for v in self.hi)
        ra = self.may.viec([
            ["r", f"execute in {D} run script in thu run quet({','.join(map(str, (*self.lo, *self.hi)))})"],
            ["r", f"execute in {D} run script in thu run thuc_the({','.join(map(str, (*a, *c)))})"],
            ["r", "time query gametime"],
            ["tep", "/data/world/scripts/thu.data/quet.txt"], ["tep", "/data/world/scripts/thu.data/tt.txt"]])
        if not (ra[0].lstrip().startswith("=") and ra[1].lstrip().startswith("=")):
            raise RuntimeError(f"đếm hỏng: {ra[0]} | {ra[1]}")
        kho, o, roi, tt = collections.Counter(), {}, collections.Counter(), collections.Counter()
        for x, y, z, _, _, nbt in json.loads(ra[3]):
            for it in (nbt or {}).get("Items", []):
                ten = it["id"].replace("minecraft:", "")
                kho[ten] += it["count"]
                o.setdefault(self.v((x, y, z)), collections.Counter())[ten] += it["count"]
        for t, _, item in json.loads(ra[4]):
            tt[t] += 1
            if item:
                roi[item[0]] += item[1]
        return Dem(kho, o, roi, tt, int(re.search(r"(\d+)", ra[2])[1]))

    # ---- người chơi giả, công tắc
    def bot(self, ten, tai, nhin=None, che_do="survival", tay=None, lam=(), bat_tu=False, them=()):
        """Thả người chơi giả ở `tai` (toạ độ bản vẽ, số thực được), nhìn vào điểm `nhin`, cầm `tay`, làm `lam`
        (vd ["attack interval 12"], ["attack continuous"], ["use interval 20"]). them = lệnh server phụ, viết {bot} thay tên."""
        x, y, z = self.w(tai if any(isinstance(v, float) for v in tai) else (tai[0] + .5, tai[1], tai[2] + .5))
        D = _dim(self.dim)
        lenh = [f"player {ten} kill", f"execute in {D} run player {ten} spawn at {x} {y} {z} facing 0 0 in {D} in {che_do}"]
        ra = self.may.viec([["rr", lenh], ["ngu", 1.5], ["r", "list"]])
        # tên trùng tài khoản thật thì game lấy cách viết hoa của tài khoản đó ("Afk" -> "afk") nên so không phân biệt hoa thường
        if ten.lower() not in ra[-1].split(":", 1)[-1].lower():
            raise RuntimeError(f"người chơi giả {ten} không vào được: {ra[0]}\n" + self.may.sh(f"grep -a '{ten}' /data/logs/latest.log | tail -5"))
        lenh = [f"effect give {ten} minecraft:saturation infinite 0 true"]
        if bat_tu:
            lenh.append(f"effect give {ten} minecraft:resistance infinite 4 true")
        if tay:
            lenh.append(f"item replace entity {ten} weapon.mainhand with {tay}")
        lenh += [t.replace("{bot}", ten) for t in them]
        if nhin:
            gx, gy, gz = self.w(nhin if any(isinstance(v, float) for v in nhin) else (nhin[0] + .5, nhin[1] + .5, nhin[2] + .5))
            lenh.append(f"player {ten} look at {gx} {gy} {gz}")
        lenh += [f"player {ten} {h}" for h in lam]
        ra = self.may.viec([["rr", lenh]])[0]
        hong = [r for r in ra if r.startswith(("Unknown", "Incorrect", "Expected", "Invalid"))]
        if hong:
            raise RuntimeError(f"lệnh cho bot sai: {hong}")
        self.bots.append(ten)

    def bo_bot(self, *ten):
        ten = ten or tuple(self.bots)
        if ten:
            self.may.r(*[f"player {t} kill" for t in ten])
        self.bots = [t for t in self.bots if t not in ten]

    def khoi(self, p):
        """(tên, props) thật ở ô p."""
        q = self.w(p)
        t = self.may.quet(self.dim, q, q).get(q)
        return (t[0], t[1]) if t else ("minecraft:air", {})

    def gat(self, p):
        """Gạt cần (bấm nút) ở ô p bằng người chơi giả chế độ creative, như người thật. Trả trạng thái powered mới."""
        ten, pr = self.khoi(p)
        if not ten.endswith(("lever", "button")):
            raise RuntimeError(f"{p} không phải cần gạt/nút mà là {ten}")
        D, (x, y, z) = _dim(self.dim), self.w(p)
        mat, f = pr.get("face", "wall"), pr.get("facing", "north")
        vec = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}
        fx, fz = vec[f]
        nham = (x + .5 - (.4 * fx if mat == "wall" else 0), y + {"floor": .15, "ceiling": .85, "wall": .5}[mat], z + .5 - (.4 * fz if mat == "wall" else 0))
        quanh = self.may.quet(self.dim, (x - 3, y - 3, z - 3), (x + 3, y + 2, z + 3))
        huong = [(fx, fz)] + [v for v in vec.values() if v != (fx, fz)]
        for dy in ((0, -1) if mat != "floor" else (0, 1)):
            for d in (1, 2):
                for hx, hz in huong:
                    chan = (x + hx * d, y + dy, z + hz * d)
                    if chan in quanh or (chan[0], chan[1] + 1, chan[2]) in quanh:
                        continue
                    duoi = (chan[0], chan[1] - 1, chan[2])
                    ke = [] if duoi in quanh else [f"setblock {duoi[0]} {duoi[1]} {duoi[2]} barrier"]  # bệ tạm để bot khỏi rơi
                    go = [f"setblock {duoi[0]} {duoi[1]} {duoi[2]} air"] if ke else []
                    truoc = [f"execute in {D} run {c}" for c in ke]
                    truoc += ["player CongTac kill", f"execute in {D} run player CongTac spawn at {chan[0] + .5} {chan[1]} {chan[2] + .5} facing 0 0 in {D} in creative"]
                    ra = self.may.viec([
                        ["rr", truoc], ["ngu", .6],
                        ["rr", [f"player CongTac look at {nham[0]} {nham[1]} {nham[2]}"]], ["ngu", .2],
                        ["r", "player CongTac use once"], ["ngu", .4],
                        ["rr", ["player CongTac kill"] + [f"execute in {D} run {c}" for c in go]]])
                    moi = self.khoi(p)[1].get("powered")
                    if moi != pr.get("powered") or ten.endswith("button"):
                        return moi == "true"
                    self.may.noi(f"gạt từ {chan} không trúng, thử chỗ khác ({ra[4]!r})")
        raise RuntimeError(f"không gạt được {p}: không có chỗ đứng nhìn thấy cần")

    def bat(self, p, bat=True):
        """Đưa cần gạt ở p về trạng thái bat (chỉ gạt khi đang khác)."""
        if (self.khoi(p)[1].get("powered") == "true") != bat:
            self.gat(p)

    # ---- thời gian, hiệu năng
    def sprint(self, n):
        """Chạy nhanh n tick (72.000 = 1 giờ game) rồi trả {'giay', 'log' (mspt của đợt sprint)}."""
        return self.may.viec([["sprint", int(n)]], giay=1800)[0]

    def nang_suat(self, n=72000, khoi_dong=1200):
        """Khởi động, đếm, sprint n tick, đếm lại. Trả dict: moi_gio (đồ trong kho), roi_moi_gio, thuc_the, tick, sprint."""
        if khoi_dong:
            self.sprint(khoi_dong)
        a = self.dem()
        sp = self.sprint(n)
        b = self.dem()
        t = b.gt - a.gt
        hs = lambda m, k: {x: round((m[x] - k[x]) * 72000 / t) for x in sorted(set(m) | set(k)) if m[x] != k[x]}
        return {"moi_gio": hs(b.kho, a.kho), "roi_moi_gio": hs(b.roi, a.roi), "thuc_the": dict(b.thuc_the), "tick": t, "sprint": sp}

    def mspt(self, giay=20):
        """mspt ở tốc độ thật 20 TPS: trung bình của avg, lớn nhất của P95/P99 qua các cửa sổ 5 giây."""
        mau = self.may.viec([["mspt", giay]], giay=int(giay) + 120)[0]
        so = lambda mau_re: [float(re.search(mau_re, m)[1]) for m in mau]
        avg = so(r"per tick: ([\d.]+)ms")
        return {"avg": round(sum(avg) / len(avg), 2), "p50": max(so(r"P50: ([\d.]+)")), "p95": max(so(r"P95: ([\d.]+)")), "p99": max(so(r"P99: ([\d.]+)"))}

    def mspt_tat_bat(self, can_gat, giay=20, cho=10):
        """Đo mspt lúc TẮT rồi gạt BẬT, đợi `cho` giây và đo lại. Để máy ở trạng thái bật."""
        self.bat(can_gat, False)
        time.sleep(cho)
        tat = self.mspt(giay)
        self.bat(can_gat, True)
        time.sleep(cho)
        return {"tat": tat, "bat": self.mspt(giay)}

    def don(self):
        """Bỏ người chơi giả, xoá máy và thôi giữ chunk."""
        self.bo_bot()
        D, lo, hi = _dim(self.dim), self.lo, self.hi
        self.may.r(*[f"execute in {D} run fill {x} {lo[1]} {z} {min(x + 31, hi[0])} {hi[1]} {min(z + 31, hi[2])} air"
                     for x in range(lo[0], hi[0] + 1, 32) for z in range(lo[2], hi[2] + 1, 32)])
        self.may.r(f"execute in {D} run forceload remove all",
                   f"execute in {D} run kill @e[type=item,x={lo[0]},y={lo[1] - 8},z={lo[2]},dx={hi[0] - lo[0]},dy={hi[1] - lo[1] + 8},dz={hi[2] - lo[2]}]")


# ================================================================ dòng lệnh
def nap_ban_ve(duong):
    """.py có hàm may() (hoặc biến b) -> Build; .litematic/.nbt -> đọc ngược."""
    sys.path.insert(0, str(DAY))
    from build import doc
    p = Path(duong)
    if p.suffix != ".py":
        return doc(p)
    import runpy
    g = runpy.run_path(str(p))
    return g["may"]() if "may" in g else g["b"]


def chinh(argv):
    import argparse
    a = argparse.ArgumentParser(prog="thu.py", description="Chạy thử máy farm trên máy thử h1..h7")
    a.add_argument("may", help="h1..h7, hoặc 'tinh' để kiểm bản vẽ không cần server")
    a.add_argument("viec", help="bat | r | sh | dat | chup | log | tat  (với 'tinh': đường dẫn bản vẽ)")
    a.add_argument("doi", nargs="*")
    a.add_argument("--dim", default="overworld")
    a.add_argument("--moi", action="store_true", help="bat: bật lại server từ đầu")
    x = a.parse_args(argv)
    if x.may == "tinh":
        b = nap_ban_ve(x.viec)
        khoi, do, buoc = b.materials()
        print(b.stats())
        print("cảnh báo:", *b.check() or ["không"], sep="\n  ")
        print("khối:", dict(sorted(khoi.items())), "\nđồ trong đồ chứa:", dict(do), "\nbước tay:", *buoc, sep="\n  ")
        if "lop" in x.doi:
            print(b.slice())
        return
    m = May(x.may)
    if x.viec == "bat":
        m.san_sang(x.doi[0] if x.doi else "trong", moi=x.moi)
    elif x.viec == "r":
        for c in x.doi:
            print(m.r(c))
    elif x.viec == "sh":
        print(m.sh(" ".join(x.doi)))
    elif x.viec == "log":
        print(m.log_loi())
    elif x.viec == "chup":
        v = [int(float(s)) for s in x.doi]
        print(m.chup(v[:3], v[3] if len(v) > 3 else 3, x.dim))
    elif x.viec == "dat":
        ban = m.dat(nap_ban_ve(x.doi[0]), tuple(int(s) for s in x.doi[1:4]) or (0, 100, 0), x.dim)
        loi = ban.so_khoi()
        print(f"so khối: {len(ban.b.o)} ô, {len(loi)} khác biệt", *loi[:30], sep="\n  ")
    elif x.viec == "tat":
        m._maythu("tat")
    else:
        a.error("việc không có: " + x.viec)


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    if sys.argv[1:2] == ["__trong__"]:
        trong_may(sys.argv[2])
    elif sys.argv[1:2] == ["__va__"]:
        va_mod()
    else:
        sys.path.insert(0, str(DAY))
        chinh(sys.argv[1:])
