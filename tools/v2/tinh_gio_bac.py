"""Ước tính giờ chơi để lên từng bậc từ dữ liệu trong mod/res/dq2.

Đọc thật: giá và điều kiện (bac/*.json), thưởng boss theo hạng (boss/*.json), thưởng quái
(quai/*.json), hạng rương của công trình (congtrinh/*.json), danh sách nguyên liệu
(bang/nguyenlieu.json). Mọi hằng số nhịp dưới đây là
ước tính, chưa đo trên máy chủ; đo được thì sửa tại đây rồi chạy lại.

Giả định người chơi chọn việc có lợi nhất: số giờ của một bậc là lời giải nhỏ nhất của bài
"chia giờ cho quái, boss, công trình sao cho đủ mọi nguyên liệu". Nguyên liệu dư không được
mang sang bậc sau và raid chưa tính, nên con số hơi dư về phía lâu hơn.

Chạy: python -I -X utf8 tools/v2/tinh_gio_bac.py   (dòng cuối 'GIO BAC: DAT' khi đạt)
"""
import itertools
import json
import sys
from pathlib import Path

GOC = Path(__file__).resolve().parents[2] / "mod" / "res" / "dq2"

# ---- hằng số nhịp (ước tính) ----
QUAI_MOI_GIO = 150          # ước tính: một con mỗi 24 giây khi chủ động đi săn, gồm cả tìm đường
TI_LE_TINH_ANH = 0.08       # ước tính: tinh anh chiếm khoảng 1/8 loài thù địch nhưng gặp thưa hơn
TRAN_BOSS = {"B": 4.0, "A": 3.0, "S": 2.0}  # ước tính: trận mỗi giờ, gồm đi tới sân và cả lần thua
TI_LE_BOSS_MOI = 0.5        # ước tính: nửa số trận là con chưa từng hạ (chỉ con mới cho Vật Chứng)
CT_MOI_GIO = 1.5            # ước tính: công trình làm xong mỗi giờ khi đã biết chỗ
CT_MOI_TIM_MOI_GIO = 2.0    # ước tính: công trình mới tìm ra mỗi giờ đi công trình (Dấu Địa Chí)

# ---- khoảng phải đạt ----
TONG_TU, TONG_DEN = 90.0, 130.0
BAC_DAU_TOI_DA = 0.25       # giờ: bậc II phải tới trong 15 phút
TI_LE_TOI_DA = 2.0          # từ bậc III, không bậc nào quá 2 lần bậc trước
HANG = ["B", "A", "S"]


def doc(thu_muc):
    return [json.loads(f.read_text(encoding="utf-8")) for f in sorted((GOC / thu_muc).glob("*.json"))]


def trung_binh(ds, khoa):
    return sum((o.get("thuong") or {}).get(khoa, 0) for o in ds) / len(ds) if ds else 0.0


def hang_ruong_tb():
    """Hạng rương trung bình của công trình có trả nguyên liệu, cùng cách lấy với can_bang.py."""
    hang = [min(5, max(1, o.get("hang_ruong", 1))) for o in doc("congtrinh")
            if not o.get("nhap") and o.get("kieu") in ("o_quai", "di_tich", "bia")]
    return sum(hang) / len(hang) if hang else 1


# đọc ngay lúc nạp: can_bang.py thay doc() bằng bộ dữ liệu của nó và đặt lại số này khi bộ ấy có công trình
HANG_RUONG = hang_ruong_tb()


def nhip_viec():
    """Mỗi việc: (nhóm hoạt động, {nguyên liệu: số mỗi giờ}, trận boss mỗi giờ, hạng boss)."""
    quai = doc("quai")
    thuong = [o for o in quai if o["loai"] in ("thu_dich", "trung_lap")]
    tinh_anh = [o for o in quai if o["loai"] == "tinh_anh"]
    viec = {}
    ra = {}
    for nl in ("tro_canh", "dong_an"):
        ra[nl] = QUAI_MOI_GIO * ((1 - TI_LE_TINH_ANH) * trung_binh(thuong, nl) + TI_LE_TINH_ANH * trung_binh(tinh_anh, nl))
    viec["quái"] = ("quái", ra, 0.0, None)
    boss = doc("boss")
    for h in HANG:
        ds = [o for o in boss if o["hang"] == h]
        khoa = sorted({k for o in ds for k in (o.get("thuong") or {})})
        viec["boss " + h] = ("boss", {k: TRAN_BOSS[h] * trung_binh(ds, k) for k in khoa}, TRAN_BOSS[h], h)
    so = CT_MOI_GIO * (5 * HANG_RUONG + 4)  # thưởng mỗi công trình như ViecCT.soThuong
    # ổ quái chia ba phần Đồng Ấn, một phần Than Hồn như ViecCT.phanThuong; di tích, bia cho Trang Sử (KIEN-TRUC 10.4)
    viec["ổ công trình"] = ("công trình", {"dong_an": so * 3 / 4, "than_hon": so / 4, "dau_dia_chi": CT_MOI_TIM_MOI_GIO}, 0.0, None)
    viec["di tích"] = ("công trình", {"trang_su": so, "dau_dia_chi": CT_MOI_TIM_MOI_GIO}, 0.0, None)
    return viec


def giai(a, b):
    """Khử Gauss hệ vuông; trả None nếu suy biến."""
    n = len(b)
    m = [list(a[i]) + [b[i]] for i in range(n)]
    for c in range(n):
        p = max(range(c, n), key=lambda r: abs(m[r][c]))
        if abs(m[p][c]) < 1e-12:
            return None
        m[c], m[p] = m[p], m[c]
        for r in range(n):
            if r != c and m[r][c]:
                k = m[r][c] / m[c][c]
                m[r] = [x - k * y for x, y in zip(m[r], m[c])]
    return [m[i][n] / m[i][i] for i in range(n)]


def it_nhat(rang_buoc, n):
    """Tối thiểu tổng x, với x >= 0 và mọi (hệ số, cần) thoả hệ số . x >= cần. Duyệt các đỉnh."""
    if not rang_buoc:
        return [0.0] * n
    tat_ca = rang_buoc + [([1.0 if i == j else 0.0 for i in range(n)], 0.0) for j in range(n)]
    tot, x_tot = float("inf"), None
    for chon in itertools.combinations(range(len(tat_ca)), n):
        x = giai([tat_ca[i][0] for i in chon], [tat_ca[i][1] for i in chon])
        if x is None or min(x) < -1e-9 or sum(x) >= tot - 1e-12:
            continue
        if all(sum(h * v for h, v in zip(he, x)) >= can - 1e-7 for he, can in rang_buoc):
            tot, x_tot = sum(x), x
    return x_tot


def chia_gio(viec, gia, hang_can, boss_moi_can, da_ha):
    """Giờ cho một bậc: trả (tổng giờ, {việc: giờ}) hoặc None nếu có nguyên liệu không nơi nào cho."""
    tran = max(HANG.index(hang_can) if hang_can else 0, 0)
    dung = [t for t, v in viec.items() if v[3] is None or HANG.index(v[3]) <= tran]
    rb = []
    for nl, so in gia.items():
        he = [viec[t][1].get(nl, 0.0) for t in dung]
        if so > 0:
            if not any(he):
                return None
            rb.append((he, float(so)))
    if boss_moi_can > 0:
        rb.append(([viec[t][2] * TI_LE_BOSS_MOI for t in dung], float(boss_moi_can)))
    if hang_can and hang_can not in da_ha:
        rb.append(([viec[t][2] if viec[t][3] == hang_can else 0.0 for t in dung], 1.0))
    x = it_nhat(rb, len(dung))
    if x is None:
        return None
    return sum(x), {t: v for t, v in zip(dung, x) if v > 1e-9}


def ba_hoat_dong(viec, gia, hang_can):
    """Có ba nguyên liệu gán được cho ba hoạt động khác nhau không."""
    tran = HANG.index(hang_can) if hang_can else 0
    nguon = {nl: {v[0] for v in viec.values() if v[1].get(nl, 0) > 0 and (v[3] is None or HANG.index(v[3]) <= tran)}
             for nl in gia if gia[nl] > 0}
    for ba in itertools.combinations(nguon, 3):
        for chon in itertools.product(*(nguon[n] for n in ba)):
            if len(set(chon)) == 3:
                return True
    return False


def main():
    viec = nhip_viec()
    nl_co = json.loads((GOC / "bang" / "nguyenlieu.json").read_text(encoding="utf-8"))["muc"]
    bac = sorted(doc("bac"), key=lambda o: o["so"])
    loi = []
    if [o["so"] for o in bac] != list(range(1, 13)):
        loi.append("không đủ 12 bậc từ 1 tới 12")

    print("Nhịp mỗi giờ (ước tính):")
    for t, v in viec.items():
        print(f"  {t:<13}" + ", ".join(f"{k} {s:.1f}" for k, s in v[1].items() if s > 0))
    print()
    print(f"{'bậc':<4}{'tên':<11}{'giờ':>7}{'cộng dồn':>10}{'x trước':>9}  {'nghẽn':<16}chia giờ")

    cong, truoc, vc, da_ha, hang_cao = 0.0, None, 0.0, set(), 0
    for o in bac[1:]:
        so, gia, dk = o["so"], o.get("gia") or {}, o.get("dieu_kien") or {}
        for nl in gia:
            if nl not in nl_co:
                loi.append(f"bậc {so}: không có nguyên liệu {nl}")
        if "vat_chung" in gia:
            loi.append(f"bậc {so}: Vật Chứng là điều kiện, không được nằm trong giá")
        hang = dk.get("boss_hang")
        if hang and hang not in HANG:
            loi.append(f"bậc {so}: boss_hang {hang!r} lạ")
            hang = None
        if hang:
            if HANG.index(hang) < hang_cao:
                loi.append(f"bậc {so}: hạng boss thấp hơn bậc trước")
            hang_cao = max(hang_cao, HANG.index(hang))
        moi = max(0.0, dk.get("vat_chung", 0) - vc)
        kq = chia_gio(viec, gia, hang, moi, da_ha)
        if kq is None:
            loi.append(f"bậc {so}: có nguyên liệu không việc nào cho ở hạng boss đang đòi")
            continue
        gio, phan = kq

        giam = {}
        for nl in gia:
            bot = chia_gio(viec, {k: v for k, v in gia.items() if k != nl}, hang, moi, da_ha)
            giam[nl] = gio - bot[0]
        nghen = max(giam, key=giam.get) if giam and max(giam.values()) > 1e-6 else None
        if nghen is None and gia:
            # không nguyên liệu nào tự nó kéo dài bậc: lấy món tốn giờ nhất nếu làm riêng
            nghen = max(gia, key=lambda n: gia[n] / max(v[1].get(n, 0) for v in viec.values()))

        for t, g in phan.items():
            vc += g * viec[t][2] * TI_LE_BOSS_MOI
            if viec[t][3]:
                da_ha.add(viec[t][3])
        cong += gio
        ti = gio / truoc if truoc else 0.0
        ct = ", ".join(f"{t} {g:.2f}" for t, g in phan.items())
        print(f"{so:<4}{o['ten']:<11}{gio:>7.2f}{cong:>10.2f}{(f'{ti:.2f}' if truoc else '-'):>9}  {nl_co.get(nghen, {}).get('ten', '-'):<16}{ct}")

        if so == 2 and gio > BAC_DAU_TOI_DA + 1e-9:
            loi.append(f"bậc 2 mất {gio * 60:.0f} phút, quá {BAC_DAU_TOI_DA * 60:.0f} phút")
        if truoc:
            if ti > TI_LE_TOI_DA + 1e-9:
                loi.append(f"bậc {so} dài {ti:.2f} lần bậc trước")
            if ti <= 1:
                loi.append(f"bậc {so} không dài hơn bậc trước")
        cach = {t for t, v in viec.items() if any(v[1].get(n, 0) > 0 for n in gia)}
        if len(cach) < 2:
            loi.append(f"bậc {so} chỉ có một đường kiếm")
        if so >= 5 and not ba_hoat_dong(viec, gia, hang):
            loi.append(f"bậc {so} chưa đủ ba nguyên liệu từ ba hoạt động")
        truoc = gio

    if not TONG_TU <= cong <= TONG_DEN:
        loi.append(f"tổng {cong:.1f} giờ ngoài khoảng {TONG_TU:.0f} tới {TONG_DEN:.0f}")
    print(f"\nTổng tới bậc XII: {cong:.1f} giờ (ước tính); Vật Chứng tích được khoảng {vc:.0f}")
    for x in loi:
        print("LỖI " + x)
    print("GIO BAC: DAT" if not loi else "GIO BAC: KHONG DAT")
    return 1 if loi else 0


if __name__ == "__main__":
    sys.exit(main())
