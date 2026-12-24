# python -X utf8 tools/so_do.py               : đọc sổ đo của server THẬT (server phải đang bật) rồi in tóm tắt.
# python -X utf8 tools/so_do.py --tep x.jsonl : đọc từ tệp, không gọi mạng.
# Sổ có dữ liệu của người chơi: chỉ in ra màn hình, không ghi tệp. Khoá đọc từ .secrets, không in ra.
import argparse
import collections
import datetime
import json
import pathlib
import sys
import urllib.error
import urllib.request

G = pathlib.Path(__file__).resolve().parents[1]
MAY = "https://your-game-worker.your-subdomain.workers.dev.invalid"
GIOI_HAN = 8 * 1024 * 1024  # trang quản trị chỉ trả chừng này byte cuối của sổ (src/index.ts, /api/sodo)
VN = datetime.timezone(datetime.timedelta(hours=7))
NGUON = {"boss": "Boss", "ruong": "Rương kho báu", "quai": "Quái", "raid": "Raid"}


def khoa():
    return (G / ".secrets/admin-key.txt").read_text().strip()


def goi(duong):
    r = urllib.request.Request(MAY + duong, headers={"x-admin-key": khoa(), "user-agent": "curl/8"})
    with urllib.request.urlopen(r, timeout=60) as tra:
        return tra.read()


def tai_so():
    try:
        return goi("/api/sodo")
    except urllib.error.HTTPError as e:
        try:
            loi = json.loads(e.read())["error"]
        except (ValueError, KeyError, TypeError):
            loi = e.reason
        sys.exit(f"Không đọc được sổ đo (lỗi {e.code}): {loi}")
    except OSError as e:
        sys.exit(f"Không gọi được trang quản trị: {e}")


def ten_nguoi():
    """Mã người chơi ra tên, theo danh sách thành viên. Không lấy được thì thôi, in mã rút gọn."""
    try:
        return {m["id"]: m["name"] for m in json.loads(goi("/api/members"))["data"]["members"] if m.get("name")}
    except (OSError, ValueError, KeyError, TypeError):
        return {}


def doc(chu):
    """Mỗi dòng một sự kiện {t, ngay, su, ai, ...}. Dòng cụt (sập giữa chừng, bị cắt đầu) thì bỏ, có đếm."""
    ds, hong = [], 0
    for dong in chu.splitlines():
        try:
            e = json.loads(dong)
            if not (isinstance(e["t"], int) and isinstance(e["su"], str)):
                raise TypeError(dong)
        except (ValueError, KeyError, TypeError):
            hong += bool(dong.strip())
            continue
        ds.append(e)
    ds.sort(key=lambda e: e["t"])
    return ds, hong


def luc(ms):
    return datetime.datetime.fromtimestamp(ms / 1000, VN).strftime("%d/%m/%Y %H:%M")


def so_le(x):
    return f"{x:.1f}".replace(".", ",")


def tom_tat(ds, ten):
    phut, kim_cuong, chet = collections.Counter(), collections.Counter(), collections.Counter()
    mon = collections.defaultdict(collections.Counter)  # nguồn -> món -> số lượng
    cho_bam = {}  # người -> lúc mở G gần nhất, chưa bấm gì
    so_mo = co_bam = thang = thua = 0
    for e in ds:
        su, ai = e["su"], e.get("ai")
        if su == "phut":  # riêng dòng này "ai" là danh sách người đang chơi thật
            phut.update(ai or [])
        elif su == "moG":
            so_mo += 1
            cho_bam[ai] = e["t"]
        elif su == "bam":
            mo = cho_bam.pop(ai, None)  # mỗi lượt mở chỉ tính một lần
            co_bam += mo is not None and e["t"] - mo <= 120_000
        elif su == "kimCuong":
            kim_cuong[ai] += e.get("so", 0)
        elif su == "raid":
            thang += bool(e.get("thang"))
            thua += not e.get("thang")
        elif su == "chet":
            chet[ai] += 1
        elif su == "monquy":
            mon[e.get("nguon", "?")][e.get("mon", "?")] += e.get("so", 0)

    def goi_ten(u):
        return ten.get(u) or str(u)[:8]

    ra = [f"Sổ đo: {len(ds)} dòng, từ {luc(ds[0]['t'])} đến {luc(ds[-1]['t'])} (giờ Việt Nam)", "", "Phút chơi (không tính lúc treo máy):"]
    ra += [f"  {goi_ten(u)}: {n} phút ({n // 60} giờ {n % 60} phút)" for u, n in phut.most_common()] or ["  chưa có"]
    ty_le = f" ({round(100 * co_bam / so_mo)}%)" if so_mo else ""
    ra += ["", f"Phím G: mở {so_mo} lượt, {co_bam} lượt có bấm nút trong 2 phút{ty_le}"]

    tong, gio = sum(kim_cuong.values()), sum(phut.values()) / 60
    ra += ["", f"Quặng kim cương: {tong} quặng trong {so_le(gio)} giờ chơi" + (f", {so_le(tong / gio)} quặng mỗi giờ" if gio else "")]
    ra += [f"  {goi_ten(u)}: {n} quặng" + (f", {so_le(n * 60 / phut[u])} mỗi giờ" if phut[u] else "") for u, n in kim_cuong.most_common()]

    ra += ["", f"Raid đã xong: {thang + thua} (thắng {thang}, thua {thua})", "", "Số lần chết:"]
    ra += [f"  {goi_ten(u)}: {n}" for u, n in chet.most_common()] or ["  chưa ai chết"]

    ra += ["", "Món quý theo nguồn:"]
    for nguon, cac_mon in sorted(mon.items(), key=lambda x: -sum(x[1].values())):
        ke = ", ".join(f"{m.removeprefix('minecraft:')} ×{n}" for m, n in cac_mon.most_common())
        ra.append(f"  {NGUON.get(nguon, nguon)}: {sum(cac_mon.values())} món ({ke})")
    if not mon:
        ra.append("  chưa có")
    return "\n".join(ra)


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    p = argparse.ArgumentParser(description="Tóm tắt sổ đo world/quantri/sodo.jsonl")
    p.add_argument("--tep", type=pathlib.Path, help="đọc từ tệp thay vì server thật")
    a = p.parse_args()
    tho = a.tep.read_bytes() if a.tep else tai_so()
    ds, hong = doc(tho.decode("utf-8", "replace"))
    if not ds:
        sys.exit("Sổ đo chưa có dòng nào đọc được.")
    print(tom_tat(ds, {} if a.tep else ten_nguoi()))
    if not a.tep and len(tho) >= GIOI_HAN:
        print("\nSổ đã dài quá 8 MB nên chỉ tính phần cuối.")
    if hong:
        print(f"\nBỏ {hong} dòng không đọc được.")


if __name__ == "__main__":
    main()
