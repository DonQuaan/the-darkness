"""Dời máy farm sang khu mới và đặt máy mới theo một tệp kế hoạch. Chạy lại không hỏng: máy đã ở đúng chỗ thì bỏ qua.
  python -X utf8 tools/doi_may.py <kế hoạch.json> --xem           chỉ hỏi thử từng chỗ, không sửa gì
  python -X utf8 tools/doi_may.py <kế hoạch.json>                 làm trên server THẬT (chỉ khi không ai chơi)
  python -X utf8 tools/doi_may.py <kế hoạch.json> --may h6        làm trên một máy thử đã bật server (MAYTHU=đường dẫn maythu.sh nếu chạy từ worktree)
Kế hoạch: {"<tên mẫu>": {"goc": [x, y, z]}, ...}. Mẫu nào đã có máy trong sổ thì dời máy đó, chưa có thì đặt mới. Tệp này có toạ độ thật nên
KHÔNG đưa vào git. Dừng ngay ở lỗi đầu tiên; in một dòng cho mỗi máy, mã thoát 1 nếu có máy chưa xong.
Dừng giữa chừng cứ gọi lại. Máy dời xong ở trạng thái tắt, chờ người gạt cần."""
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path

GOC = Path(__file__).resolve().parents[1]


def that(lenh):
    p = subprocess.run([sys.executable, "-X", "utf8", str(GOC / "tools" / "lenh.py"), lenh], capture_output=True, text=True, encoding="utf-8", timeout=120, check=True)
    return p.stdout.split(" | ", 1)[1]


def thu(may):
    bash, tep = os.environ.get("GIT_BASH", r"C:\Program Files\Git\bin\bash.exe"), os.environ.get("MAYTHU", str(GOC / "tools" / "maythu.sh"))

    def goi(lenh):
        return subprocess.run([bash, tep, "chay", may, f'sv.sh r "{lenh}"', "60"], capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=150, check=True).stdout
    return goi


def hoi(goi, lenh):
    """Trả lời của /dqmay là một dòng JSON."""
    ra = goi("dqmay " + lenh)
    m = re.search(r"\{.*\}", ra, re.S)
    if not m:
        sys.exit(f"không đọc được trả lời của «dqmay {lenh}»: {ra[:300]}")
    return json.loads(m[0])


def doi_xong(goi, xong, giay=900):
    han = time.time() + giay
    while time.time() < han:
        time.sleep(3)
        ds = hoi(goi, "ds")
        if xong(ds):
            return ds
    sys.exit("quá hạn, xem /dqmay ds và log")


def main(a):
    if not a:
        print(__doc__)
        return 2
    ke = json.loads(Path(a[0]).read_text(encoding="utf-8"))
    goi, xem = thu(a[a.index("--may") + 1]) if "--may" in a else that, "--xem" in a
    hong = 0
    for ten, m in ke.items():
        x, y, z = m["goc"]
        ds = hoi(goi, "ds")
        co = [k for k in ds["may"] if k["ten"] == ten]
        chieu = ds["thongTin"][ten]["chieu"]
        if any(k["hop"][:3] == [x, y, z] and k["trangThai"] == "xong" for k in co) and not any(k.get("tuMay") in {j["id"] for j in co} for k in co):
            print(f"{ten}: đã ở đúng chỗ, bỏ qua")
            continue
        if xem:
            kq = hoi(goi, f"thu {ten} {chieu} {x} {y} {z}")
            print(f"{ten}: {'ĐẶT ĐƯỢC' if kq['ok'] else 'KHÔNG'} {kq}")
            hong += not kq["ok"]
            continue
        lenh = f"doi {co[0]['id']} {x} {y} {z}" if co else f"dat {ten} {chieu} {x} {y} {z}"
        kq = hoi(goi, lenh)
        if not kq["ok"]:
            print(f"{ten}: DỪNG, «dqmay {lenh.split()[0]}» từ chối: {kq}")
            return 1
        if co:
            sau = doi_xong(goi, lambda d: not d.get("dangDoi"))
            kq = sau.get("doi", {})
            if not kq.get("ok") or kq.get("trangThai") != "xong" or kq.get("monTruoc") != kq.get("monSau"):
                print(f"{ten}: DỪNG, dời chưa trọn: {kq}")
                return 1
            mon = f"{kq['monSau']} món theo sang" if "monSau" in kq else "đồ đã sang từ lượt trước nên lượt này không đếm lại, tự ra kho xem"
            print(f"{ten}: dời {kq['tu']} sang {kq['sang']}, {mon}, gỡ {kq['oDaGo']} ô, giữ nguyên {kq['oGiuNguyen']} ô, trả lại {kq.get('thuTraLai', 0)} thú")
            if kq.get("ruongDatCuChuaTra"):
                print(f"{ten}: LƯU Ý, rương có đồ dưới máy cũ chưa trả được vì chỗ đó đã xây đè: {kq['ruongDatCuChuaTra']} (đồ còn trong world/quantri/may/{kq['tu']}.nbt)")
            if kq["hop"][:3] != [x, y, z]:
                print(f"{ten}: DỪNG, lượt dời dở đã về chỗ cũ của kế hoạch {kq['hop'][:3]}, không phải {[x, y, z]}; chạy lại để dời tiếp")
                return 1
        else:
            sau = doi_xong(goi, lambda d: any(k["ten"] == ten and k["trangThai"] == "xong" for k in d["may"]) or d.get("loiCuoi"))
            if not any(k["ten"] == ten and k["trangThai"] == "xong" for k in sau["may"]):
                print(f"{ten}: DỪNG, đặt hỏng: {sau.get('loiCuoi')}")
                return 1
            print(f"{ten}: đặt xong {next(k['id'] for k in sau['may'] if k['ten'] == ten)}")
    return int(hong > 0)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
