"""Soát mã Java 2.0 bằng luật cấm (nhanh, không thay người đọc).
  python -I -X utf8 tools/v2/kiem_ma.py                 mọi tệp mod/src/dq2*, dqboss/{Dl,Md,Cp,Ls,Ky}*
  python -I -X utf8 tools/v2/kiem_ma.py --goi <mã gói>  chỉ tệp của gói
  python -I -X utf8 tools/v2/kiem_ma.py --tu-kiem       dòng cố ý sai phải bị luật mixin bắt, dòng đúng thì không
LỖI thì sửa. Thật sự cần làm trái thì thêm chú thích "// CHO-PHEP: <lý do>" ở cuối dòng đó. Mã thoát 1 = còn lỗi.
"""
import json, pathlib, re, sys

GOC = pathlib.Path(__file__).resolve().parents[2]
SRC = GOC / "mod/src"
LUAT = [
    (r"getAllEntities\(|getAllLevels\(\).*getEntit", "quét mọi thực thể", ()),
    (r"\bCongTac\.bat\(", "dùng dq2nen.Bat.co (khoá chưa khai thì tắt)", ("dq2nen/Bat",)),
    (r"HeSoMoi\.dangKy", "trần của HeSoMoi đã hết, dùng dq2nen.LopDon", ()),
    (r"\bFiles\.(write|newBufferedWriter|newOutputStream|delete|copy)|FileWriter|FileOutputStream", "ghi tệp ngoài luồng đĩa: dùng SoTG hoặc dqchung.Dia.viet", ()),
    (r"Thread\.sleep|new Thread\(|Executors\.", "tạo luồng hoặc chờ trong luồng game", ()),
    (r"System\.(out|err)\b|printStackTrace", "dùng Khoi2.LOG", ()),
    (r"\.hurt(Server)?\(", "gây sát thương phải qua GayDon.don, Tran.danh hoặc LuotChieu.trung", ("dq2nen/GayDon", "dq2nen/BaiThu2", "dq2quai/")),
    (r"\.class\.getResource|toUri\(\)|URLEncoder|ProcessHandle|ProcessBuilder|Runtime\.getRuntime\(\)\.exec", "bộ kiểm bản công khai cấm", ()),
    (r'"[a-z][a-z0-9+.-]*://', "không để địa chỉ mạng trong mã", ()),
    (r"\.requires\((?!Commands\.hasPermission\(CommandPermissionLevels\.)", "requires chỉ nhận Commands.hasPermission, hàm tự viết làm server không lên", ()),
    (r"catch \([^)]*\) \{\s*\}", "nuốt lỗi im lặng", ()),
    (r"\bt\.rieng\b", "trạng thái chiêu phải nằm trong Chieu.Dien, không để ở Tran.rieng", ("dqboss/Dl",)),
    (r"Registry\.register\(", "không đăng ký mã mới vào sổ của game", ()),
    (r"LivingEntity\.class, .*inflate\((1[7-9]|[2-9]\d)", "quét thực thể quá 16 khối", ()),
    (r"[\U0001F300-\U0001FAFF\u2600-\u26FF]", "biểu tượng cảm xúc", ()),
    (r"TODO|FIXME|XXX", "việc bỏ dở", ()),
    (r"\bDQ\b(?!.*(CHO-PHEP))", "chữ DQ hiện cho người chơi", ()),
]
LOI_MIXIN = "mixin chỉ gắn ở một bên: bên kia chỉ chạm tới lớp là sập game (IllegalClassLoadError), dùng accessor ở mục \"mixins\""


def doc_mixin():
    """{gói mixin: tên các lớp gắn ở cả hai bên (mục "mixins")}, đọc từ mọi mod/*.mixins.json."""
    ra = {}
    for f in (GOC / "mod").glob("*.mixins.json"):
        o = json.loads(f.read_text("utf-8"))
        ra.setdefault(o["package"], set()).update(o.get("mixins", []))
    return ra


def soat_dong(ten, s, chung):
    """Các lỗi của một dòng trong tệp ten (đường dẫn từ mod/src); chung là kết quả của doc_mixin."""
    if "CHO-PHEP" in s:
        return []
    ma = re.sub(r"^\s*(\*|//|/\*).*", "", s)
    ra = []
    if ten.startswith("dq2") or re.match(r"dqboss/(Dl|Md|Cp|Ls|Mo|Lu|Ca)", ten):
        ra += [y for mau, y, bo in LUAT if re.search(mau, ma) and not any(ten.startswith(b) for b in bo)]
    # tên đầy đủ hay import .* của một lớp trong gói mixin, ở mã 2.0 nằm ngoài gói mixin; chú thích cuối dòng không nạp lớp nào
    if re.match(r"dq2|dqboss/(Dl|Md|Cp|Ls|Ky)[A-Z]", ten) and "/mixin/" not in ten:
        if any(lop not in chung.get(goi, {lop}) for goi, lop in re.findall(r"\b((?:\w+\.)*mixin)\.(\w+|\*)", re.sub(r"//.*", "", ma))):
            ra.append(LOI_MIXIN)
    return ra


def tu_kiem():
    chung = {"dqtoiuu.mixin": set(), "dq2nen.mixin": {"LivingEntity2Accessor"}, "dqboss.mixin": {"UongMixin"}}
    bat = [  # hai dòng đầu là DongHutDo trước khi có accessor dùng chung
        ("dq2vukhi/DongHutDo.java", "import dqtoiuu.mixin.ItemEntityInvoker;"),
        ("dq2vukhi/DongHutDo.java", "\t\treturn moiRoi(((dqtoiuu.mixin.ItemEntityInvoker) e).dqtoiuu$choNhat());"),
        ("dq2coche/A.java", "import dqtoiuu.mixin.*;"),
        ("dqboss/KyA.java", "import dqboss.mixin.LivingEntityMixin;"),
        ("dqboss/DlA.java", "\tstatic final String TEN = \"dqtoiuu.mixin.ItemEntityInvoker\";"),
    ]
    im = [
        ("dq2nen/GayDon.java", "import dq2nen.mixin.LivingEntity2Accessor;"),
        ("dq2nen/BaiThu2.java", "\t\theo instanceof dq2nen.mixin.LivingEntity2Accessor x;"),
        ("dqboss/DlA.java", "import dqboss.mixin.UongMixin;"),
        ("dq2nen/A.java", "import org.spongepowered.asm.mixin.Mixin;"),
        ("dq2nen/A.java", "\t/** dqtoiuu.mixin.ItemEntityInvoker */"),
        ("dq2nen/A.java", "\tint a; // xem dqtoiuu.mixin.ItemEntityInvoker"),
        ("dq2nen/mixin/A.java", "import dqtoiuu.mixin.ItemEntityInvoker;"),
        ("dqtoiuu/GopDo.java", "import dqtoiuu.mixin.ItemEntityInvoker;"),  # mã 1.5 chỉ chạy ở server riêng
        ("dqboss/Tran.java", "import dqtoiuu.mixin.ItemEntityInvoker;"),
    ]
    hong = [f"không bắt được: {t}: {s.strip()}" for t, s in bat if LOI_MIXIN not in soat_dong(t, s, chung)]
    hong += [f"bắt nhầm: {t}: {s.strip()}" for t, s in im if LOI_MIXIN in soat_dong(t, s, chung)]
    that = doc_mixin()  # tệp cấu hình thật phải đọc được, mục dùng chung không bị coi là một bên
    if LOI_MIXIN in soat_dong("dq2nen/GayDon.java", "import dq2nen.mixin.LivingEntity2Accessor;", that) or not that.get("dq2nen.mixin"):
        hong.append("cấu hình thật: LivingEntity2Accessor bị báo nhầm, hoặc không đọc được mod/dq2.mixins.json")
    for x in hong:
        print("HONG " + x)
    print("TU KIEM: DAT" if not hong else "TU KIEM: KHONG DAT")
    return 1 if hong else 0


def cac_tep():
    if "--goi" in sys.argv:
        ma = sys.argv[sys.argv.index("--goi") + 1]
        g = next((x for x in json.loads((GOC / "tai-lieu/v2.0/nuoc-rut/goi-viec.json").read_text("utf-8")) if x["ma"] == ma), None)
        if not g:
            print("khong co goi", ma)
            sys.exit(2)
        for f in SRC.rglob("*.java"):
            d = f.relative_to(GOC).as_posix()
            if any(d == t or t.endswith(("/", "_", "-")) and d.startswith(t) for t in g["tep_ghi"]):
                yield f
    else:
        yield from sorted(f for f in SRC.rglob("*.java") if f.relative_to(SRC).as_posix().startswith("dq2") or re.match(r"dqboss/(Dl|Md|Cp|Ls|Ky)[A-Z]", f.relative_to(SRC).as_posix()))


if "--tu-kiem" in sys.argv:
    sys.exit(tu_kiem())
chung = doc_mixin()
loi = tep = dong = 0
for f in cac_tep():
    ten = f.relative_to(SRC).as_posix()
    tep += 1
    for i, s in enumerate(f.read_text("utf-8").splitlines(), 1):
        dong += 1
        for y in soat_dong(ten, s, chung):
            print(f"LỖI mod/src/{ten}:{i}: {y}\n     {s.strip()[:140]}")
            loi += 1
if "--goi" in sys.argv and not tep:
    print("LỖI: gói chưa có tệp Java nào")
    loi = 1
print(f"{tep} tệp, {dong} dòng, {loi} lỗi")
sys.exit(1 if loi else 0)
