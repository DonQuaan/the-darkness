# Chạy TRONG máy thử: cú khựng do lưu thế giới. Chụp bản lưu mỗi 3 phút như Worker làm, đọc nhịp nặng nhất của mỗi 5 giây.
#   python3 do_luu.py <nhãn> [phút=12] [khongchup]     game tự lưu mỗi 5 phút, nên 12 phút có hai lượt; khongchup = để game tự lưu một mình
import json, re, subprocess, sys, time, urllib.request
nhan = sys.argv[1]; CHUP = "khongchup" not in sys.argv; PHUT = next((int(a) for a in sys.argv[2:] if a.isdigit()), 12)
def goi(duong, than=None):
    q = urllib.request.Request("http://127.0.0.1:8081" + duong, json.dumps(than or {}).encode(), {"x-bridge-token": "local-test-token-000000", "content-type": "application/json"})
    return json.loads(urllib.request.urlopen(q, timeout=120).read())
def r(*c): return subprocess.run(["sv.sh", "r", *c], capture_output=True, text=True).stdout
B = f"L{int(time.time()) % 1000}"
r(f"player {B} spawn at 0 150 0 facing 0 0 in minecraft:overworld in survival"); time.sleep(3)
r(f"effect give {B} minecraft:resistance infinite 4 true", f"effect give {B} minecraft:slow_falling infinite 0 true")
time.sleep(40)
t0, chup, mau, luu, n = time.time(), 0, [], [], 0
while (t := time.time() - t0) < PHUT * 60:
    if CHUP and t - chup >= 180:
        chup = t; n += 1
        p = goi("/backup/prepare", {"id": f"do-khung-{n}", "stored": []}); goi("/backup/commit", {"id": f"do-khung-{n}", "ok": True})
        luu.append((round(t), p.get("stallMs")))
    if int(t / 3) % 10 == 0: r(f"tp {B} {int(t) * 2} 150 0")  # đi chậm để có chunk mới bẩn
    mau.append((round(t), goi("/stats")["msptMax"])); time.sleep(3)
s = sorted(m for _, m in mau)
gan = lambda x: any(0 <= x - a <= 12 for a, _ in luu)
print(f"== {nhan}: {len(mau)} mau, trung vi {s[len(s) // 2]:.0f} p95 {s[int(len(s) * .95)]:.0f} max {s[-1]:.0f} ms | ban luu (giay, khung ms) {luu} | tren 80 ms ngoai luc chup: {[m for m in mau if m[1] > 80 and not gan(m[0])]} | luc chup: {[m for m in mau if m[1] > 80 and gan(m[0])]}")
r(f"player {B} kill")
