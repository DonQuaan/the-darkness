"""Chạy TRONG máy thử (python3 -I /opt/kiem_loot.py): đập thử mọi phiến trong datapacks/sualoot, phiến đơn phải rơi 1, phiến đôi rơi 2."""
import glob, os, re, socket, struct, sys

s = socket.create_connection(("127.0.0.1", 25575), 20)
def goi(loai, chu):
    b = struct.pack("<ii", 7, loai) + chu.encode() + b"\0\0"; s.sendall(struct.pack("<i", len(b)) + b)
    n = struct.unpack("<i", nhan(4))[0]; return nhan(n)[8:-2].decode("utf-8", "replace")
def nhan(n):
    b = b""
    while len(b) < n:
        c = s.recv(n - len(b))
        if not c: raise SystemExit("mat RCON")
        b += c
    return b
goi(3, "thu"); r = lambda c: goi(2, c)

r("forceload add 0 0"); r("setblock 2 250 0 minecraft:chest"); r("fill 0 249 0 2 249 0 minecraft:stone")
def roi(khoi):
    x = r(f"setblock 0 250 0 {khoi} strict")
    if "Unknown" in x or "Invalid" in x or "does not" in x: return None, x
    r("data modify block 2 250 0 Items set value []")
    r("loot insert 2 250 0 mine 0 250 0 minecraft:netherite_pickaxe")
    d = r("data get block 2 250 0 Items"); r("setblock 0 250 0 minecraft:air")
    return sum(int(n) for n in re.findall(r"count: (\d+)", d)), d
hong, dem, khong = [], 0, 0
for p in sorted(glob.glob("/datapacks/sualoot/data/*/loot_table/blocks/*slab*.json")):
    ns = p.split("/")[4]; ten = os.path.basename(p)[:-5]
    ts = ("single_slab=true", "single_slab=false") if ns == "enchanted-vertical-slabs" else ("type=bottom", "type=double")
    for t, muon in zip(ts, (1, 2)):
        n, d = roi(f"{ns}:{ten}[{t}]")
        if n is None: khong += 1; hong.append((ten, t, d[:90]))
        else:
            dem += 1
            if n != muon: hong.append((ten, t, n))
print(f"thử {dem} phiến, hỏng {len(hong)} (không đặt được {khong})"); print(hong[:12]); sys.exit(bool(hong))
