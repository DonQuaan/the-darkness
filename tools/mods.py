"""Tải mod (server + người chơi) từ Modrinth, kèm phụ thuộc, kiểm sha512, đóng gói zip cho bạn bè."""
import hashlib, json, pathlib, shutil, urllib.parse, urllib.request, zipfile

VERSION = "26.4.1"
ROOT = pathlib.Path(__file__).resolve().parent.parent
SERVER = ["fabric-api", "collective", "tree-harvester", "quickleafdecay", "clumps", "appleskin", "lithium",
          "ferrite-core", "chunky", "trade-cycling", "infinite-trading", "blossomtpa", "farmers-delight-refabricated",
          "travelersbackpack", "waystones", "repurposed-structures-fabric", "structory", "structory-towers", "nullscape",
          "formations-nether", "mes-moogs-end-structures", "moogs-voyager-structures", "true-ending"]
CLIENT = ["fabric-api", "sodium", "iris", "mouse-tweaks", "appleskin", "clumps", "buildprint", "trade-cycling",
          "journeymap", "farmers-delight-refabricated", "travelersbackpack", "waystones"]
GUIDE = """CACH VAO SERVER (lam 1 lan)
1. Cai Fabric Loader cho Minecraft 26.4.1: https://fabricmc.net/use/installer/
2. Mo thu muc .minecraft (Win+R, go %appdata%\\.minecraft). Xoa/doi ten thu muc "mods" cu neu co.
3. Giai nen file zip nay vao do (se co thu muc "mods").
4. Mo game bang profile Fabric 26.4.1, Multiplayer, them dia chi: example.com
   (File duongham-1.1.0.jar la duong vao server, thieu no se khong ket noi duoc.)
Shader: tai Complementary Reimagined tai https://modrinth.com/shader/complementary-reimagined
roi bo vao thu muc "shaderpacks", bat trong Options > Video Settings > Shader Packs.
Lenh: /tpa <ten ban> de xin dich chuyen.
"""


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


def fetch(slugs, folder):
    out = ROOT / folder
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir()
    for slug, f in resolve(slugs):
        name = f["filename"]
        if "/" in name or "\\" in name or not f["url"].startswith("https://cdn.modrinth.com/"):
            raise SystemExit(f"file khong an toan: {slug}")
        data = get(f["url"])
        if hashlib.sha512(data).hexdigest() != f["hashes"]["sha512"]:
            raise SystemExit(f"sai ma bam: {slug}")
        (out / name).write_bytes(data)
        print(folder, slug, name)
    return out


if __name__ == "__main__":
    fetch(SERVER, "server-mods")
    client = fetch(CLIENT, "client-mods")
    with zipfile.ZipFile(ROOT / "mods-cho-ban-be.zip", "w") as z:
        for jar in sorted(client.glob("*.jar")):
            z.write(jar, "mods/" + jar.name)
        for jar in (ROOT / "tunnel" / "dist").glob("*.jar"):  # đường hầm vào example.com, bắt buộc phải có
            z.write(jar, "mods/" + jar.name)
        z.writestr("HUONG_DAN.txt", GUIDE)
