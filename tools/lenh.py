# python -X utf8 tools/lenh.py "<lệnh>"... : chạy lệnh trên server THẬT, in trả lời. Khoá đọc từ .secrets, không in ra.
import json, sys, urllib.request, pathlib
G = pathlib.Path(__file__).resolve().parents[1]
KHOA = (G / ".secrets/admin-key.txt").read_text().strip()
for c in sys.argv[1:]:
    r = urllib.request.Request("https://your-game-worker.your-subdomain.workers.dev.invalid/api/cmd", data=json.dumps({"cmd": c, "silent": True}).encode(), headers={"x-admin-key": KHOA, "content-type": "application/json", "user-agent": "curl/8"})
    print(">", c, "|", json.loads(urllib.request.urlopen(r, timeout=60).read()).get("output"))
