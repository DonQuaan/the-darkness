"""Bản thử của công cụ xem dáng khối: đọc bộ xương + dáng, tính khớp, vẽ bằng hoạ tiết thật trong client.jar, đo khớp hở và số gói mạng.
  python -X utf8 ve_thu.py <dáng.json> <ảnh ra.png>"""
import io, json, math, pathlib, sys, zipfile
import numpy as np
from PIL import Image, ImageDraw, ImageFont

DAY = pathlib.Path(__file__).resolve().parent
JAR = zipfile.ZipFile(next(p / "mod/clib/client.jar" for p in DAY.parents if (p / "mod/clib/client.jar").exists()))
TEN = set(JAR.namelist())

# ---------- toán: quaternion (x, y, z, w) ----------
def qnhan(a, b):
    ax, ay, az, aw = a; bx, by, bz, bw = b
    return np.array([aw*bx+ax*bw+ay*bz-az*by, aw*by-ax*bz+ay*bw+az*bx, aw*bz+ax*by-ay*bx+az*bw, aw*bw-ax*bx-ay*by-az*bz])
def qgoc(g):  # độ, thứ tự Y rồi X rồi Z
    x, y, z = (math.radians(v)/2 for v in g)
    q = lambda i, a: np.array([math.sin(a) if i == 0 else 0, math.sin(a) if i == 1 else 0, math.sin(a) if i == 2 else 0, math.cos(a)])
    return qnhan(qnhan(q(1, y), q(0, x)), q(2, z))
def qmat(q):
    x, y, z, w = q
    return np.array([[1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)], [2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)], [2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)]])
def slerp(a, b, t):
    d = float(a @ b)
    if d < 0: b, d = -b, -d
    if d > .9995: r = a+(b-a)*t; return r/np.linalg.norm(r)
    o = math.acos(d); return (math.sin((1-t)*o)*a+math.sin(t*o)*b)/math.sin(o)

# ---------- dữ liệu ----------
def doc(tep):
    d = json.loads(pathlib.Path(tep).read_text("utf-8"))
    b = json.loads((DAY / f"{d['bo']}.json").read_text("utf-8"))
    x = {k: dict(v) for k, v in b["xuong"].items()}
    for k, v in d.get("xuong", {}).items(): x.setdefault(k, {}).update(v)
    d["xuong"] = x
    d["cham_dat"] = {**b.get("cham_dat", {}), **d.get("cham_dat", {})}
    d["hoat_anh"] = {**b["hoat_anh"], **d.get("hoat_anh", {})}
    m = []
    for p in d["manh"]:
        m.append(p)
        if p.get("doi"):  # soi gương trái sang phải
            r = json.loads(json.dumps(p)); r["x"] = p["x"][:-2]+"_p" if p["x"].endswith("_t") else p["x"]
            r["tam"][0] *= -1
            if "xoay" in r: r["xoay"][1] *= -1; r["xoay"][2] *= -1
            m.append(r)
    d["manh"] = m
    return d

def em(t, kieu):
    return {"deu": t, "em": t*t*(3-2*t), "nhanh_dan": t*t*t, "cham_dan": 1-(1-t)**3}[kieu]
def mau_khung(ha, t):
    """Góc và độ dời từng xương ở tick t."""
    k = ha["khung"]; ra = {}
    if ha.get("lap"): t %= ha["dai"]
    for x in {n for _, o, *_ in k for n in o}:
        co = [(f[0], f[1][x], f[2] if len(f) > 2 else "em") for f in k if x in f[1]]
        a = co[0]; b = co[-1]
        for c in co:
            if c[0] <= t: a = c
        for c in reversed(co):
            if c[0] >= t: b = c
        s = 0 if b[0] <= a[0] else em((t-a[0])/(b[0]-a[0]), b[2])
        g = [u+(v-u)*s for u, v in zip(a[1], b[1])]
        ra[x] = (g+[0, 0, 0])[:6]
    return ra
def dung_xuong(d, tu_the):
    ra = {}
    def lay(x):
        if x in ra: return ra[x]
        o = d["xuong"][x]; g = tu_the.get(x, [0]*6)
        goc = [a+b for a, b in zip(o.get("goc", [0, 0, 0]), g)]
        p = np.array(o["tai"], float)+g[3:]
        q = qgoc(goc)
        if o.get("cha"):
            cp, cq = lay(o["cha"]); p = cp+qmat(cq)@p; q = qnhan(cq, q)
        if o.get("phang"): q = qgoc(goc)
        ra[x] = (p, q); return ra[x]
    for x in d["xuong"]: lay(x)
    if d.get("cham_dat"):  # hạ hay nâng cả thân cho khớp thấp nhất vừa chạm sàn
        dy = max(h-ra[x][0][1] for x, h in d["cham_dat"].items())
        ra = {x: (p+[0, dy, 0], q) for x, (p, q) in ra.items()}
    return ra
def dat_manh(d, tu_the):
    """[(tâm, quaternion, cỡ)] của từng mảnh."""
    xs = dung_xuong(d, tu_the); ra = []
    for m in d["manh"]:
        p, q = xs[m["x"]]
        ra.append((p+qmat(q)@np.array(m["tam"], float), qnhan(q, qgoc(m.get("xoay", [0, 0, 0]))), np.array(m["co"], float)))
    return ra
def tron(*lop):
    ra = {}
    for l in lop: ra.update(l)
    return ra

# ---------- mô hình khối thật ----------
_K = {}
def khoi(ten):
    """[(4 góc, uv, ảnh)] trong khối đơn vị 0..1."""
    if ten in _K: return _K[ten]
    n, _, tt = ten.partition("["); tt = dict(v.split("=") for v in tt.rstrip("]").split(",") if v)
    bs = json.loads(JAR.read(f"assets/minecraft/blockstates/{n}.json"))
    if "variants" in bs:
        chon = max(bs["variants"].items(), key=lambda kv: sum(tt.get(a.split("=")[0]) == a.split("=")[1] for a in kv[0].split(",") if a))[1]
        ds = [chon[0] if isinstance(chon, list) else chon]
    else: ds = [(p["apply"][0] if isinstance(p["apply"], list) else p["apply"]) for p in bs["multipart"] if "when" not in p] or [bs["multipart"][0]["apply"]]
    ra = []
    for v in ds:
        tex, el, m = {}, None, v["model"]
        while m:
            f = f"assets/minecraft/models/{m.split(':')[-1]}.json"
            if f not in TEN: break
            o = json.loads(JAR.read(f)); tex = {**o.get("textures", {}), **tex}; el = el or o.get("elements"); m = o.get("parent")
        R = qmat(qgoc([-v.get("x", 0), -v.get("y", 0), 0]))
        for e in el or [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {h: {"texture": "#all"} for h in ("up", "down", "north", "south", "east", "west")}}]:
            (x0, y0, z0), (x1, y1, z1) = (np.array(e[k])/16 for k in ("from", "to"))
            goc = {"up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
                   "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)], "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                   "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)], "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)]}
            for h, f in e["faces"].items():
                t = f["texture"]
                while isinstance(t, dict) or t.startswith("#"): t = t["sprite"] if isinstance(t, dict) else tex.get(t[1:], "block/stone")
                a = np.array(Image.open(io.BytesIO(JAR.read(f"assets/minecraft/textures/{t.split(':')[-1]}.png"))).convert("RGBA"))[:16, :16]
                if f.get("tintindex") is not None: a = (a*np.array([.45, .68, .32, 1])).astype(np.uint8)
                c = np.array(goc[h]); 
                uv = f.get("uv") or {"up": [x0, z0, x1, z1], "down": [x0, z0, x1, z1], "north": [1-x1, 1-y1, 1-x0, 1-y0], "south": [x0, 1-y1, x1, 1-y0], "east": [1-z1, 1-y1, 1-z0, 1-y0], "west": [z0, 1-y1, z1, 1-y0]}[h]
                uv = np.array(uv, float)/(16 if f.get("uv") else 1)
                ra.append(((c-.5)@R.T, uv, a))
    _K[ten] = ra
    return ra

def ve(d, dat, goc_nhin=(38, 14), pt=30, khung=(16, 15), nguoi=True):
    """Chiếu song song có bộ đệm chiều sâu. goc_nhin: xoay quanh trục đứng, chúi xuống. pt: điểm ảnh một khối."""
    W, H = int(khung[0]*pt), int(khung[1]*pt)
    anh = np.zeros((H, W, 3), np.float32); anh[:] = np.linspace(.62, .86, H)[:, None, None]*np.array([190, 208, 235]); z = np.full((H, W), -1e9, np.float32)
    ya, pa = map(math.radians, goc_nhin)
    phai = np.array([math.cos(ya), 0, -math.sin(ya)]); toi = np.array([math.sin(ya)*math.cos(pa), math.sin(pa), math.cos(ya)*math.cos(pa)]); len_ = np.cross(toi, phai)
    nang = np.array([.35, .85, .4]); nang /= np.linalg.norm(nang)
    def mat(c, uv, a, sang):
        n = np.cross(c[1]-c[0], c[3]-c[0]); l = np.linalg.norm(n)
        if l < 1e-9: return
        n = -n/l
        if n @ toi <= 1e-4: return
        s = np.stack([c@phai*pt+W/2, H-1.2*pt-c@len_*pt], 1); sau = c@toi
        u, v = s[1]-s[0], s[3]-s[0]; det = u[0]*v[1]-u[1]*v[0]
        if abs(det) < 1e-9: return
        x0, y0 = np.maximum(np.floor(s.min(0)).astype(int), 0); x1, y1 = np.minimum(np.ceil(s.max(0)).astype(int)+1, (W, H))
        if x0 >= x1 or y0 >= y1: return
        X, Y = np.meshgrid(np.arange(x0, x1)+.5-s[0, 0], np.arange(y0, y1)+.5-s[0, 1])
        A, B = (X*v[1]-Y*v[0])/det, (Y*u[0]-X*u[1])/det
        D = sau[0]+A*(sau[1]-sau[0])+B*(sau[3]-sau[0])
        tu, tv = (np.clip((uv[i]+k*(uv[i+2]-uv[i]))*16, 0, 15.99).astype(int) for i, k in ((0, A), (1, B)))
        mau = a[np.minimum(tv, a.shape[0]-1), np.minimum(tu, a.shape[1]-1)]
        ok = (A >= 0) & (A <= 1) & (B >= 0) & (B <= 1) & (D > z[y0:y1, x0:x1]) & (mau[..., 3] > 20)
        k = 1.12 if sang else .52+.5*max(0, n@nang)
        anh[y0:y1, x0:x1][ok] = np.minimum(255, mau[..., :3][ok]*k); z[y0:y1, x0:x1][ok] = D[ok]
    def hop(ten, tam, q, co, sang=False):
        R = qmat(q)
        for c, uv, a in khoi(ten): mat((c*co)@R.T+tam, uv, a, sang)
    I = np.array([0, 0, 0, 1.])
    for i in range(-6, 7):
        for j in range(-6, 7): hop("grass_block" if False else "stone_bricks", np.array([i, -.5, j]), I, np.ones(3)*.999)
    for (p, q, co), m in zip(dat, d["manh"]): hop(m["khoi"], p, q, co, m.get("sang", 0) >= 12)
    if nguoi: hop("red_wool", np.array([3.2, .7, 4.6]), I, np.array([.5, 1.4, .3])); hop("bone_block", np.array([3.2, 1.62, 4.6]), I, np.array([.46]*3))
    return Image.fromarray(anh.astype(np.uint8))

# ---------- kiểm ----------
def goc8(p, q, co, no=0):
    s = np.array([[i, j, k] for i in (-.5, .5) for j in (-.5, .5) for k in (-.5, .5)])
    return (s*(co+2*no))@qmat(q).T+p
def cham(a, b, no=.04):
    """Hai hộp xoay có chạm nhau không (trục phân ly)."""
    A, B = goc8(*a, no), goc8(*b, no); Ra, Rb = qmat(a[1]).T, qmat(b[1]).T
    for t in [*Ra, *Rb, *(np.cross(u, v) for u in Ra for v in Rb)]:
        l = np.linalg.norm(t)
        if l < 1e-6: continue
        x, y = A@t/l, B@t/l
        if x.max() < y.min() or y.max() < x.min(): return False
    return True
def roi(d, dat):
    """Mảnh không nối được về mảnh gốc qua các mảnh chạm nhau."""
    n = len(dat); den = {0}; cho = [0]
    while cho:
        i = cho.pop()
        for j in range(n):
            if j not in den and cham(dat[i], dat[j]): den.add(j); cho.append(j)
    return [i for i in range(n) if i not in den and not d["manh"][i].get("bay")]
def lich(d, lop, dai, it=2, sai=.12):
    """Các tick gửi dáng: bước dài nhất mà nội suy thẳng ở máy người chơi còn sát dáng thật, không bước qua khung chính."""
    tt = lambda t: dat_manh(d, tron(*(mau_khung(d["hoat_anh"][l], t) for l in lop)))
    moc = sorted({0, dai} | {f[0]+k*d["hoat_anh"][l]["dai"] for l in lop for f in d["hoat_anh"][l]["khung"] for k in range(9) if f[0]+k*d["hoat_anh"][l]["dai"] <= dai})
    ra, t = [0], 0
    def lech(a, b):
        A, B = tt(a), tt(b); m = 0
        for q in (.25, .5, .75):
            C = tt(a+(b-a)*q)
            for x, y, c in zip(A, B, C):
                m = max(m, np.linalg.norm(goc8(x[0]+(y[0]-x[0])*q, slerp(x[1], y[1], q), x[2])-goc8(*c), axis=1).max())
        return m, max(np.linalg.norm(goc8(*x)-goc8(*y), axis=1).max() for x, y in zip(A, B))
    tong = 0
    while t < dai:
        ke = min(m for m in moc if m > t)
        for b in range(ke, t, -1):
            l, xa = lech(t, b)
            if l <= max(sai, .1*xa) or b-t <= it: break
        tong = max(tong, l); t = b; ra.append(t)
    return ra, tong
def do_mang(d, lop, dai, nguong=.03):
    tt = lambda t: dat_manh(d, tron(*(mau_khung(d["hoat_anh"][l], t) for l in lop)))
    ds, lech = lich(d, lop, dai); goi = 0; dinh = 0
    cu = tt(0)
    for t in ds[1:]:
        moi = tt(t); n = sum(np.abs(goc8(*x)-goc8(*y)).max() > nguong for x, y in zip(cu, moi)); goi += n; dinh = max(dinh, n); cu = moi
    return ds, goi*20/dai, dinh, lech

if __name__ == "__main__":
    d = doc(sys.argv[1]); n = len(d["manh"]); anh = []
    print(f"{d['ma']}: {n} mảnh, {len(d['xuong'])} xương")
    for ten, lop, t in d["to_anh"]:
        dat = dat_manh(d, tron(*(mau_khung(d["hoat_anh"][l], t) for l in lop)))
        r = roi(d, dat); thap = min(goc8(*x)[:, 1].min() for x in dat); cao = max(goc8(*x)[:, 1].max() for x in dat)
        print(f"  {ten:16} thấp {thap:5.2f} cao {cao:5.2f} mảnh rời {[(d['manh'][i]['x'], d['manh'][i]['khoi']) for i in r]}")
        im = ve(d, dat, tuple(d.get("goc_nhin", (38, 14)))); ImageDraw.Draw(im).text((8, 6), f"{ten} t={t}", fill=(20, 20, 40), font=ImageFont.truetype("arial.ttf", 18)); anh.append(im)
    for ten, lop, dai in d["do_mang"]:
        ds, g, dinh, l = do_mang(d, lop, dai)
        print(f"  mạng {ten:8} {len(ds)-1} lần gửi trong {dai} tick, {g:.0f} gói/giây, lệch lớn nhất {l:.2f} khối, {g*42/1024:.1f} KB/giây mỗi người xem")
    cot = 4; w, h = anh[0].size; to = Image.new("RGB", (w*cot, h*math.ceil(len(anh)/cot)))
    for i, im in enumerate(anh): to.paste(im, (i % cot*w, i//cot*h))
    to.save(sys.argv[2])
