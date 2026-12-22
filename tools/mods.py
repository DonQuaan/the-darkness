"""Tải mod (server + người chơi) từ Modrinth, kèm phụ thuộc, kiểm sha512; đóng gói zip + mrpack cho bạn bè (tools/goi_client.py).
  python tools/mods.py [--moi] [--chi-client]   --chi-client: không đụng server-mods/ (chỉ tải lại phần người chơi rồi đóng gói)
"""
import hashlib, json, pathlib, shutil, sys, urllib.parse, urllib.request

from goi_client import dong_goi, goi_hinh

VERSION = "26.4.1"
ROOT = pathlib.Path(__file__).resolve().parent.parent
# Nhóm mod: cả hai phía (nội dung), chỉ server, chỉ máy người chơi.
BOTH = """fabric-api appleskin clumps trade-cycling farmers-delight-refabricated travelersbackpack waystones
true-ending trims-overhaul daily-quests useless-reptile lost-relics ecologics rechiseled shippy-ships yet-another-minecraft-bingo little-joys
farming-for-blockheads weaponsexpanded runeforged shields xercas-tools four-elemental-swords fighting-styles enchantable-staffs
magical-scepter nycto ender-zoology from-the-fog relics-artifacts mcendgame friends-and-foes variants-and-ventures the-ice-warrior
redstone-golem pumpkillagers-quest biomes-o-plenty deadly-deadly-dungeon illager-arena lootr easy-anvils
enchantments-plus jei jade enchantment-descriptions""".split()
SERVER = BOTH + """collective tree-harvester quickleafdecay lithium ferrite-core chunky infinite-trading blossomtpa
repurposed-structures-fabric structory structory-towers nullscape formations-nether mes-moogs-end-structures moogs-voyager-structures
dungeons-and-taverns roguelikedungeons mns-moogs-nether-structures mos-moogs-ocean-structures arcana-novum""".split()
# roguelikedungeons: dù là mod "chỉ server", nó đăng ký mục registry đồng bộ; thiếu nó client bị đá ("unknown registry entry: roguelike", thử 22/12)
CLIENT = BOTH + "sodium iris mouse-tweaks buildprint journeymap ferrite-core roguelikedungeons".split()
# Có trong danh sách phụ thuộc nhưng người chơi không cần (lọc sau khi giải phụ thuộc, nên --moi cũng không kéo lại):
CLIENT_BO = {
    "launch-command": "chỉ chạy ở server (Modrinth: client unsupported)",
    "lithium": "tối ưu máy chủ; client ở server nhiều người chơi không dùng",
    "clumps": "gộp XP ở server",
    "yet-another-minecraft-bingo": "Modrinth: cài ở server thì người chơi không cần mod; bản client 33 MB (kèm kotlin+sqlite) chỉ thêm tính năng ván chơi riêng",
}
# Mod datapack: client chỉ cần hình (assets/), không cần data/ nặng. Gom thành gói hình trong them-client/resourcepacks (bộ cài tai/ cũng lấy ở đó).
# Slug đứng sau thắng khi trùng (riêng định nghĩa vật phẩm được ghép lại, xem goi_client.gop).
GOI_HINH = {"dq-hinh-datapack": ["dungeons-and-taverns", "deadly-deadly-dungeon", "the-ice-warrior"]}
TAI_NGUYEN = {slug for slugs in GOI_HINH.values() for slug in slugs}
# Gói hình Polymer của Arcana Novum do server dựng (server để Polymer không tự phát): chép vào them-client nếu có bản mới.
GOI_POLYMER = (ROOT / ".ai-tmp" / "cauhinh" / "polymer-pack.zip", "dq-hinh-arcana-polymer.zip")
LOCK = ROOT / "mods.lock.json"  # bản đã thử; chạy với --moi để lấy bản mới nhất

def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "your-game-worker-setup/0.6"})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()


def api(path, **query):
    url = "https://api.modrinth.com/v2/" + path
    if query:
        url += "?" + urllib.parse.urlencode({k: json.dumps(v) for k, v in query.items()})
    return json.loads(get(url))


def resolve(slugs):
    todo, out = list(slugs), {}
    while todo:
        project = api(f"project/{todo.pop(0)}")
        if project["id"] in out:
            continue
        versions = api(f"project/{project['id']}/version", game_versions=[VERSION], loaders=["fabric"])
        if not versions:  # thư viện chưa đánh dấu bản vá: dùng bản của dòng 26.4 (server test sẽ kiểm)
            versions = api(f"project/{project['id']}/version", game_versions=["26.4"], loaders=["fabric"])
        if not versions:
            raise SystemExit(f"khong co ban {VERSION}: {project['slug']}")
        ver = next((v for v in versions if v["version_type"] == "release"), versions[0])
        out[project["id"]] = (project["slug"], next((f for f in ver["files"] if f["primary"]), ver["files"][0]))
        todo += [d["project_id"] for d in ver["dependencies"] if d["dependency_type"] == "required" and d["project_id"]]
    return out.values()


def fetch(files, folder):
    """Tải về thư mục; file đã có và đúng sha512 thì giữ nguyên, file thừa thì xoá."""
    out = ROOT / folder
    out.mkdir(exist_ok=True)
    giu = {f["filename"] for _, f in files}
    for old in out.iterdir():
        if old.name not in giu:
            old.unlink()
    for slug, f in files:
        name = f["filename"]
        if "/" in name or "\\" in name or not f["url"].startswith("https://cdn.modrinth.com/"):
            raise SystemExit(f"file khong an toan: {slug}")
        if (out / name).is_file() and hashlib.sha512((out / name).read_bytes()).hexdigest() == f["hashes"]["sha512"]:
            continue
        data = get(f["url"])
        if hashlib.sha512(data).hexdigest() != f["hashes"]["sha512"]:
            raise SystemExit(f"sai ma bam: {slug}")
        (out / name).write_bytes(data)
        print(folder, slug, name)
    return out


def loc_client(entries):
    """Danh sách client chốt: bỏ mod chỉ-server và mod đã thay bằng gói hình."""
    return [[slug, f] for slug, f in entries if slug not in CLIENT_BO and slug not in TAI_NGUYEN]


if __name__ == "__main__":
    if "--moi" in sys.argv or not LOCK.exists():
        lock = {side: [[slug, {k: f[k] for k in ("filename", "url", "size", "hashes")}] for slug, f in sorted(resolve(slugs), key=lambda x: x[0])]
                for side, slugs in (("server", SERVER), ("client", CLIENT))}
    else:
        lock = json.loads(LOCK.read_text(encoding="utf-8"))
    # lock["client"] là danh sách chốt cho người chơi (bộ cài tools/goi_cai.py cũng đọc đúng danh sách này); phiên bản giữ nguyên
    da_co = {slug for slug, _ in lock["client"]}
    lock["client"] += [e for e in lock["server"] if e[0] in CLIENT and e[0] not in da_co]  # cùng bản đã khoá của server
    lock["client"] = sorted(loc_client(lock["client"]), key=lambda e: e[0])
    LOCK.write_text(json.dumps(lock, indent=1), encoding="utf-8")
    if "--chi-client" not in sys.argv:
        fetch(lock["server"], "server-mods")
    client = fetch(lock["client"], "client-mods")
    thu_muc = ROOT / "them-client" / "resourcepacks"
    goi_hinh(thu_muc, GOI_HINH, ROOT / "server-mods", lock["server"])
    nguon, ten = GOI_POLYMER
    if nguon.is_file():
        shutil.copyfile(nguon, thu_muc / ten)
    elif not (thu_muc / ten).is_file():
        raise SystemExit(f"thieu goi hinh Arcana: {nguon}")
    dong_goi(client, lock["client"], ROOT / "tunnel" / "dist", ROOT / "them-client")
