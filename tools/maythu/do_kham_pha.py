# Chạy TRONG máy thử (server đã "sv.sh bat that 8G", thu.py đã vá để người giả vào được): 6 người giả đứng một chỗ, 4 người đi bốn hướng 12 khối mỗi giây.
# Đo cùng một bài ở vùng đất mới và ở vùng đã sinh sẵn bằng Chunky, để biết sinh sẵn đất đỡ được bao nhiêu.
import re, subprocess, time
def r(*c): return re.sub(r"\x1b\[[0-9;]*m", "", subprocess.run(["sv.sh", "r", *c], capture_output=True, text=True).stdout)
def nghen(): return [int(x) for x in re.findall(r"Can't keep up! Is the server overloaded\? Running (\d+)ms", open("/data/ra.log", encoding="utf8", errors="replace").read())]
N, BAI = 10, [0]
def bai(ten, x, z):
    BAI[0] += 1; B = f"K{int(time.time()) % 1000}b{BAI[0]}" # tên mới mỗi bài: người giả đã chết thì không gọi lại được
    for _ in range(12): # chỗ chưa có đất thì lần gọi đầu hay hụt
        ds = r("list")
        thieu = [i for i in range(1, N + 1) if f"{B}x{i}," not in ds + "," and not re.search(rf"{B}x{i}\b", ds)]
        if not thieu: break
        for i in thieu: r(f"player {B}x{i} spawn at {x + i * 3} 200 {z} facing 0 0 in minecraft:overworld in survival")
        time.sleep(8)
    if thieu: return print(f"== {ten}: BO, thieu nguoi gia {thieu}", flush=True)
    for i in range(1, N + 1): r(f"effect give {B}x{i} minecraft:resistance infinite 4 true", f"effect give {B}x{i} minecraft:slow_falling infinite 0 true", f"effect give {B}x{i} minecraft:saturation infinite 0 true")
    r("time set day"); time.sleep(60) # đất quanh chỗ đứng sinh xong đã
    r("tick query"); n0, so, t0, k = len(nghen()), [], time.time(), 0
    while (t := time.time() - t0) < 100:
        d = int(t * 12); k += 1
        r(*[f"tp {B}x{i} {x + dx * d} 200 {z + dz * d}" for i, (dx, dz) in enumerate(((1, 0), (-1, 0), (0, 1), (0, -1)), 1)])
        if k % 5 == 0:
            m = re.search(r"Average time per tick: ([\d.]+)ms.*?P95: ([\d.]+)ms P99: ([\d.]+)ms", r("tick query"), re.S)
            if m: so.append(tuple(map(float, m.groups())))
        time.sleep(max(0, 1 - (time.time() - t0 - t)))
    g = nghen()[n0:]
    tb = sorted(a for a, _, _ in so)
    print(f"== {ten}: {len(so)} mau, mspt trung binh {sum(tb)/len(tb):.1f}, mau nang nhat {tb[-1]:.1f}, P99 cao nhat {max(c for _, _, c in so):.0f} ms, khung {len(g)} lan {g}", "|", r("list").strip()[:60], flush=True)
    for i in range(1, N + 1): r(f"player {B}x{i} kill")
    time.sleep(20)
r("chunky world minecraft:overworld", "chunky shape square", "chunky center 0 0", "chunky radius 1500", "chunky quiet 60"); t = time.time(); print(r("chunky start").strip()[:150], flush=True)
while "No tasks" not in r("chunky progress"): time.sleep(5)
print(f"sinh san xong sau {time.time() - t:.0f} giay", flush=True); time.sleep(30)
for luot in (1, 2, 3):
    bai(f"dat moi, luot {luot}", 20000 + 6000 * luot, int(time.time()) % 9000 * 20 - 90000) # chỗ khác nhau mỗi lần chạy
    bai(f"da sinh san, luot {luot}", 0, 0)
print("HETBAI")
