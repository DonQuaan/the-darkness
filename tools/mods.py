"""Tải mod (server + người chơi) từ Modrinth, kèm phụ thuộc, kiểm sha512; đóng gói zip + mrpack cho bạn bè (tools/goi_client.py).
  python tools/mods.py [--moi] [--chi-client] [--thu]
  Mod mới thêm vào danh sách được giải và ghi thêm vào mods.lock.json; mod cũ giữ nguyên phiên bản. --moi: lấy lại bản mới nhất của tất cả.
  --chi-client: không đụng server-mods/.   --thu: làm trên mods.lock.moi.json, server-mods-moi/ (không ảnh hưởng bộ đang chạy), không đóng gói.
"""
import hashlib, json, pathlib, shutil, sys, urllib.parse, urllib.request, zipfile

from goi_client import dong_goi, goi_hinh

VERSION = "26.4.1"
ROOT = pathlib.Path(__file__).resolve().parent.parent
# Nhóm mod: cả hai phía (nội dung), chỉ server, chỉ máy người chơi.
BOTH = """fabric-api appleskin clumps trade-cycling farmers-delight-refabricated travelersbackpack waystones
true-ending trims-overhaul daily-quests useless-reptile lost-relics ecologics rechiseled shippy-ships little-joys
farming-for-blockheads weaponsexpanded runeforged shields xercas-tools four-elemental-swords fighting-styles enchantable-staffs
magical-scepter nycto ender-zoology relics-artifacts mcendgame friends-and-foes variants-and-ventures the-ice-warrior
redstone-golem pumpkillagers-quest biomes-o-plenty deadly-deadly-dungeon illager-arena lootr easy-anvils
enchantments-plus jei jade enchantment-descriptions
enhancedvisuals mutant-monsters ruins-and-towers neworesandarmors server-side-blood-moon zombified-player advanced-netherite bow-infinity-fix
balkons-weaponmod-legacy knight-armor-and-weapons viking-armor-and-weapons sharpenedswords nether-chested easy-shulker-boxes toms-storage carry-on
hang-glider elytra-contrails-mod ping-wheel visible-traders respawnable-pets armor-statues medieval-glass music-maker-mod toil-and-trouble
patpat emotecraft inventory-essentials
building-wands vehicle-upgrade elevatormod joy-of-painting netherite-compass blockus ketkets-furnicraft extended-drawers superb-steeds mob-lassos untitled-duck-mod trading-post
companion
seamless-sleep clutterbestiary bl4cks-sit shutter-up blaha-replushed
hardcore-revival exposure-new-port bigger-boats useful-lanterns straw-statues beautify-refabricated enchanted-vertical-slabs
cooking-for-blockheads more-delight dark-paintings dyed-flames celestia-sky""".split()
SERVER = BOTH + """collective tree-harvester quickleafdecay lithium ferrite-core chunky infinite-trading
repurposed-structures-fabric structory structory-towers nullscape formations-nether mes-moogs-end-structures moogs-voyager-structures
dungeons-and-taverns roguelikedungeons mns-moogs-nether-structures mos-moogs-ocean-structures arcana-novum
spark skinrestorer netherportalfix double-doors rightclickharvest followers-teleport-too catenary easy-elytra-takeoff
c2me-fabric structure-layout-optimizer
veinminer stack-refill wits mmv-moogs-missing-villages mtr-moogs-temples-reimagined mss-moogs-soaring-structures hopo-better-mineshaft hopo-better-underwater-ruins
simple-fast-happy-ghasts forgiving-void healing-campfire""".split()
# companion: Modrinth ghi "client unsupported" nhưng đăng ký 3 game rule đồng bộ; thiếu ở client là bị đá ("companion:immortal_pets ... unknown", thử 23/12)
# v1.0.0 (23/12/2026): gỡ bingo (ít dùng, in hàng nghìn WARN thiếu hình) và blossomtpa kèm thư viện blossomlib (đã có lệnh dịch chuyển riêng).
# perception (kèm shatterbyte-lib): vệt sáng sau mũi tên đẹp, chạy tốt, nhưng giữ mọi quyền và không nói gì về modpack (25/12/2026).
# fancy-door-animations: fwa làm cả cửa lẫn hơn 20 khối khác (v1.2.0).
# punchy-fpa: với heap 4 GB thì client hết bộ nhớ (đo 23/12: có mod 3/3 lần, không có 0/2). rrls: client cảnh báo xung đột với dark-loading-screen.
DA_BO = {"from-the-fog", "yet-another-minecraft-bingo", "blossomtpa", "blossomlib", "punchy-fpa", "rrls", "fancy-door-animations", "perception", "shatterbyte-lib", "shut-up-dead-entities"}  # gỡ khỏi file khoá đang có
# shut-up-dead-entities: máy người chơi văng (ConcurrentModificationException, phân tích log 27/12/2026, chưa có stacktrace gốc); lợi ích chỉ là tắt tiếng quái chết nên gỡ phòng ngừa.
# roguelikedungeons: dù là mod "chỉ server", nó đăng ký mục registry đồng bộ; thiếu nó client bị đá ("unknown registry entry: roguelike", thử 22/12)
CLIENT = BOTH + """sodium iris mouse-tweaks buildprint journeymap ferrite-core roguelikedungeons
new-health-bars particular-reforged visuality continuity entitytexturefeatures entity-model-features lambdynamiclights fallingleaves
particle-rain wavify explosive-enhancement euphoria-patches elytra-physics better-biome-blend
ambientsounds sound-physics-remastered presence-footsteps sound coolrain
entityculling immediatelyfast dynamic-fps badoptimizations obe sodium-extra reeses-sodium-options particle-core modernfix-mvus modmenu
advancements-fullscreen advancements-search
not-enough-animations 3dskinlayers itemphysic-lite particle-interactions fwa chat-heads locator-heads immersive-overlays
status-effect-bars armor-hud pick-up-notifier effect-insights horsestatsvanilla immersive-hotbar smooth-gui fancy-toasts ok-zoomer renice-shot
particle-effects make_bubbles_pop dripsounds sound-controller music-notification controlling debugify moreculling crash-assistant dark-loading-screen
chatanimation smooth-scroll chunks-fade-in better-end-sky lambdabettergrass wavey-capes drop-confirm
imprint sb-enchantment-effects chest-tracker-port leave-my-bars-alone
entity-pin-cushions natural-waters cut-through clickthrough-plus adaptive-tooltips stonecutting-upgrade areas
overflowing-bars sodium-shadowy-path-blocks better-snow-coverage foodeffecttooltips rsls real-arrow-tip minecraft-cursor""".split()
# Có trong danh sách phụ thuộc nhưng người chơi không cần (lọc sau khi giải phụ thuộc, nên --moi cũng không kéo lại):
SERVER_BO = {"modmenu", "placeholder-api", "lambdynamiclights"}  # useful-lanterns: ánh sáng chỉ vẽ ở client (jar chỉ "suggests"). seamless-sleep khai cần modmenu (kéo theo placeholder-api), nhưng đó là màn hình cấu hình của client
CLIENT_BO = {
    "launch-command": "chỉ chạy ở server (Modrinth: client unsupported)",
    "lithium": "tối ưu máy chủ; client ở server nhiều người chơi không dùng",
    "clumps": "gộp XP ở server",
}
# Mod datapack: client chỉ cần hình (assets/), không cần data/ nặng. Gom thành gói hình trong them-client/resourcepacks (bộ cài tai/ cũng lấy ở đó).
# Slug đứng sau thắng khi trùng (riêng định nghĩa vật phẩm được ghép lại, xem goi_client.gop).
GOI_HINH = {"dq-hinh-datapack": ["dungeons-and-taverns", "deadly-deadly-dungeon", "the-ice-warrior"]}
TAI_NGUYEN = {slug for slugs in GOI_HINH.values() for slug in slugs}
# Gói hình Polymer của Arcana Novum do server dựng (server để Polymer không tự phát): chép vào them-client nếu có bản mới.
GOI_POLYMER = (ROOT / ".ai-tmp" / "cauhinh" / "polymer-pack.zip", "dq-hinh-arcana-polymer.zip")
# Gói hình và shader lấy thẳng từ Modrinth (không đóng lại): người chơi tải từ CDN của Modrinth. Thứ tự gói hình: sau đè trước.
# faithful-64x tải kèm nhưng để tắt (goi_client.GOI_TUY_CHON). wrf đã bỏ: khai sai metadata, 26.4.1 tự gỡ khỏi danh sách (log client 23/12).
GOI_NGOAI = {"resourcepacks": ["faithful-32x", "faithful-64x", "fresh-animations", "fresh-animations-extensions", "low-on-fire", "3d-ladders", "better-lanterns",
    "enchanted-books-re-covered", "gentler-weather-sounds", "dungeons-crit-sound", "vvi", "no-cave-ambience", "fresh-moon", "fresh-sun",
    "flower-clusters", "better-flame-particles", "fa-player-extension"], "shaderpacks": ["complementary-unbound", "solas-shader", "reverie_shader", "light-shaders"]}
# Datapack lấy từ Modrinth cho server (file chính), bọc thành mod dq-<slug>.jar để datapack của mình (thế giới) luôn đè được; gói hình kèm theo, nếu có, là file thứ hai của cùng phiên bản và đi vào gói người chơi.
DATAPACK = ["elkonia-frosts-curse", "elkonia-pillagers-conclave", "banner-flags"]
LOCK = ROOT / ("mods.lock.moi.json" if "--thu" in sys.argv else "mods.lock.json")  # bản đã thử; chạy với --moi để lấy bản mới nhất

def get(url):
    req = urllib.request.Request(url, headers={"User-Agent": "your-game-worker-setup/0.6"})
    with urllib.request.urlopen(req, timeout=120) as r:
        return r.read()


def api(path, **query):
    url = "https://api.modrinth.com/v2/" + path
    if query:
        url += "?" + urllib.parse.urlencode({k: json.dumps(v) for k, v in query.items()})
    return json.loads(get(url))


def resolve(slugs, co=()):
    """Giải phụ thuộc. co: slug đã khoá, giữ nguyên bản cũ."""
    todo, out = list(slugs), {}
    while todo:
        project = api(f"project/{todo.pop(0)}")
        if project["id"] in out or project["slug"] in co:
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


def giai_goi(nhom):
    """[[thư mục, slug, file]] cho gói hình/shader; bản đánh dấu 26.4.1 trước, rồi 26.4."""
    ra = []
    for thu_muc, slugs in nhom.items():
        for slug in slugs:
            for v in (VERSION, "26.4", "26.4-rc-1"):  # Faithful 32x đánh dấu bản 26.4 là 26.4-rc-1
                ds = api(f"project/{slug}/version", game_versions=[v])
                if ds:
                    break
            else:
                raise SystemExit(f"khong co ban {VERSION}: {slug}")
            ver = next((x for x in ds if x["version_type"] == "release"), ds[0])
            f = next((f for f in ver["files"] if f["primary"]), ver["files"][0])
            ra.append([thu_muc, slug, rut(f)])
    return ra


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


# Bản không đánh dấu dòng 26.4 mà vẫn dùng: ghi lý do. Còn lại là lỗi: immersive-overlays +26.3 vào thế giới một mình thì chạy, có người thứ hai là client văng (24/12).
KHAC_BAN = {"player-animation-library": "bản +mc.26.x dùng chung cho cả dòng 26, là bản mới nhất, client và server thử đều chạy"}


def soat_ban(lock):
    """Mọi mod đang khoá phải là bản dành cho dòng 26.4."""
    h = {f["hashes"]["sha512"]: slug for side in ("server", "client") for slug, f in lock[side]}
    req = urllib.request.Request("https://api.modrinth.com/v2/version_files", json.dumps({"hashes": list(h), "algorithm": "sha512"}).encode(),
                                 {"User-Agent": "your-game-worker-setup/0.6", "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=120) as r:
        biet = json.load(r)
    sai = [f"{slug} ({biet[k]['version_number'] if k in biet else 'khong thay tren Modrinth'})" for k, slug in h.items()
           if slug not in KHAC_BAN and not any(v.startswith("26.4") for v in biet.get(k, {}).get("game_versions", []))]
    if sai:
        raise SystemExit("mod khong danh cho 26.4: " + ", ".join(sorted(sai)))


def rut(f):
    return {k: f[k] for k in ("filename", "url", "size", "hashes")}


def giai_datapack(slugs):
    """[[slug, file datapack, file gói hình hoặc null]]"""
    ra = []
    for slug in slugs:
        ds = next(filter(None, (api(f"project/{slug}/version", game_versions=[v], loaders=["datapack"]) for v in (VERSION, "26.4"))))  # cùng dự án có khi có cả bản mod
        fs = ds[0]["files"]
        chinh = next((f for f in fs if f["primary"]), fs[0])
        ra.append([slug, rut(chinh), next((rut(f) for f in fs if f is not chinh and "resource" in f["filename"].lower()), None)])
    return ra


def boc_datapack(lock, tu, den):
    """Datapack zip -> jar có fabric.mod.json: Fabric nạp như dữ liệu của mod, nằm dưới mọi datapack trong world/datapacks."""
    for slug, f, _ in lock:
        with zipfile.ZipFile(tu / f["filename"]) as vao, zipfile.ZipFile(den / f"dq-{slug}.jar", "w", zipfile.ZIP_DEFLATED) as ra:
            meta = {"schemaVersion": 1, "id": slug, "version": f["hashes"]["sha512"][:8], "name": slug, "environment": "server"}
            ra.writestr(zipfile.ZipInfo("fabric.mod.json"), json.dumps(meta))
            for n in vao.namelist():
                if n.startswith("data/") and not n.endswith("/"):
                    ra.writestr(zipfile.ZipInfo(n), vao.read(n), zipfile.ZIP_DEFLATED)


if __name__ == "__main__":
    thu = "--thu" in sys.argv
    if thu and not LOCK.exists():
        shutil.copyfile(ROOT / "mods.lock.json", LOCK)
    lock = {"server": [], "client": []} if "--moi" in sys.argv or not LOCK.exists() else json.loads(LOCK.read_text(encoding="utf-8"))
    for side in ("server", "client"):
        lock[side] = [e for e in lock[side] if e[0] not in DA_BO]
    ban = {slug: f for side in ("server", "client") for slug, f in lock[side]}  # một mod chỉ một bản cho cả hai phía
    for side, slugs in (("server", SERVER), ("client", CLIENT)):
        co = {slug for slug, _ in lock[side]}
        for slug, f in resolve([s for s in slugs if s not in co and s not in CLIENT_BO.keys() | TAI_NGUYEN or side == "server" and s not in co], co):
            lock[side].append([slug, ban.setdefault(slug, rut(f))])
            print("them", side, slug, ban[slug]["filename"])
    lock["server"] = sorted((e for e in lock["server"] if e[0] not in SERVER_BO), key=lambda e: e[0])
    lock["client"] = sorted(loc_client(lock["client"]), key=lambda e: e[0])
    if [[a, b] for a, b, _ in lock.get("goi", [])] != [[a, b] for a, ds in GOI_NGOAI.items() for b in ds]:
        cu = {(a, b): f for a, b, f in lock.get("goi", [])}  # gói đã khoá giữ nguyên bản
        lock["goi"] = [[a, b, cu[a, b]] if (a, b) in cu else giai_goi({a: [b]})[0] for a, ds in GOI_NGOAI.items() for b in ds]
    if [a for a, *_ in lock.get("datapack", [])] != DATAPACK:
        cu = {e[0]: e for e in lock.get("datapack", [])}
        lock["datapack"] = [cu[s] if s in cu else giai_datapack([s])[0] for s in DATAPACK]
    soat_ban(lock)
    LOCK.write_text(json.dumps(lock, indent=1), encoding="utf-8")
    duoi = "-moi" if thu else ""
    if "--chi-client" not in sys.argv:
        fetch(lock["server"], "server-mods" + duoi)
        boc_datapack(lock["datapack"], fetch([[s, f] for s, f, _ in lock["datapack"]], "server-datapacks" + duoi), ROOT / ("server-mods" + duoi))
    if thu:
        raise SystemExit
    client = fetch(lock["client"], "client-mods")
    goi_lock = [["resourcepacks", s, f] for s, _, f in lock["datapack"] if f] + lock["goi"]
    goi = fetch([[slug, f] for _, slug, f in goi_lock], "client-goi")
    thu_muc = ROOT / "them-client" / "resourcepacks"
    goi_hinh(thu_muc, GOI_HINH, ROOT / "server-mods", lock["server"], sorted((ROOT / "them-client").glob("lang-phuphep*")))
    nguon, ten = GOI_POLYMER
    if nguon.is_file():
        shutil.copyfile(nguon, thu_muc / ten)
    elif not (thu_muc / ten).is_file():
        raise SystemExit(f"thieu goi hinh Arcana: {nguon}")
    dong_goi(client, lock["client"], ROOT / "mod" / "dist", ROOT / "them-client", goi, goi_lock)
