# python -X utf8 tools/sinh_dat.py [<chiều>:<x>:<z>:<bán kính>...]   sinh sẵn đất trên server THẬT bằng Chunky, chỉ khi vắng người.
# Có người vào thì tạm dừng (chậm nhất 10 giây), ra hết thì chạy tiếp; xong mỗi vùng thì lưu và in cỡ thế giới, thời gian lưu, nhịp server.
import json, pathlib, re, sys, time, urllib.request
G = pathlib.Path(__file__).resolve().parents[1]
KHOA = (G / ".secrets/admin-key.txt").read_text().strip()
VUNG = sys.argv[1:] or ["overworld:6:3:2000", "overworld:6:3:2500", "the_nether:0:0:1000", "overworld:6:3:3000"]

def api(p, d=None, t=60):
    r = urllib.request.Request("https://your-game-worker.your-subdomain.workers.dev.invalid" + p, data=None if d is None else json.dumps(d).encode(),
        headers={"x-admin-key": KHOA, "content-type": "application/json", "user-agent": "curl/8"})
    return json.loads(urllib.request.urlopen(r, timeout=t).read())
def lenh(c): return str(api("/api/cmd", {"cmd": c, "silent": True}).get("output"))
def noi(*a): print(time.strftime("%H:%M:%S"), *a, flush=True)
def cho_vang():
    while (s := api("/api/status"))["players"] or not s["ready"]: time.sleep(30)

for v in VUNG:
    chieu, x, z, r = v.split(":")
    cho_vang(); lenh("chunky cancel"); lenh("chunky confirm")
    for c in (f"world minecraft:{chieu}", "shape square", f"center {x} {z}", f"radius {r}", "quiet 60", "start"): ra = lenh("chunky " + c)
    noi(v, ra.replace("\n", " ")[:200]); dung = False; bd = lan = time.time(); hong = 0
    while True:
        time.sleep(10)
        try:
            co = int(re.search(r"There are (\d+)", lenh("list"))[1])
            if co and not dung: lenh("chunky pause"); dung = True; noi("co", co, "nguoi: tam dung")
            elif not co and dung: noi("vang nguoi: chay tiep", lenh("chunky continue")[:100]); dung = False
            p = lenh("chunky progress"); hong = 0
        except Exception as e:
            hong += 1; noi("loi", e)
            if hong > 30: sys.exit(1)
            continue
        if not dung and "No tasks" in p: break
        if time.time() - lan > 300: lan = time.time(); noi(p.replace("\n", " ")[:220], "|", lenh("tick query").split("\n")[2][:60])
    cho_vang(); s = api("/api/save", {}, 900); b = api("/api/backups")
    noi(f"XONG {v} sau {(time.time()-bd)/60:.1f} phut; the gioi {b['backups'][0]['size']/1e9:.2f} GB, kho {b['stored']/1e9:.1f} GB, luu {b['last']}")
