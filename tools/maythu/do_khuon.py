# Chạy TRONG máy thử: server đứng bao lâu khi đi tới đất mới có công trình kiểu cũ, bật và tắt kho khuôn (công tắc toiuu.khuon, toiuu.phong).
#   python3 do_khuon.py [x=40000] [z=40000] [số cặp lượt=2]     khoảng 5 phút mỗi cặp; cần /khuon/khuon.zip (xem khuon/HUONG-DAN.txt)
# Mỗi lượt dựng lại thế giới cùng hạt giống, 3 người giả bay ba hướng 20 khối mỗi giây trong 60 giây.
import re, subprocess, sys, time
so = [int(a) for a in sys.argv[1:]]; X, Z, CAP = (so + [40000, 40000, 2][len(so):])[:3]
def r(*c): return re.sub(r"\x1b\[[0-9;]*m", "", subprocess.run(["sv.sh", "r", *c], capture_output=True, text=True).stdout)
def tre(): return [int(x) for x in re.findall(r"Running (\d+)ms or", open("/data/ra.log", encoding="utf8", errors="replace").read())]
for luot in range(CAP * 2):
    viec = ("bat", "tat")[(luot + luot // 2) % 2]  # bat tat tat bat: thứ tự không nghiêng về bên nào
    subprocess.run(["sv.sh", "bat", "that", "8G"], capture_output=True); r(f"congtac toiuu.khuon {viec}", f"congtac toiuu.phong {viec}"); time.sleep(30)
    B = f"B{int(time.time()) % 1000}x"; n0 = len(tre()); so = []
    for i in range(3): r(f"player {B}{i} spawn at {X + i * 3} 200 {Z} facing 0 0 in minecraft:overworld in survival")
    time.sleep(25)
    for i in range(3): r(f"effect give {B}{i} minecraft:resistance infinite 4 true", f"effect give {B}{i} minecraft:slow_falling infinite 0 true")
    t0 = time.time()
    while (t := time.time() - t0) < 60:
        d = int(t * 20); r(*[f"tp {B}{i} {X + a * d} 200 {Z + b * d}" for i, (a, b) in enumerate(((1, 0), (-1, 0), (0, 1)))])
        m = re.search(r"P95: ([\d.]+)ms P99: ([\d.]+)ms", r("tick query")); so += [(float(m[1]), float(m[2]))] if m else []
        time.sleep(max(0, 1 - (time.time() - t0 - t)))
    time.sleep(10); r("list")
    print(f"== khuon {viec}: dung {sorted(tre()[n0:], reverse=True)} ms | P95 giua {sorted(a for a, _ in so)[len(so) // 2]:.0f}, cao nhat {max(a for a, _ in so):.0f} ms, P99 cao nhat {max(b for _, b in so):.0f} ms | {r('dq15-khuon').strip()}", flush=True)
print("HETKHUON")
