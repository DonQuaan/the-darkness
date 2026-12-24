"""Thử mod ứng viên trong máy thử (container). Cần /opt/sv.sh và /tmp/tm/lock.json (bản sao mods.lock.json).
  python3 -I /opt/thu_mod.py <tên lượt> [slug ...]      không slug = chạy gốc (làm mốc so sánh, chạy trước tiên)
Giải phụ thuộc qua Modrinth, kiểm sha512, chép vào /mods, bật server thế giới mới, đo, tắt, gỡ file đã thêm.
Không lên được hoặc sập thì chia đôi tìm mod gây lỗi. Kết quả: /tmp/tm/kq/<tên lượt>.json, .log, -config/.
"""
import hashlib, io, json, os, pathlib, re, shutil, signal, socket, subprocess, sys, time, urllib.parse, urllib.request, zipfile

VERSION = "26.4.1"
MODS, TM, DATA = pathlib.Path("/mods"), pathlib.Path("/tmp/tm"), pathlib.Path("/data")
DL, KQ, LOG = TM / "dl", TM / "kq", DATA / "ra.log"
LOCK = json.loads((TM / "lock.json").read_text(encoding="utf-8"))
DA_CO = {e[0] for e in LOCK["server"]}
CACHE = {}


def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "your-game-worker-setup/0.6"})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()


def api(path, **query):
    url = "https://api.modrinth.com/v2/" + path
    if query:
        url += "?" + urllib.parse.urlencode({k: json.dumps(v) for k, v in query.items()})
    if url not in CACHE:
        CACHE[url] = json.loads(get(url))
    return CACHE[url]


def chon_ban(project):
    for loader in ("fabric", "datapack"):
        for v in (VERSION, "26.4"):
            ds = api(f"project/{project['id']}/version", game_versions=[v], loaders=[loader])
            if ds:
                return next((x for x in ds if x["version_type"] == "release"), ds[0]), loader
    return None, None


def giai(slug):
    """Mod + phụ thuộc bắt buộc chưa có trong server. Trả (danh sách mục, ghi chú)."""
    todo, out, ghi, da = [slug], [], [], set()
    while todo:
        p = api(f"project/{todo.pop(0)}")
        if p["id"] in da:
            continue
        da.add(p["id"])
        goc = p["slug"] == slug
        if not goc and p["slug"] in DA_CO:
            continue
        if not goc and p["server_side"] == "unsupported":
            ghi.append(f"phu thuoc {p['slug']} chi chay o client, khong cai tren server")
            continue
        ver, loader = chon_ban(p)
        if not ver:
            raise LookupError(f"khong co ban {VERSION}/26.4: {p['slug']}")
        f = next((f for f in ver["files"] if f["primary"]), ver["files"][0])
        out.append({"slug": p["slug"], "ban": ver["version_number"], "loai_ban": ver["version_type"], "game_versions": ver["game_versions"],
                    "loader": loader, "file": f["filename"], "url": f["url"], "sha512": f["hashes"]["sha512"],
                    "client_side": p["client_side"], "server_side": p["server_side"]})
        for d in ver["dependencies"]:
            if d["dependency_type"] == "required":
                pid = d["project_id"] or (d["version_id"] and api(f"version/{d['version_id']}")["project_id"])
                if pid:
                    todo.append(pid)
                else:
                    ghi.append(f"phu thuoc ngoai Modrinth: {d.get('file_name')}")
    return out, ghi


def tai(muc):
    ten = muc["file"]
    if "/" in ten or "\\" in ten or not muc["url"].startswith("https://cdn.modrinth.com/"):
        raise SystemExit(f"file khong an toan: {muc['slug']}")
    dich = DL / ten
    if not (dich.is_file() and hashlib.sha512(dich.read_bytes()).hexdigest() == muc["sha512"]):
        data = get(muc["url"])
        if hashlib.sha512(data).hexdigest() != muc["sha512"]:
            raise SystemExit(f"sai ma bam: {muc['slug']}")
        dich.write_bytes(data)
    return dich


def cai(muc):
    """Chép vào /mods; datapack zip thì bọc thành jar như boc_datapack của tools/mods.py."""
    nguon = tai(muc)
    if muc["loader"] == "datapack":
        dich = MODS / f"dq-{muc['slug']}.jar"
        with zipfile.ZipFile(nguon) as vao, zipfile.ZipFile(dich, "w", zipfile.ZIP_DEFLATED) as ra:
            meta = {"schemaVersion": 1, "id": muc["slug"][:64], "version": muc["sha512"][:8], "name": muc["slug"], "environment": "*"}
            meta["environment"] = "server"
            ra.writestr(zipfile.ZipInfo("fabric.mod.json"), json.dumps(meta))
            for n in vao.namelist():
                if n.startswith("data/") and not n.endswith("/"):
                    ra.writestr(zipfile.ZipInfo(n), vao.read(n), zipfile.ZIP_DEFLATED)
    else:
        dich = MODS / muc["file"]
        if dich.exists():
            return None
        shutil.copyfile(nguon, dich)
    return dich


def phan_tich(jar):
    """Loot table rương, công trình, structure_set (spacing) trong jar, kể cả jar lồng."""
    loot, ct, bo = [], [], {}

    def quet(z):
        for n in z.namelist():
            m = re.match(r"(?:.*/)?data/([^/]+)/(loot_tables?/chests?/.+|worldgen/structure/.+|worldgen/structure_set/.+)\.json$", n)
            if m:
                ns, duong = m.groups()
                if duong.startswith("loot"):
                    loot.append(f"data/{ns}/{duong}.json")
                elif duong.startswith("worldgen/structure/"):
                    ct.append(f"{ns}:{duong[19:]}")
                else:
                    try:
                        p = json.loads(z.read(n))["placement"]
                        bo[f"{ns}:{duong[23:]}"] = {k: p[k] for k in ("type", "spacing", "separation", "frequency") if k in p}
                    except (ValueError, KeyError) as e:
                        bo[f"{ns}:{duong[23:]}"] = {"khong_doc_duoc": type(e).__name__}
            elif n.startswith("META-INF/jars/") and n.endswith(".jar"):
                quet(zipfile.ZipFile(io.BytesIO(z.read(n))))

    with zipfile.ZipFile(jar) as z:
        quet(z)
    return {"loot": sorted(set(loot)), "cong_trinh": sorted(set(ct)), "structure_set": bo}


def sv(*a, timeout=1500):
    env = {**os.environ, "PATH": "/opt:" + os.environ["PATH"]}  # sv.sh tự gọi lại chính nó theo tên
    r = subprocess.run(["bash", "/opt/sv.sh", *a], env=env, capture_output=True, text=True, timeout=timeout)
    return r.returncode, (r.stdout + r.stderr).strip()


def rcon(lenh):
    return sv("r", lenh)[1]


def doc_log():
    return LOG.read_text(encoding="utf-8", errors="replace") if LOG.exists() else ""


def da_sap():
    return bool(re.search(r"\[he-thong\] game dung|Encountered an unexpected exception|This crash report has been saved", doc_log()))


def java_pid():
    for p in pathlib.Path("/proc").iterdir():
        if p.name.isdigit():
            try:
                if (p / "comm").read_text().strip() == "java" and b"mc-monitor" not in (p / "cmdline").read_bytes():
                    return int(p.name)
            except OSError:
                continue  # tiến trình vừa kết thúc
    return None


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


def heap_mb():
    pid = java_pid()
    jcmd(pid, "GC.run")
    time.sleep(5)
    ra = jcmd(pid, "GC.heap_info")
    m = re.search(r"garbage-first heap.*?used (\d+)K", ra)
    return round(int(m[1]) / 1024) if m else "khong doc duoc: " + ra[:200]


def mspt():
    ra = rcon("tick query")
    m = re.search(r"Average time per tick: ([\d.]+)\s*ms", ra)
    return float(m[1]) if m else "khong doc duoc: " + ra[:200]


def chuan(dong):
    dong = re.sub(r"^\[\d\d:\d\d:\d\d\] ", "", dong)
    return re.sub(r"\d+", "#", dong)[:260]


def loi_log(van):
    ra = {}
    for d in van.splitlines():
        if re.search(r"/(ERROR|FATAL|WARN)\]|Exception\b|^Caused by", d):
            ra.setdefault(chuan(d), d[:400])
    return ra


def cho(dieu_kien, giay):
    het = time.time() + giay
    while time.time() < het:
        if dieu_kien():
            return True
        if da_sap():
            return False
        time.sleep(3)
    return False


def chay(slugs, giai_ra, day_du):
    """Một lần bật server với các slug. Trả dict kết quả; luôn tắt và gỡ file đã thêm."""
    them, kq = [], {"mods": slugs}
    try:
        muc = {m["slug"]: m for s in slugs for m in giai_ra[s][0]}
        ct = []
        for m in muc.values():
            f = cai(m)
            if f:
                them.append(f)
                ct += phan_tich(f)["cong_trinh"]
        t0 = time.time()
        ma, ra = sv("bat", "that", "5G")
        if ma and "CHUA LEN" in ra and not da_sap() and "Incompatible mods" not in doc_log():
            ma, ra = sv("doi")  # thế giới mới nhiều mod công trình có thể quá 5 phút
        kq.update(len_duoc=ma == 0, giay_bat=round(time.time() - t0), done=ra.splitlines()[0] if ma == 0 else None)
        if ma:
            van = doc_log()
            i = van.find("Incompatible mods")
            kq["ly_do"] = van[i:i + 2500] if i >= 0 else "\n".join(list(loi_log(van).values())[:30]) or ra[-2000:]
            return kq
        m = re.search(r"Loading (\d+) mods", doc_log())
        kq["so_mod"] = int(m[1]) if m else None
        if day_du:
            time.sleep(20)
            t0 = time.time()
            rcon("chunky world minecraft:overworld")
            rcon("chunky center 3000 3000")
            rcon("chunky radius 400")
            rcon("chunky start")
            xong = cho(lambda: "Task finished for minecraft:overworld" in doc_log(), 900)
            tk = re.findall(r"Task finished for minecraft:overworld\. Processed: ([^\n]*)", doc_log())
            kq["chunky"] = {"xong": xong, "giay": round(time.time() - t0), "ket": tk[-1] if tk else None}
            ct = sorted(set(ct))
            kq["so_cong_trinh_moi"], kq["locate"] = len(ct), {}
            for s in ct[::max(1, len(ct) // 14)][:16]:
                if da_sap():
                    break
                for dim in ("overworld", "the_nether", "the_end"):
                    r = rcon(f"execute in minecraft:{dim} run locate structure {s}")
                    toa = re.search(r"\[(-?\d+), [^,]+, (-?\d+)\]", r)
                    if toa:
                        x, z = int(toa[1]), int(toa[2])
                        rcon(f"execute in minecraft:{dim} run forceload add {x - 16} {z - 16} {x + 16} {z + 16}")
                        time.sleep(4)
                        rcon(f"execute in minecraft:{dim} run forceload remove all")
                        kq["locate"][s] = f"{dim} {x},{z}"
                        break
                else:
                    kq["locate"][s] = r[:120]
            time.sleep(45)
            if not da_sap():
                kq["heap_mb"] = heap_mb()
                kq["mspt_nghi"] = mspt()
                kq["nguoi_gia"] = rcon("player Thu spawn at 3000 120 3000 facing 0 0 in minecraft:overworld in creative")
                time.sleep(30)
                kq["mspt_co_nguoi"] = mspt()
                rcon("player Thu kill")
                time.sleep(3)
        kq["sap"] = da_sap()
        if kq["sap"]:
            kq["len_duoc"] = False
            kq["ly_do"] = "sap khi dang chay:\n" + "\n".join(list(loi_log(doc_log()).values())[-30:])
        return kq
    finally:
        kq["log_loi"] = loi_log(doc_log())
        shutil.copyfile(LOG, TM / "cuoi.log")
        sv("tat")
        for f in them:
            f.unlink()


def tim_hong(slugs, giai_ra, vet):
    """Chia đôi: trả danh sách nhóm nhỏ nhất làm server hỏng."""
    if len(slugs) == 1:
        return [slugs]
    giua, hong = len(slugs) // 2, []
    for nua in (slugs[:giua], slugs[giua:]):
        k = chay(nua, giai_ra, False)
        vet.append({"mods": nua, "len_duoc": k["len_duoc"], "ly_do": k.get("ly_do", "")[:1500]})
        if not k["len_duoc"]:
            hong += tim_hong(nua, giai_ra, vet)
    return hong or [slugs]  # hai nửa đều lên mà gộp lại hỏng: xung đột chéo


def main():
    ten, slugs = sys.argv[1], sys.argv[2:]
    DL.mkdir(parents=True, exist_ok=True)
    KQ.mkdir(parents=True, exist_ok=True)
    giai_ra, khong_giai = {}, {}
    for s in slugs:
        try:
            giai_ra[s] = giai(s)
        except (LookupError, urllib.error.HTTPError) as e:
            khong_giai[s] = str(e)
    dung = [s for s in slugs if s in giai_ra]
    kq = chay(dung, giai_ra, True)
    shutil.copyfile(TM / "cuoi.log", KQ / f"{ten}.log")
    kq["khong_giai"] = khong_giai
    kq["chi_tiet"] = {}
    for s in dung:
        muc, ghi = giai_ra[s]
        kq["chi_tiet"][s] = {"muc": muc, "ghi_chu": ghi, "jar": {m["slug"]: phan_tich(tai(m)) if m["loader"] != "datapack" else phan_tich(tai(m)) for m in muc}}
    cfg = sorted(str(p.relative_to(DATA / "config")) for p in (DATA / "config").rglob("*") if p.is_file())
    if not slugs:
        (KQ / "goc-config.txt").write_text("\n".join(cfg), encoding="utf-8")
    else:
        goc = set((KQ / "goc-config.txt").read_text(encoding="utf-8").splitlines())
        kq["config_moi"] = [c for c in cfg if c not in goc]
        for c in kq["config_moi"]:
            d = KQ / f"{ten}-config" / c
            d.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(DATA / "config" / c, d)
        for f in (DATA / "world" / "serverconfig").glob("*"):
            if f.is_file():
                d = KQ / f"{ten}-config" / "world-serverconfig" / f.name
                d.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(f, d)
        mau = json.loads((KQ / "goc.json").read_text(encoding="utf-8"))["log_loi"]
        kq["loi_moi"] = [v for k, v in kq["log_loi"].items() if k not in mau]
    if not kq["len_duoc"] and dung:
        vet = []
        kq["thu_pham"] = tim_hong(dung, giai_ra, vet)
        kq["vet_chia_doi"] = vet
    (KQ / f"{ten}.json").write_text(json.dumps(kq, ensure_ascii=False, indent=1), encoding="utf-8")
    print(json.dumps({k: kq.get(k) for k in ("len_duoc", "so_mod", "done", "heap_mb", "mspt_nghi", "mspt_co_nguoi", "chunky", "thu_pham", "khong_giai")}, ensure_ascii=False))
    for d in kq.get("loi_moi", [])[:40]:
        print(d[:250])
    if not kq["len_duoc"]:
        print(kq.get("ly_do", "")[:3000])


if __name__ == "__main__":
    main()
