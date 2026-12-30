"""Kiểm kho hạt giống boss và quái 2.0.0; mã thoát khác 0 = còn lỗi.
  python -I -X utf8 tools/v2/kiem_hat_giong.py                 kiểm và in bảng đếm
  python -I -X utf8 tools/v2/kiem_hat_giong.py --chi-muc       kiểm sạch rồi mới ghi CHI-MUC.md
Lỗi máy bắt được: JSON, trường thiếu, mã, thân, từ vựng khoá (hệ, nhịp, cách né, nết), tên trùng hoặc khác một chữ,
tên trùng 12 boss đang có, bộ (thân, hệ, nhịp, cách né) trùng, một thân quá 12 % số boss. Hai ý gần nhau chỉ in ra để người đọc xét.
"""
import collections, itertools, json, pathlib, re, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
KHO = GOC / "tai-lieu/v2.0/nuoc-rut/hat-giong"
SAN_BOSS, SAN_QUAI, TRAN_THAN = 150, 260, 0.12

THAN = set("""zombie husk drowned zombie_villager skeleton stray bogged wither_skeleton spider cave_spider creeper enderman endermite
silverfish slime magma_cube blaze ghast piglin piglin_brute zombified_piglin hoglin zoglin witch vindicator pillager evoker illusioner ravager
vex phantom guardian elder_guardian shulker iron_golem snow_golem warden breeze wolf polar_bear bee goat llama panda fox axolotl dolphin squid
glow_squid pufferfish turtle frog allay sniffer camel armadillo strider bat parrot cat ocelot horse skeleton_horse zombie_horse creaking wither
ender_dragon""".split())
HE = {"lửa", "băng", "sét", "độc", "bóng tối", "ánh sáng", "nước", "đất", "gió", "linh hồn", "máu sắt", "hư không"}
NHIP = {"du kích", "chậm nặng", "phòng thủ", "đổi pha", "dồn dập", "triệu hồi"}
CACH_NE = {"bước ra khỏi vùng", "núp sau vật", "phá vật triệu hồi", "nhảy", "đỡ khiên đúng lúc", "ngắt bằng đòn đánh", "đổi độ cao",
           "chạy vòng", "chạy vào vòng sáng", "nhìn đi chỗ khác", "đứng sát boss", "tản ra", "tụm lại"}
NET = {"giữ khoảng cách", "canh giữ một chỗ", "đẩy lùi", "đi theo đàn", "lao tới", "giáp cứng phía trước", "nhảy cao", "gọi bầy", "để lại vũng",
       "kéo lại gần", "rình sau lưng", "dựng tường", "tàng hình ngắn", "ném vật", "sợ ánh sáng", "chữa đồng đội", "phân thân", "mạnh ban đêm",
       "độn thổ", "nổ khi chết", "chỉ yếu khi quay lưng", "cắp đồ rồi chạy", "mạnh trong mưa", "hút máu"}
HANG, LOAI, HIEM = {"S", "A", "B"}, {"thù địch", "hiền", "trung lập", "tinh anh"}, {"thường", "ít", "hiếm"}
TRUONG_BOSS = "ma ten danh_hieu hang than than_phu he y_tuong nhip chieu_goi_y cach_pha loi_ra_mat loi_thua phan_thuong_goi_y noi_gap".split()
TRUONG_QUAI = "ma ten loai than he net y_tuong diem_yeu roi noi_gap do_hiem".split()
CAM = re.compile(r"\b(DQ|siêu|pro|max|ultimate|chí tôn|vip|boss|chorus|ender|nether)\b", re.I)
MIEN = {"bai-trieu": "Bãi Triệu", "bien-sau": "Biển sâu", "long-dat": "Lòng đất", "nether": "Lò Ngục", "nui-bang": "Núi băng",
        "phe-tich": "Phế tích", "rung-dam": "Rừng đầm", "sa-mac": "Sa mạc", "san-chuong": "Sân Chuông", "the-end": "Rìa Hư Không",
        "bau-troi": "Bầu trời", "co-may": "Cỗ máy cổ", "nghia-dia": "Nghĩa địa"}

loi, xet = [], []


def gan(a, b):
    """Hai tên trùng, hoặc chỉ khác (thêm, bớt, đổi) đúng một chữ."""
    a, b = a.lower().split(), b.lower().split()
    if len(a) == len(b):
        return sum(x != y for x, y in zip(a, b)) <= 1
    if abs(len(a) - len(b)) != 1:
        return False
    d, n = (a, b) if len(a) > len(b) else (b, a)
    return any(d[:i] + d[i + 1:] == n for i in range(len(d)))


def rong(v):
    return v is None or v == "" or v == [] or (isinstance(v, str) and not v.strip())


def kiem_chung(x, truong, tien_to, noi):
    thieu = [t for t in truong if rong(x.get(t)) and not (t == "than_phu" and x.get(t) == [])]
    if thieu:
        loi.append(f"{noi}: thiếu trường {thieu}")
        return False
    if set(x) - set(truong):
        loi.append(f"{noi}: thừa trường {sorted(set(x) - set(truong))}")
    if not re.fullmatch(re.escape(tien_to) + r"_[a-z0-9]+(_[a-z0-9]+)*", x["ma"]):
        loi.append(f"{noi}: mã phải bắt đầu bằng {tien_to}_ và chỉ có chữ thường không dấu")
    if x["than"] not in THAN:
        loi.append(f"{noi}: thân lạ {x['than']}")
    if x["he"] not in HE:
        loi.append(f"{noi}: hệ lạ {x['he']}")
    if not 2 <= len(x["ten"].split()) <= 4 or len(x["ten"]) > 28:
        loi.append(f"{noi}: tên phải 2-4 chữ, tối đa 28 ký tự: {x['ten']}")
    for t in ("ten", "danh_hieu", "phan_thuong_goi_y"):
        if t in x and CAM.search(x[t]):
            loi.append(f"{noi}: từ cấm trong {t}: {x[t]}")
    if re.search(r"\bDQ\b", json.dumps(x, ensure_ascii=False)):
        loi.append(f"{noi}: dính chữ DQ")
    return True


def nap(loai):
    ra = []
    for tep in sorted(KHO.glob(f"{loai}-*.json")):
        try:
            d = json.loads(tep.read_text(encoding="utf-8"))
            assert isinstance(d, list) and all(isinstance(x, dict) for x in d), "phải là mảng các đối tượng"
        except (ValueError, AssertionError) as e:
            loi.append(f"{tep.name}: {e}")
            continue
        mien = tep.stem[len(loai) + 1:]
        if mien not in MIEN:
            loi.append(f"{tep.name}: miền lạ, thêm vào bảng MIEN")
        tien_to = ("q_" if loai == "quai" else "") + mien.replace("-", "_")
        for i, x in enumerate(d):
            noi = f"{tep.name}[{i}] {x.get('ma', '?')}"
            if kiem_chung(x, TRUONG_BOSS if loai == "boss" else TRUONG_QUAI, tien_to, noi):
                ra.append((mien, x))
    return ra


boss, quai = nap("boss"), nap("quai")

for mien, x in boss:
    ch = x["chieu_goi_y"]
    if any(rong(c.get(t)) for c in ch for t in ("ten", "cach_ne", "dau_hieu")):
        loi.append(f"{x['ma']}: chiêu thiếu tên, cách né hoặc dấu hiệu")
        continue
    ne = {c["cach_ne"] for c in ch}
    if ne - CACH_NE:
        loi.append(f"{x['ma']}: cách né lạ {sorted(ne - CACH_NE)}")
    if len(ch) < 5 or len(ne) < 4:
        loi.append(f"{x['ma']}: cần ít nhất 5 chiêu và 4 cách né, đang có {len(ch)} và {len(ne)}")
    if len({c["ten"].lower() for c in ch}) < len(ch):
        loi.append(f"{x['ma']}: hai chiêu trùng tên")
    if x["hang"] not in HANG or x["nhip"] not in NHIP:
        loi.append(f"{x['ma']}: hạng hoặc nhịp lạ {x['hang']}, {x['nhip']}")
    if set(x["than_phu"]) - THAN:
        loi.append(f"{x['ma']}: thân phụ lạ {sorted(set(x['than_phu']) - THAN)}")
    if x["than"] == "ender_dragon" and x["hang"] != "S":
        loi.append(f"{x['ma']}: ender_dragon chỉ dành cho hạng S")
for mien, x in quai:
    if set(x["net"]) - NET or x["loai"] not in LOAI or x["do_hiem"] not in HIEM:
        loi.append(f"{x['ma']}: nết, loại hoặc độ hiếm lạ {x['net']}, {x['loai']}, {x['do_hiem']}")

tat = boss + quai
for ma, n in collections.Counter(x["ma"] for _, x in tat).items():
    if n > 1:
        loi.append(f"mã {ma} dùng {n} lần")
co_san = re.findall(r'^\tstatic final LoaiBoss [A-Z_]+ = goc\("[a-z_]+", "([^"]+)"', (GOC / "mod/src/dqboss/LoaiBoss.java").read_text(encoding="utf-8"), re.M)
if len(co_san) < 12:
    loi.append(f"chỉ đọc được {len(co_san)} tên từ LoaiBoss.java, cần ít nhất 12")
ten = [(x["ma"], x["ten"]) for _, x in tat] + [("đang có trong mod", t) for t in co_san]
for (m1, a), (m2, b) in itertools.combinations(ten, 2):
    if gan(a, b):
        loi.append(f"tên trùng hoặc chỉ khác một chữ: {a} ({m1}) / {b} ({m2})")
for t in ("danh_hieu", "phan_thuong_goi_y"):
    for v, n in collections.Counter(x[t].lower() for _, x in boss).items():
        if n > 1:
            loi.append(f"{t} dùng {n} lần: {v}")
roi = {r.lower() for _, x in quai for r in x["roi"]}
loi += [f"phần thưởng boss {x['ma']} trùng đồ rơi của quái: {x['phan_thuong_goi_y']}" for _, x in boss if x["phan_thuong_goi_y"].lower() in roi]
for v, n in collections.Counter(c["ten"].lower() for _, x in boss for c in x["chieu_goi_y"]).items():
    if n > 1:
        loi.append(f"tên chiêu dùng {n} lần: {v}")
bo = collections.defaultdict(list)
for _, x in boss:
    bo[x["than"], x["he"], x["nhip"], frozenset(c["cach_ne"] for c in x["chieu_goi_y"])].append(x["ma"])
loi += [f"hai boss cùng thân, hệ, nhịp và cách né: {v}" for v in bo.values() if len(v) > 1]
bo = collections.defaultdict(list)
for _, x in quai:
    bo[x["than"], x["he"], frozenset(x["net"])].append(x["ma"])
loi += [f"hai quái cùng thân, hệ và nết: {v}" for v in bo.values() if len(v) > 1]
for t, n in collections.Counter(x["than"] for _, x in boss).items():
    if n > TRAN_THAN * len(boss):
        loi.append(f"thân {t} chiếm {n}/{len(boss)} boss, quá {TRAN_THAN:.0%}")
if len(boss) < SAN_BOSS or len(quai) < SAN_QUAI:
    loi.append(f"dưới sàn: {len(boss)}/{SAN_BOSS} boss, {len(quai)}/{SAN_QUAI} quái")


def tu(x):
    return set(re.findall(r"\w+", (x["y_tuong"] + " " + x.get("cach_pha", x.get("diem_yeu", ""))).lower()))


for nhom, nguong in ((boss, 0.38), (quai, 0.38)):
    for (_, a), (_, b) in itertools.combinations(nhom, 2):
        g = len(tu(a) & tu(b)) / len(tu(a) | tu(b))
        if g >= nguong:
            xet.append(f"{g:.2f} {a['ma']} / {b['ma']}")


def bang(dau, dong):
    return "\n".join(["| " + " | ".join(dau) + " |", "|" + "---|" * len(dau)] + ["| " + " | ".join(map(str, d)) + " |" for d in dong])


def dem(nhom, khoa):
    return collections.Counter(x[khoa] for _, x in nhom).most_common()


def bang_dem():
    mb, mq = collections.Counter(m for m, _ in boss), collections.Counter(m for m, _ in quai)
    hb = collections.Counter((m, x["hang"]) for m, x in boss)
    lq = collections.Counter((m, x["loai"]) for m, x in quai)
    ra = ["### Boss theo miền và hạng\n", bang(["Miền", "S", "A", "B", "Tổng"],
          [[MIEN[m], hb[m, "S"], hb[m, "A"], hb[m, "B"], n] for m, n in sorted(mb.items())] +
          [["**Tổng**", *(sum(v for (_, h), v in hb.items() if h == k) for k in "SAB"), len(boss)]])]
    loai = ["thù địch", "trung lập", "hiền", "tinh anh"]
    ra += ["\n### Quái theo miền\n", bang(["Miền", "Thù địch", "Trung lập", "Hiền", "Tinh anh", "Tổng"],
           [[MIEN[m], *(lq[m, k] for k in loai), n] for m, n in sorted(mq.items())] +
           [["**Tổng**", *(sum(v for (_, h), v in lq.items() if h == k) for k in loai), len(quai)]])]
    for nhan, khoa in (("hệ", "he"), ("thân", "than")):
        b, q = dict(dem(boss, khoa)), dict(dem(quai, khoa))
        ra += [f"\n### Theo {nhan}\n", bang([nhan.capitalize(), "Boss", "Quái"], [[k, b.get(k, 0), q.get(k, 0)]
               for k in sorted(set(b) | set(q), key=lambda k: (-b.get(k, 0), -q.get(k, 0), k))])]
    ra += ["\n### Boss theo nhịp\n", bang(["Nhịp", "Boss"], dem(boss, "nhip"))]
    return "\n".join(ra)


print(bang_dem())
if xet:
    print(f"\nCần người đọc xét, chữ dùng gần nhau ({len(xet)}):", *sorted(xet, reverse=True)[:25], sep="\n  ")
print(f"\n{len(boss)} boss, {len(quai)} quái, {len(loi)} lỗi")
for d in loi:
    print("  LỖI", d)
if loi:
    sys.exit(1)
if "--chi-muc" in sys.argv:
    dong = [[f"`{x['ma']}`", x["ten"], x["danh_hieu"], x["hang"], f"`{x['than']}`", x["he"], MIEN[m]] for m, x in boss]
    (KHO / "CHI-MUC.md").write_text("\n".join([
        "# Chỉ mục hạt giống boss và quái 2.0.0\n",
        "Sinh bằng `python -I -X utf8 tools/v2/kiem_hat_giong.py --chi-muc`; sửa ở các tệp JSON, không sửa tay tệp này.\n",
        f"Tổng: **{len(boss)} boss**, **{len(quai)} quái**. Đây là ý thiết kế, chưa phải nội dung chạy được trong game.\n",
        "## Mọi boss\n", bang(["Mã", "Tên", "Danh hiệu", "Hạng", "Thân", "Hệ", "Miền"], dong), "\n## Bảng đếm\n", bang_dem(), ""]),
        encoding="utf-8", newline="\n")
    print("đã ghi", KHO / "CHI-MUC.md")
