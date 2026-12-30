"""Dựng khuôn công trình 2.0.
  python -I -X utf8 tools/v2/congtrinh/lam.py <mã mặt bằng>...        dựng cả 7 biến thể
  python -I -X utf8 tools/v2/congtrinh/lam.py o01_3 --khong-anh       dựng một biến thể, bỏ phần vẽ ảnh
Đọc mod/res/dq2/congtrinh/<mã>_*.json, ghi mod/res/data/thapdem/structure/<mã>_<n>.nbt (nhiều mảnh thì <mã>_<n>/<i>.nbt), ghi lại "moc", "kich_thuoc"
(cùng "chim" khi có lớp nằm dưới mặt đất, "giay_thoat" khi kiểu hiem cần hơn 60 giây mới chạy ra kịp) vào JSON, giữ nguyên trường khác. Ảnh ra .ai-tmp/goi/mat-bang-<mã>/: <mã>_<n>.png chiếu nghiêng từ hai góc,
<mã>_<n>_cat.png mặt cắt dọc giữa. Chạy lại ra byte giống hệt."""
import json
import pathlib
import re
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from nen import GOC, KHI, Loi, cat, chim, cong, dung_mot, giay_thoat, loai, loi_ma, nap_mat_bang, ngan, ten_tep  # noqa: E402

CT = GOC / "mod/res/dq2/congtrinh"

# Màu gần đúng của khối để xem ảnh, dò theo thứ tự: mẩu tên đầu tiên khớp thì lấy.
MAU = [(m, tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))) for m, h in (x.split() for x in """
soul_lantern 5fe0e0|copper_lantern e8b070|sea_lantern cfe8e0|jack_o ffa030|lantern ffc860|glowstone ffd070|shroomlight ffa050|ochre_frog ffe9a0|verdant_frog d8f5c0|pearlescent f3dcf0
torch ffd060|candle f0e0b0|fire ff8020|lava ff6a10|magma a04010|water 3f66d0|chest a8742a|jigsaw ff00ff|gilded_black 8a6a30|glazed c0a060
mossy_stone 6d7a5a|mossy_cob 68785a|moss 5a7030|cracked_stone 747474|chiseled_stone 868686|stone_brick 7c7c7c|deepslate_tile 3a3a40|polished_deep 4a4a50|cobbled_deep 505056|deepslate 48484e
tuff 6c6f66|blackstone 2f2a33|smooth_basalt 48484c|basalt 56565c|red_nether 480a0c|nether_wart 780a0a|nether 321a1e|red_sandstone bb6a26|red_terra 8f3d2e|orange_terra a25426
yellow_terra ba8523|brown_terra 4d3324|gray_terra 3a2a24|light_blue_terra 71708a|magenta_terra 96586d|terracotta 98603f|sandstone d9cda0|mud_brick 8a6a50|packed_mud 8f6c50|mud 3d3a3e
dark_prismarine 345c4c|prismarine_brick 64ac9e|prismarine 64988e|wet_sponge abb046|dead_ 837b76|quartz ece6df|polished_calcite dcdcd4|calcite e0e1dc|diorite c2c2c4|andesite 888a88|granite 95675a
purpur aa7eaa|end_stone dcdfa0|crying_obs 2a0a50|obsidian 120c1c|amethyst 8a62c0|snow f2fafa|chiseled_packed 9cc0f0|packed_ice 8db4f8|blue_ice 74a8fa|ice a0c4ff
oxidized 52a284|weathered 6c9a70|exposed a27e68|raw_copper 9a6a4e|copper c06c50|cinnabar a83a32|sulfur d8c84a|iron_chain 3e4250|iron b8b8b8|brick 97604f|cobble 808080|bone e4e0c8|hay b89a20
coarse_dirt 77553b|dirt 86603f|mushroom 96745a|stripped_spruce 74583a|stripped_dark 48361f|stripped_mang 77372e|spruce 735431|dark_oak 43291a|mangrove 763631|oak a2824e|roots 5a4630
light_blue_stained 6699d8|cyan_stained 4c7f99|orange_stained d87f33|purple_stained 7f3fb2|tinted_glass 2c2631|glass cfe6ea|light_blue_wool 3aafd9|light_gray_wool 8e8e86|black_wool 15151a
red_carpet a02822|brown_carpet 72482a|white_carpet e8ecec|ladder 7c6136|bookshelf 8a6a40|stripped_acacia ae5d3c|birch_planks c0af79|lightning_rod c06c50|cauldron 4a4a4c|bell e0b040|cobweb e4e9ea|lectern a9834e|decorated_pot 8c4a38
crafting_table 7a4e2c|flower_pot 7c4536|furnace 6c6c6c|raw_gold ddaa2f|coal_block 121212|end_rod f0e8e0|rail 8a7a62|white_wool e8ecec|red_wool a02822|gray_concrete 7d7d73|crimson 6a3448|warped 2b6c64|cactus 587f2b|leaves 4a7a28|vine 4a7a28|grass 6a9a40|air ffffff|stone 7e7e7e""".replace("\n", "|").strip("|").split("|"))]
_MAU: dict = {}


def mau(khoi):
    n = ngan(khoi[0])
    if n not in _MAU:
        _MAU[n] = next((c for m, c in MAU if m in n), (200, 80, 200))
    return _MAU[n]


def _dam(c, s, them=0):
    return tuple(max(0, min(255, int(v * s + them))) for v in c)


def _ho(k, p):
    """Mặt nào của ô này nhìn thấy được: ô bên cạnh không phải khối đặc."""
    return not k.dac(p)


def anh_nghieng(k, tep):
    """Chiếu nghiêng (isometric) nhìn từ đông nam và từ tây bắc, đặt cạnh nhau."""
    from PIL import Image, ImageDraw
    lo, co = k.goc()
    nx, ny, nz = co
    a, b, h = 8, 4, 9  # nửa rộng, nửa cao của mặt thoi, chiều cao khối (điểm ảnh)
    rong, cao = (nx + nz) * a + 40, (nx + nz) * b + ny * h + 40
    im = Image.new("RGB", (rong * 2, cao), (196, 214, 232))
    ve = ImageDraw.Draw(im)
    for mat in (0, 1):
        ox, oy = mat * rong + nz * a + 20, ny * h + 20
        nen = [(ox - nz * a, oy + nz * b), (ox, oy), (ox + nx * a, oy + nx * b), (ox + (nx - nz) * a, oy + (nx + nz) * b)]
        ve.polygon(nen, fill=(150, 170, 128))
        ds = []
        for p, khoi in k.o.items():
            if khoi == KHI:
                continue
            x, y, z = p[0] - lo[0], p[1] - lo[1], p[2] - lo[2]
            if mat:
                x, z = nx - 1 - x, nz - 1 - z
            s = -1 if mat else 1
            tren, phai, trai = _ho(k, cong(p, (0, 1, 0))), _ho(k, cong(p, (s, 0, 0))), _ho(k, cong(p, (0, 0, s)))
            if tren or phai or trai:
                ds.append((x + z, y, x, z, khoi, tren, phai, trai, p))
        for _, y, x, z, khoi, tren, phai, trai, p in sorted(ds, key=lambda t: (t[0], t[1], t[2])):
            c, lo_k = mau(khoi), loai(khoi)
            if lo_k in ("dac", "hai", "nuoc"):
                day, cao_k = 1.0, 0.8 if khoi[0].endswith("_stairs") else 1.0
            elif lo_k == "nua":
                day, cao_k = 1.0, 0.5
            else:
                day, cao_k = 0.45, 0.9 if lo_k == "cao" else 0.6
            cx, cy = ox + (x - z) * a, oy + (x + z + 1) * b - y * h
            da, db, dh = a * day, b * day, h * cao_k
            u = cy - dh
            sang = 0.92 + 0.08 * ((p[0] * 7 + p[1] * 13 + p[2] * 5) % 5) / 4
            toi = 0.72 + 0.28 * min(1.0, (y + 3) / 10)
            if phai:
                ve.polygon([(cx + da, u), (cx, u + db), (cx, cy + db), (cx + da, cy)], fill=_dam(c, 0.62 * sang * toi))
            if trai:
                ve.polygon([(cx - da, u), (cx, u + db), (cx, cy + db), (cx - da, cy)], fill=_dam(c, 0.78 * sang * toi))
            if tren:
                ve.polygon([(cx, u - db), (cx + da, u), (cx, u + db), (cx - da, u)], fill=_dam(c, sang * (0.8 + 0.2 * toi)))
    im.save(tep)


def anh_cat(k, tep):
    """Mặt cắt dọc giữa, hai hình: cắt ngang z giữa nhìn về bắc, cắt x giữa nhìn về tây. Khối bị cắt viền đen; phía sau nhạt dần theo độ xa;
    chấm trắng là điểm việc trong khoảng nhìn, nền xanh nhạt là không khí thật đã ghi, nền xám là ô để nguyên thế giới."""
    from PIL import Image, ImageDraw
    lo, co = k.goc()
    o = 12
    im = Image.new("RGB", ((co[0] + co[2] + 3) * o, (co[1] + 2) * o), (170, 170, 170))
    ve = ImageDraw.Draw(im)
    cot = 0
    for ngang, sau in ((0, 2), (2, 0)):
        giua = lo[sau] + co[sau] // 2
        for i in range(co[ngang]):
            for y in range(co[1]):
                x0, y0 = (cot + 1 + i) * o, (co[1] - y) * o
                q = [0, lo[1] + y, 0]
                q[ngang] = lo[ngang] + i
                for d in range(co[sau]):
                    q[sau] = giua - d
                    if q[sau] < lo[sau]:
                        break
                    khoi = k.o.get(tuple(q))
                    if khoi and khoi != KHI:
                        c = mau(khoi)
                        f = max(0.35, 1 - d / 40)
                        c = tuple(int(v * f + w * (1 - f)) for v, w in zip(c, (205, 222, 238))) if d else c
                        w = 0 if loai(khoi) in ("dac", "nuoc", "hai") else 3
                        hop = [x0 + w, y0 + (o // 2 if loai(khoi) == "nua" else w), x0 + o - 1 - w, y0 + o - 1]
                        ve.rectangle(hop, fill=c, outline=(20, 20, 20) if d == 0 else None)
                        break
                else:
                    khoi = None
                if not khoi or khoi == KHI:
                    q[sau] = giua
                    if k.o.get(tuple(q)) == KHI:
                        ve.rectangle([x0, y0, x0 + o - 1, y0 + o - 1], fill=(205, 222, 238))
        for ds in k.mocs.values():
            for p in ds:
                if p[sau] <= giua:
                    x0, y0 = (cot + 1 + p[ngang] - lo[ngang]) * o, (co[1] - p[1] + lo[1]) * o
                    ve.ellipse([x0 + 3, y0 + 3, x0 + o - 4, y0 + o - 4], fill=(255, 255, 255), outline=(200, 30, 30))
        cot += co[ngang] + 1
    im.save(tep)


def ghi_json(tep, o):
    """Giữ thứ tự trường cũ, mảng số viết gọn trên một dòng."""
    chu = json.dumps(o, ensure_ascii=False, indent=1)
    chu = re.sub(r"\[\s+(-?[\d.]+(?:,\s+-?[\d.]+)*)\s+\]", lambda m: "[" + re.sub(r"\s+", " ", m[1]) + "]", chu)
    tep.write_text(chu + "\n", "utf-8", newline="\n")


def lam(ma, m, anh=True):
    tep = CT / f"{ma}.json"
    o = json.loads(tep.read_text("utf-8"))
    k = dung_mot(m, ma, o)
    lo, co = k.goc()
    ds_manh = cat(k, ma)
    dich = ten_tep(ma, len(ds_manh))
    cu = {*dich[0].parent.glob("*.nbt")} if len(ds_manh) > 1 else {*(ten_tep(ma, 2)[0].parent.glob("*.nbt"))}
    if len(ds_manh) > 1:
        cu.add(ten_tep(ma, 1)[0])
    for f in cu - set(dich):  # khuôn cũ của chính công trình này, lần trước cắt khác
        f.unlink(missing_ok=True)
    for b, f in zip(ds_manh, dich):
        f.parent.mkdir(parents=True, exist_ok=True)
        b.structure(f, khong_khi=False)
    o["moc"], o["kich_thuoc"] = k.moc_ra(), list(co)
    o.pop("chim", None)
    if chim(ds_manh):
        o["chim"] = chim(ds_manh)
    o.pop("giay_thoat", None)
    if o["kieu"] == "hiem":
        giay = giay_thoat({tuple(p[i] - lo[i] for i in range(3)): v for p, v in k.o.items()}, o["moc"], co, chim(ds_manh))
        if giay != 60:
            o["giay_thoat"] = giay
    ghi_json(tep, o)
    if anh:
        # ảnh cần khuôn trước khi thay ô nối; cat() không đụng k khi chỉ có một mảnh, còn nhiều mảnh thì chép sang Build riêng
        ra = GOC / f".ai-tmp/goi/mat-bang-{ma.rsplit('_', 1)[0]}"
        ra.mkdir(parents=True, exist_ok=True)
        anh_nghieng(k, ra / f"{ma}.png")
        anh_cat(k, ra / f"{ma}_cat.png")
    khoi = sum(v != KHI for v in k.o.values())
    print(f"{ma}  {co[0]}x{co[1]}x{co[2]}  {khoi} khối, {len(k.o) - khoi} ô khí, {len(ds_manh)} mảnh, {sum(f.stat().st_size for f in dich) / 1024:.0f} KB,"
          f" mốc " + " ".join(f"{l}:{len(d)}" for l, d in o["moc"].items()))


def chon(ds):
    """Đối số -> [(mã mặt bằng, [mã công trình])]."""
    ra = {}
    for d in ds:
        mb = d.split("_")[0]
        tep = [d] if "_" in d else [f.stem for f in sorted(CT.glob(f"{d}_*.json"))]
        if not tep or not all((CT / f"{t}.json").exists() for t in tep):
            raise Loi(f"không thấy mod/res/dq2/congtrinh/{d}{'' if '_' in d else '_*'}.json: viết tệp dữ liệu trước rồi mới dựng")
        ra.setdefault(mb, []).extend(t for t in tep if t not in ra.get(mb, []))
    return ra


def main():
    doi = [a for a in sys.argv[1:] if not a.startswith("--")]
    if not doi:
        print(__doc__)
        return 2
    try:
        for mb, ds in chon(doi).items():
            m = nap_mat_bang(mb)
            for ma in ds:
                lam(ma, m, "--khong-anh" not in sys.argv)
            if "--khong-anh" not in sys.argv:
                print(f"ảnh: .ai-tmp/goi/mat-bang-{mb}/")
    except Exception as e:  # mặt bằng viết sai kiểu gì cũng báo một dòng có chỗ sửa
        print("LỖI:", loi_ma(e))
        return 1
    print("XONG")
    return 0


if __name__ == "__main__":
    sys.exit(main())
