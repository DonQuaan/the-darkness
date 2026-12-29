# Chạy TRONG máy thử (server đã "sv.sh bat that 8G"): một người giả đi qua đất CHƯA sinh ở ba tốc độ, đo cái giá của việc khám phá.
#   python3 do_di.py <nhãn> [giây mỗi bài, mặc định 40] [số lượt, mặc định 2] [goc=<số>]    khoảng 6 phút
# Mỗi bài in: thời gian mỗi nhịp, CPU, tầm đất đã có trước mặt; tệp JFR lấy về máy có JDK để đếm chunk sinh (jfr print --events minecraft.ChunkGeneration).
# Chạy lại đúng lệnh cũ với cùng goc= trên cùng thế giới: lần hai là đi trên đất đã sinh sẵn.
# So hai bản thì chạy cùng goc= trên hai thế giới mới cùng hạt giống: đi đúng một vùng đất.
import os, pathlib, re, signal, socket, subprocess, sys, threading, time
def jcmd(pid, lenh):
    """Giao thức attach của HotSpot (image chỉ có JRE, không có jcmd)."""
    os.setegid(1000)
    os.seteuid(1000)
    try:
        sock = pathlib.Path(f"/tmp/.java_pid{pid}")
        if not sock.exists():
            moi = pathlib.Path(f"/proc/{pid}/cwd/.attach_pid{pid}")
            moi.touch()
            os.kill(pid, signal.SIGQUIT)
            for _ in range(100):
                if sock.exists():
                    break
                time.sleep(0.2)
            moi.unlink(missing_ok=True)
        s = socket.socket(socket.AF_UNIX)
        s.settimeout(120)
        s.connect(str(sock))
        s.sendall(b"1\0jcmd\0" + lenh.encode() + b"\0\0\0")
        ra = b""
        while khuc := s.recv(65536):
            ra += khuc
        s.close()
        return ra.decode(errors="replace")
    finally:
        os.seteuid(0)
        os.setegid(0)


nhan = sys.argv[1]; so = [int(a) for a in sys.argv[2:] if a.isdigit()]
DAI, LUOT = (so + [40, 2][len(so):])[:2]
GOC = next((int(a[4:]) for a in sys.argv if a.startswith("goc=")), 30000)
def r(*c): return re.sub(r"\x1b\[[0-9;]*m", "", subprocess.run(["sv.sh", "r", *c], capture_output=True, text=True).stdout)
def pv(x, p): x = sorted(x); return x[min(len(x) - 1, int(len(x) * p))] if x else 0
B = f"D{int(time.time()) % 1000}"
java = subprocess.run("pgrep -x java | head -1", shell=True, capture_output=True, text=True).stdout.strip()
def cpu(): return sum(map(int, open(f"/proc/{java}/stat").read().rsplit(")", 1)[1].split()[11:13])) / os.sysconf("SC_CLK_TCK")
def bai(ten, toc, x, z, luot):
    for _ in range(10):
        r(f"player {B} spawn at {x} 200 {z} facing -90 0 in minecraft:overworld in survival"); time.sleep(3)
        if B in r("list"): break
    r(f"effect give {B} minecraft:resistance infinite 4 true", f"effect give {B} minecraft:slow_falling infinite 0 true", "time set noon", "weather clear", f"tp {B} {x} 200 {z}")
    time.sleep(20)  # vòng đất quanh chỗ đứng sinh xong đã
    ra = jcmd(int(java), "JFR.start name=di settings=profile minecraft.ServerTickTime#enabled=true minecraft.ChunkGeneration#enabled=true")
    if "Started" not in ra: print("JFR:", ra[:300], flush=True)
    t0, c0, tam, k = time.time(), cpu(), [], 0
    while (t := time.time() - t0) < DAI:
        X = x + toc * t; r(f"tp {B} {X:.1f} 200 {z}"); k += 1
        if k % 4 == 0:  # chunk đã nạp xa nhất phía trước, dò từng 16 khối
            co = 0
            for i in range(1, 9):
                if "passed" not in r(f"execute if loaded {int(X) + i * 16} 64 {z}").lower(): break
                co = i
            tam.append(co)
        time.sleep(max(0, 0.25 - (time.time() - t0 - t)))
    c = cpu() - c0; f = f"/tmp/di-{nhan}-{ten}-{luot}.jfr"
    jcmd(int(java), f"JFR.stop name=di filename={f}")
    return dict(ten=ten, tam=tam, cpu=100 * c / DAI, tep=f)
def chay(ten, toc, x, z, luot):
    mau, dung = [], threading.Event()
    def hoi():
        while not dung.wait(5): mau.append(re.search(r"Average time per tick: ([\d.]+)ms.*?P50: ([\d.]+)ms P95: ([\d.]+)ms P99: ([\d.]+)ms", r("tick query"), re.S))
    n0 = os.path.getsize("/data/ra.log"); th = threading.Thread(target=hoi); th.start()
    o = bai(ten, toc, x, z, luot); dung.set(); th.join()
    m = [tuple(map(float, a.groups())) for a in mau if a][4:]
    log = open("/data/ra.log", encoding="utf8", errors="replace"); log.seek(n0); tre = re.findall(r"Running (\d+)ms", log.read())
    print(f"== {nhan} {ten} {toc} khoi/giay luot {luot}: nhip tb {sum(a[0] for a in m)/len(m):.1f} p95 {max(a[2] for a in m):.0f} p99 {max(a[3] for a in m):.0f} ms | cpu {o['cpu']:.0f}% | dat truoc mat (chunk) giua {pv(o['tam'], .5)}, thap nhat {min(o['tam'])} | qua tai {tre} | {o['tep']}", flush=True)
for luot in range(1, LUOT + 1):
    for i, (ten, toc) in enumerate((("dung", 0), ("dibo", 5.6), ("elytra", 33))):
        chay(ten, toc, GOC + 4000 * luot, GOC + 1500 * i, luot)
r(f"player {B} kill"); print("HETBAI")
