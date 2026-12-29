"""So hai bản của cùng các tệp vùng (.mca): khối, ánh sáng, quần xã từng ô ở mọi section của bản trước có còn y nguyên ở bản sau không.
  python3 so_vung.py <thư mục region trước> <thư mục region sau> [x1 z1 x2 z2 theo chunk]     mã 0 khi không ô khối nào khác,
  không block entity nào mất. Ánh sáng, quần xã và đồ bên trong block entity (rương, máy) khác thì chỉ in dòng LƯU Ý, mã vẫn 0, vì thế giới đang chạy
  thì chúng tự đổi. Không so entities/ và poi/.
Chỉ dùng thư viện chuẩn để chạy được trong máy thử. Chunk quá lớn nằm ở tệp .mcc bên cạnh cũng được đọc. Chunk bản sau không ghi lại (giống từng byte) được đếm riêng. Mã 2 khi không có chunk nào trong phạm vi để so."""
import collections, gzip, json, multiprocessing, os, re, struct, sys, zlib

DAI = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}
KIEU = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}


def nbt(b):
    """NBT -> dict/list; mảng số giữ nguyên bytes (so nhanh)."""
    def chu(i):
        n = b[i] << 8 | b[i + 1]
        return b[i + 2:i + 2 + n].decode("utf-8", "surrogateescape"), i + 2 + n

    def doc(k, i):
        if k in DAI:
            return struct.unpack_from(KIEU[k], b, i)[0], i + DAI[k]
        if k == 8:
            return chu(i)
        if k in (7, 11, 12):
            n = struct.unpack_from(">i", b, i)[0] * {7: 1, 11: 4, 12: 8}[k]
            return bytes(b[i + 4:i + 4 + n]), i + 4 + n
        if k == 9:
            con, n = b[i], struct.unpack_from(">i", b, i + 1)[0]
            i += 5
            ra = []
            for _ in range(n if con else 0):
                v, i = doc(con, i)
                ra.append(v)
            return ra, i
        ra = {}
        while b[i]:
            con = b[i]
            ten, i = chu(i + 1)
            ra[ten], i = doc(con, i)
        return ra, i + 1

    return doc(10, chu(1)[1])[0]


def chunk_tho(b, duong=""):
    """vùng -> {chỉ số chunk: (kiểu nén, bytes nén)}; duong: đường dẫn tệp vùng, để tìm tệp .mcc"""
    ra = {}
    for i in range(1024):
        o = int.from_bytes(b[i * 4:i * 4 + 3], "big") * 4096
        if o and o + 5 > len(b):
            raise ValueError(f"{os.path.basename(duong)}: chunk {i} nằm ngoài cuối tệp, tệp vùng bị cụt")
        if o:
            n = struct.unpack_from(">I", b, o)[0]
            k, d = b[o + 4], b[o + 5:o + 4 + n]
            if k & 128:
                rx, rz = map(int, os.path.basename(duong).split(".")[1:3])
                k, d = k & 127, open(os.path.join(os.path.dirname(duong), f"c.{rx * 32 + i % 32}.{rz * 32 + i // 32}.mcc"), "rb").read()
            ra[i] = k, d
    return ra


def giai(k, d):
    if k not in (1, 2, 3):
        raise ValueError(f"kiểu nén {k} chưa đọc được")
    return nbt(d if k == 3 else gzip.decompress(d) if k == 1 else zlib.decompress(d))


def o_khoi(hop, so=4096, it_nhat=4):
    """block_states/biomes -> danh sách tên theo ô"""
    bang = [x if isinstance(x, str) else json.dumps(x, sort_keys=True, default=repr) for x in hop["palette"]]
    if len(bang) == 1 or "data" not in hop:
        return [bang[0]] * so
    bit = max(it_nhat, (len(bang) - 1).bit_length())
    moi, che, ra = 64 // bit, (1 << bit) - 1, []
    for (v,) in struct.iter_unpack(">Q", hop["data"]):
        for _ in range(moi):
            ra.append(bang[v & che])
            v >>= bit
    return ra[:so]


def quan_xa(hop):
    """biomes -> (danh sách tên theo ô, số ô): 4.096 ô (mỗi khối một ô) từ 26.4, 64 ô (lưới 4x4x4) ở chunk ghi bằng bản cũ; section một quần xã -> ([tên], 1)"""
    n = len(hop["palette"])
    if n == 1 or "data" not in hop:
        return [hop["palette"][0]], 1
    moi = 64 // (n - 1).bit_length()
    dai = {-(-so // moi): so for so in (64, 4096)}
    so = dai.get(len(hop["data"]) // 8)
    if not so:
        raise ValueError(f"biomes {n} tên mà dài {len(hop['data'])} byte: không phải lưới 64 hay 4.096 ô")
    return o_khoi(hop, so, 1), so


def khac_quan_xa(a, b):
    """số ô khác, None khi hai bên khác lưới nên không so được"""
    (p, m), (q, n) = quan_xa(a), quan_xa(b)
    so = max(m, n)
    if min(m, n) > 1 and m != n:
        return None
    return sum(u != v for u, v in zip(p * (so // m), q * (so // n)))


def mot_vung(viec):
    truoc, sau, ten, hop = viec
    rx, rz = map(int, re.match(r"r\.(-?\d+)\.(-?\d+)\.mca$", ten).groups())
    dem, vi_du = collections.Counter(), []
    A = chunk_tho(open(os.path.join(truoc, ten), "rb").read(), os.path.join(truoc, ten))
    B = chunk_tho(open(os.path.join(sau, ten), "rb").read(), os.path.join(sau, ten)) if os.path.exists(os.path.join(sau, ten)) else {}
    for i, a in A.items():
        cx, cz = rx * 32 + i % 32, rz * 32 + i // 32
        if hop and not (hop[0] <= cx <= hop[2] and hop[1] <= cz <= hop[3]):
            continue
        if i not in B:
            dem["chunk MẤT"] += 1
            continue
        if a == B[i]:
            dem["chunk không ghi lại"] += 1
            continue
        x, y = giai(*a), giai(*B[i])
        if x.get("status", x.get("Status")) != "minecraft:full":
            dem["chunk chưa sinh xong (bỏ qua)"] += 1
            continue
        dem["chunk đã so"] += 1
        moi = {s["Y"]: s for s in y.get("sections", [])}
        for s in x.get("sections", []):
            t = moi.get(s["Y"], {})
            if "block_states" in s:
                p, q = s["block_states"], t.get("block_states")
                dem["section khối đã so"] += 1
                if q is None:
                    p, q = o_khoi(p), None
                    if any('"minecraft:air"' not in v for v in p):
                        dem["ô khối KHÁC"] += 4096
                        vi_du.append((cx, s["Y"], cz, "mất section"))
                elif p != q:
                    p, q = o_khoi(p), o_khoi(q)
                    for k, (u, v) in enumerate(zip(p, q)):
                        if u != v:
                            dem["ô khối KHÁC"] += 1
                            vi_du.append((cx * 16 + k % 16, s["Y"] * 16 + (k >> 8), cz * 16 + (k >> 4) % 16, u, v))
            if "biomes" in s and ("biomes" in t or "block_states" in s):
                k = khac_quan_xa(s["biomes"], t["biomes"]) if "biomes" in t else 4096
                dem["quần xã khác lưới, không so"] += k is None
                dem["section quần xã đã so"] += k is not None
                dem["section quần xã khác"] += bool(k)
            for den in ("SkyLight", "BlockLight"):
                if den in s:
                    dem[f"{den} đã so"] += 1
                    if den not in t:
                        dem[f"{den} section vắng ở bản sau"] += 1
                    elif s[den] != t[den]:
                        dem[f"{den} section khác"] += 1
        be = lambda c: {(e["x"], e["y"], e["z"]): e for e in c.get("block_entities", [])}
        p, q = be(x), be(y)
        dem["block entity đã so"] += len(p)
        dem["block entity mất hay đổi loại"] += sum(q.get(k, {}).get("id") != v["id"] for k, v in p.items())
        dem["block entity khác nội dung"] += sum(k in q and q[k] != v for k, v in p.items())
        dem[f"số section {len(x['sections'])} -> {len(y['sections'])}"] += 1
        for loai, v in y.get("Heightmaps", {}).items():
            dem[f"heightmap {len(x['Heightmaps'].get(loai, b'')) // 8} -> {len(v) // 8} long"] += 1
        cu = {s["Y"] for s in x["sections"] if "block_states" in s}
        for Y, s in moi.items():
            if cu and min(cu) <= Y <= max(cu) and Y not in cu and "block_states" in s and any('"minecraft:air"' not in v for v in o_khoi(s["block_states"])):
                dem["ô khối KHÁC"] += 4096
                vi_du.append((cx, Y, cz, "section mới có khối"))
        tren = max((s["Y"] for s in x["sections"] if "block_states" in s), default=0)
        for Y, s in moi.items():
            if Y > tren and "biomes" in s:
                for n in set(s["biomes"]["palette"]):
                    dem[f"quần xã trên trần cũ: {n}"] += 1
    return dem, vi_du[:5]


if __name__ == "__main__":
    truoc, sau = sys.argv[1:3]
    hop = tuple(map(int, sys.argv[3:7])) or None
    viec = [(truoc, sau, t, hop) for t in sorted(os.listdir(truoc)) if t.endswith(".mca") and os.path.getsize(os.path.join(truoc, t))]
    tong, vd = collections.Counter(), []
    with multiprocessing.Pool(min(4, len(viec) or 1)) as p:
        for d, v in p.imap_unordered(mot_vung, viec):
            tong.update(d)
            vd += v
    for k, v in sorted(tong.items()):
        print(f"{k}: {v}")
    loai = collections.Counter(v[3:] if len(v) > 4 else v[3] for v in vd)
    print("ví dụ ô khác (toạ độ không in):", loai.most_common(8))
    y = [k for k in ("section quần xã khác", "quần xã khác lưới, không so", "SkyLight section khác", "BlockLight section khác", "SkyLight section vắng ở bản sau", "BlockLight section vắng ở bản sau", "block entity khác nội dung") if tong[k]]
    if y:
        print("LƯU Ý, có khác ngoài khối:", ", ".join(f"{k} {tong[k]}" for k in y))
    if tong["ô khối KHÁC"] or tong["chunk MẤT"] or tong["block entity mất hay đổi loại"]:
        sys.exit(1)
    if not tong["chunk đã so"] + tong["chunk không ghi lại"]:
        print("KHÔNG có chunk nào để so: sai thư mục hay sai phạm vi")
        sys.exit(2)
