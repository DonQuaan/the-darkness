"""Thử so_vung.py trên tệp vùng tự dựng: mỗi ca đổi đúng một thứ rồi xem mã thoát và dòng in ra.
  python -I -X utf8 tools/maythu/thu_so_vung.py      mã 0 là đạt"""
import copy, pathlib, struct, subprocess, sys, tempfile, zlib

CU = pathlib.Path(__file__).with_name("so_vung.py")


def nbt(v):
    """giá trị -> (kiểu, bytes). int là TAG_Int, bytes là TAG_Long_Array, bytearray là TAG_Byte_Array"""
    if isinstance(v, int):
        return 3, struct.pack(">i", v)
    if isinstance(v, str):
        return 8, struct.pack(">H", len(v.encode())) + v.encode()
    if isinstance(v, bytes):
        return 12, struct.pack(">i", len(v) // 8) + v
    if isinstance(v, bytearray):
        return 7, struct.pack(">i", len(v)) + bytes(v)
    if isinstance(v, list):
        con = [nbt(x) for x in v]
        return 9, bytes([con[0][0] if con else 0]) + struct.pack(">i", len(con)) + b"".join(x for _, x in con)
    return 10, b"".join(bytes([nbt(x)[0]]) + nbt(k)[1] + nbt(x)[1] for k, x in v.items()) + b"\0"


def bang(ten, o):
    """palette + data như game ghi: mỗi long chứa số ô nguyên"""
    bit = max(4 if isinstance(ten[0], dict) else 1, (len(ten) - 1).bit_length())
    moi = 64 // bit
    return {"palette": ten, "data": b"".join(struct.pack(">Q", sum(x << bit * i for i, x in enumerate(o[k:k + moi]))) for k in range(0, len(o), moi))}


def tep(thu_muc, chunk, cut=False):
    thu_muc.mkdir()
    dau, than = bytearray(8192), b""
    for i, c in enumerate(chunk):
        z = zlib.compress(b"\x0a\0\0" + nbt(c)[1])
        k = struct.pack(">I", len(z) + 1) + b"\x02" + z
        k = k.ljust(-(-len(k) // 4096) * 4096, b"\0")
        dau[i * 4:i * 4 + 4] = (2 + len(than) // 4096).to_bytes(3, "big") + bytes([len(k) // 4096])
        than += k
    (thu_muc / "r.0.0.mca").write_bytes(bytes(dau) + (b"" if cut else than))


KHOI, SINH = [{"Name": "minecraft:air"}, {"Name": "minecraft:stone"}], ["minecraft:plains", "minecraft:desert"]
o = [i % 2 for i in range(4096)]
GOC = {"DataVersion": 5141, "Status": "minecraft:full", "LastUpdate": 1, "Heightmaps": {"WORLD_SURFACE": bytes(37 * 8)},
       "sections": [{"Y": 0, "block_states": bang(KHOI, o), "biomes": bang(SINH, o), "SkyLight": bytearray(2048)}],
       "block_entities": [{"id": "minecraft:chest", "x": 1, "y": 2, "z": 3, "Lock": "a"}]}


def doi(ham):
    c = copy.deepcopy(GOC)
    c["LastUpdate"] = 2  # khác byte để chunk được so thật
    ham(c, c["sections"][0])
    return [c]


def mot_o(n):
    p = o[:]
    p[n] ^= 1
    return p


CA = [  # tên, bản sau, mã phải ra, chữ phải có, chữ không được có
    ("y hệt từng byte", [GOC], 0, "chunk không ghi lại: 1", "LƯU Ý"),
    ("chỉ khác LastUpdate", doi(lambda c, s: 0), 0, "section quần xã đã so: 1", "LƯU Ý"),
    ("một ô khối", doi(lambda c, s: s.update(block_states=bang(KHOI, mot_o(4000)))), 1, "ô khối KHÁC: 1", None),
    ("một ô quần xã trong 64 ô đầu", doi(lambda c, s: s.update(biomes=bang(SINH, mot_o(5)))), 0, "section quần xã khác: 1", None),
    ("một ô quần xã ngoài 64 ô đầu", doi(lambda c, s: s.update(biomes=bang(SINH, mot_o(4000)))), 0, "section quần xã khác: 1", None),
    ("cùng quần xã, bảng tên đảo thứ tự", doi(lambda c, s: s.update(biomes=bang(SINH[::-1], [1 - x for x in o]))), 0, "section quần xã đã so: 1", "LƯU Ý"),
    ("quần xã lưới cũ 64 ô", doi(lambda c, s: s.update(biomes=bang(SINH, o[:64]))), 0, "quần xã khác lưới, không so: 1", "section quần xã khác: 1"),
    ("cả section thành một quần xã", doi(lambda c, s: s.update(biomes={"palette": SINH[:1]})), 0, "section quần xã khác: 1", None),
    ("một byte ánh sáng", doi(lambda c, s: s.update(SkyLight=bytearray(2047) + b"\x01")), 0, "SkyLight section khác: 1", None),
    ("mất block entity", doi(lambda c, s: c.update(block_entities=[])), 1, "block entity mất hay đổi loại: 1", None),
    ("đồ trong rương khác", doi(lambda c, s: c["block_entities"][0].update(Lock="b")), 0, "block entity khác nội dung: 1", None),
    ("mất section có khối", doi(lambda c, s: c.update(sections=[])), 1, "ô khối KHÁC: 4096", None),
    ("mất chunk", [], 1, "chunk MẤT: 1", None),
    ("tệp vùng cụt", None, 1, "tệp vùng bị cụt", None),
]

if __name__ == "__main__":
    hong = 0
    with tempfile.TemporaryDirectory() as t:
        t = pathlib.Path(t)
        tep(t / "truoc", [GOC])

        def chay(ten, sau, ma, co, khong, *pham_vi):
            p = subprocess.run([sys.executable, "-I", "-X", "utf8", str(CU), str(t / "truoc"), str(sau), *pham_vi], capture_output=True, text=True, encoding="utf8", timeout=60)
            ra = p.stdout + p.stderr
            ok = p.returncode == ma and co in ra and (not khong or khong not in ra)
            print("đạt " if ok else "HỎNG", ten, "" if ok else f"mã {p.returncode}\n{ra}")
            return not ok

        for i, (ten, chunk, ma, co, khong) in enumerate(CA):
            tep(t / str(i), chunk if chunk is not None else [GOC], cut=chunk is None)
            hong += chay(ten, t / str(i), ma, co, khong)
        hong += chay("phạm vi không có chunk nào", t / "0", 2, "KHÔNG có chunk nào", None, "9", "9", "9", "9")
    print(hong, "ca hỏng")
    sys.exit(hong > 0)
