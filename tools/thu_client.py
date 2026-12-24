#!/usr/bin/env python3
"""Tải và dựng lệnh chạy client Minecraft 26.4.1 + Fabric 0.20.1 (không cửa sổ). Chỉ dùng thư viện chuẩn; chạy trong WSL/container.
  thu_client.py tai <cache>                                  tải client, thư viện, assets, Fabric (kiểm sha1)
  thu_client.py lenh <cache> <gamedir> <host:port> <tên> <ram>   in lệnh java, mỗi đối số cách nhau bằng NUL
  thu_client.py giainen <zip|mrpack> <gamedir>               xoá mods/ cũ trong gamedir rồi giải nén mods/, resourcepacks/, shaderpacks/, config/ từ gói
                                                             (.mrpack: cài như Prism: tải tệp theo modrinth.index.json, kiểm sha512, rồi chép overrides/)
  thu_client.py relay <cổng> <host:port>                     thay Cloudflare Worker khi thử: nhận WebSocket của mod duongham rồi chuyển byte tới server thử
Biến môi trường cho "lenh": DUONGHAM_URL (mặc định một địa chỉ chết, để không bao giờ nối ra ngoài), DUONGHAM_GOI (địa chỉ goi.json cục bộ), XMS (mặc định bằng <ram>), JVM_THEM (cờ JVM thêm).
"""
import asyncio, base64, hashlib, json, os, pathlib, shutil, struct, sys, urllib.request, uuid, zipfile
from concurrent.futures import ThreadPoolExecutor

MC, LOADER = "26.4.1", "0.20.1"
MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
FABRIC = f"https://meta.fabricmc.net/v2/versions/loader/{MC}/{LOADER}/profile/json"
UA = {"User-Agent": "your-game-worker-setup/0.12 (thu-client)"}


def get(url, tries=4):
    for i in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
                return r.read()
        except OSError:
            if i == tries - 1:
                raise


def tai_file(url, dst, sha1=None):
    if dst.is_file() and (sha1 is None or hashlib.sha1(dst.read_bytes()).hexdigest() == sha1):
        return False
    data = get(url)
    if sha1 and hashlib.sha1(data).hexdigest() != sha1:
        raise SystemExit(f"sai sha1: {url}")
    dst.parent.mkdir(parents=True, exist_ok=True)
    dst.write_bytes(data)
    return True


def cho_phep(rules, feats=None):
    """Quy tắc thư viện/đối số của Mojang cho Linux x86_64."""
    if not rules:
        return True
    ok = False
    for r in rules:
        hop = True
        os_ = r.get("os")
        if os_:
            hop = os_.get("name", "linux") == "linux" and os_.get("arch", "x86_64") == "x86_64" and "versionRange" not in os_
        for k, v in (r.get("features") or {}).items():
            hop = hop and (feats or {}).get(k, False) == v
        if hop:
            ok = r["action"] == "allow"
    return ok


def version_json(cache):
    return json.loads((cache / "versions" / MC / f"{MC}.json").read_text(encoding="utf-8"))


def fabric_json(cache):
    return json.loads((cache / "versions" / f"fabric-{LOADER}-{MC}.json").read_text(encoding="utf-8"))


def maven_path(name):
    g, a, v, *c = name.split(":")
    return f"{g.replace('.', '/')}/{a}/{v}/{a}-{v}" + (f"-{c[0]}" if c else "") + ".jar"


def tai(cache):
    cache.mkdir(parents=True, exist_ok=True)
    vm = json.loads(get(MANIFEST))
    entry = next(v for v in vm["versions"] if v["id"] == MC)
    vj = cache / "versions" / MC / f"{MC}.json"
    tai_file(entry["url"], vj, entry["sha1"])
    j = version_json(cache)
    c = j["downloads"]["client"]
    tai_file(c["url"], cache / "versions" / MC / f"{MC}.jar", c["sha1"])
    can = []  # (url, đích, sha1): gom lại rồi tải song song
    for lib in j["libraries"]:
        if cho_phep(lib.get("rules")):
            a = lib["downloads"]["artifact"]
            can.append((a["url"], cache / "libraries" / a["path"], a["sha1"]))
    lg = j["logging"]["client"]["file"]
    tai_file(lg["url"], cache / "assets" / "log_configs" / lg["id"], lg["sha1"])
    ai = j["assetIndex"]
    idx = cache / "assets" / "indexes" / f"{ai['id']}.json"
    tai_file(ai["url"], idx, ai["sha1"])
    objs = json.loads(idx.read_text(encoding="utf-8"))["objects"]
    full = os.environ.get("TAT_CA_ASSETS") == "1"
    bo = 0
    for name, o in objs.items():
        if not full and name.endswith(".ogg"):  # âm thanh: không có thiết bị âm thanh trong container, 400 MB vô ích
            bo += 1
            continue
        h = o["hash"]
        can.append((f"https://resources.download.minecraft.net/{h[:2]}/{h}", cache / "assets" / "objects" / h[:2] / h, h))
    f = json.loads(get(FABRIC))
    (cache / "versions" / f"fabric-{LOADER}-{MC}.json").write_text(json.dumps(f), encoding="utf-8")
    for lib in f["libraries"]:
        p = maven_path(lib["name"])
        base = lib["url"].rstrip("/") + "/" + p
        sha1 = get(base + ".sha1").decode().split()[0]
        can.append((base, cache / "libraries" / p, sha1))
    can = {c[1]: c for c in can}.values()  # hai tên asset có thể chung một tệp
    with ThreadPoolExecutor(16) as tp:
        n = sum(tp.map(lambda c: tai_file(*c), can))
    print(f"tai xong: {n} file moi, bo qua {bo} file .ogg, cache {cache}")


def lenh(cache, game, addr, ten, ram):
    j, f = version_json(cache), fabric_json(cache)
    feats = {"has_custom_resolution": True, "has_quick_plays_support": True, "is_quick_play_multiplayer": True}
    cp = []
    for lib in f["libraries"]:
        cp.append(cache / "libraries" / maven_path(lib["name"]))
    for lib in j["libraries"]:
        if cho_phep(lib.get("rules")):
            cp.append(cache / "libraries" / lib["downloads"]["artifact"]["path"])
    cp.append(cache / "versions" / MC / f"{MC}.jar")
    sub = {
        "natives_directory": str(game / "natives"), "launcher_name": "thu", "launcher_version": "1",
        "classpath": os.pathsep.join(str(p) for p in cp), "auth_player_name": ten,
        "version_name": f"fabric-loader-{LOADER}-{MC}", "game_directory": str(game), "assets_root": str(cache / "assets"),
        "assets_index_name": j["assetIndex"]["id"], "auth_uuid": str(uuid.uuid3(uuid.NAMESPACE_DNS, "OfflinePlayer:" + ten)),
        "auth_access_token": "0", "clientid": "0", "auth_xuid": "0", "version_type": "release",
        "resolution_width": "1280", "resolution_height": "720", "quickPlayPath": "quickPlay/log.json",
        "quickPlayMultiplayer": addr, "path": str(cache / "assets" / "log_configs" / j["logging"]["client"]["file"]["id"]),
    }

    def dung(args):
        out = []
        for a in args:
            if isinstance(a, dict):
                if not cho_phep(a.get("rules"), feats):
                    continue
                a = a["value"]
            for s in ([a] if isinstance(a, str) else a):
                for k, v in sub.items():
                    s = s.replace("${" + k + "}", v)
                out.append(s)
        return out
    jvm = [f"-Xmx{ram}", f"-Xms{os.environ.get('XMS', ram)}", "-XX:+UseG1GC", f"-Xlog:gc:file={game}/gc.log"]  # kiểu launcher thường: Xms=Xmx, G1
    jvm += os.environ.get("JVM_THEM", "").split()
    jvm += dung(j["arguments"]["jvm"]) + dung(f["arguments"].get("jvm", []))
    # an toàn: mod đường hầm không bao giờ nối ra ngoài trong lúc thử
    jvm += [f"-Dduongham.url={os.environ.get('DUONGHAM_URL', 'ws://127.0.0.1:9/khong-ton-tai')}",
            f"-Dduongham.goi={os.environ.get('DUONGHAM_GOI', 'http://127.0.0.1:9/khong-ton-tai.json')}",  # không bao giờ hỏi files.example.com thật
            f"-Dlog4j.configurationFile={sub['path']}"]
    args = ["java"] + jvm + [f["mainClass"]] + dung(j["arguments"]["game"]) + dung(f["arguments"].get("game", []))
    sys.stdout.write("\0".join(args))


def giainen(zip_path, game):
    n = 0
    for loai in ("mods", "resourcepacks", "shaderpacks", "config"):
        shutil.rmtree(game / loai, ignore_errors=True)
    def ghi(ten, data):
        nonlocal n
        loai = ten.split("/")[0]
        if loai not in ("mods", "resourcepacks", "shaderpacks", "config"):
            return
        dst = (game / ten).resolve()
        if (game / loai).resolve() not in dst.parents:
            raise SystemExit(f"duong dan la: {ten}")
        dst.parent.mkdir(parents=True, exist_ok=True)
        dst.write_bytes(data)
        n += 1

    with zipfile.ZipFile(zip_path) as z:
        dau = ""
        if "modrinth.index.json" in z.namelist():
            dau = "overrides/"
            kho = pathlib.Path(os.environ.get("KHO_MRPACK", "/opt/cache/mr"))

            def lay(f):
                tep = kho / f["hashes"]["sha512"][:40]
                tai_file(f["downloads"][0], tep, f["hashes"]["sha1"])
                data = tep.read_bytes()
                if hashlib.sha512(data).hexdigest() != f["hashes"]["sha512"]:
                    raise SystemExit(f"sai sha512: {f['path']}")
                return f["path"], data
            with ThreadPoolExecutor(8) as tp:
                for ten, data in tp.map(lay, json.loads(z.read("modrinth.index.json"))["files"]):
                    ghi(ten, data)
        for i in z.infolist():
            if i.filename.startswith(dau) and not i.is_dir():
                ghi(i.filename[len(dau):], z.read(i))
    print(f"da giai nen {n} tep vao {game}")


async def _ws_doc(r):
    """Đọc một khung WebSocket (máy khách luôn che mặt nạ). Trả (opcode, dữ liệu) hoặc None khi đóng."""
    try:
        h = await r.readexactly(2)
        op, ln = h[0] & 0x0F, h[1] & 0x7F
        if ln == 126:
            ln = struct.unpack(">H", await r.readexactly(2))[0]
        elif ln == 127:
            ln = struct.unpack(">Q", await r.readexactly(8))[0]
        mask = await r.readexactly(4) if h[1] & 0x80 else None
        data = bytearray(await r.readexactly(ln))
    except (asyncio.IncompleteReadError, ConnectionError):
        return None
    if mask:
        for k in range(len(data)):
            data[k] ^= mask[k & 3]
    return op, bytes(data)


def _ws_khung(op, data):
    n = len(data)
    head = bytes([0x80 | op]) + (bytes([n]) if n < 126 else b"\x7e" + struct.pack(">H", n) if n < 65536 else b"\x7f" + struct.pack(">Q", n))
    return head + data


async def _ws_ket_noi(r, w, dich):
    req = await r.readuntil(b"\r\n\r\n")
    key = next(l.split(b":", 1)[1].strip() for l in req.split(b"\r\n") if l.lower().startswith(b"sec-websocket-key"))
    acc = base64.b64encode(hashlib.sha1(key + b"258EAFA5-E914-47DA-95CA-C5AB0DC85B11").digest())
    w.write(b"HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + acc + b"\r\n\r\n")
    await w.drain()
    tr, tw = await asyncio.open_connection(*dich)

    async def len_xuong():
        while d := await tr.read(32 * 1024):
            w.write(_ws_khung(2, d))
            await w.drain()
        w.write(_ws_khung(8, b""))

    async def len_len():
        while (f := await _ws_doc(r)) is not None:
            if f[0] == 8:
                break
            if f[0] == 9:
                w.write(_ws_khung(10, f[1]))
            elif f[0] in (0, 1, 2):
                tw.write(f[1])
                await tw.drain()
    try:
        await asyncio.wait([asyncio.create_task(len_xuong()), asyncio.create_task(len_len())], return_when=asyncio.FIRST_COMPLETED)
    finally:
        tw.close()
        w.close()


def relay(cong, dich):
    host, port = dich.rsplit(":", 1)

    async def chay():
        srv = await asyncio.start_server(lambda r, w: _ws_ket_noi(r, w, (host, int(port))), "127.0.0.1", cong)
        async with srv:
            await srv.serve_forever()
    asyncio.run(chay())


if __name__ == "__main__":
    a = sys.argv[1:]
    if a[:1] == ["tai"] and len(a) == 2:
        tai(pathlib.Path(a[1]))
    elif a[:1] == ["lenh"] and len(a) == 6:
        lenh(pathlib.Path(a[1]), pathlib.Path(a[2]), a[3], a[4], a[5])
    elif a[:1] == ["relay"] and len(a) == 3:
        relay(int(a[1]), a[2])
    elif a[:1] == ["giainen"] and len(a) == 3:
        giainen(a[1], pathlib.Path(a[2]))
    else:
        raise SystemExit(__doc__)
