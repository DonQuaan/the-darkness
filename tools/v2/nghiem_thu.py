"""Nghiệm thu gói việc: chạy đúng các lệnh trong xong_khi của từng gói, in bảng đạt, hỏng.

python -X utf8 tools/v2/nghiem_thu.py <mã gói>...      vài gói
python -X utf8 tools/v2/nghiem_thu.py --dot 1           cả một đợt
python -X utf8 tools/v2/nghiem_thu.py --tep ds.txt      mỗi dòng một mã
Thêm --xem <mã> để in nguyên gói (cho người làm gói đọc việc của mình).
Thêm --json <tệp> để ghi kết quả ra tệp. Mã thoát 0 khi mọi gói đạt.
"""
import concurrent.futures as cf
import json, os, pathlib, re, subprocess, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
DS = json.loads((GOC / "tai-lieu/v2.0/nuoc-rut/goi-viec.json").read_text("utf-8"))
THEO_MA = {g["ma"]: g for g in DS}


def tim_bash():
    """Git Bash, không phải bash của WSL trong System32."""
    for d in os.environ.get("PATH", "").split(os.pathsep):
        f = pathlib.Path(d) / "bash.exe"
        if "system32" not in d.lower() and "windowsapps" not in d.lower() and f.is_file():
            return str(f)
    return "bash"


BASH = tim_bash()


def lenh_cua(g):
    """Trả [(lệnh, [chuỗi phải có trong đầu ra])] theo từng vế của xong_khi."""
    ra = []
    for ve in g["xong_khi"].split(";"):
        ls = re.findall(r"`((?:bash|python) [^`]+)`", ve)
        if not ls:
            continue
        mong = [m for m in re.findall(r"'([^']+)'", ve) if re.search(r"DAT|ĐẠT", m)]
        for x in ls:
            ra.append((x, mong))
    return ra


def chay(ma):
    g = THEO_MA.get(ma)
    if g is None:
        return {"ma": ma, "dat": False, "ly_do": "không có gói"}
    co = False
    for t in g["tep_ghi"]:
        f = GOC / t
        if f.is_file() or (f.is_dir() and any(f.rglob("*"))) or (f.parent.is_dir() and any(f.parent.glob(f.name + "*"))):
            co = True
            break
    if not co:
        return {"ma": ma, "dat": False, "ly_do": "chưa có tệp nào trong tep_ghi"}
    for x, mong in lenh_cua(g):
        try:
            r = subprocess.run([BASH, "-c", x], cwd=GOC, capture_output=True, timeout=900)
        except subprocess.TimeoutExpired:
            return {"ma": ma, "dat": False, "ly_do": "quá giờ: " + x}
        ra = (r.stdout + r.stderr).decode("utf-8", "replace")
        dong = [d for d in ra.strip().splitlines() if d.strip()]
        cuoi = dong[-1].strip() if dong else ""
        if r.returncode != 0:
            return {"ma": ma, "dat": False, "ly_do": f"mã thoát {r.returncode}: {x} | {cuoi[:200]}"}
        for m in mong:
            if m not in ra:
                return {"ma": ma, "dat": False, "ly_do": f"thiếu '{m}': {x} | {cuoi[:200]}"}
        if re.search(r"kiem_ma\.py", x) and not re.search(r"\b0 lỗi", ra):
            return {"ma": ma, "dat": False, "ly_do": f"kiem_ma còn lỗi | {cuoi[:200]}"}
    return {"ma": ma, "dat": True, "ly_do": ""}


def main():
    a = sys.argv[1:]
    if "--xem" in a:
        g = THEO_MA.get(a[a.index("--xem") + 1])
        if g is None:
            print("không có gói")
            return 2
        for k in ("ma", "ten", "dot", "cap", "phu_thuoc"):
            print(f"{k}: {g[k]}")
        print("tep_ghi (chỉ được ghi các tệp này):")
        for t in g["tep_ghi"]:
            print("  " + t)
        print("doc_truoc:")
        for t in g["doc_truoc"]:
            print("  " + t)
        print("viec:\n" + g["viec"])
        print("xong_khi:\n" + g["xong_khi"])
        return 0
    ra_json = None
    if "--json" in a:
        ra_json = a[a.index("--json") + 1]
        del a[a.index("--json"):a.index("--json") + 2]
    ma = []
    if "--dot" in a:
        d = int(a[a.index("--dot") + 1])
        ma = [g["ma"] for g in DS if g["dot"] == d]
    elif "--tep" in a:
        ma = [x.strip() for x in pathlib.Path(a[a.index("--tep") + 1]).read_text("utf-8").split() if x.strip()]
    else:
        ma = [x for x in a if not x.startswith("--")]
    with cf.ThreadPoolExecutor(8) as ex:
        kq = list(ex.map(chay, ma))
    for k in kq:
        print(("DAT   " if k["dat"] else "HONG  ") + k["ma"] + ("" if k["dat"] else "  <- " + k["ly_do"]))
    dat = sum(1 for k in kq if k["dat"])
    print(f"NGHIEM THU: {dat} dat, {len(kq) - dat} hong, tren {len(kq)} goi")
    if ra_json:
        pathlib.Path(ra_json).write_text(json.dumps(kq, ensure_ascii=False, indent=1), "utf-8")
    return 0 if dat == len(kq) else 1


if __name__ == "__main__":
    sys.exit(main())
