"""Vẽ logo pixel 128x128 của The Darkness: trăng kem khổng lồ, lâu đài gothic, máu đỏ thẫm tràn qua khe châu mai
của tháp chính, chảy xuống bậc thềm rồi nhỏ vào vùng nước tối. Tất định: chạy lại ra đúng ảnh cũ. Không có chữ.

  python -I -X utf8 tools/ve_logo.py [thư mục ra]        mặc định thuong-hieu/

Ra: logo-128.png (gốc), logo-400.png (cỡ CurseForge đòi), logo-512.png, logo-1024.png (phóng nguyên điểm ảnh),
    logo-xem-thu.png (tờ xem ở 128/64/48 px), và bia-1280x640.png nếu thư mục ra có banner.png
    (ảnh bìa: logo bên trái, chữ tiêu đề bên phải; dùng làm ảnh xem trước của kho GitHub).
Sửa hình: mọi toạ độ là ô của lưới 128; máu ở FLOWS/TOPS/RUNS/RISERS, lâu đài ở draw_castle(), trăng ở draw_sky().
"""
import sys
from pathlib import Path
import math
import numpy as np
from PIL import Image

OUT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent / "thuong-hieu"
N = 128

# ---------------------------------------------------------------- bang mau (<= 40 mau RGB khac nhau)
RAMP = {
    # troi: den ruou -> ruou vang -> hong tro khi gan trang
    "sky": ["080407", "11070d", "1e0c16", "301422", "482131", "683643", "8c5757"],
    # trang: bong hong tro, sang nga kem
    "moon": ["8f7475", "b09487", "cbb498", "e0cda9", "efe0bc", "faf1d5"],
    # da: xam tro hoi lanh de tach khoi nen ruou -> vien kem
    "stone": ["050305", "0d090d", "1a1419", "2a2128", "3e323b", "554750", "726068", "98827f", "c4ab98", "ecdcba"],
    # ngoi: da phien xanh tham
    "roof": ["0b0a10", "161520", "252433", "393749", "565266"],
    # mau
    "blood": ["1c0406", "3a070b", "5a080d", "7f0a10", "a80e14", "da161a", "ee7a66"],
    # suong do nhat duoi vuc
    "mist": ["1e0c16", "2e121b", "482029", "6a363b"],
    # nuoc
    "water": ["0a0508", "150a10"],
}
PAL, IDX = [], {}
for k, cols in RAMP.items():
    for i, h in enumerate(cols):
        IDX[k, i] = len(PAL)
        PAL.append(tuple(int(h[j:j + 2], 16) for j in (0, 2, 4)))
PAL = np.array(PAL, np.uint8)

BAYER = (np.array([[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]]) + 0.5) / 16


def bay(x, y):
    return BAYER[y & 3, x & 3]


def hsh(*a):
    h = 2166136261
    for v in a:
        h = ((h ^ (int(v) & 0xFFFF)) * 16777619) & 0xFFFFFFFF
        h ^= h >> 13
    h = (h * 2246822519) & 0xFFFFFFFF
    return ((h ^ (h >> 15)) & 0xFFFFFF) / 0x1000000


def vnoise(x, y, seed):
    xi, yi = math.floor(x), math.floor(y)
    fx, fy = x - xi, y - yi
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a, b = hsh(xi, yi, seed), hsh(xi + 1, yi, seed)
    c, d = hsh(xi, yi + 1, seed), hsh(xi + 1, yi + 1, seed)
    return (a + (b - a) * fx) * (1 - fy) + (c + (d - c) * fx) * fy


def fbm(x, y, seed, o=3):
    s = t = 0
    a = 1
    for i in range(o):
        s += a * vnoise(x * 2 ** i, y * 2 ** i, seed + i * 17)
        t += a
        a *= .5
    return s / t


def lerp_pts(u, pts):
    for (a, va), (b, vb) in zip(pts, pts[1:]):
        if u <= b:
            return va + (vb - va) * max(0, (u - a)) / (b - a)
    return pts[-1][1]


img = np.zeros((N, N), int)          # chi so mau
lay = np.zeros((N, N), int)          # 0 nen, 1 trang, 2 may, 3 lau dai, 4 vach da, 5 mau


def q(kind, v, x, y, dith=0.0):
    """dith = do rong vung dither quanh ranh gioi hai mau (0 = phang, 1 = khap noi)"""
    n = len(RAMP[kind])
    if dith > 0:
        f = math.floor(v)
        t = (v - f - .5) / dith + .5
        k = f + (1 if t > bay(x, y) else 0)
    else:
        k = math.floor(v + .5)
    return IDX[kind, max(0, min(n - 1, k))]


def put(x, y, kind, v, dith=0.0, l=None):
    if 0 <= x < N and 0 <= y < N:
        img[y, x] = q(kind, v, x, y, dith)
        if l is not None:
            lay[y, x] = l


# ---------------------------------------------------------------- troi + trang
MX, MY, MR = 62.5, 54.5, 52.0
CRATERS = [  # x, y, r
    (31, 26, 7.0), (47, 12, 3.8), (18, 48, 4.4), (90, 21, 5.6), (80, 11, 2.6), (93, 35, 2.2),
    (42, 37, 3.2), (108, 49, 3.0), (26, 63, 3.0), (54, 25, 2.4), (39, 18, 1.8), (23, 37, 1.8), (84, 46, 3.0),
    (87, 25, 2.3), (36, 22, 2.4),      # lo nho de len mieng lo lon, pha vong tron dong tam
]


def draw_sky():
    for y in range(N):
        for x in range(N):
            d = math.hypot(x - MX, y - MY)
            if d <= MR:
                dx, dy = (x - MX) / MR, (y - MY) / MR
                # anh sang chinh tu goc tren trai, ria duoi phai toi dan
                v = 4.55 - 1.0 * max(0, dx * .62 + dy * .78 + .15) ** 1.5 - 1.1 * max(0, d / MR - .82 + .16 * (vnoise(x / 6, y / 5, 31) - .5)) / .18
                m = fbm(x / 23 + 3.1, y / 19 + 7.7, 5, 3)      # bien trang
                if m > .53:
                    v -= .85 if m < .59 else 1.55
                for cx, cy, r in CRATERS:
                    e = math.hypot(x - cx, (y - cy) * 1.08)
                    ang = ((x - cx) * .7 + (y - cy) * .7) / max(e, .01)
                    soft = .55 if cx > 80 else 1                 # nua phai trang von toi: lo nhe hon de khong thanh vong dam
                    if e < r - .6:
                        v -= soft * (1.15 + 1.1 * max(0, -ang) * (e / r) - .5 * max(0, ang) * (e / r))
                    elif e < r + .5:
                        v += soft * (1.3 * ang if ang > 0 else -.5)
                    elif e < r + 1.6 and r > 3 and ang < -.2 and soft == 1:
                        v += .8
                put(x, y, "moon", v + (fbm(x / 8, y / 7, 23, 2) - .5) * .75, 0, 1)
            else:
                e = d - MR                                       # quang bi suong xe, khong dong tam cung
                e = max(0, e + min(1, e / 5) * 11 * (fbm(x / 13, y / 6.5, 64, 2) - .5))
                v = .1 + (4.6 - 1.5 * min(1, max(0, (y - 42) / 26))) * math.exp(-e / 7.5) + 1.5 * math.exp(-e / 30)
                v += 1.5 * math.exp(-((y - 78) / 17) ** 2)      # suong hat sang o chan troi
                v += (fbm(x / 26, y / 11, 40, 3) - .5) * 1.4
                put(x, y, "sky", v, .22, 0)


STARS = [(6, 9, 1), (121, 14, 1), (112, 5, 0), (3, 27, 0), (124, 33, 0), (14, 4, 0)]


def draw_stars():
    for x, y, big in STARS:
        put(x, y, "mist", 3)
        if big:
            put(x, y, "moon", 1)
            for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                put(x + a, y + b, "sky", 3)


def strand(xa, xb, y0, thick, seed, v):
    """dai may mong: day rong o giua, thuot hai dau, luon nhe"""
    for x in range(max(0, xa), min(N, xb + 1)):
        t = (x - xa) / (xb - xa)
        env = math.sin(math.pi * t) ** .8
        c = y0 + 1.6 * math.sin(t * 5 + seed) + 1.2 * (vnoise(x / 7, 1, seed) - .5)
        up = env * thick * (.35 + .9 * vnoise(x / 4.5, 2, seed))
        dn = env * thick * .45
        a, b = round(c - up), round(c + dn)
        for y in range(a, b + 1):
            put(x, y, "sky", v + (.9 if y == a and b > a else 0) - (.9 if y == b and b - a > 1 else 0), 0, 2)


def draw_clouds():
    strand(-16, 34, 56, 3.2, 3, 4.6)
    strand(-10, 20, 62, 2.2, 8, 3.7)
    strand(107, 150, 40, 3.4, 5, 4.6)
    strand(101, 156, 57, 6.0, 21, 4.0)
    strand(106, 150, 65, 2.6, 9, 3.2)


RIDGE1 = [(0, 71), (3, 66), (6, 72), (9, 70), (14, 82), (20, 90), (34, 99), (94, 99), (104, 90), (110, 80), (114, 74), (117, 77), (121, 65), (124, 70), (127, 67)]
RIDGE2 = [(0, 88), (4, 83), (8, 91), (13, 95), (24, 104), (104, 104), (113, 94), (118, 88), (121, 92), (127, 82)]


def draw_far():
    """hai lop nui rang cua phia sau; suon huong trang bat sang, chan chim vao suong"""
    for pts, base, sd in ((RIDGE1, 1.9, 71), (RIDGE2, .9, 72)):
        top = [round(lerp_pts(x, pts) + 2.4 * (hsh(x // 2, sd) - .5)) for x in range(N)]
        for x in range(N):
            s = 1 if x < MX else -1
            for y in range(top[x], 112):
                dep = y - top[x]
                crease = vnoise((x + s * dep * .55) / 3.2, dep / 14, sd + 3)      # khe nui xien
                v = base + (1.1 if dep == 0 else 0) + (.8 if crease > .62 and dep < 14 else 0) - (.7 if crease < .3 else 0)
                put(x, y, "sky", v + max(0, y - 92) * .10, .1, 0)


# ---------------------------------------------------------------- kien truc
CYL = [(0, 5.9), (.14, 5.3), (.34, 4.3), (.58, 3.0), (.82, 2.0), (1, 2.8)]


def brick(x, y, seed, bw=6, bh=4):
    row = y // bh
    off = (row % 2) * (bw // 2)
    col = (x + off) // bw
    h = hsh(col, row, seed)
    d = .75 if h > .80 else (-.7 if h < .2 else 0)
    if y % bh == bh - 1 and hsh(col, row, seed + 5) > .35:
        d -= .8
    elif (x + off) % bw == bw - 1 and hsh(col, row, seed + 9) > .35:
        d -= .8
    return d


def wall(x0, x1, y0, y1, seed, bright=0.0, flat=False, bw=6, fade=1.6):
    """than thap (flat=False: tron) hoac mat tuong phang"""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            u = (x - x0 + .5) / (x1 - x0 + 1)
            v = lerp_pts(u, CYL) if not flat else 3.3 - 1.1 * u
            v += bright - fade * (y - y0) / max(1, y1 - y0) + brick(x, y, seed, bw)
            put(x, y, "stone", v, 0, 3)


def parapet(x0, x1, y, seed, bright=0.0, merlon=3, gap=2, corbel=True, h=3):
    """hang rang cua co gio do: merlon cao h, than 3, chan con son"""
    w = x1 - x0 + 1
    for x in range(x0, x1 + 1):
        u = (x - x0 + .5) / w
        v = min(5.0, lerp_pts(u, CYL) + bright + .4)
        k = (x - x0) % (merlon + gap)
        if k < merlon:
            for j in range(h):
                put(x, y - h + j, "stone", v + (1.4 if j == 0 else 0) - (1.1 if k == merlon - 1 else 0), 0, 3)
        put(x, y, "stone", v + 1.2, 0, 3)
        put(x, y + 1, "stone", v, 0, 3)
        put(x, y + 2, "stone", v - 1.6, 0, 3)
        if corbel and x0 < x < x1:
            c = (x - x0) % 3
            put(x, y + 3, "stone", v - .6 if c else 0, 0, 3)
            if c == 1:
                put(x, y + 4, "stone", v - 1.4, 0, 3)


def spire(xc, half, ytop, ybot, seed, bright=0.0, flare=1.5):
    """mai nhon lop ngoi, hoi vong vao, loe o diem mai"""
    H = ybot - ytop
    for y in range(ytop, ybot + 1):
        t = (y - ytop) / H
        hw = half * (t ** 1.12) + (flare * max(0, (t - .86) / .14))
        a, b = round(xc - hw), round(xc + hw)
        for x in range(a, b + 1):
            u = (x - a + .5) / (b - a + 1)
            v = lerp_pts(u, [(0, 3.9), (.2, 3.2), (.42, 2.3), (.7, 1.1), (1, .5)]) + bright
            r = (y - ybot) % 4
            if r == 0:
                v -= 1.1
            elif r == 3 and (x + ((y - ybot) // 4 % 2) * 2) % 4 == 0:
                v -= 1
            elif r == 1 and hsh((x + 64) // 3, y, seed) > .72:
                v += .8
            put(x, y, "roof", v, 0, 3)
        if y == ybot:
            for x in range(a, b + 1):
                put(x, y, "roof", 0, 0, 3)
    # chop
    for j, c in ((1, 1), (2, 2), (3, 1)):
        put(round(xc), ytop - j, "stone", c, 0, 3)


def stamp(x, y, rows, key):
    for j, r in enumerate(rows):
        for i, ch in enumerate(r):
            if ch in key:
                k, v = key[ch]
                put(x + i, y + j, k, v, 0, 3)


SK = {str(i): ("stone", i) for i in range(10)}
SK.update(m=("moon", 4), n=("moon", 3))
LANCET = [".5.", "606", "500", "500", "500", "566"]
SLIT = ["5.", "50", "50", "50", "56"]
BELL = [       # cua vom nhon, nhin xuyen thay trang
    "...8...",
    "..8n6..",
    ".8n5n6.",
    ".7m5n5.",
    "7m5n5n5",
    "7mm5nn5",
    "7mm5nn5",
    "7mm5nn5",
    "7mm5nn5",
    "7mm5nn5",
    "8888776",
]
GOTHIC = [
    "....6....",
    "...656...",
    "..60506..",
    ".6005005.",
    ".6050505.",
    "600050005",
    "655555555",
    "600050005",
    "600050005",
    "600050005",
    "655555555",
    "600050005",
    "777777766",
]


def shade(x0, x1, y0, y1, dv):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if lay[y, x] in (3, 4):
                k, i = inv(img[y, x])
                put(x, y, k, i + dv, 0)


def shadow_under(x0, x1, y, n=2):
    for j in range(n):
        shade(x0, x1, y + j, y + j, -2 + j)


INV = {v: k for k, v in IDX.items()}


def inv(c):
    return INV[int(c)]


def tower(xc, half, yroof, yeave, ybot, seed, bright=0.0, head=1, headh=8):
    """thap tron: than, dau thap loe hon, mai nhon"""
    x0, x1 = xc - half, xc + half
    wall(x0, x1, yeave, ybot, seed, bright)
    if head:
        wall(x0 - head, x1 + head, yeave, yeave + headh, seed + 1, bright + .3, fade=.3)
        for x in range(x0 - head, x1 + head + 1):
            u = (x - x0 + head + .5) / (2 * (half + head) + 1)
            put(x, yeave + headh - 1, "stone", lerp_pts(u, CYL) + bright + 1.2, 0, 3)
            put(x, yeave + headh, "stone", 1 if (x - x0) % 2 else 2.4, 0, 3)
        shadow_under(x0, x1, yeave + headh + 1)
    spire(xc, half + head + 1, yroof, yeave, seed + 2, bright * .5)
    shadow_under(x0 - head, x1 + head, yeave + 1, 2)


def draw_castle():
    global back_img, back_lay
    # lop xa: hai thap manh phia sau
    tower(40, 2, 28, 42, 80, 22, -.7, 0)
    back_img, back_lay = img.copy(), lay.copy()
    # tuong noi
    wall(18, 48, 74, 98, 31, -.1, True, 6, 1.1)
    parapet(38, 48, 74, 32, -.1)
    wall(76, 108, 77, 98, 33, .1, True, 6, 1.1)
    parapet(76, 91, 77, 34, .3)
    # thap trai: thap tron day, dinh do nat, khong mai
    wall(23, 35, 58, 98, 41, .3, fade=2.3)
    wall(21, 37, 58, 65, 46, .6, fade=.2)
    for x in range(21, 38):
        u = (x - 20.5) / 17
        put(x, 65, "stone", 1 if x % 2 else 3, 0, 3)
        put(x, 64, "stone", lerp_pts(u, CYL) + 1.6, 0, 3)
        ruin = [6, 6, 6, 3, 2, 5, 5, 4, 1, 0, 1, 3, 3, 2, 0, 4, 4][x - 21]
        for j in range(ruin):
            put(x, 57 - j, "stone", lerp_pts(u, CYL) + .5 + brick(x, 57 - j, 46) + (1.3 if j == ruin - 1 else 0), 0, 3)
    shadow_under(23, 35, 66)
    # thap phai: cao, manh
    tower(97, 5, 19, 44, 98, 42, .4, 1, 9)
    # thap nho hai dau
    tower(14, 3, 65, 78, 101, 43, .1, 1, 5)
    tower(109, 3, 62, 75, 101, 44, .2, 1, 5)
    # thap chuong tren than chinh, lech phai
    tower(65, 6, 4, 28, 50, 51, .4, 1, 12)
    stamp(62, 29, BELL, SK)
    # cau noi tren cao than chinh - thap phai
    wall(76, 93, 60, 66, 71, .3, True, 6, .6)
    parapet(78, 91, 60, 72, -.2, 2, 2, False, 2)
    for x in range(80, 92):
        h = [0, 1, 2, 3, 3, 4, 4, 3, 3, 2, 1, 0][x - 80]
        for y in range(67 - h, 67):
            img[y, x], lay[y, x] = back_img[y, x], back_lay[y, x]
    # than chinh
    wall(47, 76, 50, 98, 52, .45, fade=.6)
    parapet(42, 80, 48, 53, .4, 4, 3, True, 4)
    for x in range(42, 81):                  # chop rang cua bat trang
        if (x - 42) % 7 < 4:
            put(x, 44, "stone", 7.4 - (x - 42) / 38 * 1.6 - (1.5 if (x - 42) % 7 == 3 else 0), 0, 3)
    shadow_under(47, 76, 52, 2)
    stamp(57, 62, GOTHIC, SK)
    # tru op (buttress) hai mep va giua, dinh vat bac thang
    for bx, w, yt in ((47, 4, 58), (72, 5, 58)):
        for y in range(yt, 98):
            for i in range(w):
                v = [6, 5, 4, 2.6, 1.6][i] - (1.5 if bx > 60 else 0) - (y - yt) / 40 * 1.0 + .7 * brick(bx + i, y, 83, 5)
                if y < yt + 2:
                    v = 6.6 - i * .6 - (y - yt) - (1 if bx > 60 else 0)
                put(bx + i, y, "stone", v, 0, 3)
        shade(bx + w, bx + w, yt + 1, 97, -1.2)
    # go ngang (string course)
    for x in range(47, 77):
        put(x, 78, "stone", lerp_pts((x - 46.5) / 30, CYL) + 1.1, 0, 3)
        put(x, 79, "stone", lerp_pts((x - 46.5) / 30, CYL) - 1.4, 0, 3)
    # bong do cua khoi truoc len khoi sau
    shade(36, 39, 75, 97, -1)
    shade(77, 80, 78, 97, -1)
    shade(103, 104, 80, 97, -1)
    # mep tren hai canh tuong bat trang
    for x in range(36, 48):
        if lay[74, x] == 3 and (x - 38) % 5 != 4:
            put(x, 74, "stone", 6, 0, 3)
    for x in range(77, 92):
        if (x - 76) % 5 != 4:
            put(x, 77, "stone", 6, 0, 3)
    # cua so
    stamp(27, 70, LANCET, SK)
    stamp(95, 48 + 1, ["566", "605", "500", "500"], SK)
    for x, y in ((29, 84), (95, 60), (98, 72), (95, 85), (14, 86), (109, 84), (49, 70), (42, 82), (85, 85)):
        stamp(x, y, SLIT, SK)
    # cong
    wall(51, 72, 84, 98, 61, .6, False, 6, .8)
    parapet(50, 73, 84, 62, .8, 3, 2)
    for y in range(89, 99):
        for x in range(56, 68):
            dx = abs(x - 61.5) - .5
            top = 89 + [0, 0, 1, 2, 3, 5][int(dx)]
            if y == top or (dx >= 5 and y > top):
                put(x, y, "stone", 7 if x <= 63 else 6, 0, 3)
            elif y > top:
                grid = (x % 2 == 0 and y < 96) or (y in (92, 95))
                put(x, y, "stone", 3 if grid else 0, 0, 3)


def rim():
    """vien sang theo trang: diem lau dai giap nen sang"""
    src = lay.copy()
    for y in range(1, 100):
        for x in range(1, N - 1):
            if src[y, x] != 3:
                continue
            if src[y, x - 1] != 3 and src[y, x + 1] != 3:
                continue                        # chop nhon: giu toi
            k, i = inv(img[y, x])
            left, right, up = src[y, x - 1], src[y, x + 1], src[y - 1, x]
            br = hsh(x, y // 4, 77) > .25 or k == "roof"
            if left == 1 and br:
                put(x, y, "stone", 8 if y < 70 else 7, 0, 3)
            elif left in (0, 2):
                put(x, y, "stone", 6, 0, 3)
            elif right == 1 and br:
                put(x, y, "stone", 6, 0, 3)
            elif up == 1 and k == "stone":
                put(x, y, "stone", 8, 0, 3)


# ---------------------------------------------------------------- vach da + nuoc
TOPL = [(0, 140), (5, 120), (7, 113), (9, 108), (11, 104), (13, 99), (17, 98), (52, 98), (76, 98), (104, 98),
        (112, 99), (114, 103), (116, 109), (117, 140), (127, 140)]


def cliff_top(x):
    b = 0 if 48 < x < 76 else 1.7 * max(0, vnoise(x / 3.3, 4, 55) - .40) * 3.4
    return lerp_pts(x, TOPL) + (hsh(x // 3, 3) - .5) * 1.4 * (not 48 < x < 76) - b


def waterline(x):
    return 115.5 + 1.6 * (vnoise(x / 6, 9, 14) - .5) * 2 - 3.5 * (abs(x - 64) / 58) ** 2


SEEDS = [(hsh(i, 1, 9) * 136 - 4, 90 + hsh(i, 2, 9) * 46, hsh(i, 3, 9), hsh(i, 4, 9)) for i in range(52)]


def draw_cliff():
    """da nen: khoi lon toi; chi mat tren quay ve trang moi co mang sang, duoi chim vao den"""
    for y in range(92, N):
        for x in range(N):
            top = cliff_top(x)
            if y < top or y > waterline(x):
                continue
            wx = x + (vnoise(x / 6, y / 5, 61) - .5) * 2
            wy = y
            ds = sorted((abs(wx - sx) + abs(wy - sy + (wx - sx) * (g - .5)) * .55, i) for i, (sx, sy, _, g) in enumerate(SEEDS))
            sx, sy, t, g = SEEDS[ds[0][1]]
            edge = ds[1][0] - ds[0][0]
            lit = -(wx - sx) * (.2 + .2 * g) - (wy - sy) * .15 + (t - .5) * 1.0       # huong tren-trai
            dep = y - top
            v = 1.35 + (1.05 if lit > .4 else 0) + (.9 if lit > 1.1 else 0)
            v -= dep / 9.5 + max(0, x - 60) / 130
            if edge < .9 and dep > 2 and lit < .3:
                v = 0
            elif 2 < dep < 11 and lit > .9 and edge < 1.3 and t > .3:
                v += 1.1                                                    # canh da huong trang
            if dep < 1.1 and vnoise(x / 4.0, 3, 57) > .36:
                v = 5.0 - x / 80
            put(x, y, "stone", max(0 if dep > 7 else .6, min(5, v)), 0, 4)


STEPS = ((54, 71), (52, 73), (50, 75), (48, 77))      # moi bac: 1 hang mat + 2 hang co


def draw_steps():
    for i, (a, b) in enumerate(STEPS):
        for x in range(a, b + 1):
            u = (x - a) / (b - a)
            put(x, 98 + 3 * i, "stone", 5.6 - u * 1.8 - i * .5, 0, 4)
            put(x, 99 + 3 * i, "stone", 2.7 - u * .8 - i * .35, 0, 4)
            put(x, 100 + 3 * i, "stone", 1.7 - u * .8 - i * .3, 0, 4)


def draw_water():
    for y in range(100, N):
        for x in range(N):
            if lay[y, x] == 4:
                continue
            wl = 109.5 if (x < 14 or x > 113) else waterline(x)
            if y > wl:
                put(x, y, "water", 1.0 - (y - 112) / 9 + 1.2 * (vnoise(x / 9, y / 1.6, 19) - .5), 0, 7)
    # anh trang vun tren nuoc: vach ngang ngan, thua dan
    for y, xa, xb, v in ((112, 1, 6, 2), (112, 119, 126, 2), (114, 4, 13, 1.4), (115, 114, 122, 1.4), (117, 17, 24, 1), (118, 104, 110, 1),
                         (117, 0, 5, 1), (118, 121, 127, 1), (120, 8, 14, 0), (121, 111, 117, 0)):
        for x in range(xa, xb + 1):
            if lay[y, x] == 7:
                put(x, y, "mist", v, 0, 7)


POOL = [  # vung mau dac, mep lech, khong doi xung, khong tam sang: y, x trai, x phai, sac
    (114, 61, 67, 3), (115, 58, 69, 3), (115, 72, 73, 2), (116, 60, 76, 2), (117, 57, 68, 1), (118, 63, 72, 1),
]
GLINTS = [(117, 72, 74, 1), (119, 56, 60, 1), (120, 66, 71, 1), (121, 59, 62, 0), (122, 69, 73, 0), (124, 63, 66, 0)]


def draw_pool():
    for y, a, b, v in POOL + GLINTS:
        for x in range(a, b + 1):
            put(x, y, "blood", v, 0, 8)
    for x in (60, 61, 62, 66):               # mat vung hat chut do, lech trai
        put(x, 115, "blood", 4, 0, 8)


# ---------------------------------------------------------------- mau
# moi dong: (y, tam x, be rong px); be rong noi suy, 0 = dut doan
FLOWS = [
    # trai ngoai: ngan
    [(49, 48, 4), (51, 47.5, 3), (55, 48, 2), (60, 48, 2), (62, 48, 3), (64, 48, 3), (65, 48, 1)],
    # trai trong: dong phu
    [(49, 54, 6), (51, 54, 5), (54, 54.5, 4), (58, 54.5, 3), (63, 54, 3), (66, 54, 4), (68, 54, 3), (72, 54, 2), (76, 54, 3)],
    [(49, 61.5, 3), (51, 61, 1), (53, 61, 1), (54, 61, 2), (55, 61, 2)],
    # dong chinh: nam trong hoc tuong giua cua so va tru op
    [(49, 69, 7), (51, 69, 6), (54, 69.5, 5), (57, 68.5, 6), (60, 68.5, 5), (63, 69.5, 4), (66, 69.5, 5), (69, 69, 4), (72, 69.5, 3), (74, 69, 4), (76, 69, 6)],
    [(49, 76, 2), (52, 75.5, 2), (55, 75.5, 1), (61, 75.5, 1), (62, 75.5, 2), (64, 75.5, 3), (65, 75.5, 1)],
    # duoi go ngang
    [(79, 53, 3), (81, 52.5, 2), (85, 52.5, 2), (87, 52.5, 3), (88, 52.5, 1)],
    [(79, 55.5, 1), (81, 55.5, 1)],
    [(79, 69, 5), (81, 69.5, 4), (84, 69.5, 4)],
    [(79, 73.5, 1), (81, 73.5, 1)],
    [(85, 69.5, 4), (88, 70, 3), (91, 70.5, 4), (94, 70, 3), (97, 69.5, 5)],
    [(85, 73, 1), (87, 73, 1)],
    # roi khoi bac cuoi: ba tia dai ngan khac nhau, bam mat da
    [(110, 65.5, 4), (112, 65.5, 3), (114, 65, 4)],
    [(110, 61.5, 1), (111, 61.5, 1)],
    [(110, 69, 2), (111, 68.5, 1), (112, 68.5, 1)],
]
TOPS = [  # mau tran qua khe chau mai
    (47, 46, 49), (48, 46, 49),
    (46, 53, 54), (47, 52, 55), (48, 52, 56),
    (47, 60, 62), (48, 60, 62),
    (45, 66, 68), (46, 65, 70), (47, 65, 71), (48, 65, 72),
    (47, 75, 76), (48, 75, 76),
]
RUNS = [  # mat go / mat bac: y, x trai, x phai
    (77, 52, 55), (78, 51, 56), (77, 66, 72), (78, 66, 74),
    (84, 68, 73),
    (98, 66, 72), (101, 64, 72), (104, 62, 72), (107, 60, 71),
]
RISERS = [  # mau tran mep bac: hang co bac, x trai, x phai
    (99, 66, 72), (100, 67, 71),
    (102, 64, 71), (103, 65, 71),
    (105, 62, 71), (106, 63, 71),
    (108, 60, 70), (109, 61, 62), (109, 64, 70),
]


GAPS = [(71, 53, 60), (66, 55, 59), (67, 70, 71), (69, 87, 91)]       # khe ho da: tach dong lon thanh cac tia nhap lai


def draw_blood():
    M = np.zeros((N, N), bool)
    for f in FLOWS:
        for y in range(f[0][0], f[-1][0] + 1):
            c = lerp_pts(y, [(p[0], p[1]) for p in f])
            w = max(1, round(lerp_pts(y, [(p[0], p[2]) for p in f])))
            a = math.floor(c - w / 2 + .5)
            for x in range(a, a + w):
                M[y, x] = True
    ledge = np.zeros((N, N), bool)
    for y, a, b in TOPS:
        M[y, a:b + 1] = True
    for y, a, b in RUNS:
        M[y, a:b + 1] = True
        ledge[y, a:b + 1] = True
    for y, a, b in RISERS:
        M[y, a:b + 1] = True
    for x, a, b in GAPS[:2]:
        M[a:b + 1, x] = False
    M &= np.isin(lay, (3, 4)) | ((np.arange(N) >= 110)[:, None])
    for y, x in zip(*np.nonzero(M)):           # bong do len da
        if y > 50 and not M[y, x + 1]:
            shade(x + 1, x + 1, y, y, -1.6)
        if y > 50 and not M[y + 1, x]:
            shade(x, x, y + 1, y + 1, -1.6)
    for y, x in zip(*np.nonzero(M)):
        a = b = x                               # vi tri trong be ngang dong mau
        while M[y, a - 1]:
            a -= 1
        while M[y, b + 1]:
            b += 1
        w, i = b - a + 1, x - a
        if w >= 5:
            v = 2 if i in (0, w - 1) else 3 if i >= w - 2 else 5 if 1 <= i <= w * .4 and hsh(y // 4, i, 12) > .3 and (y < 62 or hsh(y // 3, 7) > .7) else 4
        elif w >= 3:
            v = (3, 5 if (y < 62 or hsh(y // 3, 8) > .7) else 4, 4, 2)[i] if w == 4 else (3, 4 + (hsh(y // 4, 3) > .5), 2)[i]
        else:
            v = (4, 2)[i] if w == 2 else 3 if M[y + 1, x] else 4
        if ledge[y, x]:
            v = 5 if .15 < (i + .5) / w < .6 else 4 if (i + .5) / w < .85 else 3
        elif y > 97 and y < 110:
            v = 3 if .1 < (i + .5) / w < .7 else 2      # mat dung cua bac: toi hon mat bac
        if any(x == gx + 1 and a <= y <= b for gx, a, b in GAPS[2:]):
            v = 3                               # ranh toi giua hai tia
        if 50 <= y <= 51:
            v -= 1                              # khuat duoi go
        if y >= 103:
            v -= 1 if y < 110 or hsh(x, 5) > .4 else 2  # chim dan xuong toi
        put(x, y, "blood", max(1, v), 0, 5)
    for x, y in ((48, 62), (67, 47), (67, 48), (68, 58), (68, 59), (68, 60), (68, 78), (69, 88), (69, 89)):
        if M[y, x]:
            put(x, y, "blood", 6, 0, 5)


# ---------------------------------------------------------------- suong
def draw_mist():
    BANKS = [(6, 108, 20, 3.4), (28, 113, 16, 2.0), (122, 107, 18, 3.4), (100, 112, 16, 2.0)]
    for y in range(96, 119):
        for x in range(N):
            if lay[y, x] == 5:
                continue
            d = 0
            for cx, cy, rx, ry in BANKS:
                yy = y - cy + 1.6 * math.sin(x / 9 + cy) + 3 * (vnoise(x / 8, cy, 33) - .5)
                ry2 = ry * (.6 if yy < 0 else 1.3)          # mep tren sac, duoi tan
                d = max(d, math.exp(-((x - cx) / rx) ** 2 - (yy / ry2) ** 2))
            d *= .62 + .7 * fbm(x / 15 + 4, y / 3.2, 91, 2)
            v = d * 4.6 - .9
            t = math.floor(v)
            f = (v - t - .5) / .3 + .5
            k = t + (1 if f > bay(x, y) else 0) - 1
            if k >= 0:
                put(x, y, "mist", min(3, k), 0, 6)


def despeckle(layers):
    """xoa diem mo coi: khong co hang xom 8 huong nao gan mau"""
    for _ in range(2):
        old = img.copy()
        for y in range(1, N - 1):
            for x in range(1, N - 1):
                if lay[y, x] not in layers:
                    continue
                nb = [old[y + b, x + a] for a in (-1, 0, 1) for b in (-1, 0, 1) if a or b]
                k, i = inv(old[y, x])
                if not any(inv(c)[0] == k and abs(inv(c)[1] - i) <= (0 if k != "stone" else 1) for c in nb):
                    img[y, x] = max(sorted(set(nb)), key=nb.count)


def main():
    draw_sky(); draw_clouds(); draw_far()
    draw_castle(); rim()
    draw_cliff(); draw_steps(); draw_water(); draw_mist(); despeckle((0, 1, 2, 4, 6, 7))
    draw_stars(); draw_pool(); draw_blood()
    rgb = PAL[img]
    im = Image.fromarray(rgb, "RGB")
    OUT.mkdir(parents=True, exist_ok=True)
    im.save(OUT / "logo-128.png", optimize=True)
    for co in (512, 1024):                  # phóng nguyên điểm ảnh
        im.resize((co, co), Image.NEAREST).save(OUT / f"logo-{co}.png", optimize=True)
    # 400 không chia hết cho 128: phóng 25 lần rồi thu 8 lần bằng trung bình vùng, mỗi ô lưới rộng đúng 3,125 px,
    # mép ô được làm mịn một phần điểm ảnh; phóng thẳng bằng NEAREST sẽ có cột 3 px xen cột 4 px, vùng dither bị sọc
    im.resize((3200, 3200), Image.NEAREST).reduce(8).save(OUT / "logo-400.png", optimize=True)
    sheet = Image.new("RGB", (768 + 20 * 3 + 128, 808), (13, 13, 13))
    sheet.paste(im.resize((768, 768), Image.NEAREST), (20, 20))
    y = 20
    for s in (128, 64, 48):
        sheet.paste(im.resize((s, s), Image.LANCZOS), (808, y))
        y += s + 24
    for s in (64, 48):                      # bản phóng to của cỡ nhỏ để soi
        sheet.paste(im.resize((s, s), Image.LANCZOS).resize((128, 128), Image.NEAREST), (808, y))
        y += 128 + 16
    sheet.save(OUT / "logo-xem-thu.png", optimize=True)
    if (OUT / "banner.png").exists():       # ảnh bìa 1280x640: nền đỏ đen, logo trái, chữ tiêu đề phải
        yy, xx = np.mgrid[0:640, 0:1280]
        t = np.clip(1 - np.hypot((xx - 420) / 900, (yy - 300) / 520), 0, 1)[..., None]
        nen = (np.array([6, 3, 5]) + t * np.array([34, 8, 14])).astype(np.uint8)
        bia = Image.fromarray(nen, "RGB").convert("RGBA")
        bia.paste(im.resize((512, 512), Image.NEAREST), (64, 64))
        chu = Image.open(OUT / "banner.png").convert("RGBA")
        chu = chu.resize((600, round(chu.height * 600 / chu.width)), Image.LANCZOS)
        bia.alpha_composite(chu, (624, (640 - chu.height) // 2))
        bia.convert("RGB").save(OUT / "bia-1280x640.png", optimize=True)
    print("so mau:", len(np.unique(rgb.reshape(-1, 3), axis=0)), "->", OUT)


if __name__ == "__main__":
    main()
