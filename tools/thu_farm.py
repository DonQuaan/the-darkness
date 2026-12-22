#!/usr/bin/env python3
"""Thử farm: so bộ mod mới với đối chứng (chỉ mod của v0.11.0) bằng số đo.

Cách dùng (chạy bằng `python -I tools/thu_farm.py ...`, từ gốc dự án):
  prep                         tải Carpet (chỉ để thử), dựng gốc đối chứng, ghi file phụ vào .ai-tmp/farm
  up <ctl|new> [sd]            bật server thử (farm-ctl = đối chứng, farm-new = bộ mới), nạp Carpet + app đo
  sd <ctl|new> <6|8|10>        đổi simulation-distance rồi khởi động lại
  run <ctl|new> <farm> [...]   chạy các kịch bản (tên bên dưới hoặc "all"); --ticks N --reps N
  down <ctl|new>               tắt
  report                       gộp kết quả thành bảng (ctl so với new)
Server thử phải qua tools/thu.sh (có khoá 2 chỗ). Đối chứng dùng BẢN SAO thu.sh đặt trong gốc riêng .ai-tmp/farm/base-root,
nên không sửa thu.sh. Carpet chỉ nằm trong thư mục mod thêm của lần thử, không đưa vào server-mods.
"""
import argparse, glob, hashlib, io, json, math, os, pathlib, re, shutil, statistics, subprocess, sys, time, urllib.request, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
TMP = ROOT / ".ai-tmp" / "farm"
BASE = TMP / "base-root"
EXTRA = TMP / "extra-mods"
RES = TMP / "res"
IO = TMP / "io"
GITBASH = "C:/Program Files/Git/bin/bash.exe"
WSL = ["wsl.exe", "-d", "Ubuntu-24.04", "-u", "root", "-e"]
CARPET_API = "https://api.modrinth.com/v2/project/carpet/version?game_versions=%5B%2226.4.1%22%5D&loaders=%5B%22fabric%22%5D"
BASE_SLUGS = ["fabric-api", "collective", "tree-harvester", "quickleafdecay", "clumps", "appleskin", "lithium",
              "ferrite-core", "chunky", "trade-cycling", "infinite-trading", "blossomtpa", "farmers-delight-refabricated",
              "travelersbackpack", "waystones", "repurposed-structures-fabric", "structory", "structory-towers", "nullscape",
              "formations-nether", "mes-moogs-end-structures", "moogs-voyager-structures", "true-ending"]
OW, NE, EN = "minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"

# --------------------------------------------------------------------------------------------
# Phần chạy TRONG WSL: khách RCON thô + vài lệnh docker trên container thử của mình.
RCON_PY = r'''
import json, socket, struct, subprocess, sys, time, re
name, fin, fout = sys.argv[1:4]
C = "thu-" + name
def sh(*a, t=600):
    r = subprocess.run(list(a), capture_output=True, text=True, timeout=t)
    return r.stdout + (r.stderr if r.returncode else "")
def info():
    ip = sh("docker", "inspect", "-f", "{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}", C).strip()
    pw = ""
    for l in sh("docker", "exec", C, "cat", "/data/server.properties").splitlines():
        if l.startswith("rcon.password="): pw = l.split("=", 1)[1]
    return ip, pw
def clean(s): return re.sub(r"\x1b\[[0-9;]*m|§.", "", s)
class R:
    def __init__(s):
        ip, pw = info()
        s.c = socket.create_connection((ip, 25575), timeout=1800); s.i = 10
        i = s.pk(3, pw); rid = s.rd()[0]
        if rid == -1: raise SystemExit("rcon: sai mat khau")
    def rx(s, n):
        b = b""
        while len(b) < n:
            x = s.c.recv(n - len(b))
            if not x: raise EOFError
            b += x
        return b
    def pk(s, t, body):
        s.i += 1; d = struct.pack("<ii", s.i, t) + body.encode() + b"\0\0"
        s.c.sendall(struct.pack("<i", len(d)) + d); return s.i
    def rd(s):
        n = struct.unpack("<i", s.rx(4))[0]; d = s.rx(n)
        return struct.unpack("<ii", d[:8]) + (d[8:-2].decode("utf-8", "replace"),)
    def cmd(s, c):
        s.pk(2, c); j = s.pk(0, ""); out = []
        while True:
            rid, _, body = s.rd()
            if rid == j: break
            out.append(body)
        return clean("".join(out))
def cpu():
    for l in sh("docker", "exec", C, "cat", "/sys/fs/cgroup/cpu.stat").splitlines():
        if l.startswith("usage_usec"): return int(l.split()[1])
    return 0
cmds = json.load(open(fin, encoding="utf-8"))
def connect():
    for _ in range(120):
        try: return R()
        except Exception: time.sleep(2)
    raise SystemExit("khong noi duoc rcon")
r = connect()
def send(c):
    """Gửi một lệnh; nếu server đóng kết nối giữa chừng thì nối lại và đánh dấu (không gửi lại, tránh chạy hai lần)."""
    global r
    try: return r.cmd(c)
    except (EOFError, OSError):
        r = connect(); return "!!rcon-noi-lai"
out = []
for c in cmds:
    if not c.startswith("!"):
        out.append(send(c)); continue
    p = c[1:].split(" ", 2)
    if p[0] == "sprint":
        c0, t0 = cpu(), time.time(); send("tick sprint " + p[1]); q = ""
        while True:
            time.sleep(0.3); q = send("tick query")
            if "sprinting" not in q and "noi-lai" not in q: break
        out.append(json.dumps({"wall": time.time() - t0, "cpu": (cpu() - c0) / 1e6, "q": q}))
    elif p[0] == "cpu": out.append(str(cpu()))
    elif p[0] == "sh": out.append(sh("docker", "exec", C, "sh", "-c", c[4:]))
    elif p[0] == "cat": out.append(sh("docker", "exec", C, "sh", "-c", "cat " + c[5:]))
    elif p[0] == "put":
        sh("docker", "exec", C, "mkdir", "-p", p[2].rsplit("/", 1)[0])
        out.append(sh("docker", "cp", p[1], C + ":" + p[2]) + sh("docker", "exec", C, "chown", "-R", "1000:1000", p[2].rsplit("/", 1)[0]))
    elif p[0] == "sleep": time.sleep(float(p[1])); out.append("")
    else: out.append("lenh ! khong ro")
json.dump(out, open(fout, "w", encoding="utf-8"), ensure_ascii=False)
'''

# --------------------------------------------------------------------------------------------
# App Carpet (scarpet): đếm quái sinh/chết, máu sau khi rơi, đồ rơi, vụ nổ; đẩy quái về lỗ; dọn loại quái định kỳ.
FARM_SC = r"""
__config() -> {'scope' -> 'global'};

global_spawn = {};
global_dead = {};
global_items = {};
global_land = {};
global_seen = {};
global_expl = [0, 0];
global_dim = null;
global_zone = null;
global_push = null;
global_kill = null;
global_killland = false;
global_box = null;

fm_reset() -> (
    global_spawn = {}; global_dead = {}; global_items = {}; global_land = {}; global_seen = {};
    global_expl = [0, 0]; global_dim = null; global_zone = null; global_push = null; global_kill = null; global_killland = false; global_box = null;
    null
);

fm_box(x1, y1, z1, x2, y2, z2) -> (
    global_box = [x1, y1, z1, x2, y2, z2];
    null
);

fm_in(e) -> (
    b = global_box;
    if(!b, return(true));
    p = query(e, 'pos');
    p:0 >= b:0 && p:0 <= b:3 && p:1 >= b:1 && p:1 <= b:4 && p:2 >= b:2 && p:2 <= b:5
);

fm_cfg(dim, zone, push, kill, killland) -> (
    global_dim = dim; global_zone = zone; global_push = push; global_kill = kill; global_killland = killland;
    null
);

__on_start() -> (
    entity_load_handler('*', 'on_load');
    null
);

on_load(e, new) -> (
    if(new && fm_in(e), (
        t = query(e, 'type');
        if(t == 'item', (
            it = query(e, 'item');
            k = it:0;
            global_items:k = (global_items:k || 0) + it:1
        ), t != 'player', (
            global_spawn:t = (global_spawn:t || 0) + 1;
            entity_event(e, 'on_death', 'on_dead')
        ))
    ));
    null
);

on_dead(e, reason) -> (
    k = query(e, 'type') + '|' + reason;
    global_dead:k = (global_dead:k || 0) + 1;
    null
);

fm_scan(e) -> (
    t = query(e, 'type');
    if(t != 'player' && query(e, 'on_ground'), (
        id = query(e, 'uuid');
        if(!global_seen:id, (
            global_seen:id = 1;
            hp = round(query(e, 'health') * 2) / 2;
            k = t + '|' + hp;
            global_land:k = (global_land:k || 0) + 1;
            if(global_killland, modify(e, 'kill'))
        ))
    ));
    null
);

fm_push(e, p) -> (
    if(query(e, 'type') != 'player', (
        pos = query(e, 'pos');
        dx = p:6 - pos:0; dz = p:7 - pos:2;
        d = sqrt(dx * dx + dz * dz);
        if(d > 0.3, modify(e, 'motion', dx / d * p:8, (query(e, 'motion')):1, dz / d * p:8))
    ));
    null
);

fm_work(tk) -> (
    z = global_zone;
    if(z, for(entity_area('living', [z:0, z:1, z:2], [z:3, z:4, z:5]), fm_scan(_)));
    p = global_push;
    if(p && tk % 2 == 0, for(entity_area('living', [p:0, p:1, p:2], [p:3, p:4, p:5]), fm_push(_, p)));
    k = global_kill;
    if(k && tk % 100 == 0, (
        km = k:6;
        for(entity_area('*', [k:0, k:1, k:2], [k:3, k:4, k:5]), if(km:(query(_, 'type')), modify(_, 'kill')))
    ));
    null
);

__on_tick() -> (
    if(global_dim != null, in_dimension(global_dim, fm_work(tick_time())));
    null
);

__on_explosion_outcome(pos, power, source, causer, mode, fire, blocks, entities) -> (
    global_expl:0 = global_expl:0 + 1;
    global_expl:1 = global_expl:1 + length(blocks);
    null
);

fm_census(x, y, z, dx, dy, dz) -> (
    m = {};
    for(entity_area('*', [x, y, z], [dx, dy, dz]), (
        t = query(_, 'type');
        if(t != 'player' && t != 'item', m:t = (m:t || 0) + 1)
    ));
    m
);

fm_blocks(x1, y1, z1, x2, y2, z2) -> (
    m = {};
    volume([x1, y1, z1], [x2, y2, z2], (
        b = block(_x, _y, _z);
        n = str(b);
        m:n = (m:n || 0) + 1;
        a = block_state(b, 'age');
        if(a != null, m:(n + '.age') = (m:(n + '.age') || 0) + number(a))
    ));
    m
);

fm_report(extra) -> (
    write_file('rep', 'json', {'spawn' -> global_spawn, 'dead' -> global_dead, 'items' -> global_items, 'land' -> global_land, 'expl' -> global_expl, 'extra' -> extra});
    null
);
"""

# --------------------------------------------------------------------------------------------
def run(args, timeout=600, inp=None, binary=False, check=False):
    r = subprocess.run(args, capture_output=True, timeout=timeout, input=inp)
    if check and r.returncode:
        raise SystemExit(f"loi {args[:3]}: {r.stderr.decode('utf-8', 'replace')[-400:]}")
    return r if binary else (r.returncode, r.stdout.decode("utf-8", "replace"), r.stderr.decode("utf-8", "replace"))


def wsl(*a, timeout=600, inp=None):
    return run(WSL + list(a), timeout=timeout, inp=inp)


def wp(p):  # đường dẫn Windows -> WSL
    p = pathlib.Path(p).resolve().as_posix()
    return "/mnt/" + p[0].lower() + p[2:]


def sh256(path):
    return hashlib.sha256(pathlib.Path(path).read_bytes()).hexdigest()


# ---------------------------------------------------------------- chuẩn bị
def jar_meta(path):
    """id, provides, depends (mod ngoài), kể cả jar lồng một cấp."""
    out = []
    with zipfile.ZipFile(path) as z:
        def one(zf):
            try:
                m = json.loads(zf.read("fabric.mod.json").decode("utf-8-sig"))
            except KeyError:
                return None
            return m
        top = one(z)
        if top:
            out.append(top)
        for n in z.namelist():
            if n.startswith("META-INF/jars/") and n.endswith(".jar"):
                with zipfile.ZipFile(io.BytesIO(z.read(n))) as zz:
                    m = one(zz)
                    if m:
                        out.append(m)
    return out


def prep():
    for d in (TMP, EXTRA, RES, IO):
        d.mkdir(parents=True, exist_ok=True)
    # Carpet (chỉ để thử)
    if not list(EXTRA.glob("*.jar")):
        req = urllib.request.Request(CARPET_API, headers={"User-Agent": "mc-farm-test/1"})
        vers = json.load(urllib.request.urlopen(req, timeout=60))
        v = next(x for x in vers if x["version_type"] == "release")
        f = next(f for f in v["files"] if f["primary"])
        assert f["url"].startswith("https://cdn.modrinth.com/")
        data = urllib.request.urlopen(f["url"], timeout=120).read()
        assert hashlib.sha512(data).hexdigest() == f["hashes"]["sha512"], "sai sha512 Carpet"
        (EXTRA / f["filename"]).write_bytes(data)
        print("Carpet:", f["filename"])
    (TMP / "rcon_wsl.py").write_text(RCON_PY, encoding="utf-8", newline="\n")
    (TMP / "farm.sc").write_text(FARM_SC.lstrip("\n"), encoding="utf-8", newline="\n")
    # gốc đối chứng: bản sao thu.sh + jar v0.11.0 + quantri của v0.11.0 + datapack v0.11.0
    if BASE.exists():
        shutil.rmtree(BASE)
    for d in ("tools", "server-mods", "bridge/dist", "datapacks", "cauhinh", "seed"):
        (BASE / d).mkdir(parents=True, exist_ok=True)
    shutil.copy2(ROOT / "tools" / "thu.sh", BASE / "tools" / "thu.sh")
    shutil.copy2(ROOT / "entry.sh", BASE / "entry.sh")
    lock = json.loads((ROOT / "mods.lock.json").read_text(encoding="utf-8"))
    byslug = {s: f["filename"] for s, f in lock["server"]}
    allj = {p.name: p for p in (ROOT / "server-mods").glob("*.jar")}
    chosen = {byslug[s] for s in BASE_SLUGS}
    meta = {n: jar_meta(allj[n]) for n in allj}
    provided = lambda names: {k for n in names for m in meta[n] for k in [m["id"]] + [p if isinstance(p, str) else p["id"] for p in m.get("provides", [])]}
    skip = {"minecraft", "java", "fabricloader", "fabric", "fabric-api"}
    while True:
        have = provided(chosen)
        need = {d for n in chosen for m in meta[n] for d in m.get("depends", {}) if d not in have and d not in skip}
        add = set()
        for d in need:  # một jar cho mỗi phụ thuộc thiếu, ưu tiên jar có chính id đó ở cấp ngoài cùng
            cand = [n for n in allj if n not in chosen and d in provided([n])]
            cand.sort(key=lambda n: (meta[n][0]["id"] != d and d not in [x if isinstance(x, str) else x["id"] for x in meta[n][0].get("provides", [])], n))
            if cand:
                add.add(cand[0])
        if not add:
            break
        chosen |= add
    left = {d for n in chosen for m in meta[n] for d in m.get("depends", {})} - provided(chosen) - skip
    for n in sorted(chosen):
        shutil.copy2(allj[n], BASE / "server-mods" / n)
    jar = run(["git", "-C", str(ROOT), "show", "v0.11.0:bridge/dist/quantri-1.2.0.jar"], binary=True, check=True).stdout
    (BASE / "bridge" / "dist" / "quantri-1.2.0.jar").write_bytes(jar)
    tar = run(["git", "-C", str(ROOT), "archive", "v0.11.0", "datapacks"], binary=True, check=True).stdout
    with __import__("tarfile").open(fileobj=io.BytesIO(tar)) as t:
        t.extractall(BASE, filter='data')
    print(f"doi chung: {len(chosen)} jar, quantri-1.2.0; phu thuoc chua thoa (thuong la mod nen/loader): {sorted(left)}")
    (TMP / "base-jars.txt").write_text("\n".join(sorted(chosen)), encoding="utf-8")


# ---------------------------------------------------------------- server
class Srv:
    def __init__(s, tag):
        s.tag, s.name = tag, "farm-" + tag
        s.root = ROOT if tag == "new" else BASE
        s.n = 0

    def rc(self, cmds):
        """Chạy danh sách lệnh qua RCON (một lần gọi WSL). Trả về danh sách chuỗi."""
        if not cmds:
            return []
        self.n += 1
        TMP.mkdir(parents=True, exist_ok=True); IO.mkdir(parents=True, exist_ok=True); RES.mkdir(parents=True, exist_ok=True)
        (TMP / "rcon_wsl.py").write_text(RCON_PY, encoding="utf-8", newline="\n")
        fin, fout = IO / f"{self.tag}-in.json", IO / f"{self.tag}-out.json"
        fin.write_text(json.dumps(cmds, ensure_ascii=False), encoding="utf-8")
        if fout.exists():
            fout.unlink()
        rcode, so, se = wsl("python3", wp(TMP / "rcon_wsl.py"), self.name, wp(fin), wp(fout), timeout=3600)
        if not fout.exists():
            raise RuntimeError(f"rcon loi: {so[-300:]} {se[-500:]}")
        return json.loads(fout.read_text(encoding="utf-8"))

    def c(self, cmd):
        return self.rc([cmd])[0]

    def sprint(self, n):
        r = json.loads(self.rc([f"!sprint {n}"])[0])
        m = re.search(r"Average time per tick: ([\d.]+)ms", r["q"])
        p = re.search(r"P50: ([\d.]+)ms P95: ([\d.]+)ms P99: ([\d.]+)ms", r["q"])
        return {"ticks": n, "wall_ms_tick": r["wall"] * 1000 / n, "cpu_ms_tick": r["cpu"] * 1000 / n,
                "avg_ms": float(m.group(1)) if m else None, "p50": float(p.group(1)) if p else None,
                "p95": float(p.group(2)) if p else None, "p99": float(p.group(3)) if p else None}

    def up(self, sd=None):
        for _ in range(12):
            code, so, se = run([GITBASH, str(self.root / "tools" / "thu.sh"), "up", self.name, "moi", str(EXTRA)], timeout=1500)
            print(so[-1500:], se[-300:])
            if code != 75:
                break
        if code:
            raise SystemExit(f"thu.sh up loi {code}")
        wsl("docker", "update", "--cpus", "4", "thu-" + self.name)  # như máy thật 4 vCPU
        if sd:
            self.set_sd(sd, restart=True)
        else:
            self.install()
        self.snapshot()

    def snapshot(self):
        mods = sorted(p.name for p in (self.root / "server-mods").glob("*.jar"))
        info = {"server": self.name, "mods": len(mods), "quantri": [p.name for p in (self.root / "bridge" / "dist").glob("*.jar")],
                "quantri_sha": [sh256(p)[:12] for p in (self.root / "bridge" / "dist").glob("*.jar")],
                "cauhinh_files": len(list((self.root / "cauhinh").rglob("*"))) if (self.root / "cauhinh").exists() else 0,
                "time": time.strftime("%Y-%m-%d %H:%M:%S")}
        (RES / f"snapshot-{self.tag}.json").write_text(json.dumps(info, indent=1), encoding="utf-8")

    def install(self):
        # đường dẫn dự án có dấu cách/nháy nên chép sang /tmp của WSL trước (lệnh "!put" tách theo dấu cách)
        (TMP / "farm.sc").write_text(FARM_SC.lstrip("\n"), encoding="utf-8", newline="\n")
        wsl("bash", "-c", 'cp "$1" /tmp/farm-app.sc', "_", wp(TMP / "farm.sc"))
        out = self.rc(["!put /tmp/farm-app.sc /data/world/scripts/farm.sc", "script load farm"])
        print("script load:", out[1][:200])
        self.rc(["gamerule spawn_mobs true", "difficulty normal"])

    def set_sd(self, sd, restart=True):
        ent = (self.root / "entry.sh").read_text(encoding="utf-8").replace("\r\n", "\n")
        view = max(8, sd)
        ent = ent.replace("set -u\n", f"set -u\nexport SIMULATION_DISTANCE={sd} VIEW_DISTANCE={view}\n", 1)
        # ghi đè TẠI CHỖ (bind-mount một tệp theo inode) trong thư mục chụp của server thử
        wsl("bash", "-c", f"cat > /opt/thu/{self.name}/entry.sh", inp=ent.encode("utf-8"))
        if restart:
            wsl("docker", "restart", "thu-" + self.name, timeout=600)
            for _ in range(150):
                time.sleep(3)
                code, so, se = wsl("docker", "logs", "--tail", "40", "thu-" + self.name)
                if "Done (" in so + se:
                    break
            self.install()
        print("sd =", sd, self.c("tick query")[:80])

    def dokho(self, bac):
        """Đặt bậc độ khó của mod quantri bằng cách tua ngày (bậc = ngày / 7), rồi đọc lại bằng lệnh /dokho."""
        self.c(f"time add {7 * bac}d" if bac else "dokho datlai")
        self.sprint(100)
        return self.c("dokho")

    def down(self):
        code, so, se = run([GITBASH, str(self.root / "tools" / "thu.sh"), "down", self.name])
        print(so.strip())


# ---------------------------------------------------------------- dựng khối
class B:
    def __init__(s, dim=OW):
        s.c, s.dim = [], dim

    def cmd(s, x):
        s.c.append(x if s.dim == OW else f"execute in {s.dim} run {x}")

    def set(s, x, y, z, blk):
        s.cmd(f"setblock {x} {y} {z} {blk}")

    def fill(s, x1, y1, z1, x2, y2, z2, blk, mode=""):
        x1, x2 = sorted((x1, x2)); y1, y2 = sorted((y1, y2)); z1, z2 = sorted((z1, z2))
        dx, dy, dz = x2 - x1 + 1, y2 - y1 + 1, z2 - z1 + 1
        if dx * dy * dz <= 32768:
            s.cmd(f"fill {x1} {y1} {z1} {x2} {y2} {z2} {blk}" + (" " + mode if mode else ""))
            return
        if dy >= dx and dy >= dz:
            m = y1 + dy // 2 - 1; s.fill(x1, y1, z1, x2, m, z2, blk, mode); s.fill(x1, m + 1, z1, x2, y2, z2, blk, mode)
        elif dx >= dz:
            m = x1 + dx // 2 - 1; s.fill(x1, y1, z1, m, y2, z2, blk, mode); s.fill(m + 1, y1, z1, x2, y2, z2, blk, mode)
        else:
            m = z1 + dz // 2 - 1; s.fill(x1, y1, z1, x2, y2, m, blk, mode); s.fill(x1, y1, m + 1, x2, y2, z2, blk, mode)

    def biome(s, x1, y1, z1, x2, y2, z2, biome):
        for x in range(x1, x2 + 1, 16):
            for z in range(z1, z2 + 1, 16):
                for y in range(y1, y2 + 1, 32):
                    s.cmd(f"fillbiome {x} {y} {z} {min(x + 15, x2)} {min(y + 31, y2)} {min(z + 15, z2)} {biome}")

    def room(s, x1, y1, z1, x2, y2, z2, blk="stone"):
        s.fill(x1, y1, z1, x2, y2, z2, blk)
        s.fill(x1 + 1, y1 + 1, z1 + 1, x2 - 1, y2 - 1, z2 - 1, "air")


class Plan:
    def __init__(s, dim=OW, bbox=None):
        s.b = B(dim)
        s.dim = dim
        s.boxes = [bbox] if bbox else []   # các hộp (x1,y1,z1,x2,y2,z2): forceload, dựng, dọn
        s.players = []                     # (tên, x, y, z)
        s.cfg = "null"                     # lệnh scarpet fm_cfg(...)
        s.after = None                     # hàm(S, plan) -> dict số đo thêm
        s.ticks = 6000
        s.warm = 200
        s.pre = []                         # hàm(S, plan) trước khi thả người
        s.post = []                        # hàm(S, plan) ngay trước khi bắt đầu đo
        s.census = None                    # tuple (x,y,z,dx,dy,dz) hoặc chuỗi biểu thức scarpet
        s.rts = None                       # random_tick_speed riêng cho kịch bản
        s.late_read = False                # đọc số liệu bằng cách nạp lại chunk (kiểm tầm hoạt động)
        s.ready = []                       # điểm (x,y,z) phải nạp xong trước khi đo
        s.notes = ""


def lst(*v):
    return "[" + ",".join(str(round(x, 2)) if isinstance(x, float) else str(x) for x in v) + "]"


def dimname(d):
    return {OW: "overworld", NE: "the_nether", EN: "the_end"}[d]


def platform(b, px, py, pz):
    b.fill(px - 1, py - 1, pz - 1, px + 1, py - 1, pz + 1, "glass")


# ---------------------------------------------------------------- kịch bản
def sc_dark(p):
    """Phòng tối 3 tầng 15x15, lỗ 2x2 giữa, ống rơi 22 block, buồng hạ cánh 4x4. Quái được đẩy về lỗ bằng app (thay dòng nước)."""
    dim, y0, F = p.get("dim", OW), p.get("y0", 200), p.get("floors", 3)
    cx, cz, drop = p.get("cx", 0), p.get("cz", 0), 22
    biome = p.get("biome", "minecraft:plains")
    top, yp = y0 + 4 * F, y0 - drop
    pl = Plan(dim, (cx - 9, yp - 1, cz - 9, cx + 24, y0 + 46, cz + 9))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(cx - 16, yp - 2, cz - 16, cx + 31, y0 + 48, cz + 16, biome)
    b.room(cx - 8, y0, cz - 8, cx + 8, top, cz + 8)
    for k in range(1, F):
        b.fill(cx - 7, y0 + 4 * k, cz - 7, cx + 7, y0 + 4 * k, cz + 7, "stone")
    for k in range(F):
        b.fill(cx, y0 + 4 * k, cz, cx + 1, y0 + 4 * k, cz + 1, "air")
    b.room(cx - 2, yp, cz - 2, cx + 3, y0 - 1, cz + 3)
    b.fill(cx, y0 - 1, cz, cx + 1, y0 - 1, cz + 1, "air")   # mở nắp ống dưới lỗ 2x2
    b.set(cx, yp + 2, cz, "minecraft:light[level=15]")   # chặn quái tự sinh trong buồng hạ cánh
    px, py, pz = cx + 20, y0 + 40, cz
    platform(b, px, py, pz)
    pl.players = [("fp1", px, py, pz)]
    pl.cfg = (f"fm_cfg('{dimname(dim)}',{lst(cx + 1, yp + 2, cz + 1, 2.5, 2.5, 2.5)},"
              f"{lst(cx + 0.5, (y0 + top) / 2, cz + 0.5, 8, (top - y0) / 2, 8, cx + 1, cz + 1, 0.25)},null,true)")
    pl.census = (cx, (y0 + top) / 2, cz, 9, (top - y0) / 2 + 1, 9)
    pl.notes = f"{F} tầng, rơi {drop}, biome {biome}"
    return pl


def dark_variant(**kw):
    return lambda p: sc_dark({**p, **kw})


def sc_iron(p):
    """5 dân làng trong ô kính 3x3, đã 'ngủ' (trí nhớ last_slept đặt bằng lệnh), sân đá 17x17 để golem sinh ra."""
    y0, cx, cz = p.get("y0", 200), p.get("cx", 0), p.get("cz", 0)
    pl = Plan(OW, (cx - 10, y0 - 1, cz - 10, cx + 24, y0 + 46, cz + 10))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(cx - 16, y0 - 2, cz - 16, cx + 31, y0 + 48, cz + 16, "minecraft:plains")
    b.room(cx - 9, y0, cz - 9, cx + 9, y0 + 9, cz + 9)
    for dx in (-8, 8):
        for dz in (-8, 8):
            b.set(cx + dx, y0 + 8, cz + dz, "minecraft:light[level=15]")
    b.room(cx - 1, y0 + 1, cz - 1, cx + 1, y0 + 4, cz + 1, "glass")
    b.set(cx, y0 + 5, cz, "minecraft:light[level=15]")
    platform(b, cx + 20, y0 + 40, cz)
    pl.players = [("fp1", cx + 20, y0 + 40, cz)]
    pl.warm = 10

    def post(S, plan):
        gt = int(re.search(r"(\d+)", S.c("time query gametime")).group(1))
        mem = '{memories:{"minecraft:last_slept":{value:%dL}}}' % gt
        S.rc([f'summon villager {cx} {y0 + 2} {cz} {{VillagerData:{{profession:"minecraft:farmer",level:1,type:"minecraft:plains"}},PersistenceRequired:1b,Brain:{mem}}}'] * 5)

    pl.post = [post]
    pl.cfg = "fm_cfg('overworld',null,null,[%d,%d,%d,9,5,9,{'iron_golem'->1}],false)" % (cx, y0 + 4, cz)
    pl.census = (cx, y0 + 4, cz, 10, 6, 10)
    pl.ticks = p.get("ticks", 12000)
    pl.notes = "5 dân làng + sân 17x17; golem bị dọn mỗi 100 tick"
    return pl


def sc_spawner(p):
    """Spawner: zombie / skeleton / blaze (người đứng 8 block), cave_spider 15 block, spider 17 block (tầm kích hoạt 16)."""
    y0, cx, cz = p.get("y0", 200), p.get("cx", 0), p.get("cz", 0)
    pl = Plan(OW, (cx - 6, y0 - 3, cz - 6, cx + 126, y0 + 12, cz + 60))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(cx - 16, y0 - 4, cz - 16, cx + 130, y0 + 14, cz + 64, "minecraft:plains")
    rooms = [("zombie", cx, cz, 8), ("skeleton", cx + 24, cz, 8), ("blaze", cx + 48, cz, 8),
             ("cave_spider", cx + 72, cz, 15), ("spider", cx + 96, cz, 17)]
    for i, (e, x, z, d) in enumerate(rooms):
        b.room(x - 4, y0, z - 4, x + 4, y0 + 4, z + 4)
        b.set(x, y0 + 1, z, 'minecraft:spawner{SpawnData:{entity:{id:"minecraft:%s"}},RequiredPlayerRange:16}' % e)
        pz = z + d
        b.fill(x - 1, y0, pz - 1, x + 1, y0, pz + 1, "glass")
        pl.players.append((f"fp{i + 1}", x, y0 + 1, pz))
    pl.cfg = "fm_cfg('overworld',null,null,%s,false)" % lst(cx + 60, y0 + 1, cz + 20, 80, 6, 30, "{'zombie'->1,'skeleton'->1,'blaze'->1,'cave_spider'->1,'spider'->1}")
    pl.ticks = p.get("ticks", 6000)
    pl.notes = "5 spawner: 8/8/8 block (zombie, skeleton, blaze), 15 (cave_spider), 17 (spider)"
    return pl


CROPS = [("wheat", "wheat[age=0]", "farmland"), ("carrots", "carrots[age=0]", "farmland"), ("potatoes", "potatoes[age=0]", "farmland"),
         ("beetroots", "beetroots[age=0]", "farmland"), ("pumpkin_stem", "pumpkin_stem[age=0]", "farmland"),
         ("melon_stem", "melon_stem[age=0]", "farmland"), ("fd_cabbages", "farmersdelight:cabbages[age=0]", "farmland"),
         ("fd_onions", "farmersdelight:onions[age=0]", "farmland"), ("fd_tomatoes", "farmersdelight:tomatoes[age=0]", "farmland"),
         ("nether_wart", "nether_wart[age=0]", "soul_sand"), ("sweet_berries", "sweet_berry_bush[age=0]", "dirt"),
         ("sugar_cane", "sugar_cane[age=0]", "sand"), ("cactus", "cactus[age=0]", "sand"), ("bamboo", "bamboo", "dirt")]


def crop_patch(b, x0, z0, y0, name, spec, ground):
    b.fill(x0 - 1, y0 - 1, z0 - 1, x0 + 8, y0 - 1, z0 + 8, "stone")
    b.fill(x0 - 1, y0, z0 - 1, x0 + 8, y0 + 1, z0 + 8, "stone")
    b.fill(x0, y0, z0, x0 + 7, y0 + 1, z0 + 7, "air")
    if ground == "farmland":
        b.fill(x0, y0, z0, x0 + 7, y0, z0 + 7, "minecraft:farmland[moisture=7]")
        b.fill(x0, y0 + 1, z0, x0 + 7, y0 + 1, z0 + 7, spec)
        b.set(x0 + 3, y0, z0 + 3, "water"); b.set(x0 + 3, y0 + 1, z0 + 3, "air")
    elif name == "sugar_cane":
        for r in range(0, 8, 2):
            b.fill(x0, y0, z0 + r, x0 + 7, y0, z0 + r, "sand")
            b.fill(x0, y0, z0 + r + 1, x0 + 7, y0, z0 + r + 1, "water")
            b.fill(x0, y0 + 1, z0 + r, x0 + 7, y0 + 1, z0 + r, spec)
    else:
        b.fill(x0, y0, z0, x0 + 7, y0, z0 + 7, ground)
        for i in range(0, 8, 2):
            for j in range(0, 8, 2):
                b.set(x0 + i, y0 + 1, z0 + j, spec)
    for x in range(x0, x0 + 8, 5):
        for z in range(z0, z0 + 8, 5):
            b.set(x, y0 + 7, z, "minecraft:light[level=15]")


def sc_crops(p):
    """14 loại cây trên ô 8x8, random_tick_speed 20 (cùng cho cả hai server) để tăng độ nhạy; đo tổng 'age' hoặc số khối."""
    y0, cx, cz = p.get("y0", 200), p.get("cx", 0), p.get("cz", 0)
    pl = Plan(OW, (cx - 2, y0 - 2, cz - 2, cx + 11 * len(CROPS) + 2, y0 + 34, cz + 12))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(cx - 16, y0 - 2, cz - 16, cx + 11 * len(CROPS) + 16, y0 + 36, cz + 24, "minecraft:plains")
    for i, (nm, spec, ground) in enumerate(CROPS):
        crop_patch(b, cx + 11 * i, cz, y0, nm, spec, ground)
    mx = cx + 11 * len(CROPS) // 2
    platform(b, mx, y0 + 30, cz + 4)
    pl.players = [("fp1", mx, y0 + 30, cz + 4)]
    pl.rts = 20
    pl.ticks = p.get("ticks", 6000)
    pl.warm = 10
    items = ",".join("'%s'->fm_blocks(%d,%d,%d,%d,%d,%d)" % (nm, cx + 11 * i, y0, cz, cx + 11 * i + 7, y0 + 7, cz + 7) for i, (nm, _, _) in enumerate(CROPS))
    pl.census = "in_dimension('overworld', {%s})" % items
    pl.notes = "random_tick_speed 20, 8x8 mỗi loại"
    return pl


def sc_range(p):
    """Lúa 8x8 đặt ở chunk cách người đứng k = 2..11; hỏi vùng nào còn mọc (tầm simulation-distance). Đọc bằng cách nạp lại chunk."""
    y0 = p.get("y0", 200)
    ks = [2, 4, 5, 6, 7, 8, 9, 10, 11]
    pl = Plan(OW)
    b = pl.b
    for k in ks:
        x0, z0 = 16 * k + 4, 4
        pl.boxes.append((x0 - 2, y0 - 2, z0 - 2, x0 + 9, y0 + 8, z0 + 9))
        b.fill(*pl.boxes[-1], "air")
        b.biome(16 * k, y0 - 2, 0, 16 * k + 15, y0 + 8, 15, "minecraft:plains")
        crop_patch(b, x0, z0, y0, "wheat", "wheat[age=0]", "farmland")
    pl.boxes.append((0, y0 + 20, 0, 15, y0 + 40, 15))
    platform(b, 8, y0 + 30, 8)
    pl.players = [("fp1", 8, y0 + 30, 8)]
    pl.rts = 20
    pl.late_read = True
    pl.ticks = p.get("ticks", 4000)
    pl.warm = 10
    items = ",".join("'k%d'->fm_blocks(%d,%d,%d,%d,%d,%d)" % (k, 16 * k + 4, y0, 4, 16 * k + 11, y0 + 3, 11) for k in ks)
    pl.census = "in_dimension('overworld', {%s})" % items
    pl.notes = "chunk cách người: " + ",".join(map(str, ks))
    return pl


def nbt_items(*stacks):
    return "[" + ",".join('{Slot:%db,id:"minecraft:%s",count:%d}' % (i, n, c) for i, (n, c) in enumerate(stacks)) + "]"


def sc_auto(p):
    """Lò nung (lò thường, lò cao, lò xông) + dây hopper 20 cái; đếm sản phẩm theo số tick."""
    y0, cx, cz = p.get("y0", 200), p.get("cx", 0), p.get("cz", 0)
    pl = Plan(OW, (cx - 2, y0 - 2, cz - 2, cx + 26, y0 + 12, cz + 24))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(cx - 16, y0 - 4, cz - 16, cx + 32, y0 + 14, cz + 32, "minecraft:plains")
    b.fill(cx - 1, y0 - 1, cz - 1, cx + 24, y0 - 1, cz + 20, "stone")
    spec = [("furnace", "raw_iron", cz), ("blast_furnace", "raw_iron", cz + 4), ("smoker", "beef", cz + 8)]
    fur = []
    for nm, raw, z in spec:
        for i in range(8):
            x = cx + 2 * i
            b.set(x, y0, z, f"minecraft:{nm}[facing=south]{{Items:{nbt_items((raw, 64), ('coal', 20))}}}")
            fur.append((nm, x, y0, z))
    z = cz + 14
    b.set(cx + 1, y0 + 1, z, 'minecraft:chest{Items:%s}' % nbt_items(*[("cobblestone", 64)] * 27))
    for i in range(1, 21):
        b.set(cx + i, y0, z, "minecraft:hopper[facing=east]")
    b.set(cx + 21, y0, z, "minecraft:chest")
    platform(b, cx + 10, y0 + 8, cz + 18)
    pl.players = [("fp1", cx + 10, y0 + 8, cz + 18)]
    pl.ticks = p.get("ticks", 3000)
    pl.warm = 10

    def after(S, plan):
        out = {}
        for nm, x, y, zz in fur:
            r = S.c(f"data get block {x} {y} {zz} Items")
            m = re.search(r"\{[^{}]*Slot: 2b[^{}]*\}", r)
            n = int(re.search(r"count: (\d+)", m.group(0)).group(1)) if m else 0
            out[f"{nm}_out"] = out.get(f"{nm}_out", 0) + n
        r = S.c(f"data get block {cx + 21} {y0} {cz + 14} Items")
        out["hopper_moved"] = sum(int(c) for c in re.findall(r"count: (\d+)", r))
        return out

    pl.after = after
    pl.notes = "24 lò (8 mỗi loại), hopper 20 cái"
    return pl


def sc_lavacow(p):
    """Bò/gà/lợn/cừu/thỏ rơi vào dung nham: đo đồ rơi (chín hay sống) và loại sinh vật."""
    y0, cx, cz = p.get("y0", 200), p.get("cx", 0), p.get("cz", 0)
    pl = Plan(OW, (cx - 5, y0 - 2, cz - 5, cx + 20, y0 + 12, cz + 7))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(cx - 16, y0 - 4, cz - 16, cx + 32, y0 + 14, cz + 16, "minecraft:plains")
    b.room(cx - 4, y0 - 1, cz - 4, cx + 4, y0 + 7, cz + 4)
    b.fill(cx - 3, y0, cz - 3, cx + 3, y0, cz + 3, "lava")
    b.set(cx, y0 + 4, cz, "minecraft:light[level=15]")
    platform(b, cx + 14, y0 + 4, cz)
    pl.players = [("fp1", cx + 14, y0 + 4, cz)]
    pl.ticks = p.get("ticks", 800)
    pl.warm = 10

    def post(S, plan):
        S.rc([f"summon minecraft:{t} {cx} {y0 + 3} {cz} {{PersistenceRequired:1b}}" for t in ("cow", "chicken", "pig", "sheep", "rabbit") for _ in range(5)])

    pl.post = [post]
    pl.notes = "25 con vào dung nham"
    return pl


def sc_clock(p):
    """Đồng hồ observer + dropper thả cobblestone vào rương: đếm số lần thả sau N tick."""
    y0, cx, cz = p.get("y0", 200), p.get("cx", 0), p.get("cz", 0)
    pl = Plan(OW, (cx - 3, y0 - 3, cz - 3, cx + 16, y0 + 12, cz + 3))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(cx - 16, y0 - 4, cz - 16, cx + 32, y0 + 14, cz + 16, "minecraft:plains")
    b.set(cx - 1, y0 - 1, cz, "minecraft:chest")
    b.set(cx - 1, y0, cz, 'minecraft:dropper[facing=down]{Items:%s}' % nbt_items(*[("cobblestone", 64)] * 9))
    b.set(cx, y0, cz, "minecraft:observer[facing=east]")
    b.set(cx + 1, y0, cz, "minecraft:observer[facing=west]")
    platform(b, cx + 10, y0 + 6, cz)
    pl.players = [("fp1", cx + 10, y0 + 6, cz)]
    pl.ticks = p.get("ticks", 1000)
    pl.warm = 10

    def after(S, plan):
        r = S.c(f"data get block {cx - 1} {y0 - 1} {cz} Items")
        return {"dropped": sum(int(c) for c in re.findall(r"count: (\d+)", r))}

    pl.after = after
    pl.notes = "observer đôi + dropper -> rương"
    return pl


def sc_pearls(p):
    """Ngọc ender: 300 viên ném xuống sàn End, số endermite sinh ra (xác suất 5 %)."""
    y0 = 100
    pl = Plan(EN, (-6, y0 - 2, -6, 6, y0 + 8, 6))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(-8, y0 - 2, -8, 8, y0 + 8, 8, "minecraft:the_end")
    b.fill(-5, y0 - 1, -5, 5, y0 - 1, 5, "stone")
    b.room(-5, y0 - 1, -5, 5, y0 + 5, 5)
    b.set(0, y0 + 4, 0, "minecraft:light[level=15]")
    pl.players = [("fp1", 0, y0, 0)]
    pl.ticks = p.get("ticks", 200)
    pl.warm = 10

    def post(S, plan):
        u = S.c("data get entity fp1 UUID")
        m = re.search(r"\[I; (-?\d+), (-?\d+), (-?\d+), (-?\d+)\]", u)
        own = "[I;%s]" % ",".join(m.groups()) if m else "[I;0,0,0,0]"
        S.rc([f"execute in {EN} run summon minecraft:ender_pearl {(i % 5) - 2}.5 {y0 + 3} {(i // 5 % 5) - 2}.5 {{Owner:{own},Motion:[0.0d,-0.8d,0.0d]}}" for i in range(300)])

    pl.post = [post]
    pl.notes = "300 ngọc, kỳ vọng ~15 endermite"
    return pl


def sc_load(n, farm):
    def f(p):
        sites = [(0, 0), (600, 0), (0, 600), (-600, 0), (0, -600)][:n]
        pl = None
        for i, (x, z) in enumerate(sites):
            if farm:
                q = sc_dark({**p, "cx": x, "cz": z})
                q.players = [(f"fp{i + 1}",) + q.players[0][1:]]
            else:
                q = Plan(OW, (x - 3, 230, z - 3, x + 3, 245, z + 3))
                q.b.fill(*q.boxes[0], "air"); platform(q.b, x, 240, z)
                q.players = [(f"fp{i + 1}", x, 240, z)]
            if pl is None:
                pl = q
            else:
                pl.b.c += q.b.c; pl.boxes += q.boxes; pl.players += q.players
            pl.ready += [(x + 100, 100, z + 100), (x - 100, 100, z - 100)]
        pl.cfg, pl.census, pl.ticks, pl.warm = "null", None, p.get("ticks", 3000), 600
        pl.notes = f"{n} người cách nhau 600 block, {'mỗi người 1 phòng tối' if farm else 'đứng yên, không farm'}"
        return pl
    return f


def sc_raid(p):
    """Làng nhỏ (1 nhà có giường + máy ủ phân + 1 dân làng), người giả kích raid; raider bị dọn mỗi 100 tick để các đợt tiếp tục."""
    y0, cx, cz = p.get("y0", 200), p.get("cx", 0), p.get("cz", 0)
    pl = Plan(OW, (cx - 42, y0 - 1, cz - 42, cx + 42, y0 + 12, cz + 42))
    b = pl.b
    b.fill(*pl.boxes[0], "air")
    b.biome(cx - 48, y0 - 2, cz - 48, cx + 47, y0 + 14, cz + 47, "minecraft:plains")
    b.fill(cx - 40, y0 - 1, cz - 40, cx + 40, y0, cz + 40, "stone")
    for x in range(cx - 40, cx + 41, 6):
        for z in range(cz - 40, cz + 41, 6):
            b.set(x, y0 + 5, z, "minecraft:light[level=15]")
    b.room(cx - 3, y0, cz - 3, cx + 3, y0 + 4, cz + 3, "oak_planks")
    b.set(cx - 2, y0 + 1, cz - 2, "minecraft:red_bed[part=foot,facing=south]")
    b.set(cx - 2, y0 + 1, cz - 1, "minecraft:red_bed[part=head,facing=south]")
    b.set(cx + 2, y0 + 1, cz - 2, "minecraft:composter")
    b.set(cx, y0 + 3, cz + 2, "minecraft:light[level=15]")
    pl.players = [("fp1", cx + 10, y0 + 1, cz + 10)]
    pl.cfg = "fm_cfg('overworld',null,null,%s,false)" % lst(cx, y0 + 4, cz, 44, 8, 44, "{'pillager'->1,'vindicator'->1,'evoker'->1,'ravager'->1,'witch'->1,'vex'->1,'illusioner'->1}")
    pl.ticks = p.get("ticks", 6000)
    pl.warm = 10

    def post(S, plan):
        S.c(f'summon villager {cx}.5 {y0 + 1} {cz}.5 {{VillagerData:{{profession:"minecraft:none",level:1,type:"minecraft:plains"}},PersistenceRequired:1b}}')
        S.sprint(1500)  # để dân làng nhận giường + chỗ làm (lúc đó khu mới thành "làng")
        # lệnh /raid chỉ có khi chạy trong IDE; dùng đúng cách chơi thật: Bad Omen khi đứng trong làng -> Raid Omen 30 giây -> raid
        plan.notes += " | omen: " + S.c("effect give fp1 minecraft:bad_omen 1000 0")[:60]

    def after(S, plan):
        eff = S.c("data get entity fp1 active_effects")
        return {"hero_of_the_village": 1 if "hero_of_the_village" in eff else 0}

    pl.post, pl.after = [post], after
    pl.notes = "raid omen 1"
    return pl


SCEN = {
    "dark": sc_dark, "iron": sc_iron, "spawner": sc_spawner, "crops": sc_crops, "auto": sc_auto, "lavacow": sc_lavacow,
    "clock": sc_clock, "pearls": sc_pearls, "range": sc_range, "raid": sc_raid,
    "gold": dark_variant(dim=NE, y0=200, biome="minecraft:nether_wastes"),
    "gold_abyss": dark_variant(dim=NE, y0=200, biome="biomesoplenty:withered_abyss"),
    "gold_undergrowth": dark_variant(dim=NE, y0=200, biome="biomesoplenty:undergrowth"),
    "gold_heap": dark_variant(dim=NE, y0=200, biome="biomesoplenty:visceral_heap"),
    "gold_inferno": dark_variant(dim=NE, y0=200, biome="biomesoplenty:erupting_inferno"),
    "gold_chasm": dark_variant(dim=NE, y0=200, biome="biomesoplenty:crystalline_chasm"),
    "end": dark_variant(dim=EN, y0=150, biome="minecraft:the_end"),
    "end_mid": dark_variant(dim=EN, y0=150, biome="minecraft:end_midlands"),
    "end_null_shadow": dark_variant(dim=EN, y0=150, biome="nullscape:shadowlands"),
    "end_null_infest": dark_variant(dim=EN, y0=150, biome="nullscape:infestation"),
    "end_null_void": dark_variant(dim=EN, y0=150, biome="nullscape:void_barrens"),
    "end_null_crystal": dark_variant(dim=EN, y0=150, biome="nullscape:crystal_peaks"),
    "idle1": sc_load(1, False), "idle5": sc_load(5, False), "load1": sc_load(1, True), "load5": sc_load(5, True),
}
ONLY_NEW = ("gold_abyss", "gold_undergrowth", "gold_heap", "gold_inferno", "gold_chasm")  # biome của Biomes O' Plenty: đối chứng không có
DEFAULT = ["dark", "iron", "spawner", "crops", "auto", "lavacow", "clock", "pearls", "gold", "end", "raid"]


# ---------------------------------------------------------------- chạy kịch bản
BAD = ("Unknown", "Expected", "not loaded", "Invalid", "Incorrect", "Cannot", "No entity", "Unable", "error", "Found no", "Failed")


def wait_loaded(S, dim, x, y, z, timeout=1200):
    for i in range(timeout // 2):
        if "passed" in S.c(f"execute in {dim} if loaded {x} {y} {z}"):
            return True
        if i % 15 == 14:  # nhắc lại lệnh forceload (có lần lệnh đầu không có hiệu lực)
            S.c(f"execute in {dim} run forceload add {x} {z}")
        time.sleep(2)
    return False


def force(S, pl, add=True):
    S.rc([f"execute in {pl.dim} run forceload {'add' if add else 'remove'} {bx[0]} {bx[2]} {bx[3]} {bx[5]}" for bx in pl.boxes])


def run_plan(S, name, pl, rep):
    errs = []
    S.rc([f"player {n} kill" for (n, *_r) in pl.players])  # xoá người giả còn sót từ lượt lỗi trước
    force(S, pl)
    for bx in pl.boxes:
        my = (bx[1] + bx[4]) // 2
        if not (wait_loaded(S, pl.dim, bx[0], my, bx[2]) and wait_loaded(S, pl.dim, bx[3], my, bx[5])):
            raise RuntimeError(f"chunk khong nap duoc {bx}")
    for i in range(0, len(pl.b.c), 200):
        for r in S.rc(pl.b.c[i:i + 200]):
            if r.startswith(BAD) and len(errs) < 12:
                errs.append(r[:140])
    if pl.late_read:
        force(S, pl, False)
    if pl.rts is not None:
        S.c(f"gamerule random_tick_speed {pl.rts}")
    for f in pl.pre:
        f(S, pl)
    S.c("script in farm run fm_reset()")
    for (n, x, y, z) in pl.players:
        r = S.c(f"player {n} spawn at {x} {y} {z} facing 0 0 in {pl.dim}")
        if "rror" in r or "nknown" in r or "Incorrect" in r:
            r2 = S.c(f"execute in {pl.dim} run player {n} spawn at {x} {y} {z}")
            errs.append(f"spawn {n}: {r[:80]} | {r2[:80]}")
        S.c(f"gamemode creative {n}")
    # chờ địa hình quanh người đứng nạp xong: sprint chạy nhanh hơn việc sinh chunk, đo sớm sẽ thiếu chunk để quái sinh
    around = [(x + dx, 64, z + dz) for (_n, x, _y, z) in pl.players for dx in (-80, 80) for dz in (-80, 80)]
    for (x, y, z) in pl.ready + around:
        if not wait_loaded(S, pl.dim, x, y, z):
            errs.append(f"chunk xa khong nap: {x} {z}")
    if pl.warm:
        S.sprint(pl.warm)
    S.sprint(40)
    online = S.c("list")
    lost = [n for (n, *_r) in pl.players if n.lower() not in online.lower()]
    if lost:  # đừng đo khi người giả đã bị đá (mod đòi gói client): kết quả sẽ là 0 giả tạo
        raise RuntimeError(f"nguoi gia khong con trong server: {lost}; danh sach: {online[:120]}")
    S.c("script in farm run fm_reset()")
    r = S.c("script in farm run " + pl.cfg)
    if "rror" in r or "xception" in r:
        errs.append("cfg: " + r[:200])
    ux = [min(b[0] for b in pl.boxes), min(b[1] for b in pl.boxes), min(b[2] for b in pl.boxes),
          max(b[3] for b in pl.boxes), max(b[4] for b in pl.boxes), max(b[5] for b in pl.boxes)]
    S.c("script in farm run fm_box(%s)" % ",".join(map(str, ux)))   # chỉ đếm sinh vật trong vùng dựng (bỏ quái tự sinh ở địa hình)
    for f in pl.post:
        f(S, pl)
    t = S.sprint(pl.ticks)
    cen = "null"
    if pl.census:
        if isinstance(pl.census, str):
            cen = pl.census
        else:
            cen = "in_dimension('%s', fm_census(%s))" % (dimname(pl.dim), ",".join(str(x) for x in pl.census))
    if pl.late_read:
        S.c("gamerule random_tick_speed 0")
        force(S, pl)
        for bx in pl.boxes:
            wait_loaded(S, pl.dim, bx[0], (bx[1] + bx[4]) // 2, bx[2])
    r = S.c(f"script in farm run fm_report({cen})")
    if "rror" in r or "xception" in r:
        errs.append("report: " + r[:200])
    raw = S.rc(["!cat $(find /data/world -name rep.json | head -1)"])[0]
    try:
        rep_d = json.loads(raw)
    except Exception:
        rep_d = {"loi_doc": raw[:300]}
    extra = pl.after(S, pl) if pl.after else {}
    for (n, *_r) in pl.players:
        S.c(f"player {n} kill")
    pb = B(pl.dim)
    for bx in pl.boxes:
        pb.fill(*bx, "air")
    if not pl.late_read:
        pass
    S.rc(pb.c + [f"execute in {pl.dim} run kill @e[type=!player,x={bx[0]},y={bx[1]},z={bx[2]},dx={bx[3] - bx[0]},dy={bx[4] - bx[1]},dz={bx[5] - bx[2]}]" for bx in pl.boxes])
    force(S, pl, False)
    S.c("gamerule random_tick_speed 3")
    return {"scenario": name, "server": S.name, "rep": rep, "timing": t, "report": rep_d, "extra": extra, "errors": errs, "notes": pl.notes}


def cmd_run(args):
    S = Srv(args.srv)
    S.install()   # nạp lại app đo mới nhất
    names = DEFAULT if "all" in args.farm else args.farm
    if args.bac is not None:
        print("dokho:", S.dokho(args.bac))
    tag = f"{args.srv}{args.suffix}"
    for nm in names:
        if args.srv == "ctl" and nm in ONLY_NEW:
            print(nm, "bo qua: biome BOP khong co o doi chung"); continue
        for rep in range(1, args.reps + 1):
            pl = SCEN[nm]({"ticks": args.ticks} if args.ticks else {})
            if args.ticks:
                pl.ticks = args.ticks
            t0 = time.time()
            try:
                res = run_plan(S, nm, pl, rep)
            except Exception as e:  # ghi lỗi thật, không nuốt
                res = {"scenario": nm, "server": S.name, "rep": rep, "fatal": repr(e)}
                print(nm, rep, "LOI:", repr(e)[:300])
            (RES / f"{tag}-{nm}-{rep}.json").write_text(json.dumps(res, ensure_ascii=False, indent=1), encoding="utf-8")
            if "fatal" not in res:
                print(nm, rep, f"{time.time() - t0:.0f}s", summarize(res))


def summarize(res):
    r = res["report"]
    if "spawn" not in r:
        return str(r)[:200]
    return json.dumps({"spawn": r["spawn"], "dead": r["dead"], "land_n": sum(r["land"].values()), "items": r["items"], "expl": r["expl"],
                       "left": r.get("extra"), "x": res["extra"],
                       "cpu": round(res["timing"]["cpu_ms_tick"], 2), "err": res["errors"][:3]}, ensure_ascii=False)[:900]


# ---------------------------------------------------------------- bảng
NOISE = {"marker", "ender_pearl", "falling_block", "experience_orb", "area_effect_cloud", "item", "text_display", "interaction"}


def metrics(res):
    """Tách số đo từ một kết quả."""
    m = {}
    t, r = res["timing"], res["report"]
    m["cpu_ms_tick"], m["wall_ms_tick"] = t["cpu_ms_tick"], t["wall_ms_tick"]
    if t.get("p95") is not None:
        m["p95_ms"] = t["p95"]
    if "spawn" in r:
        sp = {k: v for k, v in r["spawn"].items() if k not in NOISE}
        m["sinh_tong"] = sum(sp.values())
        m["so_loai"] = len(sp)
        for k, v in sp.items():
            m[f"sinh.{k}"] = v
        for k, v in r["dead"].items():
            m[f"chet.{k}"] = v
        land = r["land"]
        n = sum(land.values())
        m["roi_xuong"] = n
        if n:
            hs = [(float(k.split("|")[1]), v) for k, v in land.items()]
            m["hp_sau_roi_tb"] = sum(h * v for h, v in hs) / n
            m["hp_sau_roi_max"] = max(h for h, v in hs)
        for k, v in r["items"].items():
            m[f"do.{k}"] = v
        m["no_lan"], m["no_khoi"] = r["expl"]
        ex = r.get("extra")
        if isinstance(ex, dict):
            for k, v in ex.items():
                if isinstance(v, (int, float)):
                    m[f"con_lai.{k}"] = v
                elif isinstance(v, dict):
                    if all(isinstance(x, (int, float)) for x in v.values()):
                        for kk, vv in v.items():
                            if kk.endswith(".age") or kk == k or kk in ("wheat", "sugar_cane", "cactus", "bamboo", "pumpkin", "melon"):
                                m[f"cay.{k}.{kk}"] = vv
    for k, v in res.get("extra", {}).items():
        if isinstance(v, (int, float)):
            m[f"x.{k}"] = v
    return m


def cmd_report(args):
    data = {}
    for f in sorted(RES.glob("*-*-*.json")):
        if f.name.startswith("snapshot"):
            continue
        res = json.loads(f.read_text(encoding="utf-8"))
        if "fatal" in res:
            continue
        data.setdefault((res["scenario"], f.name.split("-")[0]), []).append(metrics(res))   # tag: ctl, new, ctlsd8, newbac10 ...
    pairs = [("ctl", "new", "đối chứng", "mới")]
    for suf in sorted({t[3:] for _, t in data if t[:3] in ("ctl", "new") and t[3:] and not t[3:].startswith("bac")}):
        pairs.append(("ctl" + suf, "new" + suf, f"đối chứng {suf}", f"mới {suf}"))
    for suf in sorted({t[3:] for _, t in data if t.startswith("newbac")}):
        pairs.append(("new", "new" + suf, "mới bậc 0", f"mới {suf}"))
    lines = []
    for ta, tb, na, nb in pairs:
        for s in sorted({sc for sc, t in data if t in (ta, tb)}):
            a, b = data.get((s, ta), []), data.get((s, tb), [])
            lines.append(f"\n### {s}: {na} so với {nb}")
            lines.append(f"| số đo | {na} (các lượt) | {nb} (các lượt) | chênh % | ghi chú |\n|---|---|---|---|---|")
            for k in sorted({k for m in a + b for k in m}):
                va, vb = [m[k] for m in a if k in m], [m[k] for m in b if k in m]
                fa = "/".join(f"{x:.4g}" for x in va) or "-"
                fb = "/".join(f"{x:.4g}" for x in vb) or "-"
                ma = statistics.mean(va) if va else None
                mb = statistics.mean(vb) if vb else None
                ch = "-" if (ma is None or mb is None or ma == 0) else f"{(mb - ma) / ma * 100:+.1f}"
                note = ""
                if ma is not None and mb is not None and ma != 0 and abs((mb - ma) / ma) > 0.10:
                    sd = lambda v: statistics.stdev(v) if len(v) > 1 else 0.0
                    se = math.sqrt(sd(va) ** 2 / len(va) + sd(vb) ** 2 / len(vb))
                    note = "> 10 %, ngoài nhiễu" if (len(va) > 2 and len(vb) > 2 and abs(mb - ma) > 3 * se) else "> 10 %, trong nhiễu / ít lượt"
                elif (ma is None) != (mb is None):
                    note = "chỉ có ở một bên"
                lines.append(f"| {k} | {fa} | {fb} | {ch} | {note} |")
    out = "\n".join(lines)
    (RES / "bang.md").write_text(out, encoding="utf-8")
    print(out)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = ap.add_subparsers(dest="cmd", required=True)
    sub.add_parser("prep")
    u = sub.add_parser("up"); u.add_argument("srv", choices=["ctl", "new"]); u.add_argument("sd", nargs="?", type=int)
    s = sub.add_parser("sd"); s.add_argument("srv", choices=["ctl", "new"]); s.add_argument("sd", type=int)
    d = sub.add_parser("down"); d.add_argument("srv", choices=["ctl", "new"])
    r = sub.add_parser("run"); r.add_argument("srv", choices=["ctl", "new"]); r.add_argument("farm", nargs="+")
    r.add_argument("--ticks", type=int); r.add_argument("--reps", type=int, default=2)
    r.add_argument("--bac", type=int, help="đặt bậc độ khó theo ngày (mod quantri) trước khi chạy")
    r.add_argument("--suffix", default="", help="gắn vào tiền tố tệp kết quả, ví dụ sd8 hoặc bac10")
    sub.add_parser("report")
    a = ap.parse_args()
    if a.cmd == "prep": prep()
    elif a.cmd == "up": Srv(a.srv).up(a.sd)
    elif a.cmd == "sd": Srv(a.srv).set_sd(a.sd)
    elif a.cmd == "down": Srv(a.srv).down()
    elif a.cmd == "run": cmd_run(a)
    elif a.cmd == "report": cmd_report(a)


if __name__ == "__main__":
    main()
