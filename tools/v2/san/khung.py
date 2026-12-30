"""Khung chung của sáu sân đấu: hình bát giác, nền theo bản đồ độ cao, tường, khán đài, cửa quái, bệ hồi sinh.
Mọi khối đặt qua San.dat nên luôn đủ bốn góc xoay. Trục x, z tính từ tâm sân; y tính từ đáy hộp."""
import sys
from pathlib import Path

GOC = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(GOC / "tools" / "litematic"))
from build import Build, _xoay_pos, _xoay_state, tach  # noqa: E402

R, NUA, CAO, MANH = 44, 49, 30, 33   # bán kính đánh, nửa cạnh hộp (99 = 3 x 33), chiều cao, cạnh một mảnh
NEN = 4                              # y của lớp mặt sàn chuẩn; chân đứng ở NEN + 1
CUA, BE = (42, 0), (27, 27)          # một cửa, một bệ; ba cái kia là bản xoay
TRAN = CAO - 1
BEN = ("bedrock", "barrier", "obsidian", "crying_obsidian")   # khối mà vụ nổ của quái không phá được


def trong(x, z, r):
    return max(abs(x), abs(z)) <= r and abs(x) + abs(z) <= round(r * 2 ** .5)


_VANH = {(x, z): next((r for r in range(80) if trong(x, z, r)), 99) for x in range(NUA + 1) for z in range(NUA + 1)}


def vanh(x, z):
    """Vành bát giác nhỏ nhất chứa ô (0 là tâm)."""
    return _VANH.get((abs(x), abs(z)), 99)


def bam(a, b, giong=0):
    """Số giả ngẫu nhiên 0..99 cố định theo ô, để dựng lại luôn ra cùng một sân."""
    n = (a * 73856093 ^ b * 19349663 ^ (giong + 7) * 83492791) & 0xFFFFFFFF
    n = (n ^ n >> 13) * 1274126177 & 0xFFFFFFFF
    return (n ^ n >> 16) % 100


def doc_canh(u, v, r):
    """(cạnh thẳng?, khoảng cách tới giữa cạnh) của một ô ở vành r; u >= v >= 0."""
    return (True, v) if u >= r else (False, (u - v) // 2)


class San:
    def __init__(self, ma, ten, nen=NEN):
        self.ma, self.ten, self.nen = ma, ten, nen   # nen: độ cao mặt sàn ở rìa, nơi có cửa và bệ
        self.o = {}

    def dat(self, p, khoi, guong=False):
        """Đặt một khối ở cả bốn góc xoay; guong=True thì thêm bản soi gương (chỉ cho khối không có hướng)."""
        ten, pr = tach(khoi)
        for q in ((p, (p[0], p[1], -p[2])) if guong else (p,)):
            for k in range(4):
                self.o[_xoay_pos(q, k)] = (ten, _xoay_state(ten, pr, k))

    def xoa(self, p, guong=False):
        for q in ((p, (p[0], p[1], -p[2])) if guong else (p,)):
            for k in range(4):
                self.o.pop(_xoay_pos(q, k), None)

    def hop(self, x, y, z, khoi, guong=False):
        """Khối đặc trong ba khoảng (đầu, cuối) tính cả hai đầu."""
        for a in range(x[0], x[1] + 1):
            for b in range(y[0], y[1] + 1):
                for c in range(z[0], z[1] + 1):
                    self.dat((a, b, c), khoi, guong)

    def la(self, la, go):
        """Ghi đúng khoảng cách tới gỗ cho từng khối lá, để game không phải tự đổi lại sau khi dán."""
        bien, xong = [p for p, k in self.o.items() if k[0] == go], set()
        for d in range(1, 7):
            moi = []
            for x, y, z in bien:
                for q in ((x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)):
                    if q not in xong and self.o.get(q, ("",))[0] == la:
                        xong.add(q)
                        self.o[q] = (la, {**self.o[q][1], "distance": str(d)})
                        moi.append(q)
            bien = moi

    # ------------------------------------------------------------ nền
    def nen_san(self, cao, mat, than):
        """cao(u, v, vành) -> y của mặt sàn; mat(u, v, vành) -> khối mặt; than: khối ở vách chênh độ cao."""
        h = {}
        for x in range(-R - 1, R + 2):
            for z in range(-R - 1, R + 2):
                u, v = max(abs(x), abs(z)), min(abs(x), abs(z))
                h[x, z] = cao(u, v, vanh(u, v)) if trong(x, z, R) else self.nen
        ke = ((1, 0), (-1, 0), (0, 1), (0, -1))
        day = {(x, z): min(h[x, z], *(h.get((x + a, z + b), self.nen) for a, b in ke)) for x, z in h}
        for x in range(0, R + 1):
            for z in range(0, R + 1):
                if not trong(x, z, R):
                    continue
                u, v, y = max(x, z), min(x, z), h[x, z]
                # đá gốc xuống tới đáy của ô bên cạnh: vách hố có bị nổ thủng cũng không ra khoảng không
                for b in range(min(day[x, z], *(day[x + a, z + c] for a, c in ke)) - 1, day[x, z]):
                    self.dat((x, b, z), "bedrock")
                for b in range(day[x, z], y):
                    self.dat((x, b, z), than)
                self.dat((x, y, z), mat(u, v, vanh(u, v)))
                self.dat((x, TRAN, z), "barrier")

    # ------------------------------------------------------------ tường và khán đài
    def tuong(self, m, kieu="khan_dai"):
        """m: bảng khối (chan, tuong, cot, go, den, ghe, dem, hoc). kieu: khan_dai (ba bậc ghế) hoặc vach (vách đá gồ ghề).
        Sau lớp tường nhìn thấy luôn có một vỏ kín bằng khối BEN: quái nổ thủng tường thì trong sân vẫn không ai lọt ra."""
        n, vo = self.nen, {}
        for x in range(0, NUA):
            for z in range(0, NUA):
                r = vanh(x, z)
                if not 45 <= r <= 48:
                    continue
                u, v = max(x, z), min(x, z)
                thang, s = doc_canh(u, v, r)
                cot = s in (6, 12, 18, 19) if thang else s % 6 == 0
                thap = (u - 46.5) ** 2 + (v - 19) ** 2 <= 7
                if kieu == "vach":
                    dinh = n + 7 + (r - 45) * 2 + bam(u // 2, v // 2, r) % 4
                    for y in range(n if r == 45 else dinh - 4, dinh + 1):
                        self.dat((x, y, z), m["tuong"](u, v, y))
                    self.dat((x, dinh, z), m["den"] if bam(u, v, 5) < 7 else m["ghe"])
                    if r == 45:
                        self.dat((x, n - 1, z), "bedrock")
                        vo[x, z] = dinh
                        for y in range(dinh + 1, TRAN + 1):
                            self.dat((x, y, z), "barrier")
                    continue
                dinh = n + 8 + (r - 45 if r > 45 else 1) - 1
                if r == 45:
                    self.dat((x, n - 1, z), "bedrock")
                    for y in range(n, n + 9):
                        k = m["chan"] if y <= n + 1 else m["go"] if y in (n + 2, n + 8) else m["cot"] if cot else m["tuong"]
                        if not cot and n + 3 <= y <= n + 6:
                            k = "barrier"
                        self.dat((x, y, z), k)
                    for y in range(n + 9, TRAN + 1):
                        self.dat((x, y, z), "barrier")
                else:
                    if r == 46:
                        for y in (n - 1, n, n + 1):
                            self.dat((x, y, z), "bedrock")
                        for y in range(n + 2, n + 8):
                            self.dat((x, y, z), m["den"] if not cot and y == n + 6 and s % 3 == 0 else m["hoc"])
                    if r == 47:
                        for y in range(n + 2, n + 9):
                            self.dat((x, y, z), "bedrock")
                    self.dat((x, dinh, z), m["den"] if r == 48 and s % 5 == 2 else "obsidian" if r == 46 else m["dem"] if (s // 2) % 3 == 0 else m["ghe"])
                    if r == 48 and s % 4 < 2:
                        self.dat((x, dinh + 1, z), m["go"])
                if thap and r > 45:      # tháp đứng sau lớp vách vô hình, không đè lên vỏ
                    for y in range(n + 9 if r < 48 else n + 2, n + 15):
                        self.dat((x, y, z), m["go"] if y in (n + 8, n + 13) else m["den"] if y == n + 12 else m["cot"])
                    self.dat((x, n + 15, z), m["go"])
        for (x, z), dinh in vo.items():      # vỏ sau vách đá: cao bằng lớp vách phía trước nên không nhìn thấy
            for a, b in ((x + 1, z), (x, z + 1)):
                if vanh(a, b) == 46:
                    for y in range(n - 1, dinh + 1):
                        self.dat((a, y, b), "bedrock")

    def cua(self, m):
        """Cửa quái rộng 7 cao 7: hốc sâu hai ô, song sắt phía sau, khung nhô ra sân."""
        n = self.nen
        for z in range(-5, 6):
            for x in range(44, 49):
                for y in range(n + 1, n + 12):
                    self.xoa((x, y, z))
                if x > 44:
                    self.dat((x, n - 1, z), "bedrock")
                    self.dat((x, n, z), m["chan"])
                for y in range(n + 1, n + 11):
                    if abs(z) >= 4 or y >= n + 8:
                        self.dat((x, y, z), m["go"] if y in (n + 8, n + 10) or abs(z) == 5 else m["cot"])
                    elif x == 47:
                        self.dat((x, y, z), "iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
                if x > 45:
                    self.dat((x, n + 9, z), "bedrock")
            for y in range(n, n + 9):        # lưng cửa: hai mắt sáng trên nền đen, không nổ thủng được
                self.dat((48, y, z), "crying_obsidian" if (abs(z), y) in ((1, n + 5), (2, n + 5)) else "obsidian")
            for y, k in ((n + 9, "bedrock"), (n + 10, "bedrock"), (n + 11, "barrier")):
                self.dat((45, y, z), k)
        self.hop((46, 47), (n, n + 8), (6, 6), "bedrock", True)
        self.dat((46, n + 8, 0), m["den"])
        self.dat((44, n + 9, 0), m["den"])
        self.dat((44, n + 9, 4), m["den"], True)
        for z in (12, -12, 18, -18):
            self.dat((44, n + 7, z), m["co"] + "_wall_banner[facing=west]")

    def be(self, mat, bac, den, cot, cao=1):
        """Bệ hồi sinh 5 x 5 có bậc bốn phía, hai trụ đèn ở hai góc không che đường nhìn vào tâm."""
        n, (cx, cz) = self.nen, BE
        for i in range(-3, 4):
            for j in range(-3, 4):
                p = (cx + i, n + 1, cz + j)
                if max(abs(i), abs(j)) < 3:
                    self.dat(p, den if (i, j) == (0, 0) or abs(i) == abs(j) == 2 else mat)
                elif abs(i) == abs(j) == 3:
                    if i != j:
                        self.hop((p[0], p[0]), (n + 1, n + 3), (p[2], p[2]), cot)
                        self.dat((p[0], n + 4, p[2]), den)
                    else:
                        self.dat(p, f"{bac}[facing={'east' if i < 0 else 'west'},half=bottom,shape=outer_right,waterlogged=false]")
                else:
                    h = "east" if i == -3 else "west" if i == 3 else "south" if j == -3 else "north"
                    self.dat(p, f"{bac}[facing={h},half=bottom,shape=straight,waterlogged=false]")

    # ------------------------------------------------------------ ghi
    def moc(self):
        """Mục trong bang/san.json: ô đặt chân, tính từ góc nhỏ nhất của mảnh 0."""
        def doi(p, y, k):
            x, _, z = _xoay_pos((p[0], 0, p[1]), k)
            return [x + NUA, y, z + NUA]
        tam = max(y for (x, y, z) in self.o if x == z == 0 and y < TRAN) + 1
        return {"ten": self.ten, "tam": [NUA, tam, NUA], "ban_kinh": R,
                "cua": [doi(CUA, self.nen + 1, k) for k in range(4)], "be": [doi(BE, self.nen + 2, k) for k in range(4)]}

    def ghi(self, thu_muc):
        """Chín mảnh 33 x 30 x 33; ô trống không ghi, chỉ neo hai góc để hộp luôn đủ cỡ."""
        manh = [Build(f"{self.ma}/{i}") for i in range(9)]
        for (x, y, z), khoi in self.o.items():
            a, b = x + NUA, z + NUA
            manh[a // MANH + 3 * (b // MANH)].o[a % MANH, y, b % MANH] = khoi
        for i, b in enumerate(manh):
            for p in ((0, 0, 0), (MANH - 1, CAO - 1, MANH - 1)):
                b.o.setdefault(p, ("minecraft:air", {}))
            b.structure(Path(thu_muc) / self.ma / f"{i}.nbt", khong_khi=False)
