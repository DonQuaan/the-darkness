"""Đổi hạt giống (tai-lieu/v2.0/nuoc-rut/hat-giong) thành bản NHÁP đúng khuôn dữ liệu ở mod/res/dq2/boss và mod/res/dq2/quai.
  python -I -X utf8 tools/v2/nhap_hat_giong.py          chỉ ghi tệp chưa có
Bản nháp mang "nhap": true. Gói nội dung nhận tệp, chỉnh từng con cho có hồn, rồi xoá dòng "nhap". kiem_noi_dung.py --chot không đếm tệp còn nháp.
"""
import collections, hashlib, json, pathlib, re

GOC = pathlib.Path(__file__).resolve().parents[2]
KHO, RES = GOC / "tai-lieu/v2.0/nuoc-rut/hat-giong", GOC / "mod/res/dq2"
HE = {"lửa": "tro", "băng": "suong", "sét": "loi", "gió": "loi", "nước": "trieu", "độc": "gai", "đất": "gai", "máu sắt": "huyet", "linh hồn": "tich", "bóng tối": "tich", "hư không": "tich", "ánh sáng": "quang"}
RGB = {"lửa": "FF7A2F", "băng": "B3E5FC", "sét": "FFEB3B", "gió": "C5E1A5", "nước": "29B6F6", "độc": "9CCC65", "đất": "A1887F", "máu sắt": "D32F2F", "linh hồn": "80DEEA", "bóng tối": "5E35B1", "hư không": "AB47BC", "ánh sáng": "FFF59D"}
THANH = {"tro": "RED", "suong": "WHITE", "loi": "YELLOW", "trieu": "BLUE", "gai": "GREEN", "huyet": "RED", "tich": "PURPLE", "quang": "YELLOW"}
# thân không dùng được làm boss (khảo sát 1) -> thân thay
DOI_THAN = {"wither": "wither_skeleton", "ender_dragon": "phantom", "slime": "zoglin", "magma_cube": "blaze", "creaking": "bogged", "warden": "iron_golem", "mannequin": "zombie"}
BAY = {"phantom", "ghast", "blaze", "bee", "vex", "allay", "bat", "parrot"}
BOI = {"guardian", "elder_guardian", "squid", "glow_squid", "pufferfish", "dolphin"}
KHONG_DANH = {"ghast", "shulker", "strider", "copper_golem", "snow_golem", "squid", "glow_squid", "turtle", "pufferfish", "sniffer", "skeleton_horse", "zombie_horse", "horse", "armadillo", "camel", "bat", "allay", "parrot", "cat", "frog", "axolotl", "llama", "goat", "witch", "evoker", "illusioner", "breeze", "chicken", "silverfish_"}
MAC_DUOC = {"zombie", "husk", "drowned", "zombie_villager", "skeleton", "stray", "bogged", "wither_skeleton", "piglin", "piglin_brute", "zombified_piglin"}
NHIP = {"du kích": ("du_kich", 44), "chậm nặng": ("cham_nang", 72), "phòng thủ": ("phong_thu", 64), "đổi pha": ("doi_pha", 56), "dồn dập": ("don_dap", 36), "triệu hồi": ("trieu_hoi", 60)}
CAM = [{"dung_yen", "tia_xoay"}, {"dung_yen", "vung"}, {"bom_gan", "chiu_chung"}, {"mat_den", "quay_mat"}]
MD = {f.stem: json.loads(f.read_text("utf-8")) for f in sorted((RES / "modun").glob("*.json"))}
MD = {k: v for k, v in MD.items() if "rieng" not in v}
# cách né của khuôn không có trong 12 cách của hạt giống: coi như gần với cách này khi chọn khuôn
GAN = {"đứng đúng ô": "bước ra khỏi vùng", "đi ngược gương": "chạy vòng", "mang vật về chỗ": "phá vật triệu hồi", "theo nhịp": "nhảy", "đứng yên": "nhìn đi chỗ khác", "dừng tay": "đỡ khiên đúng lúc", "tìm con thật": "ngắt bằng đòn đánh", "giữ vùng sáng": "núp sau vật"}
NET = {json.loads(f.read_text("utf-8"))["ten"]: f.stem for f in (RES / "net").glob("*.json")}
CP = sorted(f.stem for f in (RES / "cachpha").glob("*.json"))
LS = sorted(f.stem for f in (RES / "luatsan").glob("*.json") if f.stem != "khong_luat")
CP_CHU = [("xích", "dut_xich"), ("nến", "nen_tat"), ("đèn", "nen_tat"), ("đuốc", "nen_tat"), ("đánh trả", "tra_dan_du"), ("bật lại", "tra_dan_du"), ("đỡ", "do_khien_dung"), ("khiên", "do_khien_dung"), ("tường", "du_tuong"), ("cột", "du_tuong"), ("đâm vào", "du_tuong"),
          ("lưng", "lo_loi"), ("lõi", "lo_loi"), ("bụng", "lo_loi"), ("im", "im_lang"), ("đừng đánh", "im_lang"), ("bánh", "can_du"), ("cần gạt", "can_du"), ("cùng lúc", "can_du"), ("phá", "pha_vat"), ("đập", "pha_vat"), ("lửa", "khac_he"), ("nước", "khac_he")]
LS_CHU = [("cột", "cot_sup"), ("nước", "nuoc_dang"), ("triều", "nuoc_dang"), ("phiến", "lang_troi"), ("đảo", "lang_troi"), ("đèn", "den_giu_sang"), ("nến", "den_giu_sang"), ("gió", "gio_thoi"), ("bão", "gio_thoi"), ("ô ", "o_co"), ("tầng", "hai_tang"), ("cao", "hai_tang"), ("cây", "cay_hoi"), ("tuyết", "tuyet_phu"), ("băng", "tuyet_phu"), ("tường", "goc_khuat"), ("đêm", "troi_dem"), ("lính", "xac_linh"), ("xác", "xac_linh")]
dem_md, dem_cp, dem_ls, ghep_da = collections.Counter(), collections.Counter(), collections.Counter(), set()
ghi = collections.Counter()


def bam(s, n):
    return int(hashlib.sha1(s.encode()).hexdigest(), 16) % n


def viet(loai, o):
    f = RES / loai / f"{o['ma']}.json"
    if f.exists():
        return
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps(o, ensure_ascii=False, indent=1) + "\n", "utf-8", newline="\n")
    ghi[loai] += 1


def ma(s):
    return re.sub(r"[^a-z0-9_]", "_", s)


def chon(bang, dem, chu, cam=()):
    diem = [m for t, m in bang if t in chu.lower() and m not in cam]
    ds = diem or [m for m in sorted({m for _, m in bang}) if m not in cam]
    m = min(ds, key=lambda x: (dem[x], bam(chu + x, 1000)))
    dem[m] += 1
    return m


def hop(m, kieu, da):
    k = MD[m]
    if kieu not in k["kieu"] or m in da or any({m} | set(da) >= c for c in CAM):
        return False
    vai = collections.Counter(MD[x]["vai"] for x in da + [m])
    if vai["goi"] > 1 or vai["khong"] > 2 or vai["giu"] > 2:
        return False
    ne = collections.Counter(MD[x]["ne"] for x in da + [m])
    return max(ne.values()) <= 2


def boss(x, vung):
    than = DOI_THAN.get(x["than"], x["than"])
    he = HE[x["he"]]
    kieu = "BAY" if than in BAY else "BOI" if than in BOI else "BO"
    hang = x["hang"]
    can = {"B": 5, "A": 6, "S": 7}[hang]
    da, chieu = [], []
    goi_y = x["chieu_goi_y"][: can - (hang != "B")]
    if kieu == "BAY":  # B12: chiêu thứ hai là sà xuống
        goi_y = sorted(goi_y, key=lambda c: c["cach_ne"] != "bước ra khỏi vùng")
        if len(goi_y) > 1:
            goi_y[0], goi_y[1] = goi_y[1], goi_y[0]
    for i, c in enumerate(goi_y):
        ds = [m for m in MD if c["cach_ne"] in (MD[m]["ne"], GAN.get(MD[m]["ne"])) and hop(m, kieu, da)] or [m for m in MD if hop(m, kieu, da)]
        if kieu == "BAY" and i == 1:
            ds = ["bo_nhao"]
        m = min(ds, key=lambda y: (dem_md[y], bam(x["ma"] + y, 1000)))
        dem_md[m] += 1
        da.append(m)
        k = MD[m]
        chieu.append({"ten": c["ten"], "modun": m, "gd": 1 if i < 3 else 2, "di": k["vai"] in ("giu", "goi"), "st": round(k["st"] * {"B": .85, "A": 1, "S": 1.15}[hang], 1), "so": {}, "dau_hieu": c["dau_hieu"]})
    gd = {"B": 2, "A": 2, "S": 3}[hang]
    if hang != "B":  # chiêu ký tên: ghép hai khuôn theo cặp không boss nào khác có
        co = [m for m in MD if hop(m, kieu, []) and MD[m]["vai"] in ("st", "giu")]
        cap = [(a, b) for a in co for b in co if a != b and frozenset((a, b)) not in ghep_da and not any({a, b} >= c for c in CAM)]
        a, b = min(cap, key=lambda y: (dem_md[y[0]] + dem_md[y[1]], bam(x["ma"] + y[0] + y[1], 9999)))
        ghep_da.add(frozenset((a, b)))
        chieu.append({"ten": "Tuyệt Chiêu " + x["ten"].split()[-1], "ghep": [a, b], "cach_tick": 30, "chu_ky": True, "gd": 2, "di": False, "st": 10, "so": {}, "dau_hieu": "cả sân đổi màu theo hệ trong hai giây"})
    if hang == "S":
        chieu[-2 if len(chieu) > can else -1]["gd"] = 2
        chieu.append({"ten": "Ấn " + x["ten"].split()[-1], "modun": "ky_" + x["ma"], "chu_ky": True, "gd": 3, "di": False, "st": 13, "so": {}, "dau_hieu": "tiếng gầm dài, mọi đèn quanh sân tắt một nhịp"})
    n = bam(x["ma"], 100)
    mac = {}
    if than in MAC_DUOC:
        rgb = RGB[x["he"]]
        mac = {"HEAD": {"mon": ["iron_helmet", "golden_helmet", "chainmail_helmet", "copper_helmet"][n % 4]}, "CHEST": {"mon": "leather_chestplate", "nhuom": rgb}, "LEGS": {"mon": "leather_leggings", "nhuom": rgb}, "MAINHAND": {"mon": ["iron_sword", "stone_axe", "golden_spear", "iron_spear", "trident", "mace"][n % 6]}}
    viet("boss", {
        "ma": x["ma"], "ten": x["ten"], "danh_hieu": x["danh_hieu"], "hang": hang, "vung": vung, "he": he, "than": than, "kieu": kieu, "nhap": True,
        "chi_so": {"mau": {"B": 360, "A": 620, "S": 1050}[hang] + n % 9 * {"B": 15, "A": 20, "S": 40}[hang], "giap": {"B": 8, "A": 10, "S": 12}[hang], "chem": {"B": 8, "A": 10, "S": 12}[hang], "chem_phep": than in KHONG_DANH, "toc_do": round(.24 + n % 7 * .01, 2), "co": round({"B": 1.4, "A": 1.8, "S": 2.2}[hang] + n % 4 * .1, 1), "so_gd": gd, "nghi": NHIP[x["nhip"]][1]},
        "nhip": NHIP[x["nhip"]][0], "rgb": RGB[x["he"]], "thanh": THANH[he], "mac": mac,
        "trang_suc": [{"khoi": {"tro": "magma_block", "suong": "blue_ice", "loi": "lightning_rod", "trieu": "prismarine", "gai": "moss_block", "huyet": "redstone_block", "tich": "sculk", "quang": "glowstone"}[he], "lech": .9, "cao": -.2, "co": .4}] * (2 + n % 3),
        "chieu": chieu, "cach_pha": [{"ma": chon(CP_CHU, dem_cp, x["cach_pha"]), "so": {}, "loi": x["cach_pha"]}],
        "luat_san": [{"ma": chon(LS_CHU, dem_ls, x["y_tuong"] + " " + x["noi_gap"]), "so": {}}],
        "loi": {"ra_mat": [x["loi_ra_mat"]], "doi_pha": [], "thua": [x["loi_thua"]]},
        "thuong": {"B": {"than_hon": 3, "tro_canh": 24}, "A": {"manh_thien_dang": 2, "than_hon": 4, "tro_canh": 40}, "S": {"sap_rang_dong": 2, "manh_thien_dang": 4, "tro_canh": 60}}[hang],
        "ky_vat": x["phan_thuong_goi_y"], "y_tuong": x["y_tuong"], "noi_gap": x["noi_gap"], "meo": x["cach_pha"],
    })


def quai(x, vung):
    than = {"ender_dragon": "phantom", "wither": "wither_skeleton"}.get(x["than"], x["than"])
    loai = {"thù địch": "thu_dich", "hiền": "hien", "tinh anh": "tinh_anh", "trung lập": "trung_lap"}[x["loai"]]
    n = bam(x["ma"], 100)
    nen = {"thu_dich": 26, "hien": 12, "tinh_anh": 70, "trung_lap": 30}[loai]
    viet("quai", {
        "ma": x["ma"], "ten": x["ten"], "loai": loai, "vung": vung, "he": HE[x["he"]], "than": than, "nhap": True,
        "chi_so": {"mau": nen + n % 6 * (nen // 10 or 1), "danh": {"thu_dich": 5, "hien": 0, "tinh_anh": 9, "trung_lap": 5}[loai] + (n % 3 if loai != "hien" else 0), "danh_phep": than in KHONG_DANH and loai != "hien", "toc": round(.9 + n % 5 * .07, 2), "co": round((1.25 if loai == "tinh_anh" else .9) + n % 4 * .08, 2)},
        "net": [{"ma": NET[t], "so": {}} for t in x["net"]], "mac": {}, "do_hiem": {"thường": "thuong", "ít": "it", "hiếm": "hiem"}[x["do_hiem"]],
        "gio": "dem" if "đêm" in x["noi_gap"] else "ngay" if "ban ngày" in x["noi_gap"] else "moi",
        "thuong": {"thu_dich": {"tro_canh": 1}, "hien": {}, "tinh_anh": {"tro_canh": 6, "dong_an": 1}, "trung_lap": {"tro_canh": 1}}[loai],
        "chien_loi_pham": x["roi"], "y_tuong": x["y_tuong"], "diem_yeu": x["diem_yeu"], "noi_gap": x["noi_gap"],
    })


for f in sorted(KHO.glob("*.json")):
    loai, vung = f.stem.split("-", 1)
    d = json.loads(f.read_text("utf-8"))
    for x in d if isinstance(d, list) else next(v for v in d.values() if isinstance(v, list)):
        (boss if loai == "boss" else quai)(x, vung.replace("-", "_"))
print("ghi", dict(ghi), "| khuon chieu dung it nhat/nhieu nhat:", dem_md.most_common()[-3:], dem_md.most_common(3))
