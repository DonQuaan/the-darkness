"""Ghi các tệp KHAI của 2.0 (bảng hệ, nguyên liệu, khuôn chiêu, nết, cách phá, luật sân, dòng vũ khí, bậc) từ bảng gọn dưới đây.
  python -I -X utf8 tools/v2/khai_bao.py          chỉ ghi tệp CHƯA có (gói việc sau đó sửa thẳng tệp JSON của mình)
  python -I -X utf8 tools/v2/khai_bao.py --de     ghi đè tham số (chỉ người điều phối dùng); chữ cho người chơi, giá và điều kiện bậc đã điền thì giữ
Tham số viết "tên=mặc định:từ:đến", ngăn bằng dấu phẩy.
"""
import json, pathlib, sys

GOC = pathlib.Path(__file__).resolve().parents[2] / "mod/res/dq2"
DE = "--de" in sys.argv
GIU = {"mo_ta", "mo", "gia", "dieu_kien"}
dem = 0


def ghi(loai, ma, o):
    global dem
    f = GOC / loai / f"{ma}.json"
    if f.exists() and not DE:
        return
    if f.exists():  # giữ khoá gói việc tự thêm mà bảng dưới không khai (qua...) và phần gói việc đã điền (GIU); tệp hết nháp không quay lại nháp
        cu = json.loads(f.read_text("utf-8"))
        o = {k: v if k in GIU or k not in o else o[k] for k, v in cu.items()} | {k: v for k, v in o.items() if k not in cu and k != "nhap"}
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps(o, ensure_ascii=False, indent=1) + "\n", "utf-8", newline="\n")
    dem += 1


def so(s):
    ra = {}
    for x in filter(None, s.replace(" ", "").split(",")):
        ten, v = x.split("=")
        mac, tu, den = map(float, v.split(":"))
        ra[ten] = {"mac": mac, "tu": tu, "den": den}
        assert tu <= mac <= den, x
    return ra


def hoa(ma):
    return "".join(x.capitalize() for x in ma.split("_"))


# ---- tám hệ: hai vòng khắc, mỗi vòng bốn hệ ----
HE = {
    "tro": ("Tro", "FF8A3D", "flame", "item.firecharge.use", "magma_block", "gai"),
    "gai": ("Gai", "7CB342", "spore_blossom_air", "block.sweet_berry_bush.pick_berries", "moss_block", "loi"),
    "loi": ("Lôi", "FFEB3B", "electric_spark", "entity.lightning_bolt.impact", "yellow_stained_glass", "trieu"),
    "trieu": ("Triều", "29B6F6", "splash", "entity.player.splash.high_speed", "prismarine", "tro"),
    "quang": ("Quang", "FFF3B0", "end_rod", "block.amethyst_block.chime", "glowstone", "tich"),
    "tich": ("Tịch", "7E57C2", "soul", "particle.soul_escape", "sculk", "huyet"),
    "huyet": ("Huyết", "D32F2F", "crimson_spore", "block.honey_block.break", "redstone_block", "suong"),
    "suong": ("Sương", "B3E5FC", "snowflake", "block.powder_snow.break", "blue_ice", "quang"),
}
ghi("bang", "he", {"ma": "he", "muc": {k: dict(zip(("ten", "rgb", "hat", "tieng", "khoi", "khac"), v)) for k, v in HE.items()}})

NL = {
    "tro_canh": ("Tro Canh", "Rơi từ mọi loài quái có tên riêng. Dùng nhiều nhất ở Lò Rèn."),
    "dong_an": ("Đồng Ấn Cũ", "Quái tinh anh, rương công trình."),
    "than_hon": ("Than Hồn", "Boss hạng B, vòng cuối của ổ quái."),
    "trang_su": ("Trang Sử Rách", "Bia, thư khố, câu đố. Đủ trang thì mở đoạn sử."),
    "manh_thien_dang": ("Mảnh Thiên Đăng", "Boss hạng A, raid."),
    "sap_rang_dong": ("Sáp Rạng Đông", "Boss hạng S, raid tầng sâu."),
    "vat_chung": ("Vật Chứng", "Dấu hạ một boss lần đầu; điều kiện lên bậc cao, không tiêu mất."),
    "dau_dia_chi": ("Dấu Địa Chí", "Tìm ra một công trình mới."),
}
ghi("bang", "nguyenlieu", {"ma": "nguyenlieu", "muc": {k: {"ten": a, "nguon": b} for k, (a, b) in NL.items()}})

# ---- 40 khuôn chiêu: mã | tên | cách né | vai trò | kiểu boss | bao | st | phép | tham số | mô tả ----
MD = """
vong_no|Vòng nổ|bước ra khỏi vùng|st|BO BAY BOI|24|9|1|ban_kinh=3:2:5,them=1:0:4,xa=7:3:12|Vòng dưới chân từng người khép lại rồi nổ.
hang_no|Hàng nổ|bước ra khỏi vùng|st|BO BOI|24|9|1|so=7:4:12,cach=2.5:2:4,ban_kinh=2:1.5:3,cach_tick=4:2:8,hang=1:1:5|Một hay nhiều hàng nổ chạy từ boss về phía người.
vung|Vùng giữ đất|bước ra khỏi vùng|giu|BO BAY BOI|26|3|1|ban_kinh=3:2:5,lau=120:60:200,nhip=10:10:20,so=2:1:4|Vùng ở lại trên sàn, đứng trong là mất máu đều.
song|Sóng|nhảy|st|BO|26|10|0|tam=18:10:24,toc=0.6:0.4:0.9,so=1:1:3,cach=16:12:30|Vành sóng sát đất lan ra từ boss, nhảy là qua.
lao|Lao tới|bước ra khỏi vùng|st|BO BAY BOI|24|11|0|lan=1:1:3,dai=14:8:22,rong=1.4:1:2.5,toc=1.1:0.8:1.6|Lao theo vệt kẻ sẵn; đâm tường thì dừng.
tia_thang|Tia thẳng|bước ra khỏi vùng|st|BO BAY BOI|24|11|1|so=3:1:7,dai=20:12:28,rong=0.9:0.6:1.5,xoe=25:12:60|Các vệt thẳng toả ra, chém cùng lúc.
tia_xoay|Tia xoay|chạy vòng|giu|BO BOI|28|7|1|so=2:1:4,dai=18:10:24,lau=120:80:200,do=2.2:1.2:3.5|Chùm tia quét quanh boss như kim đồng hồ.
hut|Hút|bước ra khỏi vùng|giu|BO BAY BOI|28|12|1|ban_kinh=10:6:16,lau=50:30:80,luc=0.09:0.04:0.16,tam_no=4:3:6|Kéo mọi người về tâm rồi nổ ở tâm.
an_toan|Chỗ an toàn|chạy vào vòng sáng|khong|BO BAY BOI|50|14|1|so=2:1:4,ban_kinh=2.5:2:4|Cả sân nổ trừ vài vòng sáng.
dung_yen|Đứng yên|đứng yên|khong|BO BOI|32|11|1|kiem=40:30:60|Mắt boss mở: ai còn nhúc nhích là trúng.
dan_duoi|Đạn đuổi|núp sau vật|st|BO BAY BOI|24|8|1|so=3:1:6,toc=0.35:0.2:0.55,song=120:60:160|Đạn bám theo người, chạm vật cản thì tan.
ban_loat|Bắn loạt|bước ra khỏi vùng|st|BO BAY BOI|24|7|0|so=5:3:9,toc=0.9:0.6:1.4,dot=2:1:4,xoe=50:20:360|Quạt đạn bay thẳng, lách giữa hai viên.
goi_linh|Gọi lính|phá vật triệu hồi|goi|BO BAY BOI|30|0|0|so=3:1:6,song=600:300:900,khien=0:0:1|Gọi lính theo dữ liệu quái; bật khien thì boss miễn đòn tới khi lính chết.
lan_troi|Lặn rồi trồi|chạy vòng|st|BO|30|12|0|lan=2:1:4,ban_kinh=3:2:4.5,dan=30:20:50|Boss chìm xuống đất, vệt đất chạy theo người rồi trồi lên.
hien_sau_lung|Hiện sau lưng|chạy vòng|st|BO BAY|24|11|0|lan=2:1:4,tam=3:2.5:5|Biến mất, hiện ra sau lưng một người và chém.
loc_duoi|Lốc đuổi|núp sau vật|giu|BO|28|6|1|so=2:1:4,toc=0.18:0.12:0.3,lau=160:100:220,ban_kinh=2:1.5:3|Cột lốc bám theo người, chạm tường thì vỡ.
bom_gan|Bom gắn người|tản ra|khong|BO BAY BOI|60|13|1|ban_kinh=5:4:7,so=2:1:4|Người bị gắn phải tách khỏi bạn trước khi nổ.
khien_phan|Khiên phản đòn|dừng tay|khong|BO BOI|24|8|1|lau=60:40:100,phan=0.5:0.3:0.8|Boss phủ gương: ai đánh vào là ăn lại.
phan_than|Phân thân|tìm con thật|khong|BO BAY|30|9|0|so=3:2:4,lau=200:120:300|Bóng giả xếp vòng, chỉ con thật có dấu.
xich_keo|Xích kéo|ngắt bằng đòn đánh|st|BO BOI|28|10|0|so=1:1:3,mau=3:2:5,luc=0.35:0.2:0.6,lau=80:50:120|Xích nối người với boss, kéo dần vào; chém đứt xích.
cuong_phong|Cuồng phong|núp sau vật|khong|BO BAY|40|8|1|lau=60:40:100,luc=0.5:0.3:0.9|Gió quét cả sân, đứng sau vật cản hoặc ngồi thấp.
bo_nhao|Bổ nhào|bước ra khỏi vùng|st|BAY|26|13|0|lan=1:1:3,ban_kinh=3.5:2.5:5,dau_dat=50:30:90|Bay cao, bóng in dưới đất, lao xuống và mắc lại một lúc.
mat_den|Mất đèn|giữ vùng sáng|khong|BO|40|6|1|so=3:2:5,ban_kinh=3.5:3:5,lau=140:80:200|Đèn sân tắt dần, ở ngoài vùng sáng là mất máu.
mam_hoi_mau|Mầm hồi máu|phá vật triệu hồi|goi|BO BOI|24|0|0|so=2:1:3,mau=10:5:30,hoi=0.01:0.004:0.02,lau=240:160:400|Mầm nối tia vào boss và hồi máu cho nó.
he_khien|Hộ vệ khiên|phá vật triệu hồi|goi|BO BAY BOI|30|0|0|so=2:1:3,lau=400:200:600|Hộ vệ đứng quanh giữ khiên cho boss.
vanh_khuyen|Vành khuyên|đứng sát boss|st|BO BAY BOI|28|12|1|trong=5:3.5:7,ngoai=16:10:22|Nổ cả sân trừ vòng sát chân boss.
song_khep|Sóng khép|nhảy|st|BO|28|10|0|tam=16:10:22,toc=0.5:0.35:0.8|Vành sóng chạy từ ngoài vào trong.
trong_luc|Trọng lực|đổi độ cao|khong|BO BAY BOI|30|8|1|ban_kinh=4:3:6,lau=60:40:100,nang=0:0:1|Ô nặng ghì xuống hoặc hất bay, tuỳ dấu.
do_khien|Đỡ khiên đúng lúc|đỡ khiên đúng lúc|st|BO|30|13|0|nhat=1:1:3,cua=10:6:14|Đòn chém có vạch sáng: giơ khiên đúng lúc, hoặc lùi quá bốn khối.
tra_dan|Trả đạn|đỡ khiên đúng lúc|st|BO BAY BOI|26|10|1|so=1:1:3,toc=0.45:0.3:0.7,mau_boss=0.02:0.01:0.04|Quả cầu chậm: đánh trúng thì nó quay về boss.
chiu_chung|Chịu chung|tụm lại|khong|BO BAY BOI|50|18|1|ban_kinh=3:2.5:4,nguoi=2:2:4|Một vòng phải có đủ người chia đòn; thiếu người thì cột đá đứng thay.
hau_quan|Hậu quân|mang vật về chỗ|khong|BO|60|12|1|so=2:1:4,han=200:140:300|Nhặt vật sáng rồi mang về bệ trước khi hết giờ.
cao_thap|Cao thấp|đổi độ cao|giu|BO|36|11|1|dot=2:1:4,cao=1.2:1:2|Tầng trên hoặc tầng dưới nổ, nhìn màu để đứng.
quay_mat|Quay mặt|nhìn đi chỗ khác|khong|BO BAY|34|10|1|goc=60:45:80,lau=20:10:40|Ai còn nhìn boss lúc mắt nó mở thì choáng.
theo_nhip|Theo nhịp|theo nhịp|khong|BO BOI|30|7|1|nhip=16:12:24,so=5:3:8|Chuông điểm nhịp, bước đúng nhịp thì không trúng.
doi_o|Đổi ô|đứng đúng ô|giu|BO|34|10|1|o=4:3:6,dot=3:2:5,sang=0.4:0.25:0.6|Sàn chia ô, đứng vào ô sáng trước khi nổ.
day_troi|Dây trói|ngắt bằng đòn đánh|khong|BO BAY BOI|26|6|0|so=1:1:4,mau=3:2:5,lau=80:50:120|Dây quấn chân, chém đứt bằng vài nhát.
guong_nguoi|Gương người|đi ngược gương|khong|BO BAY|30|10|1|lau=100:60:160,ban_kinh=2.5:2:3.5,keo=0.35:0:0.45|Bóng chép bước chân, đi sao cho bóng ra khỏi vùng nổ.
moc_no|Mồi nổ|phá vật triệu hồi|goi|BO BOI|40|13|1|so=3:1:6,ban_kinh=4:3:6,han=100:70:160|Mồi đếm ngược; đánh sớm thì nổ nhỏ và trúng boss.
lua_nuoc|Lửa nước|đổi độ cao|giu|BO BOI|34|8|1|dot=2:1:4,so=3:2:5|Nền đổi qua lại nóng và lạnh, đứng lên bệ đúng loại.
"""
# khuôn người chơi ngắt được trong lúc báo trước (DlChieu.hanNgat đọc cờ này)
NGAT = set("hut tia_xoay tia_thang trong_luc chiu_chung mat_den an_toan goi_linh mam_hoi_mau".split())
for d in MD.strip().splitlines():
    ma, ten, ne, vai, kieu, bao, st, phep, p, mo = d.split("|")
    ghi("modun", ma, {"ma": ma, "ten": ten, "lop": "dqboss.Md" + hoa(ma), "ne": ne, "vai": vai, "kieu": kieu.split(), "bao": int(bao), "st": float(st), "phep": phep == "1", "so": so(p), "mo_ta": mo}
        | ({"ngat": True} if ma in NGAT else {}))

NET = """
canh_giu|canh giữ một chỗ|ban_kinh=12:6:20,hoi=0.02:0:0.05|Không rời chỗ canh quá xa, về chỗ thì hồi máu.
giu_khoang_cach|giữ khoảng cách|tu=6:4:10,den=12:8:16|Lùi khi bị áp sát, tiến khi quá xa.
theo_dan|đi theo đàn|ban_kinh=10:6:14,gay=0.06:0.03:0.1|Mỗi đồng loại gần đó tăng sức đánh, tối đa năm con.
day_lui|đẩy lùi|luc=0.9:0.4:1.6,nhip=80:40:160|Cú đánh hất người lùi xa.
lao_toi|lao tới|tam=10:6:14,luc=1.1:0.7:1.6,nhip=100:60:180|Khựng lại lấy đà rồi lao thẳng.
nhay_cao|nhảy cao|luc=0.8:0.5:1.2,nhip=100:60:180,ban_kinh=2.5:2:4|Bật cao rồi giậm xuống.
goi_bay|gọi bầy|so=2:1:4,nhip=400:240:900,mau=0.5:0.2:0.9|Yếu máu thì gọi thêm đồng loại, một lần mỗi đợt.
giap_truoc|giáp cứng phía trước|chiu=0.35:0.2:0.6,goc=70:45:90|Đòn từ phía trước chỉ còn một phần.
de_vung|để lại vũng|ban_kinh=2:1.5:3,st=2:1:4,lau=80:40:120|Đi qua để lại vũng hại theo hệ.
nem_vat|ném vật|tam=12:8:18,st=5:3:9,nhip=80:50:140|Ném vật theo đường cong có thể lách.
keo_gan|kéo lại gần|tam=9:6:14,luc=0.8:0.5:1.3,nhip=120:80:200|Kéo người ở xa về phía mình.
manh_dem|mạnh ban đêm|gay=0.35:0.15:0.6,toc=0.15:0:0.3|Trời tối thì đánh mạnh và nhanh hơn.
rinh_sau|rình sau lưng|gay=0.8:0.4:1.4,tam=12:8:16|Chỉ áp sát khi người quay lưng; đòn sau lưng rất đau.
chua_ban|chữa đồng đội|ban_kinh=8:5:12,hoi=0.05:0.02:0.1,nhip=80:40:140,nguoi=0:0:1|Hồi máu cho con gần nhất đang bị thương.
don_tho|độn thổ|nhip=200:140:320,tam=8:5:12|Chui xuống đất rồi trồi cạnh người.
tang_hinh|tàng hình ngắn|lau=60:30:100,nhip=200:120:320|Mờ đi một lúc, đánh trúng thì hiện.
no_khi_chet|nổ khi chết|ban_kinh=3:2:5,st=8:4:14,cho=24:20:40|Chết xong nhấp nháy rồi nổ.
so_sang|sợ ánh sáng|muc=10:7:14,chiu=1.4:1.1:1.8|Đứng chỗ sáng thì yếu và lùi ra.
yeu_lung|chỉ yếu khi quay lưng|chiu=0.2:0.05:0.5,lung=1.6:1.2:2.2|Gần như không xước nếu đánh từ phía trước.
manh_mua|mạnh trong mưa|gay=0.4:0.2:0.7,hoi=0.01:0:0.03|Trời mưa hoặc dưới nước thì hồi máu, đánh mạnh.
dung_tuong|dựng tường|dai=3:2:5,lau=100:60:160,nhip=200:140:320|Dựng tường tạm chắn đường chạy.
cap_do|cắp đồ rồi chạy|so=2:1:5,toc=0.35:0.2:0.5|Đánh trúng thì lấy nguyên liệu 2.0 rồi chạy; hạ nó trả lại gấp đôi.
phan_than|phân thân|so=2:1:3,mau=0.35:0.2:0.6|Nửa máu thì tách thành các con nhỏ.
hut_mau|hút máu|phan=0.5:0.2:1|Hồi máu theo sát thương gây ra.
"""
for d in NET.strip().splitlines():
    ma, ten, p, mo = d.split("|")
    ghi("net", ma, {"ma": ma, "ten": ten, "lop": "dq2quai.Net" + hoa(ma), "so": so(p), "mo_ta": mo})

CP = """
dut_xich|Đứt Xích|so=3:2:4,mau=4:3:8,choang=80:60:100|Chém đứt các mắt xích nối boss với cột.
nen_tat|Thắp Nến|so=4:3:6,han=300:200:500,choang=80:60:100|Thắp lại số nến boss vừa thổi tắt.
do_khien_dung|Bẻ Thế Đánh|so=3:2:5,choang=80:60:100|Đỡ khiên trúng đòn của boss đủ số lần liên tiếp.
du_tuong|Mời Vào Tường|choang=90:60:110|Dụ boss lao vào cột hay tường.
tra_dan_du|Trả Lễ|so=3:2:5,choang=80:60:100|Đánh trả đủ số viên đạn về phía boss.
lo_loi|Lộ Lõi|mo=80:60:120,st=0.04:0.02:0.08,choang=80:60:100|Đánh vào lõi mở phía sau lưng boss trong lúc nó mở.
khac_he|Nghịch Hệ|st=0.06:0.03:0.1,han=200:140:300,choang=80:60:100|Gây đủ sát thương hệ khắc trong thời hạn.
im_lang|Im Lặng|lau=100:60:140,choang=90:60:110|Không ai đánh trong lúc boss lắng nghe.
pha_vat|Phá Tế Đàn|so=3:2:5,mau=12:6:30,choang=80:60:100|Phá các vật đang nuôi boss.
can_du|Cân Đủ|so=2:2:3,giu=40:20:80,choang=80:60:100|Đè đủ các ô cân cùng lúc; một mình thì dùng vật nặng có sẵn trên sân.
"""
for d in CP.strip().splitlines():
    ma, ten, p, mo = d.split("|")
    ghi("cachpha", ma, {"ma": ma, "ten": ten, "lop": "dqboss.Cp" + hoa(ma), "so": so(p), "mo_ta": mo})

LS = """
cot_sup|Cột Sụp|so=4:3:6,ben=2:1:4|Các cột che được đòn, chịu vài lần rồi sập.
nuoc_dang|Nước Dâng|cao=1:1:3|Nước dâng một khối mỗi giai đoạn.
lang_troi|Phiến Trôi|so=5:3:8,toc=0.04:0.02:0.08|Phiến nổi trôi chậm quanh tâm.
den_giu_sang|Đèn Giữ Sáng|so=4:2:6,ban_kinh=3:2.5:4|Vùng sáng quanh đèn đỡ một loại đòn.
san_thu_hep|Sân Thu Hẹp|con=0.65:0.6:0.85|Vành ngoài hỏng dần theo giai đoạn.
gio_thoi|Gió Thổi|nhip=400:300:600,luc=0.03:0.015:0.05|Gió đổi hướng theo nhịp, báo trước bằng hạt.
o_co|Bàn Cờ|o=4:3:6,nhip=300:200:500|Nền chia ô, ô sáng đỡ đòn.
hai_tang|Hai Tầng|cao=3:2:4,be=4:2:6|Có tầng cao và bệ nhảy.
cay_hoi|Cây Hồi|so=2:1:4,hoi=0.5:0.25:1|Cây hồi máu cho ai ở gần, kể cả boss.
tuyet_phu|Tuyết Phủ|day=3:2:6|Tuyết dày làm chậm, lửa dọn được tuyết.
goc_khuat|Góc Khuất|so=5:3:8|Tường thấp che tia nhưng không che vòng nổ.
troi_dem|Trôi Đêm|nhip=900:700:1400,lau=240:160:400|Sân sang đêm theo nhịp, boss đổi tính.
xac_linh|Xác Lính|st=0.01:0.005:0.02|Lính chết để lại vật nhặt, dùng đánh boss.
khong_luat|Sân Trống||Không có luật riêng, dành cho boss đã nhiều chiêu.
"""
for d in LS.strip().splitlines():
    ma, ten, p, mo = d.split("|")
    ghi("luatsan", ma, {"ma": ma, "ten": ten, "lop": "dqboss.Ls" + hoa(ma), "so": so(p), "mo_ta": mo})

DONG = """
no_lan|Nổ Lan|vukhi|moi=5:3:10,he=0.8:0.4:1.5,ban_kinh=3:2:4.5|Cứ đủ số nhát thì nổ quanh mục tiêu.
day_set|Dây Sét|vukhi|so=3:2:6,he=0.4:0.2:0.8,tam=6:4:9,nhip=30:20:80|Đòn nhảy sang các con gần đó.
hut_mau|Hút Máu|vukhi|phan=0.06:0.02:0.12,tran=2:1:4|Hồi máu theo sát thương, có trần mỗi giây.
dau_an|Dấu Ấn|vukhi|chong=4:3:8,he=1.2:0.6:2.2|Đánh dấu chồng, đủ dấu thì bùng.
pha_giap|Phá Giáp|vukhi|he=0.3:0.1:0.5|Mạnh hơn với kẻ nhiều giáp.
ket_lieu|Kết Liễu|vukhi|nguong=0.25:0.15:0.35,he=0.5:0.2:0.9|Mạnh hơn với kẻ sắp gục.
dam_lung|Đâm Lưng|vukhi|he=0.6:0.3:1|Mạnh hơn khi đánh từ phía sau.
nap_song|Nạp Sóng|vukhi|can=8:5:14,he=1.4:0.8:2.4,dai=9:6:14,hoi=20:10:100|Nạp bằng đòn đánh, chuột phải phóng sóng.
nem_ve|Ném Rồi Về|vukhi|he=0.9:0.5:1.5,tam=14:8:16,hoi=100:60:240|Ném vũ khí đi một vòng rồi quay về.
moc_keo|Móc Kéo|vukhi|tam=12:8:16,he=0.4:0.2:0.8,hoi=120:80:240|Kéo mục tiêu về, hoặc kéo mình tới con quá nặng.
hat_tung|Hất Tung|vukhi|luc=0.8:0.4:1.3,moi=4:3:8|Cứ vài nhát thì hất mục tiêu lên không.
vung_he|Vùng Hệ|vukhi|ban_kinh=2.5:2:4,he=0.2:0.1:0.4,lau=80:40:140,hoi=160:100:300|Để lại vùng gây hại theo hệ.
lao_chem|Lao Chém|vukhi|xa=6:4:9,he=1:0.6:1.8,hoi=120:80:240|Lướt tới và chém mọi thứ trên đường.
nhay_dap|Nhảy Đập|vukhi|cao=0.9:0.6:1.3,ban_kinh=4:3:6,he=1.2:0.7:2,hoi=160:100:300|Bật lên rồi nện xuống.
the_thu|Thế Thủ|vukhi|cua=12:8:18,he=1.5:0.8:2.5,hoi=80:50:160|Bấm đúng lúc bị đánh thì chặn và trả đòn.
dung_nhip|Đúng Nhịp|vukhi|nhip=16:12:26,cua=4:3:6,cong=0.12:0.06:0.2,toi_da=5:3:8|Đánh đều nhịp thì mỗi nhát mạnh dần.
cuong_mau|Cuồng Máu|vukhi|he=0.5:0.25:0.9|Càng ít máu càng đánh đau.
mua_ten|Mưa Tên|vukhi|so=8:5:14,he=0.25:0.12:0.45,hoi=200:140:400|Gọi mưa tên xuống chỗ nhìn.
goi_bong|Gọi Bóng|vukhi|lau=200:120:320,he=0.3:0.15:0.5,hoi=500:300:900|Bóng đánh cùng người cầm.
dong_cung|Đóng Cứng|vukhi|moi=6:4:10,lau=30:20:50|Đủ nhát thì mục tiêu cứng lại một lúc; boss chỉ chậm.
gai_chong|Gai Chồng|vukhi|chong=6:4:10,he=0.08:0.04:0.15,lau=100:60:160|Mỗi nhát thêm một tầng gai rút máu dần.
ghi_no|Ghi Nợ|vukhi|phan=0.3:0.15:0.5,lau=100:60:160,hoi=260:180:500|Ghi lại sát thương trong một lúc rồi trả thêm một phần.
phan_doi|Phân Đôi|vukhi|he=0.5:0.3:0.8,tam=5:3:7|Đòn đánh chia thêm cho con thứ hai gần nhất.
soi_sang|Soi Sáng|vukhi|he=0.2:0.1:0.4,lau=100:60:200|Mục tiêu bị soi thì cả đội đánh đau hơn, và lộ hình.
do_quang|Dò Quặng|congcu|ban_kinh=10:6:16,lau=100:60:200,hoi=300:200:900|Chỉ hướng quặng gần nhất cùng loại đang cầm ở tay phụ.
dao_rong|Đào Rộng|congcu|canh=3:3:5|Đào cả mặt vuông; ngồi thì đào một ô.
gat_trong|Gặt Trồng|congcu|ban_kinh=2:1:4,hoi=10:5:40|Gặt cây chín rồi trồng lại ngay.
hut_do|Hút Đồ|congcu|ban_kinh=6:4:10|Đồ rơi do mình đào bay về túi.
moc_minh|Móc Mình|congcu|tam=20:12:30,hoi=60:40:160|Móc vào khối và kéo mình tới.
den_tam|Đèn Tạm|congcu|lau=1200:600:2400,hoi=20:10:60|Đặt đốm sáng tự tan, không tốn đuốc.
la_ban|La Bàn Địa Chí|congcu|hoi=600:300:2400|Chỉ công trình 2.0 gần nhất chưa tìm ra.
chat_cay|Chặt Cây|congcu|toi_da=48:24:96|Hạ cả cây đứng tự nhiên từ gốc.
cau_tam|Cầu Tạm|congcu|dai=8:5:16,lau=200:120:400,hoi=200:120:500|Trải cầu sáng về phía trước rồi tự tan.
dem_roi|Đệm Rơi|congcu|hoi=400:200:900|Rơi từ cao không mất máu, một lần mỗi hồi.
goi_ban|Gọi Bạn|congcu|hoi=1200:600:3600|Đánh dấu chỗ đứng cho cả đội thấy.
soi_quai|Soi Quái|congcu|ban_kinh=16:8:16,lau=100:60:200,hoi=400:200:900|Lộ quái quanh mình qua tường.
nung_tay|Nung Tay|congcu|phan=0.5:0.2:1|Quặng đào ra có phần được nung sẵn.
cau_ca|Bùa Câu|congcu|nhanh=0.3:0.1:0.5|Cá cắn nhanh hơn, có phần quà riêng.
thuan_thu|Thuần Thú|congcu|hoi=200:100:600|Dỗ thú hoang đi theo, thu gọn thú của mình.
doc_ke|Đọc Kẻ Địch|congcu|hoi=40:20:100|Nhìn quái thì biết hệ, nết, điểm yếu.
"""
for d in DONG.strip().splitlines():
    ma, ten, loai, p, mo = d.split("|")
    ghi("dong", ma, {"ma": ma, "ten": ten, "loai": loai, "lop": "dq2vukhi.Dong" + hoa(ma), "so": so(p), "mo_ta": mo})

BAC = ["Tro Nguội", "Than Hồng", "Đốm Lửa", "Đuốc Canh", "Lửa Rèn", "Hoả Ấn", "Hồn Hoả", "Lửa Cổ", "Tinh Hoả", "Nhật Thực", "Rạng Đông", "Thần Khí"]
GAY = [.50, .65, .82, 1, 1.12, 1.26, 1.42, 1.60, 1.82, 2.08, 2.39, 2.76]
THU = [1, 1, 1, 1, 1.08, 1.17, 1.27, 1.38, 1.51, 1.66, 1.83, 2.02]
MO = {5: "tuyệt kỹ bản yếu", 7: "chọn nhánh", 8: "tuyệt kỹ đủ", 12: "hai nhánh hợp lại"}
for i, t in enumerate(BAC, 1):
    ghi("bac", f"b{i:02}", {"ma": f"b{i:02}", "so": i, "ten": t, "gay": GAY[i - 1], "thu": THU[i - 1], "nhap": True, "mo": MO.get(i, ""), "gia": {}, "dieu_kien": {}})
print("ghi", dem, "tep")
