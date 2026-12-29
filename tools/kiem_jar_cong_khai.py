"""Soát jar CÔNG KHAI của mod The Darkness trước khi đăng lên một kho mod: không còn phần của server riêng, không địa chỉ lạ,
không tệp thực thi, và mọi chỗ dùng mạng hay tiến trình đều nằm trong danh sách đã khai.
  python -I -X utf8 tools/kiem_jar_cong_khai.py                         soát mod/dist-cong-khai/the-darkness-*.jar (không có thì mod/dist/)
  python -I -X utf8 tools/kiem_jar_cong_khai.py <jar>                   soát một jar
  python -I -X utf8 tools/kiem_jar_cong_khai.py <jar> --doi-chung <jar riêng>   thêm: jar riêng PHẢI bị bắt ở cả ba nhóm (lớp, chuỗi, khai báo)
Mã thoát: 0 sạch, 1 có lỗi (in từng lỗi), 2 gọi sai.
Soát bằng danh sách ĐƯỢC PHÉP: địa chỉ hay lớp dùng mạng nào chưa có trong bảng dưới đây đều là lỗi, kể cả khi vô hại. Thêm một
dòng vào bảng là một quyết định phải ghi lý do, vì bảng này cũng là lời khai với người kiểm duyệt.
"""
import json, pathlib, re, sys, zipfile

GOC = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))  # tools/loc_mod.py, dùng ở bước đối chứng

# Lớp và tệp chỉ thuộc bản của server riêng (mod/rieng/): có mặt trong jar công khai là lỗi.
LOP_RIENG = re.compile(r"^(duongham/(Tunnel|KiemMod|KhoaTen)(\$[^/]*)?\.class|duongham/rieng/.*|rieng\.mixins\.json|fabric\.rieng\.json|the-darkness-rieng\.json)$")
# Tệp chạy được hoặc mã nạp lúc chạy: jar mod chỉ gồm .class và tài nguyên.
THUC_THI = re.compile(r"\.(exe|dll|so|dylib|bat|cmd|ps1|sh|vbs|js|jar|msi|scr|com|py)$", re.I)

# Mọi chuỗi dạng <giao thức>://... trong jar phải khớp một dòng ở đây. (mẫu, lý do)
DIA_CHI_DUOC = [
    (r"https://github\.com/DonQuaan/the-darkness\b", "trang chủ và mã nguồn trong fabric.mod.json"),
    (r"https://discord(app)?\.com/api/webhooks/", "tiền tố hợp lệ của webhook Discord do chủ server tự đặt (dqchung/Discord)"),
    (r"https?://discord\.com(\.ke\.gian)?/api/webhooks/1/a", "địa chỉ giả trong bài tự kiểm của Discord, không bao giờ được gọi"),
    (r"https://vi\.du/api/webhooks/1/a", "địa chỉ giả trong bài tự kiểm của Discord, không bao giờ được gọi"),
    (r"http://a\.b/c\.png", "tham số giả của lệnh /skin trong bài tự kiểm, lệnh bị từ chối trước khi tải"),
]
# Chuỗi không bao giờ được có: địa chỉ giữ chỗ (dấu hiệu của mã nối ra ngoài đã bị che), khoá riêng trong thư mục nhà.
CHUOI_CAM = [rb"\.invalid\b", rb"example\.(com|org|net)\b", rb"\.dq-minecraft", rb"\bwss?://"]

# Lớp JDK chạm mạng hoặc tiến trình -> những lớp của mod được phép nhắc tới nó (tiền tố tên lớp), kèm lý do.
MANG_DUOC = {
    "java/net/http/HttpClient": [("dqchung/Discord", "gửi tin lên webhook Discord; chỉ khi chủ server đặt DISCORD_WEBHOOK")],
    "com/sun/net/httpserver/HttpServer": [("quantri/Bridge", "cổng quản trị 8081; chỉ mở khi chủ server đặt BRIDGE_TOKEN")],
    "java/lang/ProcessBuilder": [], "java/lang/Process": [],
    "java/net/ServerSocket": [], "java/net/Socket": [], "java/net/DatagramSocket": [], "java/net/http/WebSocket": [],
    "java/net/URL": [], "java/net/URLClassLoader": [], "java/net/HttpURLConnection": [], "java/net/URLConnection": [],
    "java/nio/channels/SocketChannel": [], "java/nio/channels/ServerSocketChannel": [], "java/awt/Desktop": [],
    "javax/script/ScriptEngine": [], "java/lang/instrument/Instrumentation": [],
    "java/net/URI": [("dqchung/Discord", "địa chỉ webhook Discord do chủ server đặt")],
    "java/net/InetSocketAddress": [("quantri/Bridge", "địa chỉ nghe của cổng quản trị 8081; chỉ mở khi chủ server đặt BRIDGE_TOKEN")],
    "java/net/InetAddress": [], "java/net/Inet4Address": [], "java/net/Inet6Address": [], "java/net/NetworkInterface": [],
    "java/net/MulticastSocket": [], "java/net/Proxy": [], "java/nio/channels/DatagramChannel": [],
    "java/nio/channels/AsynchronousSocketChannel": [], "java/nio/channels/AsynchronousServerSocketChannel": [],
    "io/netty/bootstrap/": [], "io/netty/channel/socket/": [], "javax/net/": [], "java/rmi/": [], "javax/naming/": [],
    "sun/misc/Unsafe": [],
}
# Lời gọi không hiện ra ở tên lớp: Runtime.exec (chạy tiến trình) và loadLibrary (nạp mã máy). Dò theo hằng tên hàm trong lớp.
GOI_CAM = [
    (rb"java/lang/Runtime(?![A-Za-z])[\s\S]*\x01\x00\x04exec|\x01\x00\x04exec[\s\S]*java/lang/Runtime(?![A-Za-z])", "Runtime.exec"),
    (rb"\x01\x00\x0bloadLibrary", "loadLibrary"),
]
DIA_CHI = re.compile(rb"[a-z][a-z0-9+.-]{1,9}://[^\s\"'<>\\\x00-\x1f\x7f-\xff]{3,}")


def chuoi_rieng():
    """Chuỗi trong mod/rieng/ trông như tên máy hay địa chỉ: không chuỗi nào được lọt sang jar công khai. Kho công khai không có mod/rieng/."""
    ra = set()
    goc = GOC / "mod" / "rieng"
    if not goc.is_dir():
        return ra
    for p in goc.rglob("*"):
        if p.suffix not in (".java", ".json"):
            continue
        for m in re.finditer(r'"((?:[^"\\]|\\.)*)"', p.read_text(encoding="utf-8")):
            s = m.group(1)
            for ten in re.findall(r"(?:[a-z0-9-]+\.)+(?:vn|dev|com|net|org|io|app|xyz)\b", s, re.I):
                if not re.fullmatch(r"(www\.)?github\.com", ten, re.I):
                    ra.add(ten.lower())
    return ra


def soat(duong):
    loi, mang = [], []
    rieng = chuoi_rieng()
    with zipfile.ZipFile(duong) as z:
        ten = z.namelist()
        tep = [t for t in ten if not t.endswith("/")]
        for t in tep:
            if LOP_RIENG.match(t):
                loi.append(f"lop-rieng: {t}")
            if THUC_THI.search(t):
                loi.append(f"thuc-thi: {t}")
            d = z.read(t)
            for m in DIA_CHI.finditer(d):
                dc = m.group(0).decode("latin-1")
                if not any(re.match(mau, dc) for mau, _ in DIA_CHI_DUOC):
                    loi.append(f"dia-chi: {t}: {dc[:120]}")
            for mau in CHUOI_CAM:
                m = re.search(mau, d)
                if m:
                    loi.append(f"chuoi-cam: {t}: {m.group(0).decode('latin-1')}")
            thap = d.lower()
            for r in rieng:
                if r.encode() in thap:
                    loi.append(f"chuoi-rieng: {t}: {r}")
            if t.endswith(".class"):
                lop = t[:-6]
                for jdk, duoc in MANG_DUOC.items():
                    if jdk.encode() in d:
                        hop = next((ly for tien, ly in duoc if lop.startswith(tien)), None)
                        if hop is None:
                            loi.append(f"mang: {lop} dùng {jdk} mà chưa khai")
                        else:
                            mang.append((lop, jdk, hop))
                for mau, ten_goi in GOI_CAM:
                    if re.search(mau, d):
                        loi.append(f"mang: {lop} gọi {ten_goi}")
        if "fabric.mod.json" not in tep:
            loi.append("khai-bao: thiếu fabric.mod.json")
            return loi, mang
        fm = json.loads(z.read("fabric.mod.json").decode("utf-8"))
        for ben, ds in fm.get("entrypoints", {}).items():
            for e in ds:
                if e.replace(".", "/") + ".class" not in tep:
                    loi.append(f"khai-bao: entrypoint {ben} {e} không có lớp trong jar")
                if LOP_RIENG.match(e.replace(".", "/") + ".class"):
                    loi.append(f"khai-bao: entrypoint {ben} {e} là lớp của bản riêng")
        for c in fm.get("mixins", []):
            if c not in tep:
                loi.append(f"khai-bao: thiếu tệp mixin {c}")
                continue
            if LOP_RIENG.match(c):
                loi.append(f"khai-bao: mixin {c} là của bản riêng")
            mc = json.loads(z.read(c).decode("utf-8"))
            for nhom in ("mixins", "client", "server"):
                for lop in mc.get(nhom, []):
                    if mc["package"].replace(".", "/") + "/" + lop + ".class" not in tep:
                        loi.append(f"khai-bao: {c} khai {lop} nhưng jar không có lớp đó")
        if not fm.get("description", "x").isascii():
            loi.append("khai-bao: mô tả trong fabric.mod.json phải là tiếng Anh (ASCII)")
        if not re.match(r"https://github\.com/DonQuaan/the-darkness$", fm.get("contact", {}).get("homepage", "")):
            loi.append("khai-bao: homepage phải là kho mã nguồn")
    return loi, mang


def main(a):
    doi_chung = None
    if "--doi-chung" in a:
        i = a.index("--doi-chung")
        doi_chung = a[i + 1]
        a = a[:i] + a[i + 2:]
    if a:
        duong = pathlib.Path(a[0])
    else:
        d = GOC / "mod"
        ds = sorted((d / "dist-cong-khai").glob("the-darkness-*.jar")) or sorted((d / "dist").glob("the-darkness-*.jar"))
        if not ds:
            print("chưa có jar: chạy bash mod/build.sh trước")
            return 2
        duong = ds[-1]
    loi, mang = soat(duong)
    print(f"jar: {duong.name}, {duong.stat().st_size} byte")
    for lop, jdk, ly in sorted(set(mang)):
        print(f"  mạng/tiến trình đã khai: {lop} -> {jdk} ({ly})")
    for l in loi:
        print("LỖI", l)
    if doi_chung:
        # lưới gác của lưới gác: jar riêng phải bị bắt ở cả ba nhóm, không thì bộ soát này đã mù
        l2, _ = soat(doi_chung)
        for nhom in ("lop-rieng", "khai-bao", "mang"):
            if not any(x.startswith(nhom) for x in l2):
                loi.append(f"đối chứng: jar riêng không bị bắt ở nhóm {nhom}")
                print("LỖI", loi[-1])
        if (GOC / "mod" / "rieng").is_dir() and not any(x.startswith(("chuoi-rieng", "dia-chi")) for x in l2):
            loi.append("đối chứng: jar riêng không bị bắt ở nhóm chuỗi")
            print("LỖI", loi[-1])
        print(f"đối chứng: jar riêng bị bắt {len(l2)} chỗ")
        # Lớp nào có mã nguồn bị phép lọc công khai đổi (toạ độ quanh căn cứ, tên hạ tầng riêng) thì trong jar công khai phải KHÁC
        # jar riêng; giống nhau nghĩa là jar công khai dựng thẳng từ mã chưa lọc và còn mang hằng số thật.
        import loc_mod
        with zipfile.ZipFile(duong) as cong, zipfile.ZipFile(doi_chung) as rieng:
            ten_cong, ten_rieng = set(cong.namelist()), set(rieng.namelist())
            doi = loc_mod.java_doi(GOC / "mod")
            for j in doi:
                lop = j[:-5] + ".class"
                if lop in ten_cong and lop in ten_rieng and cong.read(lop) == rieng.read(lop):
                    loi.append(f"chua-loc: {lop} giống hệt jar riêng dù mã nguồn có chỗ phải lọc")
                    print("LỖI", loi[-1])
        print(f"đối chứng: {len(doi)} lớp có mã phải lọc, đã so với jar riêng")
    print("SẠCH" if not loi else f"HỎNG: {len(loi)} lỗi")
    return 1 if loi else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
