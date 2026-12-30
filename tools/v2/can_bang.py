"""Máy mô phỏng cân số: đọc dữ liệu trong mod/res/dq2, in năm bảng và chỉ ra chỗ lệch kèm số nên sửa.

  python -I -X utf8 tools/v2/can_bang.py             in năm bảng, dòng cuối 'CAN BANG: ...'
  python -I -X utf8 tools/v2/can_bang.py --sua       thêm tệp .ai-tmp/can-bang/sua.json (khuôn của ghi_du_lieu.py)
  python -I -X utf8 tools/v2/can_bang.py --tu-kiem   dữ liệu giả cố ý lệch phải bị bắt, dữ liệu giả cân thì không

Tệp thiếu, hỏng hoặc còn "nhap" thì bỏ qua và nói rõ. Mọi số ghi "ước tính" là giả định chưa đo trên máy chủ.
Bảng 4 và 5 dùng chung nhịp mỗi giờ và cách chia giờ của tools/v2/tinh_gio_bac.py để hai công cụ không nói khác nhau.
"""
import contextlib
import copy
import importlib.util
import json
import math
import re
import statistics
import sys
from pathlib import Path

GOC = Path(__file__).resolve().parents[2]
DU_LIEU = GOC / "mod" / "res" / "dq2"

VAI = ("hiep_si thiet_ve tien_thu chu_su te_tu cuong_chien anh_sat thuong_ky trong_tran "
       "hoa_khi_su ngu_linh_su phong_an_su").split()

# ---- vũ khí (bảng 1) ----
ST_CAY = 16.0        # đo từ dữ liệu: danh x toc chia nhân bậc của cay_hiep_si_04 và các món độc đều ra khoảng 16
LECH_MON = 0.10      # món lệch quá một phần mười so với cây chuẩn cùng bậc thì nêu tên (đề xuất 2 mục 3.1)
# Phần sát thương một dòng cộng thêm, ước tính từ tham số mặc định của dòng (nhịp kích, số con trúng). Dòng công cụ: 0.
DONG = {"cuong_mau": .12, "dam_lung": .18, "dau_an": .20, "day_set": .15, "dong_cung": .05, "dung_nhip": .15,
        "gai_chong": .12, "ghi_no": .10, "goi_bong": .12, "hat_tung": .05, "hut_mau": 0.0, "ket_lieu": .10,
        "lao_chem": .10, "moc_keo": .03, "mua_ten": .12, "nap_song": .12, "nem_ve": .10, "nhay_dap": .10,
        "no_lan": .15, "pha_giap": .08, "phan_doi": .12, "soi_sang": .08, "the_thu": .08, "vung_he": .10}
DONG_TB = sum(DONG.values()) / len(DONG)  # dùng cho vai chưa có món, để không vai nào được lợi vì thiếu dữ liệu
# Phần thời gian đánh được. Đề xuất 2 mục 4.2, ước tính trên giấy.
THOI_GIAN = {"hiep_si": .82, "thiet_ve": .86, "cuong_chien": .80, "thuong_ky": .80, "anh_sat": .74, "tien_thu": .94,
             "hoa_khi_su": .74, "chu_su": .80, "te_tu": .86, "trong_tran": .88, "ngu_linh_su": .88, "phong_an_su": .84}
# Phần bù khi một mình mà lớp vai tự nhân (gây, chịu), ngoài "mot_minh" của tệp vai. --tu-kiem so với hằng trong mã.
BU_LOP = {"thiet_ve": (1.20, .98), "hoa_khi_su": (1.0, .92), "te_tu": (1.32, 1.0), "trong_tran": (1.32, .82),
          "ngu_linh_su": (1.10, .93), "phong_an_su": (1.22, .88)}
THOI_GIAN_CHUAN = .80  # đề xuất 2 lấy 80 % làm mốc chia
LECH_VAI = .15         # yêu cầu của gói
NHOM = (1, 3, 6)

# ---- thời gian hạ (bảng 2) ----
TRUNG_BOSS = .45       # ước tính: né chiêu, đổi giai đoạn, boss di chuyển nên chỉ chừng nửa nhát trên giấy tới đích
TRUNG_QUAI = .70       # ước tính: áp sát, quái bật lùi, đổi mục tiêu
# Hạng S chấm hai điểm của một người đúng bậc, không lấy trung bình sáu tình huống: Uy Hiếp là thứ kéo trận theo sức người chơi, nên trận dài
# tới qua nó chứ không qua máu trơn.
S_KHONG_UH_TU = 180           # không Uy Hiếp: ít nhất chừng ấy giây, mọi boss S
S_UH_TU, S_UH_DEN = 300, 540  # Uy Hiếp đủ số mũ cuối: trong khoảng này
S_UH_DEN_MAM = 720            # trần riêng cho boss S có mầm hồi máu: kiểu trận bền bỉ, phần tự hồi kéo dài trận chứ máu không dày thêm
# bậc giữa của hạng, giây dưới, giây trên (hạng B, A: trung bình nhân sáu tình huống; hạng S: một người có Uy Hiếp)
HANG_BAC = {"B": (5, 90, 180), "A": (8, 180, 300), "S": (11, S_UH_TU, S_UH_DEN)}
# Hai cách phá đòi gây một phần máu tối đa của boss trong thời hạn (cachpha: tham số phần máu, tham số số tick, phần thời gian đánh trúng).
# Phần thời gian là ước tính: lõi mở thì boss đứng yên; nghịch hệ chỉ tính nhát đúng hệ hoặc nhát rơi.
PHA_HAN = {"lo_loi": ("st", "mo", .80), "khac_he": ("st", "han", .50)}
PHA_TRE = 20           # ước tính: một giây để thấy cửa mở và tới nơi
# Mầm hồi máu trả boss một phần máu TỐI ĐA mỗi giây (MdMamHoiMau; một mình chỉ mọc một mầm), nên boss càng trâu thì nó càng lấn sức đánh.
# Ước tính: một người gãy mầm sau 5 giây, khoảng 40 giây boss ra lại chiêu này; phần hồi không được quá một phần tư sức đánh.
MAM_SONG, MAM_NHIP, MAM_PHAN = 5, 40, .25
# Hai chiêu ký tên hạng S cũng hồi một phần máu tối đa (tham số "hoi"), chỉ ra từ giai đoạn của chiêu. Ước tính: chiêu quay lại sau KY_NHIP giây
# (một vòng tám chiêu); một người để rễ ngập mặn còn 3, 2, 2 góc ở ba con triều (KY_GOC) và không đập đứt mạch quặng nào trước nhịp cuối.
KY_NHIP, KY_GOC = 60, 7
KY_LOP = {"ky_rung_dam_chua_re_ngap": "MdKyRungDamChuaReNgap", "ky_long_dat_to_mach": "MdKyLongDatToMach"}
# Lớp bền của boss dữ liệu (DlBen.HANG_S): sát thương người chơi lên boss chia chừng này. Cửa phá không bị chia; xích và cây hồi cũng chia theo.
BEN = {"S": 1.5}
# Mầm hồi máu chỉ chia theo khi MdMamHoiMau gọi DlBen.hoi; đọc thẳng từ mã để hai bên không nói khác nhau.
MAM_CHIA = "DlBen.hoi(" in (GOC / "mod" / "src" / "dqboss" / "MdMamHoiMau.java").read_text("utf-8")
KY_CHIA = {k: "DlBen.hoi(" in (GOC / "mod" / "src" / "dqboss" / f"{v}.java").read_text("utf-8") for k, v in KY_LOP.items()}
# Xích nuôi máu (CpDutXich): mỗi sợi trả HOI_XICH máu tối đa mỗi giây, chỉ từ giai đoạn 2; đứt hết thì XICH_NGHI giây sau mọc lại, tối đa
# XICH_LUOT lượt. Ước tính: một người mất XICH_CHAY giây để tới mỗi mắt xích, rồi chém đủ số nhát của khuôn ở nhịp XICH_NHAT nhát mỗi giây.
HOI_XICH, XICH_NGHI, XICH_LUOT = .001, 45, 3
XICH_CHAY, XICH_NHAT = 2, 1.3
# Cây hồi (LsCayHoi): boss đứng cạnh thì được HOI_CAY máu tối đa mỗi giây; chém CAY_NHAT nhát thì cây héo CAY_HEO giây.
# Ước tính về phía xấu: cây nào vừa mọc lại cũng có boss đứng cạnh, và đội mất CAY_SONG giây mới chém xong.
HOI_CAY, CAY_NHAT, CAY_HEO, CAY_SONG = .001, 4, 30, 5
QUAI_BAC, QUAI_TU, QUAI_DEN = 4, 2.0, 6.0  # quái thường chấm ở mốc đồ netherite (bậc IV), một người
TRAN_MAU = 2500        # trần máu boss trong khuôn dữ liệu
MOI_NGUOI, TOI_DA_NGUOI = .45, 6  # Tran.heDoi trong mã: máu boss cộng 45 % mỗi người, tính tới 6
TRAN_LOP_DOI = .35     # trần phần đồng đội cho sát thương (đề xuất 2 mục 2.3)

# ---- đòn giết người (bảng 3) ----
MAU_NGUOI = 20.0       # máu gốc, không tính máu cộng thêm
GIAP_BOSS = (20, 12)   # netherite (giáp, độ cứng): mốc đồ khi đi đánh boss
GIAP_QUAI = (15, 0)    # sắt: mốc đồ của người còn đang sợ quái thường (đề xuất 2 mục 6.2)
TINH_ANH_BAC = 5       # ước tính: người săn tinh anh đã mặc netherite, vũ khí bậc V
DON_TU, DON_DEN = 4, 9
# Đo trên máy thử (độ khó Khó): 5A-4 đòn 3 của quái mất 4,7025 = 3 x 1,5 x 1,045; 1A-39 ô đỏ st 10 mất 12,78 = 10 x 1,5 x 0,8 x 1,065.
KHO = 1.5              # độ Khó nhân trước giáp, cả đòn đánh lẫn đòn phép
MOT_MINH = .8          # liDon.motMinh của cauhinh/dq-boss.json, chỉ đòn của boss và lính của nó; --tu-kiem so với tệp
# Đo: quái mang cấp Runeforged 9 tới 19, mỗi cấp 0,5 % sức đánh, trần 24. Lấy cấp 12. Boss dữ liệu và lính của nó từ vòng 8 không nhận cấp.
RUNE_QUAI = 1 + .005 * 12
# Đòn phép (indirect_magic) nằm trong thẻ bypasses_armor và AttackDamageReducer của MCEndgame bỏ hẳn bước giáp với thẻ ấy;
# chỉ Bảo Vệ đỡ được. st từ mức dưới đây trở lên thì Tran.danh đổi thành đòn thường (donManhTu của cauhinh/dq-boss.json).
DON_MANH = 18
# Mốc chấm đòn phép theo hạng: (máu, phần Bảo Vệ giảm, tên). Người ấy phải chịu được ít nhất DON_TU đòn khi Uy Hiếp đủ mũ.
# Hạng B là boss đầu tiên gặp nên chấm bằng người 20 máu mặc netherite không phù phép. Hạng A và S chấm bằng người 53 máu, netherite Bảo Vệ IV
# (bộ đồ đo ở ghi chép đo của bản 1.5; Bảo Vệ 16 điểm giảm 64 %). Vai và bậc không cho thêm máu; 53 máu là 20 gốc cộng 34 của 12 boss gốc hạ
# lần đầu (cauhinh/quantri-boss.json), đá rune máu trên giáp chưa tính.
MOC_PHEP = {"B": (20.0, 0.0, "20 máu, không BV"), "A": (53.0, .64, "53 máu, BV IV"), "S": (53.0, .64, "53 máu, BV IV")}
# Luật trần: một đòn có báo trước không lấy quá 85 % của 20 máu, kể cả khi đứng yên không giáp (nen.bao_truoc của bang/uyhiep.json).
TRAN_BAO_TRUOC = .85
GHEP = .8              # DlChieu.GHEP: mỗi nửa của chiêu ghép
CAN_NHIP = {"vung", "tia_xoay", "loc_duoi", "cuong_phong", "mat_den", "theo_nhip"}  # DlChieu.CAN_NHIP
# Phần lớn nhất của st mà một đòn của khuôn ký tên lấy (đọc từ LuotChieu.trung trong lớp MdKy...); khuôn khác tối đa là 1.
# Ấn Nuốt Hồn: một mình chỉ có bốn hồn (soHon) nên nang() tối đa 1, nhân 1,25 ở hồi cuối; hai người lên 1,375, từ ba người 1,5.
PHAN_KY = {"ky_nether_co_nguc_vuong": 1.2, "ky_nether_van_hon_chung": 1.25, "ky_sa_mac_nhat_quy": 1.25,
           "ky_sa_mac_chu_suoi": 1.2, "ky_san_chuong_dai_soai": 1.2, "ky_phe_tich_thu_chuong": .75}

# ---- nguyên liệu (bảng 4) ----
# Đề xuất 2 mục 3.4 "Nhịp nhắm": một giờ công đáng giá chừng ấy món, dùng làm tỉ giá giữa các nguyên liệu.
NHIP_NHAM = {"tro_canh": 60, "dong_an": 12, "than_hon": 10, "trang_su": 5, "manh_thien_dang": 3, "sap_rang_dong": 2.5}
RAID_MOI_GIO = 2.5     # ước tính: trận 20 phút cộng gọi đội
DOT_MOI_RAID = 6       # ước tính: trận có 5 tới 7 đợt
LECH_DUONG = 1.25      # yêu cầu của gói: đường lời nhất chia đường kém nhất


def nap(goc, ghi_chu):
    """Đọc mọi tệp của các thư mục cần dùng; bỏ tệp hỏng hoặc còn nháp."""
    ra = {}
    for t in ("vai", "bac", "vukhi", "boss", "quai", "coche", "bang", "modun", "cachpha", "luatsan", "congtrinh"):
        ds, nhap, hong = [], 0, []
        for f in sorted((goc / t).glob("*.json")):
            try:
                o = json.loads(f.read_text("utf-8-sig"))
            except (ValueError, OSError):
                hong.append(f.name)
                continue
            if not isinstance(o, dict):
                hong.append(f.name)
            elif o.get("nhap"):
                nhap += 1
            else:
                ds.append(o)
        ra[t] = ds
        if nhap:
            ghi_chu.append(f"{t}: bỏ {nhap} tệp còn nháp")
        if hong:
            ghi_chu.append(f"{t}: bỏ tệp hỏng {', '.join(hong)}")
    return ra


def bu_mot_minh(vai):
    """(gây, chịu) nhân thêm khi đi một mình: "mot_minh" của tệp vai (kẹp như SoVai.nen) nhân phần lớp vai tự bù."""
    khai = vai.get("mot_minh")
    khai = khai if isinstance(khai, dict) else {}
    lop = BU_LOP.get(vai["ma"], (1.0, 1.0))
    ra = []
    for o, k in zip(("gay", "chiu"), lop):
        v = khai.get(o, 1)
        ra.append(k * (max(.5, min(1.6, v)) if isinstance(v, (int, float)) else 1))
    return tuple(ra)


def giam_giap(don, giap, cung):
    """Phần sát thương giáp game gốc chặn được của một đòn."""
    return min(20.0, max(giap / 5, giap - don / (2 + cung / 4))) / 25


class Mau:
    """Các số suy ra từ dữ liệu: nhân bậc, vai, Uy Hiếp, sức đánh từng vai từng bậc."""

    def __init__(self, d):
        self.d = d
        self.bac = {b["so"]: b for b in d["bac"]}
        self.vai = {v["ma"]: v for v in d["vai"] if v["ma"] in THOI_GIAN and v.get("gay") and v.get("chiu")}
        self.modun = {x["ma"]: x for x in d.get("modun", [])}
        uh = next((b for b in d["bang"] if b.get("ma") == "uyhiep"), None)
        self.moc_cong, self.moc_thu, self.don_thu, self.mu = 12.8, 75.8, 8, 0.0
        if uh:
            self.moc_cong, self.moc_thu, self.don_thu = (uh["moc"][k] for k in ("cong", "thu", "don_thu"))
            self.mu = max(uh["lich"], key=lambda x: x["tu_ngay"])["mu"]

    def gay(self, b):
        return self.bac[b]["gay"]

    def mon(self, vai, b):
        return [w for w in self.d["vukhi"] if w.get("loai") == "cay" and w.get("vai") == vai and w.get("bac") == b]

    def dong_cho(self, b):
        return 1 if b <= 6 else 2 if b <= 11 else 3

    def vu_khi(self, vai, b):
        """(ST mỗi giây của món kể cả dòng, có món thật không)."""
        that = self.mon(vai, b)
        if that:
            return statistics.mean(w["danh"] * w["toc"] * (1 + sum(DONG.get(x["ma"], 0) for x in w.get("dong", [])))
                                   for w in that), True
        return ST_CAY * self.gay(b) * (1 + DONG_TB * self.dong_cho(b)), False

    def st_vai(self, vai, b):
        return self.vu_khi(vai, b)[0] * self.vai[vai]["gay"] * THOI_GIAN[vai]

    def tb(self, ham):
        return statistics.mean(ham(v) for v in self.vai)

    def dai(self, b, doi=1.0):
        """doi: phần đồng đội cho. LopDon báo sức đánh cho Uy Hiếp SAU lớp ĐỘI nên phần ấy cũng nằm trong C."""
        c = self.tb(lambda v: self.vu_khi(v, b)[0] * self.vai[v]["gay"]) * doi / self.moc_cong
        return max(1.0, c ** self.mu)

    def nhan_don(self, don, giap, b, bao_ve=0.0):
        """Sát thương một đòn sau giáp (None: đòn phép, giáp không đỡ), Bảo Vệ, bậc và vai; trung bình các vai lúc đi một mình."""
        qua = 1 if giap is None else 1 - giam_giap(don, *giap)
        return don * qua * (1 - bao_ve) / self.bac[b]["thu"] * self.tb(lambda v: self.vai[v]["chiu"] * bu_mot_minh(self.vai[v])[1])

    def dau(self, giap, b, mau=MAU_NGUOI, bao_ve=0.0):
        """Uy Hiếp nhân đòn lên người này; độ bền tính như DqUyHiep.doBen: máu, giáp trước đòn don_thu, Bảo Vệ, bậc, vai."""
        giam = 1 - self.nhan_don(self.don_thu, giap, b, bao_ve) / self.don_thu
        return max(1.0, (mau / (1 - min(giam, .995)) / self.moc_thu) ** self.mu)


def bang_vai(m, loi, sua, in_):
    in_("BẢNG 1. ST/giây từng vai (món x nhân vai x thời gian đánh x dòng), rồi chỉ số đã tính phần cho bạn")
    in_("bậc " + " ".join(f"{v[:7]:>7}" for v in m.vai))
    te = {}  # vai -> [(độ lệch, bậc, nhóm, tỉ số)]
    that = 0
    for b in sorted(m.bac):
        cs = {}
        for n in NHOM:
            k, gt = n - 1, {}
            chuan = ST_CAY * m.gay(b) * (1 + DONG_TB * m.dong_cho(b))
            for v, o in m.vai.items():
                bu_gay, bu_chiu = bu_mot_minh(o)
                gay = m.st_vai(v, b) / chuan / THOI_GIAN_CHUAN * (bu_gay if k == 0 else 1) + k * o.get("ban_cong", 0)
                song = 1 / o["chiu"] / (bu_chiu if k == 0 else 1) + k * o.get("ban_song", 0)
                gt[v] = math.sqrt(gay * song)
            tb = statistics.mean(gt.values())
            cs[n] = {v: 100 * x / tb for v, x in gt.items()}
            for v, x in cs[n].items():
                te.setdefault(v, []).append((abs(x / 100 - 1), b, n, x / 100))
        that += sum(m.vu_khi(v, b)[1] for v in m.vai)
        in_(f"{b:>3} " + " ".join(f"{m.st_vai(v, b):>7.1f}" for v in m.vai))
    for n in NHOM:
        in_(f"cs{n} " + " ".join(f"{100 * statistics.mean(x[3] for x in te[v] if x[2] == n):>7.0f}" for v in m.vai))
    in_(f"(cs1, cs3, cs6: chỉ số khi đi 1, 3, 6 người, 100 = trung bình; {that}/{len(m.vai) * len(m.bac)} ô có món thật, còn lại dùng cây chuẩn)")
    for v, ds in te.items():
        lech = [x for x in ds if x[0] > LECH_VAI]
        if lech:
            _, b, n, ti = max(lech)
            tb = statistics.mean(x[3] for x in ds)
            # chỉ số là căn của (gây x sống) nên đổi nhân gây theo bình phương tỉ số
            moi = round(m.vai[v]["gay"] / tb ** 2, 2)
            loi.append(f"vai {v}: lệch {ti * 100 - 100:+.0f} % (bậc {b}, nhóm {n}), {len(lech)} ô quá {LECH_VAI:.0%};"
                       f" gay {m.vai[v]['gay']} nên sửa {moi}")
            sua.setdefault("vai", {}).setdefault(v, {})["gay"] = moi
    for w in m.d["vukhi"]:
        if w.get("loai") not in ("cay", "doc") or w.get("bac") not in m.bac:
            continue
        ti = w["danh"] * w["toc"] / (ST_CAY * m.gay(w["bac"]))
        if abs(ti - 1) > LECH_MON:
            moi = round(w["danh"] / ti, 1)
            loi.append(f"món {w['ma']}: ST/giây lệch {ti * 100 - 100:+.0f} % so với bậc {w['bac']}; danh {w['danh']} nên sửa {moi}")
            sua.setdefault("vukhi", {}).setdefault(w["ma"], {})["danh"] = moi


def ben(boss):
    return BEN.get(boss.get("hang"), 1.0)


def giay_ha_tho(m, boss, b, n, uy_hiep):
    """Số giây gây đủ số máu của boss, chưa tính lớp bền và phần boss tự hồi."""
    cs = boss["chi_so"]
    mau = cs["mau"] * (1 + MOI_NGUOI * (min(n, TOI_DA_NGUOI) - 1))
    don = m.tb(lambda v: statistics.mean([w["danh"] for w in m.mon(v, b)] or [ST_CAY * m.gay(b) / 1.3]) * m.vai[v]["gay"])
    st = m.tb(lambda v: m.st_vai(v, b) * (bu_mot_minh(m.vai[v])[0] if n == 1 else 1))
    doi = 1 + min(TRAN_LOP_DOI, m.tb(lambda v: m.vai[v].get("ban_cong", 0)) * (n - 1))
    st *= n * doi * TRUNG_BOSS * (1 - giam_giap(don, cs.get("giap", 0), cs.get("giap", 0) / 4))  # Tran.nhan: độ cứng = giáp / 4
    return mau * (m.dai(b, doi) if uy_hiep else 1) / st


def so_khuon(m, loai, muc, ten):
    """Tham số của một mục trong tệp boss, không khai thì lấy số mặc định của khuôn."""
    khai = next((x for x in m.d.get(loai, []) if x["ma"] == muc["ma"]), {}).get("so", {})
    return (muc.get("so") or {}).get(ten, khai.get(ten, {}).get("mac", 0))


def hoi_xich(m, boss, n, tho):
    """Xích trả cho boss mấy phần máu tối đa trong cả trận dài tho giây, khi n người chia nhau chém đứt từng sợi."""
    muc = next((x for x in boss.get("cach_pha", []) if x["ma"] == "dut_xich"), None)
    if muc is None:
        return 0.0
    so, gd = so_khuon(m, "cachpha", muc, "so"), boss["chi_so"].get("so_gd", 2)
    moi = (XICH_CHAY + so_khuon(m, "cachpha", muc, "mau") / XICH_NHAT) / n  # giây để đứt một sợi
    luot = min(XICH_LUOT, tho * (gd - 1) / gd / (moi * so + XICH_NGHI))
    return HOI_XICH / ben(boss) * luot * moi * so * (so + 1) / 2


def hoi_mam(m, boss):
    """[(tên chiêu, hoi đang khai, giai đoạn bắt đầu ra)] của các chiêu mọc mầm."""
    mac = m.modun.get("mam_hoi_mau", {}).get("so", {}).get("hoi", {}).get("mac", 0)
    return [(c.get("ten", "?"), (c.get("so") or {}).get("hoi", mac), c.get("gd", 1)) for c in boss.get("chieu", [])
            if "mam_hoi_mau" in (c.get("ghep") or [c.get("modun")])]


def nhip_mam(boss):
    """Phần thời gian có một mầm đang nuôi boss, đã chia theo lớp bền nếu mã có chia."""
    return MAM_SONG / MAM_NHIP / (ben(boss) if MAM_CHIA else 1)


def hoi_cay(boss):
    """Cây hồi trả cho boss mấy phần máu tối đa mỗi giây, trung bình cả nhịp. Luật sân thứ hai chỉ chạy ở giai đoạn cuối nên không tính."""
    co = any(x["ma"] == "cay_hoi" for x in boss.get("luat_san", [])[:1])
    return HOI_CAY / ben(boss) * CAY_SONG / (CAY_SONG + CAY_HEO) if co else 0.0


def hoi_ky(m, boss):
    """[(tên chiêu, phần máu tối đa mỗi giây lúc chiêu còn ra, giai đoạn bắt đầu ra)] của hai chiêu ký tên biết hồi."""
    ra = []
    for c in boss.get("chieu", []):
        ma = c.get("modun")
        if ma not in KY_LOP:
            continue
        muc = {"ma": ma, "so": c.get("so")}
        # mạch đỏ mỗi nhịp trước nhịp cuối: một, một, rồi hai (MdKyLongDatToMach.soDo)
        lan = KY_GOC if ma == "ky_rung_dam_chua_re_ngap" else sum(2 if d >= 2 else 1 for d in range(int(so_khuon(m, "modun", muc, "dap")) - 1))
        toc = so_khuon(m, "modun", muc, "hoi") * lan / KY_NHIP / (ben(boss) if KY_CHIA[ma] else 1)
        ra.append((c.get("ten", "?"), toc, c.get("gd", 1)))
    return ra


def giay_ha_boss(m, boss, b, n, uy_hiep):
    """Số giây hạ boss, gồm lớp bền và phần nó tự hồi; vô hạn khi nó hồi nhanh hơn sức đánh."""
    tho = giay_ha_tho(m, boss, b, n, uy_hiep) * ben(boss)
    so_gd, tong = boss["chi_so"].get("so_gd", 2), 0.0
    for g in range(1, so_gd + 1):  # các giai đoạn chia đều máu (LoaiBoss.nguongGd); chiêu hồi chỉ tính từ giai đoạn nó được ra
        mam = max((h for _, h, gd in hoi_mam(m, boss) if gd <= g), default=0) * nhip_mam(boss)
        con = 1 - tho * (mam + hoi_cay(boss) + sum(toc for _, toc, gd in hoi_ky(m, boss) if gd <= g))
        if con <= 0:
            return math.inf
        tong += tho / so_gd / con
    return tong * (1 + hoi_xich(m, boss, n, tho))


def thieu_pha(m, boss, b):
    """Cách phá mà một người, Uy Hiếp đủ mũ, đánh hết cửa cũng không đủ: [(chỗ trong cach_pha, mã, phần làm được)]."""
    ra = []
    khai = {x["ma"] for x in m.d.get("cachpha", [])}
    for i, x in enumerate(boss.get("cach_pha", [])):
        if x["ma"] not in PHA_HAN or x["ma"] not in khai:
            continue
        st, han, trung = PHA_HAN[x["ma"]]
        so = {k: so_khuon(m, "cachpha", x, k) for k in (st, han)}
        ca_tran = giay_ha_tho(m, boss, b, 1, True) * TRUNG_BOSS / trung  # cửa phá cộng số trước lớp bền
        lam = max(0, so[han] - PHA_TRE) / 20 / (so[st] * ca_tran)
        if lam < 1:
            ra.append((i, x["ma"], lam))
    return ra


def hoi_qua(m, boss, b):
    """Phần boss tự hồi lấn quá MAM_PHAN sức đánh của một người, Uy Hiếp đủ mũ: [câu báo]."""
    tho = giay_ha_tho(m, boss, b, 1, True) * ben(boss)  # một người gây 1 / tho máu tối đa mỗi giây
    ra = []
    for ten, hoi, _ in hoi_mam(m, boss):
        phan = hoi * nhip_mam(boss) * tho
        if phan > MAM_PHAN + 1e-9:
            moi = math.floor(MAM_PHAN / tho / nhip_mam(boss) * 2000) / 2000
            ra.append(f"«{ten}»: mầm hồi máu lấy lại {phan:.0%} sức đánh của một người; hoi {hoi} nên sửa {moi}")
    for ten, toc, _ in hoi_ky(m, boss):  # chấm riêng lúc chiêu còn ra, không pha loãng ra cả trận
        if toc * tho > MAM_PHAN + 1e-9:
            ra.append(f"«{ten}»: chiêu ký tên lấy lại {toc * tho:.0%} sức đánh của một người; hoi nên nhân {MAM_PHAN / toc / tho:.2f}")
    for ten, hang, phan in (("xích", "HOI_XICH", hoi_xich(m, boss, 1, tho)), ("cây", "HOI_CAY", hoi_cay(boss) * tho)):
        if phan > MAM_PHAN + 1e-9:
            ra.append(f"{ten} hồi máu lấy lại {phan:.0%} sức đánh của một người; {hang} nên nhân {MAM_PHAN / phan:.2f}")
    return ra


def giay_ha_quai(m, q, uy_hiep):
    st = m.tb(lambda v: m.st_vai(v, QUAI_BAC)) * TRUNG_QUAI
    return q["chi_so"]["mau"] * (m.dai(QUAI_BAC) if uy_hiep else 1) / st


def s_uh_den(m, boss):
    """Trần số giây có Uy Hiếp của một boss S: con mọc mầm hồi máu (MdMamHoiMau) được trận dài hơn."""
    return S_UH_DEN_MAM if hoi_mam(m, boss) else S_UH_DEN


def cham_s(khong, co, den=S_UH_DEN):
    """Vì sao số giây của một boss S trái luật hai điểm; rỗng là được. khong, co: một người đúng bậc, không và có Uy Hiếp."""
    ly = []
    if khong < S_KHONG_UH_TU:
        ly.append(f"không Uy Hiếp hạ trong {khong:.1f} s, cần ít nhất {S_KHONG_UH_TU} s")
    if not S_UH_TU <= co <= den:
        ly.append(f"có Uy Hiếp hạ trong {co:.1f} s, cần {S_UH_TU}-{den} s")
    return "; ".join(ly)


def quai_thuong(d):
    return [q for q in d["quai"] if q.get("loai") in ("thu_dich", "trung_lap")]


def bang_gio_ha(m, loi, sua, in_, ghi_chu):
    in_("\nBẢNG 2. Thời gian hạ (giây, trung vị; 'UH' là có Uy Hiếp)")
    in_("hạng bậc  số   " + "  ".join(f"{n} người  {n} UH" for n in NHOM) + "   mục tiêu")
    for h, (b, tu, den) in HANG_BAC.items():
        ds = [o for o in m.d["boss"] if o.get("hang") == h]
        if not ds or b not in m.bac:
            ghi_chu.append(f"bảng 2: không có boss hạng {h} hoặc bậc {b}, bỏ qua")
            continue
        o_ = {(n, u): [giay_ha_boss(m, o, b, n, u) for o in ds] for n in NHOM for u in (False, True)}
        in_(f"{h:<4} {b:>3} {len(ds):>3}   " + "  ".join(
            f"{statistics.median(o_[n, False]):>7.0f} {statistics.median(o_[n, True]):>4.0f}" for n in NHOM) + f"   {tu}-{den}")
        if h == "S":
            in_(f"     S, một người, thấp / giữa / cao: " + "; ".join(
                f"{ten} {min(o_[1, u]):.0f} / {statistics.median(o_[1, u]):.0f} / {max(o_[1, u]):.0f}"
                for ten, u in (("không UH", False), ("có UH", True)))
                + f" (luật: không UH từ {S_KHONG_UH_TU}, có UH {tu}-{den}, boss có mầm hồi máu tới {S_UH_DEN_MAM})")
        for i, o in enumerate(ds):
            if h == "S":
                den_s = s_uh_den(m, o)
                xau = cham_s(*(o_[1, u][i] for u in (False, True)), den_s)
                if not xau:
                    continue
                # boss tự hồi thì số giây không tỉ lệ thẳng với máu, nên dò từng số máu thay vì nhân chia
                duoc = [x for x in range(10, TRAN_MAU + 1, 10) if not cham_s(*(
                    giay_ha_boss(m, {**o, "chi_so": {**o["chi_so"], "mau": x}}, b, 1, u) for u in (False, True)), den_s)]
                if not duoc:
                    loi.append(f"boss {o['ma']} ({h}): {xau}; không số máu nào tới trần {TRAN_MAU} đạt cả hai điểm")
                    continue
                moi = min(duoc, key=lambda x: abs(x - o["chi_so"]["mau"]))
                loi.append(f"boss {o['ma']} ({h}): {xau}; mau {o['chi_so']['mau']} nên sửa {moi} (được từ {duoc[0]} tới {duoc[-1]})")
            else:
                # nhóm đông và Uy Hiếp kéo giãn hơn cả khoảng mục tiêu, nên chấm trung bình nhân của sáu tình huống
                giua = statistics.geometric_mean(x[i] for x in o_.values())
                if tu <= giua <= den:
                    continue
                moc = giua if math.isfinite(giua) else statistics.geometric_mean(giay_ha_tho(m, o, b, n, u) * ben(o) for n, u in o_)
                can = o["chi_so"]["mau"] * math.sqrt(tu * den) / moc
                moi = min(TRAN_MAU, round(can / 10) * 10)
                loi.append(f"boss {o['ma']} ({h}): hạ trong {giua:.0f} s, cần {tu}-{den} s; mau {o['chi_so']['mau']} nên sửa {moi}"
                           + (f" (cần {can:.0f}, vướng trần {TRAN_MAU})" if can > TRAN_MAU else ""))
            sua.setdefault("boss", {}).setdefault(o["ma"], {})["chi_so"] = {**o["chi_so"], "mau": moi}
        for o in ds:
            for _, ma, lam in thieu_pha(m, o, b):
                loi.append(f"boss {o['ma']} ({h}): cách phá {ma} một mình chỉ kịp gây {lam:.0%} số máu đòi; bớt phần máu hoặc nới thời hạn")
            loi += [f"boss {o['ma']} ({h}) {x}" for x in hoi_qua(m, o, b)]
    ds = quai_thuong(m.d)
    if not ds or QUAI_BAC not in m.bac:
        ghi_chu.append("bảng 2: không có quái thường, bỏ qua")
        return
    khong, co = ([giay_ha_quai(m, q, u) for q in ds] for u in (False, True))
    in_(f"quái thường ({len(ds)} loài, bậc {QUAI_BAC}, một người): trung vị {statistics.median(khong):.1f} s, "
        f"có UH {statistics.median(co):.1f} s; mục tiêu {QUAI_TU:.0f}-{QUAI_DEN:.0f}")
    for q, a, c in zip(ds, khong, co):
        giua = math.sqrt(a * c)
        # khuôn ghi máu là số nguyên nên nới nửa máu ở hai đầu
        nua = .5 * giua / q["chi_so"]["mau"]
        if not QUAI_TU - nua <= giua <= QUAI_DEN + nua:
            dich = QUAI_TU if giua < QUAI_TU else QUAI_DEN
            moi = (math.ceil if giua < QUAI_TU else math.floor)(q["chi_so"]["mau"] * dich / giua)
            loi.append(f"quái {q['ma']}: hạ trong {giua:.1f} s; mau {q['chi_so']['mau']} nên sửa {moi}")
            sua.setdefault("quai", {}).setdefault(q["ma"], {})["chi_so"] = {**q["chi_so"], "mau": moi}


def so_don(m, don, giap, b, uy_hiep):
    mat = m.nhan_don(don, giap, b) * (m.dau(giap, b) if uy_hiep else 1)
    return math.ceil(MAU_NGUOI / mat - 1e-9)


def so_don_phep(m, don, b, uy_hiep, moc):
    """Số đòn phép để hạ người ở mốc MOC_PHEP. Uy Hiếp không tính giáp cho đòn giáp không đỡ được (DqUyHiep.heDon)."""
    mau, bv, _ = moc
    return math.ceil(mau / (m.nhan_don(don, None, b, bv) * (m.dau(None, b, mau, bv) if uy_hiep else 1)) - 1e-9)


def don_vua(m, dat, don, buoc):
    """Số gần số cũ nhất (bội của buoc) mà dat(số) đúng; không có thì None."""
    hop = [x * buoc for x in range(1, int(60 / buoc) + 1) if dat(x * buoc)]
    return min(hop, key=lambda x: abs(x - don)) if hop else None


def nhat(m, boss, chieu):
    """Các loại đòn của một chiêu: [(phần của st mà một đòn lấy, trần riêng của nửa ghép, là đòn phép)]."""
    ra = []
    for ma in chieu.get("ghep") or [chieu.get("modun")]:
        khai = m.modun.get(ma, {})
        phep = bool(chieu.get("phep", khai.get("phep", True)) or boss["chi_so"].get("chem_phep"))
        phan, tran = PHAN_KY.get(ma, 1.0), math.inf
        if chieu.get("ghep"):
            phan *= GHEP
            if ma in CAN_NHIP:
                tran = khai.get("st", math.inf)
        ra.append((phan, tran, phep))
    return ra


def giap_do(st, phep):
    return phep and st < DON_MANH


def cham_boss(m, st, nhat_, b, hang):
    """(số đòn ở mốc netherite không UH, có UH; số đòn phép ở mốc của hạng có UH hoặc None; phần 20 máu người không giáp mất)."""
    x = min(st * nhat_[0], nhat_[1])
    don = x * KHO * MOT_MINH
    phep = giap_do(x, nhat_[2])
    giap = None if phep else GIAP_BOSS
    mat = m.nhan_don(don, giap, b)
    return (math.ceil(MAU_NGUOI / mat - 1e-9), math.ceil(MAU_NGUOI / (mat * m.dau(giap, b)) - 1e-9),
            so_don_phep(m, don, b, True, MOC_PHEP[hang]) if phep else None, don / MAU_NGUOI)


def loi_nhat(k, hang):
    """Vì sao một đòn quá nặng; rỗng là được."""
    khong, co, that, tran = k
    if tran > TRAN_BAO_TRUOC + 1e-9:
        return f"đứng yên không giáp mất {tran:.0%} của {MAU_NGUOI:.0f} máu một đòn, luật trần {TRAN_BAO_TRUOC:.0%}"
    if that is not None:
        return f"đòn phép hạ người {MOC_PHEP[hang][2]} sau {that} đòn (có UH)" if that < DON_TU else ""
    return f"giết sau {khong} đòn (có UH {co})" if min(khong, co) < DON_TU else ""


def bang_don(m, loi, sua, in_, ghi_chu):
    in_(f"\nBẢNG 3. Số đòn nặng để giết một người đi một mình, độ Khó (mục tiêu {DON_TU}-{DON_DEN}); trung vị và khoảng")
    in_("loại            bậc  đồ                số    không UH        có UH")

    def dong(ten, b, do, x, y):
        in_(f"{ten:<15} {b:>3}  {do:<16} {len(x):>4}    " + "    ".join(f"{statistics.median(z):>4.0f} ({min(z)}-{max(z)})" for z in (x, y)))

    for h, (b, _, _) in HANG_BAC.items():
        ds = [o for o in m.d["boss"] if o.get("hang") == h]
        if not ds or b not in m.bac:
            ghi_chu.append(f"bảng 3: không có boss {h}, bỏ qua")
            continue
        thuong, phep, nang = [], [], []
        for o in ds:
            chem = o["chi_so"].get("chem", 0)
            # (chỗ trong "chieu", -1 là đòn thường; tên; số; các loại đòn)
            muc = [(-1, "đòn thường", chem, [(1.0, math.inf, bool(o["chi_so"].get("chem_phep")))])] if chem else []
            muc += [(i, c.get("ten", "?"), c["st"], nhat(m, o, c)) for i, c in enumerate(o.get("chieu", [])) if c.get("st", 0) > 0]
            moi_st, it = {}, []
            for i, ten, st, ds_nhat in muc:
                ks = [cham_boss(m, st, x, b, h) for x in ds_nhat]
                for k in ks:
                    (thuong if k[2] is None else phep).append(k)
                it += [min(k[:2]) for k in ks] if i >= 0 else []
                xau = next(filter(None, (loi_nhat(k, h) for k in ks)), "")
                if not xau:
                    continue
                moi = don_vua(m, lambda v, n=ds_nhat: not any(loi_nhat(cham_boss(m, v, x, b, h), h) for x in n), st, .5)
                loi.append(f"boss {o['ma']} ({h}) «{ten}»: {xau}; {'chem' if i < 0 else 'st'} {st} nên sửa {moi}")
                moi_st[i] = moi
            nang.append(min(it, default=0))
            if it and min(it) > DON_DEN:
                loi.append(f"boss {o['ma']} ({h}): chiêu nặng nhất cũng phải {min(it)} đòn mới giết, quá nhẹ")
            if moi_st:
                muc_sua = sua.setdefault("boss", {}).setdefault(o["ma"], {})
                if -1 in moi_st:
                    muc_sua["chi_so"] = {**o["chi_so"], **muc_sua.get("chi_so", {}), "chem": moi_st.pop(-1)}
                if moi_st:
                    muc_sua["chieu"] = [{**c, "st": moi_st[i]} if i in moi_st else c for i, c in enumerate(o["chieu"])]
        if thuong:
            dong(f"boss {h} đánh", b, "netherite", [k[0] for k in thuong], [k[1] for k in thuong])
        if phep:
            dong(f"boss {h} phép", b, "netherite", [k[0] for k in phep], [k[1] for k in phep])
            dong(f"boss {h} phép", b, MOC_PHEP[h][2], [k[2] for k in phep], [k[2] for k in phep])
        tran = [k[3] for k in thuong + phep]
        in_(f"   không giáp, đứng yên: đòn nặng nhất lấy {max(tran):.0%} của 20 máu (luật trần {TRAN_BAO_TRUOC:.0%})")
    in_("   (đòn phép chấm bằng hàng thứ hai, cột có UH, và luật trần; hàng netherite của hạng A và S chỉ để biết)")
    if 1 in m.bac and TINH_ANH_BAC in m.bac:
        cham_quai(m, "quái", quai_thuong(m.d), 1, GIAP_QUAI, "sắt", dong, loi, sua, ghi_chu)
        cham_quai(m, "tinh anh", [q for q in m.d["quai"] if q.get("loai") == "tinh_anh"], TINH_ANH_BAC, GIAP_BOSS, "netherite", dong, loi, sua, ghi_chu)


def cham_quai(m, ten, loai, b, giap, do, dong, loi, sua, ghi_chu):
    ds = [(q, q["chi_so"].get("danh", 0)) for q in loai if q["chi_so"].get("danh", 0) > 0]
    if not ds:
        ghi_chu.append(f"bảng 3: không có {ten}, bỏ qua")
        return

    # đòn chạm, vật ném, vũng, nổ xác của quái đều đi qua DqQuai2.gay (mobAttack): giáp đỡ được cả khi danh_phep là true
    def quai(d):
        return [so_don(m, d * KHO * RUNE_QUAI, giap, b, u) for u in (False, True)]

    def duoc(d):
        return all(DON_TU <= x <= DON_DEN for x in quai(d))

    x = [quai(d) for _, d in ds]
    dong(ten, b, do, [k[0] for k in x], [k[1] for k in x])
    for q, d in ds:
        if duoc(d):
            continue
        moi = don_vua(m, duoc, d, 1)
        a, c = quai(d)
        loi.append(f"quái {q['ma']}: giết sau {a} đòn (có UH {c}); danh {d} nên sửa {moi}")
        if moi is not None:
            muc = sua.setdefault("quai", {}).setdefault(q["ma"], {})
            muc["chi_so"] = {**q["chi_so"], **muc.get("chi_so", {}), "danh": moi}


def nap_gio_bac(d):
    """Mượn tinh_gio_bac.py làm nguồn nhịp mỗi giờ, cho đọc đúng bộ dữ liệu đang xét."""
    f = Path(__file__).with_name("tinh_gio_bac.py")
    spec = importlib.util.spec_from_file_location("tinh_gio_bac", f)
    sys.dont_write_bytecode = True  # không để lại __pycache__ trong tools/v2
    tg = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(tg)
    tg.doc = lambda thu_muc: d[thu_muc]
    # hạng rương trung bình lấy thẳng từ công trình có trả nguyên liệu, thay cho số ước tính trong tinh_gio_bac.py
    hang = [min(5, max(1, c.get("hang_ruong", 1))) for c in d.get("congtrinh", []) if c.get("kieu") in ("o_quai", "di_tich", "bia")]
    if hang:
        tg.HANG_RUONG = statistics.mean(hang)
    return tg


def gia_tri(thuong):
    return sum(v / NHIP_NHAM[k] for k, v in thuong.items() if k in NHIP_NHAM)


def doi_thuong(thuong, he):
    return {k: max(1, round(v * he)) if k in NHIP_NHAM and v else v for k, v in thuong.items()}


def bang_nguon(m, tg, loi, sua, in_, ghi_chu):
    in_("\nBẢNG 4. Nguyên liệu mỗi giờ theo bốn đường (giá trị tính bằng giờ công theo nhịp nhắm; ước tính)")
    viec = tg.nhip_viec()
    duong = {}
    duong["quái"] = viec["quái"][1]
    hang_co = [h for h in HANG_BAC if any(o.get("hang") == h for o in m.d["boss"])]
    if len(hang_co) < len(HANG_BAC):
        ghi_chu.append(f"bảng 4: đường boss chỉ tính hạng {', '.join(hang_co) or 'nào cũng chưa có'}")
    boss = [viec[f"boss {h}"][1] for h in hang_co]
    duong["boss"] = {k: sum(x.get(k, 0) for x in boss) / max(1, len(boss)) for k in NHIP_NHAM}
    ct = [viec["ổ công trình"][1], viec["di tích"][1]]
    duong["công trình"] = {k: sum(x.get(k, 0) for x in ct) / len(ct) for k in NHIP_NHAM}
    ruong = next((c for c in m.d["coche"] if c.get("ma") == "bon_ruong_chien_loi_pham"), None)
    if ruong:
        r = {k: 0.0 for k in NHIP_NHAM}
        for o in (x for x in ruong["so"].values() if isinstance(x, dict)):
            for k, v in o.items():
                if k.startswith("nl:") and k[3:] in r:
                    r[k[3:]] += v * DOT_MOI_RAID * RAID_MOI_GIO
        duong["raid"] = r
    else:
        ghi_chu.append("bảng 4: thiếu coche/bon_ruong_chien_loi_pham, không tính đường raid")
    in_("đường       " + " ".join(f"{k[:9]:>9}" for k in NHIP_NHAM) + "  giá trị")
    gt = {}
    for t, v in duong.items():
        gt[t] = gia_tri(v)
        in_(f"{t:<11} " + " ".join(f"{v.get(k, 0):>9.1f}" for k in NHIP_NHAM) + f"  {gt[t]:>7.2f}")
    co = {t: x for t, x in gt.items() if x > 0}
    for t in gt.keys() - co.keys():
        ghi_chu.append(f"bảng 4: đường {t} chưa cho nguyên liệu nào, bỏ qua")
    if len(co) < 2 or max(co.values()) / min(co.values()) <= LECH_DUONG:
        return
    # đích là trung bình nhân của đường cao nhất và thấp nhất; chỉ sửa đường nằm ngoài dải quanh đích
    dich = math.sqrt(max(co.values()) * min(co.values()))
    bien = math.sqrt(LECH_DUONG)
    for t, x in co.items():
        he = dich / x
        if 1 / bien <= he <= bien:
            continue
        nhac = f"đường {t}: {x:.2f} giờ công mỗi giờ, lệch đích {dich:.2f}; thưởng nên nhân {he:.2f}"
        if t == "công trình":
            nhac += " (số nằm trong mã: ViecCT.soThuong, hiện 5 x hạng rương + 4)"
        loi.append(nhac)
        if t in ("boss", "quái"):
            doi = 0
            for o in m.d[t if t == "boss" else "quai"]:
                cu = o.get("thuong") or {}
                moi = doi_thuong(cu, he)
                if moi != cu:
                    sua.setdefault("boss" if t == "boss" else "quai", {}).setdefault(o["ma"], {})["thuong"] = moi
                    doi += 1
            loi[-1] += f" ({doi} tệp đổi được trong sua.json" + (", số 1 làm tròn không nhỏ hơn được: giảm số loài có rơi" if not doi else "") + ")"
        elif t == "raid":
            so = {a: {k: round(v * he * 4) / 4 if k.startswith("nl:") else v for k, v in o.items()}
                  if a in ("cong", "thu", "tro", "doi") and isinstance(o, dict) else o for a, o in ruong["so"].items()}
            sua.setdefault("coche", {})[ruong["ma"]] = {"so": so}


def bang_bac(m, tg, loi, sua, in_, ghi_chu):
    in_("\nBẢNG 5. Giờ tới từng bậc theo 'gia' (ước tính, cách chia giờ của tinh_gio_bac.py)")
    viec = tg.nhip_viec()
    in_("bậc tên             giờ  cộng dồn  x trước")
    cong, truoc, vc, da_ha = 0.0, None, 0.0, set()
    bac = [m.bac[i] for i in sorted(m.bac) if i > 1]
    hang_co = {o.get("hang") for o in m.d["boss"]}
    bo = []
    for o in bac:
        if (o.get("dieu_kien") or {}).get("boss_hang") not in hang_co | {None}:
            bo.append(o["so"])
            truoc = None
            continue
        gia, dk = o.get("gia") or {}, o.get("dieu_kien") or {}
        moi = max(0.0, dk.get("vat_chung", 0) - vc)
        kq = tg.chia_gio(viec, gia, dk.get("boss_hang"), moi, da_ha) if gia else None
        if kq is None:
            loi.append(f"bậc {o['so']}: thiếu giá hoặc có nguyên liệu không việc nào cho")
            truoc = None
            continue
        gio, phan = kq
        for t, g in phan.items():
            vc += g * viec[t][2] * tg.TI_LE_BOSS_MOI
            if viec[t][3]:
                da_ha.add(viec[t][3])
        cong += gio
        ti = gio / truoc if truoc else None
        in_(f"{o['so']:<4}{o.get('ten', ''):<13}{gio:>7.2f}{cong:>10.2f}" + (f"{ti:>9.2f}" if ti else "        -"))
        if ti and ti > tg.TI_LE_TOI_DA + 1e-9:
            he = tg.TI_LE_TOI_DA / ti
            moi_gia = {k: max(1, math.floor(v * he)) for k, v in gia.items()}
            loi.append(f"bậc {o['so']}: dài {ti:.2f} lần bậc trước; giá nên nhân {he:.2f}: {moi_gia}")
            sua.setdefault("bac", {}).setdefault(o["ma"], {})["gia"] = moi_gia
        truoc = gio
    if bo:
        ghi_chu.append(f"bảng 5: bỏ bậc {bo} vì boss hạng bậc ấy đòi chưa có (thiếu hoặc còn nháp), không chấm tổng giờ")
    elif len(bac) < 11:
        ghi_chu.append(f"bảng 5: mới có {len(bac)}/11 bậc có giá, không chấm tổng giờ")
    elif cong and not tg.TONG_TU <= cong <= tg.TONG_DEN:
        he = (tg.TONG_TU + tg.TONG_DEN) / 2 / cong
        loi.append(f"tổng {cong:.1f} giờ tới bậc XII ngoài {tg.TONG_TU:.0f}-{tg.TONG_DEN:.0f}; giá mọi bậc nên nhân {he:.2f}")
        for o in bac:
            sua.setdefault("bac", {}).setdefault(o["ma"], {})["gia"] = {
                k: max(1, round(v * he)) for k, v in (o.get("gia") or {}).items()}


def mo_phong(d, in_, ghi_chu):
    """Chạy cả năm bảng. Trả (lỗi theo bảng, số nên sửa theo loại rồi mã)."""
    loi, sua = {i: [] for i in range(1, 6)}, {}
    m = Mau(d)
    thieu = [v for v in VAI if v not in m.vai]
    if thieu:
        ghi_chu.append("chưa có vai: " + ", ".join(thieu))
    if not m.vai or not m.bac:
        ghi_chu.append("không có vai hoặc bậc, không mô phỏng được")
        loi[1].append("thiếu dữ liệu vai hoặc bậc")
        return loi, sua
    bang_vai(m, loi[1], sua, in_)
    bang_gio_ha(m, loi[2], sua, in_, ghi_chu)
    bang_don(m, loi[3], sua, in_, ghi_chu)
    try:
        tg = nap_gio_bac(d)
        bang_nguon(m, tg, loi[4], sua, in_, ghi_chu)
        bang_bac(m, tg, loi[5], sua, in_, ghi_chu)
    except (OSError, ImportError, SyntaxError, AttributeError, KeyError) as e:
        ghi_chu.append(f"bảng 4 và 5 không chạy được: {e!r}")
        loi[4].append("không dùng được tinh_gio_bac.py")
    return loi, sua


def du_lieu_gia():
    """Bộ số cân cho bảng 1 tới 3: mọi vai như nhau, boss và quái đúng giữa khoảng."""
    d = {"vai": [{"ma": v, "gay": 1.0, "chiu": 1.0} for v in VAI], "vukhi": [], "coche": [], "bang": [],
         # nhân bậc thấp để boss hạng S vẫn hạ đủ lâu mà chưa vướng trần máu
         "bac": [{"ma": f"b{i:02}", "so": i, "gay": .5, "thu": 1, "gia": {}} for i in range(1, 13)]}
    d["boss"] = [{"ma": "boss_" + h, "hang": h, "chi_so": {"mau": 1000, "giap": 0}, "chieu": [{"st": 12, "phep": False}]} for h in HANG_BAC]
    d["quai"] = [{"ma": "q_thu", "loai": "thu_dich", "chi_so": {"mau": 18, "danh": 6}}]
    return d


def ap(d, sua):
    for loai, ds in sua.items():
        for o in d[loai]:
            o.update(ds.get(o["ma"], {}))


def lech_bu_lop(goc_ma):
    """Hằng phần bù trong lớp vai phải trùng BU_LOP; trả danh sách chỗ lệch."""
    ra = []
    for ma, can in BU_LOP.items():
        f = goc_ma / f"Vai{''.join(x.capitalize() for x in ma.split('_'))}.java"
        ma_lop = f.read_text("utf-8") if f.is_file() else ""
        if ma == "ngu_linh_su":  # lớp này viết số thẳng trong heChu
            m = re.search(r"motMinh \? ([\d.]+) : 1 : \(motMinh \? ([\d.]+) : 1\)", ma_lop)
            co = tuple(map(float, m.groups())) if m else (None, None)
        else:
            co = []
            for ten in ("GAY_MOT_MINH", "CHIU_MOT_MINH"):
                m = re.search(rf"\b{ten} = ([\d.]+)", ma_lop)
                co.append(float(m[1]) if m else 1.0)
            co = tuple(co)
        if co != can:
            ra.append(f"BU_LOP[{ma}] = {can} mà mã ghi {co}")
    return ra


def lech_ma():
    """Hằng số chép từ cấu hình và mã Java phải còn trùng; trả danh sách chỗ lệch."""
    cau = json.loads((GOC / "cauhinh" / "dq-boss.json").read_text("utf-8-sig"))
    uh = json.loads((DU_LIEU / "bang" / "uyhiep.json").read_text("utf-8-sig"))
    lop = (GOC / "mod" / "src" / "dqboss" / "DlChieu.java").read_text("utf-8")
    ghep = re.search(r"\bGHEP = ([\d.]+)", lop)
    nhip = re.search(r"\bCAN_NHIP = Set\.of\(([^)]*)\)", lop)
    boss = GOC / "mod" / "src" / "dqboss"

    def hang_so(tep, ten):
        x = re.search(rf"\b{ten} = ([\d_.]+)", (boss / f"{tep}.java").read_text("utf-8"))
        return float(x[1].replace("_", "")) if x else None

    uy_hiep = (GOC / "mod" / "src" / "dq2uyhiep" / "DqUyHiep.java").read_text("utf-8")
    thuong = re.search(r"return (\d+) \* Math\.clamp\(hangRuong, 1, 5\) \+ (\d+);", (GOC / "mod" / "src" / "dq2congtrinh" / "ViecCT.java").read_text("utf-8"))
    may = re.search(r"CT_MOI_GIO \* \((\d+) \* .*? \+ (\d+)\)", Path(__file__).with_name("tinh_gio_bac.py").read_text("utf-8"))
    return [f"{ten} = {co} mà mã ghi {can}" for ten, co, can in (
        ("BEN", BEN, {"S": hang_so("DlBen", "HANG_S")}), ("HOI_XICH", HOI_XICH, hang_so("CpDutXich", "HOI")),
        ("XICH_NGHI", XICH_NGHI * 20, hang_so("CpDutXich", "MO_LAI")), ("XICH_LUOT", XICH_LUOT, hang_so("CpCanDu", "TOI_DA")),
        ("HOI_CAY", HOI_CAY, hang_so("LsCayHoi", "BOSS_HOI")), ("CAY_NHAT", CAY_NHAT, hang_so("LsCayHoi", "NHAT")),
        ("CAY_HEO", CAY_HEO * 20, hang_so("LsCayHoi", "HEO")),
        ("Uy Hiếp của đòn phép bỏ giáp", True, "giamDo(false" in uy_hiep and "n.so.phep()" in uy_hiep),
        ("thưởng công trình trong tinh_gio_bac.py", may and may.groups(), thuong and thuong.groups()),
        ("MOT_MINH", MOT_MINH, cau["liDon"]["motMinh"]), ("DON_MANH", DON_MANH, cau["donManhTu"]),
        ("MOI_NGUOI", MOI_NGUOI, cau["mauMoiNguoi"]), ("TOI_DA_NGUOI", TOI_DA_NGUOI, cau["nguoiToiDa"]),
        ("TRAN_BAO_TRUOC", TRAN_BAO_TRUOC, uh["nen"]["bao_truoc"]), ("GHEP", GHEP, float(ghep[1]) if ghep else None),
        ("CAN_NHIP", CAN_NHIP, set(re.findall(r'"(\w+)"', nhip[1])) if nhip else None)) if co != can]


def tu_kiem():
    # 12 vai giống hệt nhau về thời gian đánh và phần bù, để bộ số cân thật sự cân
    hong = lech_bu_lop(GOC / "mod" / "src" / "dq2vai") + lech_ma()
    THOI_GIAN.update(dict.fromkeys(VAI, THOI_GIAN_CHUAN))
    BU_LOP.clear()
    im = lambda *_: None  # noqa: E731

    def chay(d):
        return mo_phong(d, im, [])

    can = du_lieu_gia()
    for _ in range(2):  # áp số gợi ý cho boss rồi đo lại: số gợi ý phải thật sự đưa về đúng khoảng
        _, sua = chay(can)
        ap(can, {"boss": sua.get("boss", {})})
    loi, _ = chay(can)
    for i in (1, 2, 3):
        if loi[i]:
            hong.append(f"bộ số cân vẫn bị báo ở bảng {i}: {loi[i][:3]}")

    lech = copy.deepcopy(can)
    lech["vai"][0]["gay"] *= 2
    lech["vukhi"] = [{"ma": "mon_lech", "loai": "doc", "bac": 8, "danh": 60, "toc": 1.0}]
    lech["boss"][0]["chi_so"]["mau"] = 20
    lech["boss"][1]["chieu"] = [{"st": 90}]
    lech["quai"] = [{"ma": "q_trau", "loai": "thu_dich", "chi_so": {"mau": 900, "danh": 6}},
                    {"ma": "q_giay", "loai": "thu_dich", "chi_so": {"mau": 18, "danh": 60}}]
    lech["boss"][2]["thuong"] = {"sap_rang_dong": 500}
    lech["boss"][2]["chieu"] = [*lech["boss"][2]["chieu"], {"ten": "mam_lech", "modun": "mam_hoi_mau", "st": 0, "so": {"hoi": .5}}]
    lech["bac"][1]["gia"] = {"tro_canh": 1}
    lech["bac"][2]["gia"] = {"tro_canh": 5000}
    loi, sua = chay(lech)
    for i, ma in ((1, "vai hiep_si"), (1, "mon_lech"), (2, "boss_B"), (2, "mam_lech"), (2, "q_trau"), (3, "boss_A"), (3, "q_giay"),
                  (4, "đường boss"), (5, "bậc 3")):
        if not any(ma in x for x in loi[i]):
            hong.append(f"bảng {i} không bắt được {ma}")
    ap(lech, {k: v for k, v in sua.items() if k in ("vukhi", "boss", "quai")})
    loi2, _ = chay(lech)
    for i, ma in ((1, "mon_lech"), (2, "boss_B"), (2, "q_trau"), (3, "boss_A"), (3, "q_giay")):
        if any(ma in x for x in loi2[i]):
            hong.append(f"áp số gợi ý rồi mà bảng {i} còn báo {ma}")
    # "mot_minh" của tệp vai phải đổi được chỉ số đi một mình: vai bù quá tay bị nêu, bù bằng 1 thì không
    for bu, bat in (({"gay": 1.6, "chiu": .5}, True), ({"gay": 1.0, "chiu": 1.0}, False)):
        d = copy.deepcopy(can)
        d["vai"][0]["mot_minh"] = bu
        loi, _ = chay(d)
        if any("vai hiep_si" in x and "nhóm 1)" in x for x in loi[1]) != bat:
            hong.append(f"mot_minh {bu}: bảng 1 {'không nêu' if bat else 'nêu nhầm'} hiep_si")
    # lớp bền nhân số giây của riêng hạng S, không đụng cửa phá; xích và cây kéo dài trận
    d = copy.deepcopy(can)
    d["cachpha"] = [{"ma": "lo_loi", "so": {"st": {"mac": .04}, "mo": {"mac": 80}}}, {"ma": "dut_xich", "so": {"so": {"mac": 3}, "mau": {"mac": 4}}}]
    m = Mau(d)
    goc = {"ma": "x", "hang": "A", "chi_so": {"mau": 2000, "giap": 0}, "cach_pha": [{"ma": "lo_loi"}]}
    s = {**goc, "hang": "S"}
    giay = giay_ha_boss(m, goc, 8, 1, True)
    if abs(giay_ha_boss(m, s, 8, 1, True) / giay - BEN["S"]) > 1e-9:
        hong.append("lớp bền không nhân đúng số giây hạ boss S")
    if thieu_pha(m, s, 8) != thieu_pha(m, goc, 8) or not thieu_pha(m, {**goc, "chi_so": {"mau": 2e5, "giap": 0}}, 8):
        hong.append("cửa phá của boss S khác boss A cùng máu, hoặc cửa quá sức không bị bắt")
    for them in ({"cach_pha": [{"ma": "dut_xich"}]}, {"luat_san": [{"ma": "cay_hoi"}]}):
        if not giay_ha_boss(m, {**goc, **them}, 8, 1, True) > giay:
            hong.append(f"boss tự hồi mà không lâu hơn: {them}")
    if not any("xích" in x for x in hoi_qua(m, {**goc, "cach_pha": [{"ma": "dut_xich", "so": {"so": 20}}]}, 8)):
        hong.append("xích hồi quá sức đánh mà không bị bắt")
    # luật hai điểm của hạng S: đúng mép thì được, hụt một giây ở bất kỳ điểm nào thì nêu; vô hạn cũng nêu
    for khong, co, duoc in ((180, 300, True), (180, 540, True), (179, 400, False), (200, 299, False), (200, 541, False),
                            (math.inf, math.inf, False)):
        if (cham_s(khong, co) == "") != duoc:
            hong.append(f"luật hạng S chấm sai ({khong}, {co}): {cham_s(khong, co)!r}")
    # trần riêng của boss có mầm: nới đúng đầu trên, hai đầu dưới giữ nguyên
    for khong, co, duoc in ((180, 720, True), (200, 700, True), (200, 721, False), (179, 600, False), (200, 299, False)):
        if (cham_s(khong, co, S_UH_DEN_MAM) == "") != duoc:
            hong.append(f"luật hạng S có mầm chấm sai ({khong}, {co}): {cham_s(khong, co, S_UH_DEN_MAM)!r}")
    for chieu, can_den in (([], S_UH_DEN), ([{"modun": "mam_hoi_mau"}], S_UH_DEN_MAM), ([{"modun": "x", "ghep": ["mam_hoi_mau"]}], S_UH_DEN_MAM)):
        if s_uh_den(Mau(can), {"chieu": chieu}) != can_den:
            hong.append(f"trần số giây của boss S sai với chiêu {chieu}: {s_uh_den(Mau(can), {'chieu': chieu})}")
    d = copy.deepcopy(can)
    d["boss"][2]["chi_so"]["mau"] = 20
    if not any("boss_S" in x and "không Uy Hiếp" in x for x in chay(d)[0][2]):
        hong.append("bảng 2 không chấm boss S bằng luật hai điểm")
    # mầm chỉ mọc từ giai đoạn sau thì kéo trận ít hơn mầm mọc từ đầu
    dai_mam = [giay_ha_boss(m, {**goc, "chieu": [{"ten": "mam", "modun": "mam_hoi_mau", "gd": g, "so": {"hoi": .002}}]}, 8, 1, True) for g in (1, 2)]
    if not dai_mam[0] > dai_mam[1] > giay:
        hong.append(f"mầm không tính theo giai đoạn: {dai_mam}, không mầm {giay}")
    # chiêu ký tên biết hồi: trận dài thêm, mã có chia lớp bền thì boss S hồi ít đi, hồi quá tay thì bị nêu
    for ma in KY_LOP:
        ky = {"ten": "ky_thu", "modun": ma, "gd": 2, "so": {"dap": 5, "hoi": .004}}
        k = {**goc, "chieu": [ky]}
        if not giay_ha_boss(m, k, 8, 1, True) > giay:
            hong.append(f"{ma} hồi máu mà trận không lâu hơn")
        if KY_CHIA[ma] and abs(hoi_ky(m, k)[0][1] / hoi_ky(m, {**k, "hang": "S"})[0][1] - BEN["S"]) > 1e-9:
            hong.append(f"{ma} không hồi theo lớp bền")
        if not any("ky_thu" in x for x in hoi_qua(m, {**goc, "chieu": [{**ky, "so": {"dap": 5, "hoi": .5}}]}, 8)):
            hong.append(f"{ma} hồi quá sức đánh mà không bị bắt")
    # cùng một đòn phép: quá nặng với người 20 máu của hạng B, vừa với người 53 máu Bảo Vệ IV của hạng A và S
    phep = {h: loi_nhat(cham_boss(m, 12, (1.0, math.inf, True), 8, h), h) for h in HANG_BAC}
    if not phep["B"] or phep["A"] or phep["S"]:
        hong.append(f"mốc chấm đòn phép theo hạng sai: {phep}")
    for x in hong:
        print("HONG " + x)
    print("TU KIEM: DAT" if not hong else "TU KIEM: KHONG DAT")
    return 1 if hong else 0


def main(tham_so):
    if "--tu-kiem" in tham_so:
        return tu_kiem()
    ghi_chu = []
    loi, sua = mo_phong(nap(DU_LIEU, ghi_chu), print, ghi_chu)
    if ghi_chu:
        print("\nGhi chú:")
        for x in ghi_chu:
            print("  " + x)
    tong = sum(len(x) for x in loi.values())
    for i, ds in loi.items():
        if ds:
            print(f"\nChỗ lệch ở bảng {i} ({len(ds)}):")
            for x in ds:
                print("  " + x)
    if "--sua" in tham_so:
        f = GOC / ".ai-tmp" / "can-bang" / "sua.json"
        f.parent.mkdir(parents=True, exist_ok=True)
        ra = {loai: [{"ma": ma, **o} for ma, o in ds.items()] for loai, ds in sua.items() if ds}
        f.write_text(json.dumps(ra, ensure_ascii=False, indent=1) + "\n", "utf-8", newline="\n")
        print(f"\nĐã ghi {f.relative_to(GOC).as_posix()}: " + ", ".join(f"{k} {len(v)}" for k, v in ra.items()))
    print(f"\nCAN BANG: {'DAT' if not tong else f'{tong} cho lech'}")
    return 0


if __name__ == "__main__":
    with contextlib.suppress(AttributeError):
        sys.stdout.reconfigure(encoding="utf-8")
    sys.exit(main(sys.argv[1:]))
