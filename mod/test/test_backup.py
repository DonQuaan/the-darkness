"""Kiểm sao lưu phần thay đổi trên server thử tại máy: lưu 3 lần, dựng lại ở thư mục khác, so từng tệp với bản mục lục."""
import gzip, hashlib, json, pathlib, struct, subprocess, sys, tempfile, urllib.request, zlib

JAR = sys.argv[1]
TOKEN = "local-test-token-000000"
D = pathlib.Path(tempfile.mkdtemp(prefix="quantri-"))
packs, stored = {}, []


def call(path, body, raw=False):
    r = urllib.request.Request("http://127.0.0.1:8081" + path, data=json.dumps(body).encode(), headers={"x-bridge-token": TOKEN})
    b = urllib.request.urlopen(r, timeout=300).read()
    return b if raw else json.loads(b)


def save(n, ok=True):
    i = "thu-nghiem-%02d" % n
    p = call("/backup/prepare", {"id": i, "stored": stored})
    man = call("/backup/file", {"what": "mucluc"}, True)
    assert hashlib.sha256(man).hexdigest() == p["manifestSha256"]
    assert sum(g["co"] for g in p["goi"]) == p["packBytes"]
    for so, g in enumerate(p["goi"], 1):
        b = call("/backup/file", {"what": str(so)}, True)
        assert len(b) == g["co"] and hashlib.sha256(b).hexdigest() == g["sha256"]
        if ok:
            packs[g["ten"]] = b
    call("/backup/commit", {"id": i, "ok": ok})
    if ok:
        stored[:] = p["packs"]
    print({k: p[k] for k in ("changed", "files", "size", "packBytes", "full", "stallMs", "ms")})
    return p, man


def java(man, names):
    out = pathlib.Path(tempfile.mkdtemp(dir=D))
    data = struct.pack(">q", len(man)) + man + b"".join(packs[n] for n in names)
    r = subprocess.run(["java", "-cp", JAR, "quantri.Restore", str(out)], input=data, capture_output=True)
    return r, out


def rebuild(man, names, out):
    """Dựng lại độc lập bằng Python để đối chiếu với bản Java."""
    n = 0
    cur, buf = None, b""

    def check():
        assert (out / cur[0]).read_bytes() == buf, cur[0]
        assert len(buf) == cur[1]
        assert int((out / cur[0]).stat().st_mtime * 1000 + .5) == cur[2] or abs((out / cur[0]).stat().st_mtime * 1000 - cur[2]) < 2
    for l in gzip.decompress(man).decode().splitlines():
        if l[:2] == "F " or l == "END":
            if cur:
                check()
                n += 1
            if l != "END":
                _, s, m, f = l.split(" ", 3)
                cur, buf = (f, int(s), int(m)), b""
        elif l[:2] == "B ":
            _, h, p, o, c, k = l.split(" ")
            o, c = int(o), int(c)
            x = zlib.decompress(packs[names[int(p)]][o:o + c])
            assert len(x) == int(k) and hashlib.sha256(x).hexdigest()[:32] == h
            buf += x
    return n


p1, _ = save(1)
assert p1["full"]
p2, _ = save(2)
assert not p2["full"] and p2["packBytes"] < p1["packBytes"] / 10, "lần hai phải nhỏ hơn nhiều"
call("/run", {"cmd": "setblock 0 100 0 minecraft:gold_block", "silent": True})
save(3, ok=False)  # tải lên hỏng: bản sau phải tự gom lại phần đổi
p4, man = save(4)
r, out = java(man, p4["packs"])
print(r.stdout.decode(errors="replace").strip(), r.stderr.decode(errors="replace")[-300:])
assert r.returncode == 0
print("khớp từng byte:", rebuild(man, p4["packs"], out), "tệp")
last = p4["packs"][0]
bad = bytearray(packs[last])
bad[len(bad) // 2] ^= 0xFF
packs[last] = bytes(bad)
r, _ = java(man, p4["packs"])
assert r.returncode != 0
print("gói bị hỏng 1 byte: từ chối đúng")
stored.clear()  # R2 mất gói cũ → phải tự lưu lại toàn bộ
p5, _ = save(5)
assert p5["full"]
print("DAT")
import shutil
shutil.rmtree(D)
