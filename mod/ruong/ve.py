# /// script
# dependencies = ["pillow"]
# ///
"""Vẽ mọi PNG của mod dqruong và ảnh xem thử .ai-tmp/v104/xem.png. Chạy: uv run mod/ruong/ve.py"""
import random
from pathlib import Path

from PIL import Image, ImageDraw

GOC = Path(__file__).resolve().parent
RA = GOC / "res/assets/dqruong/textures"
XEM = GOC.parents[1] / ".ai-tmp/v104/xem.png"

# viền, tối, nền, sáng, bóng
MAU = {
    "iron_chest": ((62, 64, 72), (146, 149, 158), (196, 198, 204), (226, 228, 232), (252, 252, 255)),
    "gold_chest": ((104, 66, 4), (198, 136, 16), (246, 196, 44), (255, 228, 104), (255, 250, 200)),
    "diamond_chest": ((8, 72, 82), (30, 148, 154), (76, 208, 200), (150, 240, 230), (232, 255, 252)),
    "netherite_chest": ((18, 13, 17), (42, 34, 39), (68, 57, 62), (100, 87, 91), (148, 132, 132)),
}
# chốt khoá: viền, tối, nền, sáng — tương phản với thân
CHOT = {
    "iron_chest": ((34, 34, 40), (72, 74, 84), (104, 108, 120), (164, 168, 180)),
    "gold_chest": ((84, 54, 6), (150, 152, 162), (208, 210, 218), (255, 255, 255)),
    "diamond_chest": ((6, 50, 58), (156, 164, 170), (216, 224, 228), (255, 255, 255)),
    "netherite_chest": ((10, 6, 8), (176, 116, 30), (232, 180, 62), (255, 232, 140)),
}
SO_COT = {"iron_chest": 9, "gold_chest": 12, "diamond_chest": 15, "netherite_chest": 18}


def mat_phang(bac, hat):
    """Tấm kim loại 14x14: nền lấm tấm, viền đậm, gờ sáng trên-trái, tối dưới-phải."""
    vien, toi, nen, sang, _ = MAU[bac]
    r = random.Random(hat)
    im = Image.new("RGB", (14, 14), nen)
    for y in range(14):
        for x in range(14):
            d = r.choice((-7, -3, 0, 0, 0, 3, 7))
            im.putpixel((x, y), tuple(max(0, min(255, c + d)) for c in nen))
    v = ImageDraw.Draw(im)
    v.line((1, 1, 12, 1), fill=sang)
    v.line((1, 1, 1, 12), fill=sang)
    v.line((1, 12, 12, 12), fill=toi)
    v.line((12, 1, 12, 12), fill=toi)
    v.rectangle((0, 0, 13, 13), outline=vien)
    return im


def dinh_tan(im, bac, x, y):
    vien, _, _, _, bong = MAU[bac]
    im.putpixel((x, y), bong)
    im.putpixel((x + 1, y), MAU[bac][1])
    im.putpixel((x, y + 1), MAU[bac][1])
    im.putpixel((x + 1, y + 1), vien)


def hoa_tiet(im, bac):
    """Dấu riêng của từng bậc, nằm ở thân rương (dưới khe nắp)."""
    vien, toi, nen, sang, bong = MAU[bac]
    v = ImageDraw.Draw(im)
    if bac == "iron_chest":  # hai đai dọc
        for x in (3, 9):
            v.line((x, 1, x, 12), fill=sang)
            v.line((x + 1, 1, x + 1, 12), fill=toi)
    elif bac == "gold_chest":  # khung nổi
        v.rectangle((3, 7, 10, 10), outline=toi)
        v.line((4, 8, 9, 8), fill=bong)
        v.line((4, 9, 9, 9), fill=sang)
    elif bac == "diamond_chest":  # một viên đá quý lớn dưới chốt
        v.line((4, 8, 9, 8), fill=vien)
        v.line((4, 9, 9, 9), fill=bong)
        v.line((5, 10, 8, 10), fill=sang)
        v.line((6, 11, 7, 11), fill=sang)
        v.line((8, 9, 9, 9), fill=sang)
        for x, y in ((3, 9), (10, 9), (4, 10), (9, 10), (5, 11), (8, 11), (6, 12), (7, 12)):
            im.putpixel((x, y), vien)
    else:  # netherite: hai tấm ốp ngang, góc bọc đồng tối
        for y in (7, 10):
            v.line((1, y, 12, y), fill=sang)
            v.line((1, y + 1, 12, y + 1), fill=vien)
        for x, dx in ((1, 1), (12, -1)):
            for y, dy in ((1, 1), (12, -1)):
                v.line((x, y, x + dx * 2, y), fill=(128, 92, 76))
                v.line((x, y, x, y + dy * 2), fill=(128, 92, 76))


def than(bac, hat):
    """Mặt bên: có khe nắp ở hàng 5 từ trên."""
    vien, toi, _, sang, _ = MAU[bac]
    im = mat_phang(bac, hat)
    hoa_tiet(im, bac)
    v = ImageDraw.Draw(im)
    v.line((1, 3, 12, 3), fill=toi)
    v.line((0, 4, 13, 4), fill=vien)
    v.line((1, 5, 12, 5), fill=sang)
    for x, y in ((2, 2), (10, 2), (2, 10), (10, 10)):
        if bac != "diamond_chest" or y == 2:  # viên đá chiếm chỗ đinh dưới
            dinh_tan(im, bac, x, y)
    return im


def mat_truoc(bac):
    im = than(bac, 11)
    vien, toi, nen, sang = CHOT[bac]
    v = ImageDraw.Draw(im)
    v.rectangle((5, 2, 8, 7), fill=vien)
    v.rectangle((6, 3, 7, 6), fill=nen)
    v.line((6, 3, 7, 3), fill=sang)
    v.line((6, 6, 7, 6), fill=toi)
    v.line((6, 5, 7, 5), fill=vien)  # lỗ khoá
    return im


def mat_tren(bac):
    vien, toi, _, sang, bong = MAU[bac]
    im = mat_phang(bac, 23)
    v = ImageDraw.Draw(im)
    v.rectangle((4, 4, 9, 9), outline=toi)
    v.line((5, 5, 8, 5), fill=sang)
    v.line((5, 5, 5, 8), fill=sang)
    v.line((4, 10, 10, 10), fill=sang)
    v.line((10, 4, 10, 10), fill=sang)
    if bac == "iron_chest":
        for x in (2, 10):
            v.line((x, 1, x, 12), fill=sang)
            v.line((x + 1, 1, x + 1, 12), fill=toi)
    elif bac == "diamond_chest":
        v.polygon(((6, 5), (8, 7), (7, 8), (5, 6)), fill=bong)
    elif bac == "netherite_chest":
        for x, dx in ((1, 1), (12, -1)):
            for y, dy in ((1, 1), (12, -1)):
                v.line((x, y, x + dx * 2, y), fill=(128, 92, 76))
                v.line((x, y, x, y + dy * 2), fill=(128, 92, 76))
    for x, y in ((2, 2), (10, 2), (2, 10), (10, 10)):
        dinh_tan(im, bac, x, y)
    return im


def ra_16(art):
    """Đặt 14x14 vào giữa 16x16, kéo dài mép để hạt vỡ khối không bị trong suốt."""
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            im.putpixel((x, y), art.getpixel((min(13, max(0, x - 1)), min(13, max(0, y - 1)))) + (255,))
    return im


def o_vat(v, x, y):
    """Ô 18x18 như vanilla; (x, y) là góc ô đồ 16x16."""
    x, y = x - 1, y - 1
    v.rectangle((x, y, x + 17, y + 17), fill=(139, 139, 139, 255))
    v.line((x, y, x + 16, y), fill=(55, 55, 55, 255))
    v.line((x, y, x, y + 16), fill=(55, 55, 55, 255))
    v.line((x + 1, y + 17, x + 17, y + 17), fill=(255, 255, 255, 255))
    v.line((x + 17, y + 1, x + 17, y + 17), fill=(255, 255, 255, 255))


def bang(rong, cao):
    """Nửa trên khung vanilla (bo góc, viền đen, gờ trắng), nửa dưới là đối xứng 180 độ với gờ xám."""
    den, trang, xam, nen = (0, 0, 0, 255), (255, 255, 255, 255), (85, 85, 85, 255), (198, 198, 198, 255)
    im = Image.new("RGBA", (rong, cao))
    nua = Image.new("RGBA", (rong, cao))
    for im_, dao in ((im, False), (nua, True)):
        v = ImageDraw.Draw(im_)
        sang = xam if dao else trang
        toi = trang if dao else xam
        v.rectangle((1, 2, rong - 2, cao - 1), fill=nen)
        v.line((2, 0, rong - 4, 0), fill=den)
        v.point((1, 1), fill=den)
        v.line((2, 1, rong - 4, 1), fill=sang)
        v.point((rong - 3, 1), fill=den)
        v.point((0, 2), fill=den)
        v.line((1, 2, rong - 4, 2), fill=sang)
        v.point((rong - 2, 2), fill=den)
        v.point((0, 3), fill=den)
        v.line((1, 3, 3, 3), fill=sang)
        v.line((rong - 3, 3, rong - 2, 3), fill=toi)
        v.point((rong - 1, 3), fill=den)
        v.line((0, 4, 0, cao - 1), fill=den)
        v.rectangle((1, 4, 2, cao - 1), fill=sang)
        v.rectangle((rong - 3, 4, rong - 2, cao - 1), fill=toi)
        v.line((rong - 1, 4, rong - 1, cao - 1), fill=den)
    giua = cao // 2
    duoi = nua.crop((0, 0, rong, cao - giua)).rotate(180)
    im.paste(duoi, (0, giua))
    return im


def nen_gui(cot):
    rong, cao = max(cot * 18 + 14, 176), 221  # hai mảnh ảnh rương đôi vanilla cộng lại cao 221 px
    ruong_x, tui_x = (rong - cot * 18) // 2 + 1, (rong - 162) // 2 + 1
    im = Image.new("RGBA", (512, 256))
    im.paste(bang(rong, cao), (0, 0))
    v = ImageDraw.Draw(im)
    for y in range(6):
        for x in range(cot):
            o_vat(v, ruong_x + x * 18, 18 + y * 18)
    for x in range(9):
        for y in range(3):
            o_vat(v, tui_x + x * 18, 139 + y * 18)
        o_vat(v, tui_x + x * 18, 197)
    return im


def khoi_cheo(xem, truoc, ben, tren, x0, y0, co):
    """Vẽ khối nhìn chéo: mặt trước bên trái, mặt bên bên phải, nắp ở trên."""
    v = ImageDraw.Draw(xem)
    ngang, doc = co, co / 2

    def mat(im, goc, du, dv, sang):
        for j in range(14):
            for i in range(14):
                p = [(goc[0] + (i + a) * du[0] + (j + b) * dv[0], goc[1] + (i + a) * du[1] + (j + b) * dv[1])
                     for a, b in ((0, 0), (1, 0), (1, 1), (0, 1))]
                v.polygon(p, fill=tuple(int(c * sang) for c in im.getpixel((i, j))[:3]))

    dinh = (x0 + 14 * ngang, y0)
    trai = (x0, y0 + 14 * doc)
    giua = (x0 + 14 * ngang, y0 + 28 * doc)
    mat(tren, trai, (ngang, -doc), (ngang, doc), 1.0)
    mat(truoc, trai, (ngang, doc), (0, co * 1.1), 0.82)
    mat(ben, giua, (ngang, -doc), (0, co * 1.1), 0.62)
    return dinh


def main():
    (RA / "block").mkdir(parents=True, exist_ok=True)
    (RA / "gui").mkdir(parents=True, exist_ok=True)
    xem = Image.new("RGB", (1200, 1240), (116, 140, 92))
    for k, bac in enumerate(MAU):
        truoc, ben, tren = mat_truoc(bac), than(bac, 17), mat_tren(bac)
        for ten, art in (("front", truoc), ("side", ben), ("top", tren)):
            ra_16(art).save(RA / f"block/{bac}_{ten}.png")
        gui = nen_gui(SO_COT[bac])
        gui.save(RA / f"gui/{bac}.png")
        x = 20 + k * 295
        xem.paste(truoc.resize((224, 224), Image.NEAREST), (x, 20))
        khoi_cheo(xem, truoc, ben, tren, x, 265, 8)
        xem.paste(truoc.resize((28, 28), Image.NEAREST), (x + 40, 525))  # nhìn từ xa
        xem.paste(ben.resize((112, 112), Image.NEAREST), (x + 100, 525))
        xem.paste(tren.resize((112, 112), Image.NEAREST), (x + 100, 645))
    for k, bac in enumerate(("iron_chest", "netherite_chest")):
        rong = max(SO_COT[bac] * 18 + 14, 176)
        gui = nen_gui(SO_COT[bac]).crop((0, 0, rong, 222)).resize((rong * 2, 444), Image.NEAREST)
        xem.paste(gui, (20 + k * 420, 775), gui)
    XEM.parent.mkdir(parents=True, exist_ok=True)
    xem.save(XEM)


if __name__ == "__main__":
    main()
