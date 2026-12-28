"""Đóng gói mod cho người chơi: .zip (Legacy Launcher, launcher thường) và .mrpack (Prism, Modrinth App).

Gọi từ tools/mods.py. Chạy riêng để kiểm file đã đóng:  python tools/goi_client.py kiem [file.mrpack]  |  so-sanh (zip và mrpack cùng một bộ tệp)
"""
import hashlib, io, json, pathlib, random, struct, sys, urllib.request, zipfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
PACK_VERSION = "1.4.0"
BAN_CAN = "1.3.0"  # bản cũ hơn bản này không vào được server (đổi khi thêm/bỏ mod mà cả hai phía phải có); trang tải và HUONG_DAN.txt lấy từ đây
MC, LOADER = "26.4.1", "0.20.1"
DATA_VERSION = 5141  # world_version của 26.4.1 (version.json trong client.jar)
RP_FORMAT = (104, 0)  # pack_version.resource của 26.4.1
DIA_CHI = "example.com"
TRANG = "https://pack.example.com"
TEN_SERVER = "The Darkness"
# Gói tải kèm nhưng để tắt {nặng: bản nhẹ đang bật}: bộ cài tự đổi sang bản nặng trên máy từ 16 GB RAM
GOI_TUY_CHON = {"faithful-64x": "faithful-32x"}
CO_GON = "-XX:+UseCompactObjectHeaders"  # Java 25, bớt khoảng 0,5 GB bộ nhớ game (đo 23/12); cai-dat.ps1 cũng đặt
TONG_MB = 0  # tổng dung lượng tải, tính lúc đóng gói
# Cài đặt game cho MÁY MỚI, dùng chung cho .mrpack và bộ cài (goi.json "tuyChonMoi"): server chỉ gửi 8 chunk nên để mặc định 12 chỉ tốn máy;
# particles 1 = Decreased. Máy đã có options.txt thì không đụng.
TUY_CHON_MOI = [f"version:{DATA_VERSION}", "onboardAccessibility:false", "skipMultiplayerWarning:true", "renderDistance:8", "particles:1"]


def sha(data, algo):
    return hashlib.new(algo, data).hexdigest()


def goi_hinh(thu_muc, nhom, server_dir, server_lock, chu=()):
    """Gói hình (resource pack) cho mod datapack: chỉ lấy assets/ của jar server đã khoá, bỏ data/ và code.
    nhom = {tên-file: [slug, ...]}; slug đứng sau bị slug đứng trước đè khi trùng đường dẫn (trừ định nghĩa vật phẩm: ghép lại).
    chu: các thư mục chứa <ngôn ngữ>.json (tên phù phép, boss... của mod tự viết), gom vào assets/dq/lang của gói đầu tiên."""
    server = {slug: f for slug, f in server_lock}
    thu_muc.mkdir(parents=True, exist_ok=True)
    ra = []
    for ten, slugs in nhom.items():
        goi = {}
        for slug in slugs:
            f = server[slug]
            nguon = pathlib.Path(server_dir) / f["filename"]
            if sha(nguon.read_bytes(), "sha512") != f["hashes"]["sha512"]:
                raise SystemExit(f"sai ma bam: {nguon.name}")
            with zipfile.ZipFile(nguon) as z:
                for n in sorted(z.namelist()):
                    if not n.startswith("assets/") or n.endswith("/"):
                        continue
                    data = z.read(n)
                    if n in goi and goi[n] != data:
                        data = gop(n, goi[n], data)
                    goi[n] = data
        if not goi:
            raise SystemExit(f"khong co assets: {slugs}")
        if not ra:
            lang = {}
            for d in chu:
                for t in sorted(pathlib.Path(d).glob("*.json")):
                    moi = json.loads(t.read_text(encoding="utf-8"))
                    if trung := lang.setdefault(t.name, {}).keys() & moi.keys():
                        raise SystemExit(f"trung khoa ngon ngu {t}: {sorted(trung)[:3]}")
                    lang[t.name] |= moi
            goi |= {f"assets/dq/lang/{n}": json.dumps(v, ensure_ascii=False, indent=1).encode("utf-8") for n, v in lang.items()}
            # chữ tiếng Việt đè lên mod có sẵn: them-client/lang-mod/<mã mod>/<ngôn ngữ>.json
            goi |= {f"assets/{t.parent.name}/lang/{t.name}": t.read_bytes() for t in sorted((thu_muc.parent / "lang-mod").glob("*/*.json"))}
            # tệp hình/tiếng của mình: them-client/assets/... (tiếng gió cánh nhỏ lại...)
            goi |= {t.relative_to(thu_muc.parent).as_posix(): t.read_bytes() for t in sorted((thu_muc.parent / "assets").rglob("*.json"))}
        meta = {"pack": {"description": "Hình ảnh cho server example.com: " + ", ".join(slugs), "min_format": 104, "max_format": 104}}
        dst = thu_muc / f"{ten}.zip"
        with zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as z:  # ngày cố định để lần nào cũng ra cùng byte
            z.writestr(zipfile.ZipInfo("pack.mcmeta", (2026, 1, 1, 0, 0, 0)), json.dumps(meta, ensure_ascii=False, indent=1), compress_type=zipfile.ZIP_DEFLATED)
            for n in sorted(goi):
                z.writestr(zipfile.ZipInfo(n, (2026, 1, 1, 0, 0, 0)), goi[n], compress_type=zipfile.ZIP_DEFLATED)
        if dst.stat().st_size > 25 * 1024 * 1024:
            raise SystemExit(f"{dst.name} lon hon 25 MB")
        ra.append(dst)
    return ra


def gop(duong_dan, cu, moi):
    """Hai mod cùng định nghĩa một tệp assets. Định nghĩa vật phẩm (select): cái đến sau đứng ngoài, cái trước thành fallback."""
    if duong_dan.startswith("assets/minecraft/items/"):
        a, b = json.loads(cu), json.loads(moi)
        b["model"]["fallback"] = a["model"]
        return json.dumps(b, ensure_ascii=False, indent=1).encode("utf-8")
    if duong_dan.startswith("assets/minecraft/models/item/"):  # mẫu gốc của vật phẩm nền: giữ bản đầu (bản sau chỉ thêm predicate cũ)
        return cu
    raise SystemExit(f"hai mod trung {duong_dan}, can xu ly tay")


def servers_dat():
    """NBT không nén: {servers:[{name, ip}]}. Chỉ đưa vào .mrpack (instance mới), không đưa vào zip để khỏi đè danh sách server của người ta."""
    def s(tag, name, val):
        n, v = name.encode(), val.encode()
        return struct.pack(">bH", tag, len(n)) + n + struct.pack(">H", len(v)) + v
    item = s(8, "ip", DIA_CHI) + s(8, "name", TEN_SERVER) + b"\x00"
    lst = struct.pack(">bH", 9, 7) + b"servers" + struct.pack(">bi", 10, 1) + item
    return struct.pack(">bH", 10, 0) + lst + b"\x00"


def huong_dan(so_mod, tunnel, packs):
    ds = ", ".join(packs)
    return f"""HƯỚNG DẪN VÀO THE DARKNESS  (Minecraft {MC}, Fabric {LOADER}, Java 25)
Địa chỉ server: {DIA_CHI}
Gói này có {so_mod} mod. Dùng ĐÚNG một trong ba cách dưới đây, không trộn. Bản mới nhất luôn ở {TRANG}
Máy nên có từ 8 GB RAM trở lên. Cấp cho game theo RAM máy: máy 8 GB thì cấp 3,5 GB, máy 12 GB thì 4,5 GB, máy từ 16 GB thì 6 GB.
Đo trên máy thử với bản 1.1.0: cấp 3 GB vẫn nạp được và đi 24 vùng đất mới ở tầm nhìn 16 không hết bộ nhớ, nên mức trên đã có dư. Máy 8 GB nên đóng trình duyệt khi chơi.

======================================================================
CÁCH NHANH NHẤT - TỰ CÀI (Windows, dùng được với Prism, MultiMC, PolyMC, Legacy, TLauncher, launcher chính thức)
======================================================================
1. Giải nén file zip này ra một thư mục, mở CaiMod-DQ.bat.
2. Windows hiện bảng xanh thì bấm "More info" > "Run anyway"; hỏi quyền quản trị thì bấm "Yes". Nhớ lưu game trước, vì file sẽ tắt Minecraft.
3. Đợi chữ "XONG!" rồi vào chơi. Mod cũ được cất vào thư mục mods-cu, không bị xoá.

======================================================================
CÁCH A - PRISM LAUNCHER (dễ nhất: tự tải mod, tự cài Fabric)
======================================================================
1. Cài Prism Launcher: https://prismlauncher.org/download/  rồi đăng nhập theo hướng dẫn của launcher.
2. Bật tự tải Java: Settings (thanh trên cùng) > Java > tick "Autodetect Java version" và "Auto-download Mojang Java". Prism sẽ tự tải Java 25 lúc chạy game. (Muốn cài tay: Temurin 25 tại https://adoptium.net)
3. Bấm "Add Instance" > cột trái chọn "Import" > chọn file mods-cho-ban-be.mrpack (có sẵn trong file zip này) > OK. Chờ launcher tải mod (khoảng {TONG_MB} MB, cần mạng).
   Prism tự dùng Minecraft {MC} + Fabric Loader {LOADER}, có sẵn mục server "{TEN_SERVER}" ({DIA_CHI}) và bật sẵn gói hình.
4. Cấp RAM: chuột phải instance > Edit > Settings > tick "Java" > "Memory" > "Maximum memory allocation" = 3584 (máy 8 GB), 4608 (12 GB) hoặc 6144 (từ 16 GB).
   Cùng chỗ đó, tick "Java arguments" rồi dán: {CO_GON}  (bớt khoảng 0,5 GB bộ nhớ).
5. Bấm Launch. Vào Multiplayer > {TEN_SERVER} (máy cài từ trước vẫn hiện tên Server bạn bè).

======================================================================
LAUNCHER KHÁC: NHẬP FILE mods-cho-ban-be.mrpack BẰNG TAY
======================================================================
* Modrinth App: tạo bản chơi mới, chọn nhập từ tệp, chọn file .mrpack (tên nút có thể khác theo bản app).
* ATLauncher: Instances > Import > chọn file .mrpack > đặt tên > Install.
* CurseForge App không nhận .mrpack: tạo profile trống Minecraft {MC}, Fabric {LOADER}, mở thư mục profile rồi làm bước 4 của Cách B.
Sau khi nhập, đặt RAM như bước cấp RAM bên dưới và chọn Java 25.

======================================================================
CÁCH B - LEGACY LAUNCHER (hoặc launcher thường khác)
======================================================================
1. Cài Legacy Launcher: https://llaun.ch . Launcher tự tải đúng Java (Java 25) cho Minecraft {MC}; chỉ cần cài Java riêng khi Fabric Installer ở bước 2 báo thiếu Java (Temurin 25: https://adoptium.net).
2. Cài Fabric cho Minecraft {MC}:
   - Tải Fabric Installer: https://fabricmc.net/use/installer/ rồi mở lên, chọn tab "Client".
   - Minecraft Version = {MC}, Loader Version = {LOADER}.
   - "Location" phải trỏ đúng thư mục game của launcher (Legacy Launcher: nút hình thư mục ở màn hình chính, hoặc Preferences > Minecraft > Game folder). Bấm Install.
   - LƯU Ý: mục "Fabric" có sẵn trong danh sách của Legacy Launcher có thể mới chỉ có bản 26.4, KHÔNG dùng được. Phải là {MC}.
3. Mở lại launcher, chọn phiên bản fabric-loader-{LOADER}-{MC} (không thấy thì vào Preferences > Minecraft > Version list, tick "Modified" và bỏ tick "Only installed").
4. Mở thư mục game (nút hình thư mục). Nếu launcher đang bật Subfolders thì dùng thư mục của phiên bản đó. Xoá hoặc đổi tên thư mục "mods" cũ, rồi chép các thư mục "mods", "resourcepacks", "shaderpacks" trong file zip này vào đó.
   Chép tiếp thư mục "config": Windows hỏi trùng tệp thì chọn "Bỏ qua" (Skip), đừng chọn thay thế, kẻo mất cài đặt bạn đã chỉnh.
   Có thư mục "schematics" (bản vẽ máy farm) thì chép luôn; thiếu nó vẫn vào được server.
5. Cấp RAM: Preferences > Launcher & game preferences > Minecraft > "Memory (RAM)" = 3584 (máy 8 GB), 4608 (12 GB) hoặc 6144 (từ 16 GB). Mục Java để "Recommended".
   Có ô "JVM arguments" thì dán thêm: {CO_GON}
6. Mở game > Options > Resource Packs: bấm lần lượt từng gói theo đúng thứ tự này để chuyển sang cột bên phải (gói bấm sau nằm trên): {ds}. Gói nào báo "made for another version" cứ bấm Yes. Bấm Done.
   Faithful 64x (nét gấp đôi, tốn bộ nhớ hơn) để tắt sẵn. Máy từ 16 GB muốn dùng: bật nó vào đúng chỗ Faithful 32x (ngay dưới Fresh Animations), tắt 32x.
7. Multiplayer > Add Server > Server Address: {DIA_CHI} > Done > chọn server.

======================================================================
MỚI Ở BẢN NÀY
======================================================================
* Bản cũ hơn {BAN_CAN} không vào được server: phải cài lại. Cài bằng file .bat hoặc .mrpack là xong. Chép tay thư mục config thì chỉ chép những tệp máy chưa có, đừng đè cài đặt của bạn.
* Gục rồi mới chết: hết máu thì gục xuống 60 giây. Bạn khác đứng sát, giữ chuột phải 2 giây là đỡ dậy. Chơi một mình hoặc rơi dung nham thì chết luôn.
* Máy ảnh phim: ngồi (Shift) + chuột phải để lắp phim, đứng dậy chuột phải để ngắm rồi chụp. In ở khối Lightroom, cắm đuốc trên nóc cho đủ sáng.
* Đặt tên khu nhà: cắm biển, dòng đầu ghi [Area] 12, dòng dưới ghi tên.
* Thuyền gỗ chở 6 người. Rơi vực ở The End thì rơi lại từ trên trời, mất 5 tim.
* Đồ trang trí mới: rèm, dây thừng, chậu treo, tấm lát dựng đứng, tượng rơm, đèn đeo hông. Tìm bằng JEI.
* 0 giờ ngày 1/1 có pháo hoa ở phía bắc điểm hồi sinh.

CÓ TỪ BẢN 1.1
* Thú mới: hơn 20 loài (hải ly, capybara, gấu trúc đỏ, cá đuối...), chỉ có nhiều ở vùng đất mới. Cá sấu ở đầm lầy cắn đau.
* Tên công trình: bước vào là hiện tên, độ khó và giáp nên có.
* Ngồi: tay không, chuột phải vào MẶT TRÊN của bậc thang hoặc tấm lát đặt sát đất, phía trên trống. Shift để đứng dậy.
* Tìm đồ: rê chuột vào một món trong túi hoặc danh sách JEI rồi bấm Y, rương nào có món đó thì sáng lên. Phím ` (trên Tab) mở danh sách đồ đã cất. Chỉ nhớ rương bạn từng mở, trong khoảng 256 khối quanh bạn.
* Cờ treo ngang: Shift rồi cắm cờ hiệu lên hàng rào, xích hoặc song sắt.
* Bấm G gợi ý công trình hợp với giáp của nhóm. Về nhà không còn làm mất chỗ vừa chết.

CÓ TỪ BẢN 1.0
* Bấm G: màn "Giờ làm gì?". Xem việc nên làm, rủ bạn, tới chỗ bạn, về nhà, quay lại.
* Gõ /nha để về nhà (đứng yên 3 giây).
* Đũa xây: bấm Y để mở bảng, End để ghim, Home để huỷ chọn, ] để mở bảng khối. Một lần đặt: đũa gỗ 16 khối, đũa đá và đồng 32, đũa sắt 64, đũa tốt hơn 128. Không đặt được cây trồng, tổ ong, thùng ủ và vạc đầy.
* Đào quặng: giữ Shift thì vỡ cả mạch, tối đa 32 khối.
* Túi đồ: bấm chuột giữa để sắp xếp túi hoặc rương. Rê chuột vào hộp Shulker là thấy đồ bên trong.
* Vắng người hoặc cả nhóm treo máy ban ngày thì trời đứng yên. Cột dịch chuyển ai đặt cũng dùng chung được.
* Cưỡi rồng: hai chiêu dời sang phím ; và ' (dấu chấm phẩy và dấu nháy).
* Bản vẽ .litematic (BuildPrint): chép file vào thư mục schematics trong thư mục game, bấm Insert để mở bảng.
* Bản đồ: bấm J. Danh sách điểm đánh dấu mở bằng nút ngay trong bản đồ đó.
* Chín máy farm dùng chung đã dựng sẵn, tới bằng cột dịch chuyển. Cách dùng: https://pack.example.com/huong-dan . Raid không tự tới: chuông sáng, ai rung thì mới đánh.
* Boss: vào lần đầu được phát Sổ Tay Săn Boss. Hạ boss lần đầu được thêm tim vĩnh viễn.
* Hiệu ứng để mức nhẹ sẵn. Muốn tắt: Options > Video Settings > Particles = Minimal; máu và bụi trên màn hình tắt ở Mods > EnhancedVisuals; shader bật tắt bằng phím K.

======================================================================
LỖI HAY GẶP
======================================================================
* Không vào được {DIA_CHI}: thiếu file {tunnel} trong thư mục mods (đây là đường vào server). Kiểm tra file còn đó, và địa chỉ gõ đúng {DIA_CHI} (không thêm cổng).
* Game hiện "Gói mod của bạn chưa phải bản mới nhất (N tệp cần cập nhật)" khi bấm vào server: bấm "Cài tự động" (mở trang cài đặt) hoặc chép đủ file vào thư mục mods rồi mở lại game.
* Màn hình lỗi "Incompatible mods" / sai phiên bản: phải đúng Minecraft {MC} và Fabric Loader {LOADER}.
* Game đóng ngay khi mở và báo trùng hoặc thiếu mod: trong thư mục mods còn mod cũ. Xoá hết file trong mods rồi chép lại từ đầu. Với Prism, tạo instance mới bằng file .mrpack, đừng chép chồng.
* Bị đá khỏi server với chữ "registry" hoặc "missing": thiếu một mod trong gói. Chép đủ thư mục mods, đừng bỏ bớt file nào.
* "Out of memory", giật lag, game tự tắt: cấp đúng mức RAM ở bước cấp RAM, dán thêm cờ {CO_GON}, dùng gói Faithful 32x, đóng bớt chương trình khác.
* Game báo cần Java mới hơn (Java 25): chọn Java "Recommended" (tự tải) trong launcher, hoặc cài Temurin 25.
* Shader để tắt sẵn cho nhẹ Bấm K để bật/tắt, O để chọn: Complementary Unbound (đẹp và cân bằng), Solas (fantasy), Reverie (rất đẹp, cần card mạnh), Light (nhẹ nhất). Vẫn giật: Options > Video Settings, để Render Distance 6; tắt bớt gói hình trong Options > Resource Packs. Máy dưới 30 khung hình mỗi giây thì game tự nhắc một dòng (không muốn nhắc: config/duongham.json, sửa nhacMayCham thành false).
* Hình ảnh vỡ, đen hoặc game văng khi bật shader: bấm K để tắt, cập nhật driver card đồ hoạ.
* Cài tay từ gói cũ, game văng khi đánh đông quái, nhiều hạt hay đang dán bản vẽ: xoá jar shut-up-dead-entities trong mods,
  xoá config/particle_core_disabled_optimizations_v2.json và config/voxelsprout/command_pace.json rồi lấy hai tệp đó từ gói này (máy chưa có thì game mới nhận bản của gói).
  Cài bằng file .bat thì bộ cài tự làm hết.
* Vật phẩm của mod hiện ô vuông tím đen hoặc sai hình: chưa bật gói hình ({ds}) trong Options > Resource Packs.

Lệnh trong game: /tp <tên bạn> để tới chỗ bạn mình, /nha để về nhà, /viec để xem "Giờ làm gì?" bằng chữ.
"""


def bo_cai():
    """Bộ cài tự động dạng .bat và .ps1 (cùng một nội dung cai-dat/cai-dat.ps1). Khi xin quyền admin, script tự đọc lại phần sau dấu #--PS--# thứ hai."""
    ps = (ROOT / "cai-dat" / "cai-dat.ps1").read_text(encoding="utf-8").replace("@@GOC@@", TRANG)
    bat = """@echo off
chcp 65001 >nul
title Cai mod vao server example.com
set "DQ_FILE=%~f0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "iex (([IO.File]::ReadAllText($env:DQ_FILE) -split '#--PS--#',3)[2])"
if errorlevel 1 if not defined DQ_THU pause
exit /b %errorlevel%
#--PS--#
""" + ps
    ps1 = "# Chuột phải vào file này, chọn Run with PowerShell. #--PS--#\n$env:DQ_FILE = $PSCommandPath\n#--PS--#\n" + ps

    def crlf(s, bom=b""):
        return bom + s.replace("\r\n", "\n").replace("\n", "\r\n").encode("utf-8")
    return {"CaiMod-DQ.bat": crlf(bat), "CaiMod-DQ.ps1": crlf(ps1, b"\xef\xbb\xbf")}  # PowerShell 5.1 cần BOM để đọc đúng tiếng Việt


def phan_kem(client_lock, goi_lock, mod_dir, them_client):
    """Phần gói không tải từ Modrinth, tên các gói hình bật sẵn và byte của HUONG_DAN.txt. Chỉ đọc khoá mod và tệp nguồn (cai-dat/thu.py dùng lại)."""
    global TONG_MB
    mod = sorted(pathlib.Path(mod_dir).glob("the-darkness-*.jar"))
    if len(mod) != 1:
        raise SystemExit("mod/dist phai co dung 1 jar the-darkness")
    them = {"mods/" + mod[0].name: mod[0]}  # mod tự viết, cùng một jar với server; không có trên Modrinth nên nằm trong overrides
    packs = [f["filename"] for loai, slug, f in goi_lock if loai == "resourcepacks" and slug not in GOI_TUY_CHON]
    for loai in ("resourcepacks", "shaderpacks"):
        for t in sorted((pathlib.Path(them_client) / loai).glob("*.zip")):
            them[f"{loai}/{t.name}"] = t
            if loai == "resourcepacks":
                packs.append(t.name)
    cau_hinh = pathlib.Path(them_client) / "config"  # cấu hình mặc định của mod phía người chơi
    for t in sorted(cau_hinh.rglob("*")):
        if t.is_file():
            them["config/" + t.relative_to(cau_hinh).as_posix()] = t
    ban_ve = pathlib.Path(them_client) / "schematics"  # bản vẽ máy farm, tuỳ chọn
    for t in sorted(ban_ve.rglob("*.litematic")):
        them["schematics/" + t.relative_to(ban_ve).as_posix()] = t
    tong = sum(f["size"] for f in [f for _, f in client_lock] + [f for _, _, f in goi_lock]) + sum(p.stat().st_size for p in them.values())
    TONG_MB = int(tong / 1e6 + 0.5)
    so_mod = len(client_lock) + sum(k.startswith("mods/") for k in them)
    return them, packs, huong_dan(so_mod, mod[0].name, packs).replace("\n", "\r\n").encode("utf-8-sig")


def dong_goi(client_dir, client_lock, mod_dir, them_client, goi_dir, goi_lock):
    """client_lock: [[slug, file]] đã lọc. Mọi tệp có cùng đường dẫn/kích thước với tai/goi.json của bộ cài (tools/goi_cai.py)."""
    jars, index_files = {}, []
    for slug, f in sorted(client_lock, key=lambda x: x[1]["filename"].lower()):
        p = pathlib.Path(client_dir) / f["filename"]
        data = p.read_bytes()
        if sha(data, "sha512") != f["hashes"]["sha512"] or sha(data, "sha1") != f["hashes"]["sha1"]:
            raise SystemExit(f"sai ma bam: {p.name}")
        jars[f["filename"]] = p
        index_files.append({"path": "mods/" + f["filename"], "hashes": {"sha1": f["hashes"]["sha1"], "sha512": f["hashes"]["sha512"]},
                            "env": {"client": "required", "server": "unsupported"}, "downloads": [f["url"]], "fileSize": f["size"]})
    ngoai = {}
    for loai, slug, f in goi_lock:
        p = pathlib.Path(goi_dir) / f["filename"]
        data = p.read_bytes()
        if sha(data, "sha512") != f["hashes"]["sha512"] or sha(data, "sha1") != f["hashes"]["sha1"]:
            raise SystemExit(f"sai ma bam: {p.name}")
        ngoai[f"{loai}/{p.name}"] = p
        index_files.append({"path": f"{loai}/{p.name}", "hashes": {"sha1": f["hashes"]["sha1"], "sha512": f["hashes"]["sha512"]},
                            "env": {"client": "required", "server": "unsupported"}, "downloads": [f["url"]], "fileSize": f["size"]})
    them, packs, text = phan_kem(client_lock, goi_lock, mod_dir, them_client)
    so_mod = len(jars) + sum(k.startswith("mods/") for k in them)

    index = {"formatVersion": 1, "game": "minecraft", "versionId": PACK_VERSION, "name": TEN_SERVER,
             "summary": f"Mod cho server {DIA_CHI} (Minecraft {MC}, Fabric {LOADER}, Java 25)",
             "files": index_files, "dependencies": {"minecraft": MC, "fabric-loader": LOADER}}
    mr_path = ROOT / "mods-cho-ban-be.mrpack"
    with zipfile.ZipFile(mr_path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, ensure_ascii=False, indent=1))
        for path, p in them.items():
            z.write(p, "overrides/" + path)
        z.writestr("overrides/servers.dat", servers_dat())
        opt = options_mrpack(packs, [p for p in packs if goi_lech((ngoai | them)[f"resourcepacks/{p}"])])
        if opt:
            z.writestr("overrides/options.txt", opt)

    zip_path = ROOT / "mods-cho-ban-be.zip"
    with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_STORED) as z:
        for name, p in jars.items():
            z.write(p, "mods/" + name)
        for path, p in (ngoai | them).items():
            z.write(p, path)
        z.writestr("HUONG_DAN.txt", text, compress_type=zipfile.ZIP_DEFLATED)
        z.write(mr_path, mr_path.name)
        for ten, data in bo_cai().items():
            z.writestr(ten, data, compress_type=zipfile.ZIP_DEFLATED)
    print(f"zip {zip_path.stat().st_size/1e6:.1f} MB, mrpack {mr_path.stat().st_size/1e6:.1f} MB, {so_mod} mod, goi hinh: {packs}")


def goi_lech(p):
    """Gói hình không khai hỗ trợ đúng số phiên bản của game: Minecraft tự tắt nếu không ghi vào incompatibleResourcePacks."""
    def so(x):
        return (x, 0) if isinstance(x, int) else (x[0], x[1] if len(x) > 1 else 0)
    with zipfile.ZipFile(p) as z:
        pack = json.loads(z.read("pack.mcmeta").decode("utf-8-sig"), strict=False)["pack"]
    if "min_format" in pack:
        return not so(pack["min_format"]) <= RP_FORMAT <= (so(pack["max_format"])[0], so(pack["max_format"])[1] if not isinstance(pack["max_format"], int) else 10**9)
    sp = pack.get("supported_formats", pack.get("pack_format"))
    lo, hi = (sp, sp) if isinstance(sp, int) else (sp[0], sp[1]) if isinstance(sp, list) else (sp["min_inclusive"], sp["max_inclusive"])
    return not lo <= RP_FORMAT[0] <= hi


def options_mrpack(packs, lech):
    """options.txt cho instance MỚI của Prism (không có trong zip: không đè cài đặt của người ta): bật sẵn gói hình, bỏ màn hình trợ năng lần đầu."""
    ds = ",".join(json.dumps(f"file/{p}") for p in packs)
    dong = [TUY_CHON_MOI[0], f'resourcePacks:["vanilla","fabric",{ds}]', f'incompatibleResourcePacks:[{",".join(json.dumps(f"file/{p}") for p in lech)}]', *TUY_CHON_MOI[1:]]
    return "\n".join(dong) + "\n"


def kiem(mr_path, mau=6):
    """Kiểm .mrpack: cấu trúc, hash sha1+sha512 của vài file tải lại từ CDN, và nội dung overrides."""
    z = zipfile.ZipFile(mr_path)
    idx = json.loads(z.read("modrinth.index.json"))
    assert idx["formatVersion"] == 1 and idx["game"] == "minecraft", "index sai"
    assert idx["dependencies"] == {"minecraft": MC, "fabric-loader": LOADER}, idx["dependencies"]
    paths = [f["path"] for f in idx["files"]]
    assert len(paths) == len(set(paths)), "path trung"
    over = [n for n in z.namelist() if n.startswith("overrides/") and not n.endswith("/")]
    assert not set(paths) & {n[len("overrides/"):] for n in over}, "file vua co url vua o overrides"
    for f in idx["files"]:
        assert set(f["hashes"]) >= {"sha1", "sha512"} and f["fileSize"] > 0 and f["env"]["client"] == "required"
        assert f["path"].split("/")[0] in ("mods", "resourcepacks", "shaderpacks") and ".." not in f["path"] and "\\" not in f["path"], f["path"]
        for u in f["downloads"]:
            assert u.startswith("https://cdn.modrinth.com/"), u
    chon = random.Random(1).sample(idx["files"], min(mau, len(idx["files"])))
    for f in chon:
        data = urllib.request.urlopen(urllib.request.Request(f["downloads"][0], headers={"User-Agent": "your-game-worker-setup/0.12"}), timeout=120).read()
        assert len(data) == f["fileSize"], f"{f['path']}: kich thuoc {len(data)} != {f['fileSize']}"
        assert sha(data, "sha1") == f["hashes"]["sha1"] and sha(data, "sha512") == f["hashes"]["sha512"], f"{f['path']}: sai hash"
        print("tai lai + hash khop:", f["path"], len(data))
    print(f"OK: {len(paths)} file co url, {len(over)} file overrides:", [n[len('overrides/'):] for n in over])


def so_sanh(mr_path, zip_path):
    """Giải nén mô phỏng .mrpack (file có url lấy theo mã băm đã khai, overrides giải nén) rồi so với thư mục mods/resourcepacks/shaderpacks của .zip."""
    z, mr = zipfile.ZipFile(zip_path), zipfile.ZipFile(mr_path)
    ben_zip = {i.filename: sha(z.read(i), "sha512") for i in z.infolist() if i.filename.split("/")[0] in ("mods", "resourcepacks", "shaderpacks", "config", "schematics") and not i.is_dir()}
    ben_mr = {f["path"]: f["hashes"]["sha512"] for f in json.loads(mr.read("modrinth.index.json"))["files"]}
    for i in mr.infolist():
        if i.filename.startswith("overrides/") and not i.is_dir() and i.filename.split("/")[1] in ("mods", "resourcepacks", "shaderpacks", "config", "schematics"):
            ben_mr[i.filename[len("overrides/"):]] = sha(mr.read(i), "sha512")
    khac = {k for k in ben_zip.keys() | ben_mr.keys() if ben_zip.get(k) != ben_mr.get(k)}
    assert not khac, f"khac nhau: {sorted(khac)[:5]}"
    print(f"OK: zip va mrpack cho cung {len(ben_zip)} tep (mods/resourcepacks/shaderpacks), ma bam sha512 trung khop")


if __name__ == "__main__":
    if sys.argv[1:2] == ["so-sanh"]:
        so_sanh(ROOT / "mods-cho-ban-be.mrpack", ROOT / "mods-cho-ban-be.zip")
    elif sys.argv[1:2] == ["kiem"]:
        kiem(sys.argv[2] if len(sys.argv) > 2 else ROOT / "mods-cho-ban-be.mrpack")
    else:
        raise SystemExit(__doc__)
