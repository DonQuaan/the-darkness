# Chạy các bộ tự kiểm trên một máy thử đã dong_bo.sh, TỪNG BỘ MỘT: bộ sau chỉ bắt đầu khi bộ trước im hẳn.
#   CUM=3 python -I -X utf8 tools/maythu/tu_kiem.py h5 [im=30] [bộ...]     không ghi bộ nào = mọi bộ trừ boss và raid
#   Boss (20 phút) và raid (13 phút) để riêng mỗi bộ một máy, im=90: chạy chung với bộ khác là hỏng lẫn nhau (chúng đổi giờ, công tắc, thả quái).
#   dq15-tukiem-khu-tran cũng chạy riêng (đổi công tắc và thả quái) nên không nằm trong BO.
#   dq15-tukiem-linh-chieu cũng vậy (thả quái, đổi công tắc): chạy riêng.
#   quantri-tukiem-napthem (4 phút, có quãng im hơn 90 giây lúc đo từng lô) cũng chạy riêng, im=120.
# Trong container tệp này tự chạy lại với chữ "trong" (sv.sh bat that 8G rồi gọi lệnh qua RCON). quantri-tukiem phải chạy trước dqquai-tukiem.
import os, pathlib, re, subprocess, sys, time

BO = "quantri-tukiem quantri-tukiem-khoaten quantri-tukiem-soat quantri-tukiem-web quantri-tukiem-tenct quantri-tukiem-g4 quantri-tukiem-kho quantri-tukiem-ghep quantri-tukiem-lenh dqchung-tukiem dqduan-tukiem dqmay-tukiem dqruong-tukiem dqquai-tukiem dqtoiuu-tukiem dq15-tukiem-khu-nen dq15-tukiem-khu-banco dq15-tukiem-khu-den dq15-tukiem-khu-gop dq15-tukiem-khu dq15-tukiem-linh-nen dq15-tukiem-linh-viec dq15-tukiem-linh-suc dq15-tukiem-linh dq15-tukiem-maiam-nen dq15-tukiem-maiam-lo dq15-tukiem-maiam-hoi dq15-tukiem-maiam-chuyen dq15-tukiem-maiam-khach dq15-tukiem-maiam dq15-tukiem-cosu-nen dq15-tukiem-cosu-viet dq15-tukiem-cosu-dao dq15-tukiem-cosu-luan dq15-tukiem-cosu-chu dq15-tukiem-cosu dq15-tukiem-dathat-nen dq15-tukiem-dathat-phap dq15-tukiem-dathat-nghe dq15-tukiem-dathat-dien dq15-tukiem-dathat-hieu dq15-tukiem-dathat dq15-tukiem-cuudao-nen dq15-tukiem-cuudao-nguon dq15-tukiem-cuudao-canh dq15-tukiem-cuudao-vo dq15-tukiem-cuudao-suc dq15-tukiem-cuudao-chany dq15-tukiem-cuudao".split()


def trong(im, bo):
    def doc(): return re.sub(r"\x1b\[[0-9;]*m", "", open("/data/ra.log", encoding="utf8", errors="replace").read()).split("\n")
    print(subprocess.run(["sv.sh", "bat", "that", "8G"], capture_output=True, text=True).stdout[-200:], flush=True)
    time.sleep(30)
    for c in bo:
        n0, t0, cu, luc, k = len(doc()), time.time(), -1, time.time(), []
        subprocess.run(["sv.sh", "r", c], capture_output=True)
        while time.time() - t0 < 2700 and time.time() - luc <= im:
            time.sleep(3)
            k = [x for x in doc()[n0 - 1:] if re.search(r"\[(TuKiem|Thu|DqTuKiem)\]", x)]
            if len(k) != cu: cu, luc = len(k), time.time()
            # đã có dòng tổng kết và im thêm 9 giây thì khỏi chờ hết im: bộ đã xong
            elif time.time() - luc > 9 and any(re.search(r"XONG|TONG", x) for x in k): break
        dat = sum(bool(re.search(r"\] (web: |khoa ten: )?DAT\b", x)) for x in k)
        hong = [x for x in k if re.search(r"\bHONG\b", x) and not re.search(r"\b0 HONG|0 hong", x)]
        print(f"== {c}: {dat} dat, {len(hong)} hong, {time.time() - t0:.0f} giay {[x.split(']: ', 1)[-1] for x in k if re.search(r'XONG|TONG', x)]}", flush=True)
        if c != "quantri-tukiem-web" and not any(re.search(r"XONG|TONG", x) for x in k): print("    KHONG THAY DONG TONG KET: bộ này còn dở, chạy lại với im= lớn hơn", flush=True)
        for x in hong[:12]: print("   ", x[:400], flush=True)
    print([x[-40:] for x in doc() if "SoatMixin] lop" in x])


def ngoai(h, im, bo):
    def m(*a):
        # gọi thẳng bash của Git: chữ "bash" trơ trọi từ Python trên Windows là bash của WSL
        try: return subprocess.run([os.environ.get("GIT_BASH", r"C:\Program Files\Git\bin\bash.exe"), "tools/maythu.sh", *a], capture_output=True, text=True, encoding="utf8", errors="replace", timeout=150).stdout
        except subprocess.TimeoutExpired: return ""
    m("day", h, "tools/maythu/tu_kiem.py", "/tmp/tu_kiem.py")
    m("chay", h, f"setsid nohup python3 /tmp/tu_kiem.py trong {im} {' '.join(bo)} > /tmp/tu_kiem.out 2>&1 < /dev/null & sleep 1", "30")
    o = ""
    for _ in range(300):
        time.sleep(20)
        o = m("chay", h, "cat /tmp/tu_kiem.out; pgrep -f 'tu_kiem.p[y] trong' > /dev/null || echo HETVIEC", "30")
        if "HETVIEC" in o: break
    print(o)


a = sys.argv[1:]
if not a: sys.exit(pathlib.Path(__file__).read_text(encoding="utf8").split("\nimport")[0])
im = next((int(x[3:]) for x in a if x.startswith("im=")), 30)
if a[0] == "trong": trong(int(a[1]), a[2:])
else: ngoai(a[0], im, [x for x in a[1:] if not x.startswith("im=")] or BO)
