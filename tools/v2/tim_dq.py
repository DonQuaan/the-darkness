"""Tìm chữ viết tắt "DQ" đứng riêng trong chuỗi người chơi có thể nhìn thấy.
  python -I -X utf8 tools/v2/tim_dq.py                     quét mod/src, mod/res, tools/phuphep, src
  python -I -X utf8 tools/v2/tim_dq.py cai-dat datapacks   quét đúng các thư mục hay tệp nêu ra (tính từ gốc kho)
  thêm --het                                               còn bất kỳ dòng nào cũng là chưa đạt

Không tính (danh sách cho phép):
  chú thích trong mã, khoá "_..." trong JSON;
  dòng log cho người vận hành (LOG.*, console.*, print trong công cụ, nhãn kiem(...) của bài tự kiểm);
  mã và đường dẫn: DQ dính liền tên bằng - _ / \\ (Server-DQ-26.4.1, CaiMod-DQ.bat, DQ_FILE); tên có khoảng trắng rồi đuôi tệp vẫn tính;
  cột "cu" của bảng đổi tên mod/res/dq2/bang/ten.json.

Mỗi dòng in ra có nhãn [trong gói] hoặc [ngoài gói] theo tep_ghi của gói ten-moi. Mã thoát 1 khi còn dòng [trong gói]
(với --het: còn dòng nào), 2 khi đường dẫn nêu ra không có.
"""
import gzip, json, pathlib, re, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
MAC_DINH = ("mod/src", "mod/res", "tools/phuphep", "src")
BANG_TEN = "mod/res/dq2/bang/ten.json"
BO_THU_MUC = {"dist", "node_modules", "build", "__pycache__", ".git", ".ai-tmp"}
BO_DUOI = {".png", ".jpg", ".jpeg", ".webp", ".gif", ".ico", ".ogg", ".jar", ".zip", ".class", ".woff", ".woff2", ".ttf", ".pyc"}

CHU = re.compile(r"(?<![A-Za-z0-9_])DQ(?![A-Za-z0-9_])")
MA_DUONG_DAN = re.compile(r"[\w./\\%$:-]*(?:(?<=\w[./\\_-])DQ|DQ(?=[/\\_-]\w))[\w./\\%$:-]*")
LOG = re.compile(r"\b(?:LOG|LOGGER)\.(?:trace|debug|info|warn|error)\(|\bconsole\.(?:log|debug|info|warn|error)\(")

# nhóm 1 là chuỗi (giữ), nhóm 2 là chú thích (bỏ)
KIEU_C = re.compile(r'''("""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`)|(//[^\n]*|/\*[\s\S]*?\*/)''')
KIEU_PY = re.compile(r'''("""[\s\S]*?"""|\'\'\'[\s\S]*?\'\'\'|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*')|((?<![^\s;(\[{,])#[^\n]*)''')
KIEU_HTML = re.compile(r"()(<!--[\s\S]*?-->)")
KHOI_MA = re.compile(r"(<(script|style)\b[^>]*>)([\s\S]*?)(</\2\s*>)", re.I)
THEO_DUOI = {".java": KIEU_C, ".ts": KIEU_C, ".tsx": KIEU_C, ".js": KIEU_C, ".mjs": KIEU_C, ".css": KIEU_C, ".py": KIEU_PY, ".sh": KIEU_PY}


def bo(mau, chu):
    """Thay chú thích bằng khoảng trống, giữ nguyên số dòng."""
    return mau.sub(lambda m: m.group(1) if m.group(1) is not None else "\n" * m.group(2).count("\n") + " ", chu)


def bo_chu_thich(duoi, chu):
    if duoi in THEO_DUOI:
        return bo(THEO_DUOI[duoi], chu)
    if duoi in (".html", ".htm"):
        return KHOI_MA.sub(lambda m: m.group(1) + bo(KIEU_C, m.group(3)) + m.group(4), bo(KIEU_HTML, chu))
    if duoi == ".mcfunction":
        return re.sub(r"(?m)^[ \t]*#.*", "", chu)
    if duoi in (".json", ".mcmeta"):
        return re.sub(r'(?m)^([ \t]*)"_[^"\n]*"[ \t]*:[ \t]*"(?:\\.|[^"\\\n])*",?', r"\1", chu)
    return chu


def con_chu(dong, ten, duoi):
    if LOG.search(dong) or (duoi == ".py" and re.match(r"\s*print\(", dong)):
        return False
    if duoi == ".java" and re.match(r"(Tu)?(Kiem|Thu)", pathlib.PurePosixPath(ten).name) and re.match(r"\s*kiem\(", dong):
        return False
    if ten == BANG_TEN:
        dong = re.sub(r'"cu"\s*:\s*"(?:\\.|[^"\\])*"', "", dong)
    # mã màu và ký tự thoát đứng sát chữ không được che mất nó
    dong = re.sub(r"(?:§|\\u00[aA]7)[0-9a-fk-or]|\\[ntr]", " ", dong)
    return bool(CHU.search(MA_DUONG_DAN.sub(" ", dong)))


def cac_tep(noi):
    for n in noi:
        p = GOC / n
        if p.is_file():
            yield p
        elif p.is_dir():
            yield from sorted(f for f in p.rglob("*") if f.is_file() and not BO_THU_MUC & set(f.relative_to(p).parts[:-1]))
        else:
            print(f"khong co duong dan {n}")
            sys.exit(2)


def tim(f, ten):
    """Trả [(số dòng, nội dung)]; tệp nbt nén thì số dòng là 0."""
    duoi = f.suffix.lower()
    if duoi in BO_DUOI:
        return []
    byte = f.read_bytes()
    if duoi == ".nbt":
        if byte[:2] == b"\x1f\x8b":
            byte = gzip.decompress(byte)
        return [(0, "chữ nằm trong dữ liệu nbt")] if CHU.search(byte.decode("utf-8", "replace")) else []
    if b"\0" in byte[:4096]:
        return []
    goc = byte.decode("utf-8-sig", "replace").replace("\r\n", "\n")
    that = goc.split("\n")
    return [(i, that[i - 1].strip()) for i, d in enumerate(bo_chu_thich(duoi, goc).split("\n"), 1) if con_chu(d, ten, duoi)]


def cua_goi():
    """tep_ghi của gói ten-moi; không đọc được thì coi mọi dòng là trong gói."""
    try:
        ds = json.loads((GOC / "tai-lieu/v2.0/nuoc-rut/goi-viec.json").read_text("utf-8"))
        return next(g["tep_ghi"] for g in ds if g["ma"] == "ten-moi")
    except (OSError, ValueError, StopIteration):
        return None


def main():
    het = "--het" in sys.argv
    noi = [a for a in sys.argv[1:] if a != "--het"] or MAC_DINH
    ghi = cua_goi()
    trong = ngoai = tep = 0
    for f in cac_tep(noi):
        ten = f.relative_to(GOC).as_posix()
        if f == pathlib.Path(__file__).resolve():
            continue  # chính công cụ này phải viết ra chữ đang tìm
        tep += 1
        cua = ghi is None or any(ten == t or t.endswith(("/", "_", "-")) and ten.startswith(t) for t in ghi)
        for i, d in tim(f, ten):
            trong += cua
            ngoai += not cua
            cho = CHU.search(d)
            dau = max(0, cho.start() - 80) if cho else 0
            print(f"{ten}:{i}: [{'trong' if cua else 'ngoài'} gói] {d[dau:dau + 160]}")
    print(f"{tep} tệp, còn {trong} dòng trong gói, {ngoai} dòng ngoài gói")
    return 1 if trong or het and ngoai else 0


if __name__ == "__main__":
    sys.exit(main())
