"""Lọc mã của mod trước khi dựng jar CÔNG KHAI: cùng phép thay của tools/xuat_cong_khai.py (dời toạ độ quanh căn cứ thật về quanh
gốc, bỏ tên hạ tầng riêng), áp cho src/, res/ và các tệp .json ở gốc thư mục mod. Jar công khai dựng từ bản đã lọc này, nên hằng số
trong lớp biên dịch không còn mang toạ độ thật (bước soát chuỗi của jar không thấy được số nằm trong mã máy).
  python -I -X utf8 tools/loc_mod.py <thư mục mod nguồn> <thư mục ra>     chép và lọc, rồi soát lại bản ra
  python -I -X utf8 tools/loc_mod.py --doi <thư mục mod nguồn>            in các tệp .java trong src/ mà phép lọc làm đổi nội dung
Mã thoát: 0 sạch, 3 bản ra còn sót mẫu cấm hoặc toạ độ đáng ngờ (không được dựng jar công khai từ nó), 2 gọi sai.
"""
import gzip, pathlib, re, shutil, sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import xuat_cong_khai as x  # noqa: E402


def loc_chu(s):
    for mau, moi in x.THAY:
        s = re.sub(mau, moi, s)
    for mau, moi in x.THAY_TOA_DO:
        s = re.sub(mau, moi, s)
    return s


def loc_tep(p):
    """Nội dung đã lọc của một tệp (bytes)."""
    data = p.read_bytes()
    if p.suffix.lower() in x.CHU or p.name in x.TEN_CHU:
        try:
            return loc_chu(data.decode("utf-8")).encode("utf-8")
        except UnicodeDecodeError:
            return data
    if data[:2] == b"\x1f\x8b":
        trong = gzip.decompress(data)
        if any(cu in trong for cu, _ in x.THAY_NBT):
            for cu, moi in x.THAY_NBT:
                trong = trong.replace(cu, moi)
            return gzip.compress(trong, mtime=0)
    return data


def tep_nguon(goc):
    for con in ("src", "res"):
        if (goc / con).is_dir():
            yield from (p for p in sorted((goc / con).rglob("*")) if p.is_file())
    yield from sorted(goc.glob("*.json"))


def java_doi(goc):
    """Các tệp .java trong src/ (đường dẫn tính từ src/) mà phép lọc làm đổi nội dung."""
    ra = []
    for p in sorted((goc / "src").rglob("*.java")):
        if loc_tep(p) != p.read_bytes():
            ra.append(p.relative_to(goc / "src").as_posix())
    return ra


def main(a):
    if len(a) == 2 and a[0] == "--doi":
        print(*java_doi(pathlib.Path(a[1]).resolve()), sep="\n")
        return 0
    if len(a) != 2:
        print(__doc__)
        return 2
    goc, ra = pathlib.Path(a[0]).resolve(), pathlib.Path(a[1]).resolve()
    if ra == goc or goc in ra.parents:
        print("thu muc ra phai nam ngoai thu muc mod nguon")
        return 2
    if ra.exists():
        shutil.rmtree(ra)
    n = doi = 0
    for p in tep_nguon(goc):
        dich = ra / p.relative_to(goc)
        dich.parent.mkdir(parents=True, exist_ok=True)
        moi = loc_tep(p)
        doi += moi != p.read_bytes()
        dich.write_bytes(moi)
        n += 1
    that = x.toa_do_that()
    sot = []
    for p in sorted(ra.rglob("*")):
        if p.is_file():
            sot += [f"{p.relative_to(ra).as_posix()}:{cho}" for cho in x.soat_tep(p, that)]
    print(f"loc mod: {n} tep, {doi} tep doi noi dung")
    if sot:
        print(f"CON SOT {len(sot)} cho, khong duoc dung jar cong khai:", *sot[:40], sep="\n  ")
        return 3
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
