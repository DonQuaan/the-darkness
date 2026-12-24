"""Gộp stack của async-profiler (collapsed, -t) cho luồng game: phần trăm theo khung lớn, theo hàm mixin của từng mod, và hàm tốn nhất."""
import collections
import re
import sys

tong = 0
luong = collections.Counter()
gom = collections.Counter()  # tính cả hàm con (mỗi stack chỉ đếm một lần cho mỗi khung)
rieng = collections.Counter()
goi = collections.Counter()
for dong in open(sys.argv[1], encoding="utf8", errors="replace"):
    stack, _, so = dong.rstrip("\n").rpartition(" ")
    if not so.isdigit():
        continue
    so = int(so)
    khung = stack.split(";")
    luong[re.sub(r"[-#]?\d+", "", khung[0])] += so
    if "Server thread" not in khung[0]:
        continue
    tong += so
    rieng[khung[-1]] += so
    for k in set(khung[1:]):
        gom[k] += so
    # mod: khung sâu nhất không thuộc game, JDK hay thư viện nền
    for k in reversed(khung[1:]):
        g = re.split(r"[/.]", k)
        m = re.search(r"\$([a-z][a-z0-9_-]+)\$", k)  # hàm mixin: handler$abc000$modid$ten
        if m and k.startswith(("net/minecraft", "net.minecraft")):
            goi["mixin " + m.group(1)] += so
            break
        if k.startswith(("net/minecraft", "com/mojang", "java/", "jdk/", "it/unimi", "org/spongepowered", "com/llamalad7")) or len(g) < 3:
            continue
        goi["/".join(g[:3])] += so
        break
print("LUONG:", ", ".join(f"{k} {v}" for k, v in luong.most_common(8)))
if not tong:
    sys.exit("khong co mau cua Server thread")


def in_ra(ten, c, n, loc=lambda k: True):
    print(f"== {ten}")
    for k, v in [(k, v) for k, v in c.most_common(600) if loc(k)][:n]:
        print(f"{100 * v / tong:5.1f}%  {k[:170]}")


in_ra("mod (khung sau nhat cua mod)", goi, 25)
in_ra("ham rieng", rieng, 25)
in_ra("khung lon (gom ca ham con)", gom, 90, lambda k: gom[k] < tong * 0.97)
