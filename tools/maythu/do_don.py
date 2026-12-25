# Đo đòn đánh thật trên máy thử: dòng của đá rune (Runeforged) có tác dụng không, quái thường và quái raid đánh người chơi đau bao nhiêu.
#   CUM=3 python -I -X utf8 tools/maythu/do_don.py h5 [bài...] [jar=<đường dẫn jar mod nhà ở máy này>]     không ghi bài nào = cả bốn; máy phải đã bật và đã dong_bo.sh
#   rune       người giả mặc giáp, cầm vũ khí có dòng rune so với cùng món không dòng (MCEndgame bật damageDebug)
#   rune-goc   y như trên nhưng tạm gỡ MCEndgame (và mod nhà, vì nó bắt buộc có MCEndgame): đối chứng, để biết món đồ thử có đúng là món có dòng chạy được không
#   quai       xác sống, creeper, Warden (đấm và thét) x không giáp, kim cương, netherite Bảo Vệ IV x Normal, Hard
#   raid       y như "quai" nhưng quái do raid 6 đợt 5 của mod nhà thả ra (ghi sẵn sổ world/quantri/raid.json rồi cho game bật lại)
# Kết quả: bảng trên màn hình và .ai-tmp/do-don/<bài>.json (từng đòn một). Mỗi bài tự bật một thế giới siêu phẳng mới, chạy 3 tới 12 phút.
# Mất máu đọc từ máu của người (hoặc bia) trước và sau đòn. "goc" và "tinh" lấy từ log MCEndgame: goc = số game đưa vào, tinh = số MCEndgame tự tính lại trước giáp.
import hashlib, json, os, pathlib, re, socket, statistics, struct, subprocess, sys, time

LAP = 6 # số đòn mỗi ô
LOG = "/data/ra.log"
BO = ("rune", "rune-goc", "quai", "raid")


# ---------- Trong container ----------
class Rcon:
    def __init__(s):
        s.k = socket.create_connection(("127.0.0.1", 25575), 150)
        s.gui(3, "thu")

    def gui(s, loai, chu):
        b = struct.pack("<ii", 7, loai) + chu.encode() + b"\0\0"
        s.k.sendall(struct.pack("<i", len(b)) + b)
        n = struct.unpack("<i", s.doc(4))[0]
        return re.sub("\x1b\\[[0-9;]*m|§.", "", s.doc(n)[8:-2].decode("utf8", "replace"))

    def doc(s, n):
        b = b""
        while len(b) < n:
            x = s.k.recv(n - len(b))
            if not x: raise EOFError("mat RCON")
            b += x
        return b

    def __call__(s, *c):
        o = ""
        for x in c: o = s.gui(2, x)
        return o


def log_tu(vt):
    with open(LOG, encoding="utf8", errors="replace") as f:
        f.seek(vt)
        return f.read()


def bat(kieu="phang"):
    p = pathlib.Path("/cauhinh/mcendgame.json")
    p.write_text(p.read_text().replace('"damageDebug": false', '"damageDebug": true')) # chỉ bản chép trong máy thử
    o = subprocess.run(["sv.sh", "bat", kieu, "8G"], capture_output=True, text=True).stdout
    if "Done (" not in o: sys.exit("server khong len: " + o[-1500:])
    time.sleep(8)


def doi_len(vt):
    for _ in range(200):
        if "Done (" in log_tu(vt): return time.sleep(8)
        time.sleep(2)
    sys.exit("game khong bat lai: " + log_tu(vt)[-1500:])


class San:
    """Sàn đá 161 x 161 quanh 0 0 ở y = 69, một người giả tên A đứng yên giữa sân. Không đo ngay mặt đất siêu phẳng (y = -61): Runeforged cộng cấp quái theo độ sâu, tới 15 cấp."""

    def __init__(s, raid=False):
        s.r, s.raid, s.kq = Rcon(), raid, []
        s.r("difficulty hard", "gamerule spawn_mobs false", "gamerule advance_time false", "gamerule advance_weather false", "gamerule natural_health_regeneration false", "gamerule mob_griefing false", "gamerule max_entity_cramming 0",
            "time set midnight", "weather clear", "forceload add -80 -80 80 80", "fill -80 69 -80 80 69 80 minecraft:stone")
        if not raid: s.r("kill @e[type=!player]")
        # raid: hai người vào sát nhau, trước lúc quái ra sân; chỉ thấy một người là mod gỡ hết Warden khỏi hàng đợi
        nguoi = {"A": 0, "B": 30} if raid else {"A": 0}
        for _ in range(10):
            thieu = [t for t in nguoi if not re.search(rf"\b{t}\b", s.r("list").split(":")[-1])]
            if not thieu: break
            for t in thieu: s.r(f"player {t} spawn at {nguoi[t]} 70 {nguoi[t]} facing 0 0 in minecraft:overworld in survival")
            time.sleep(3)
        else: sys.exit(f"khong goi duoc nguoi gia {thieu}")
        for t in nguoi: s.r(f"clear {t}")
        if raid: s.r("gamemode creative B") # quái raid không nhắm người ở chế độ sáng tạo, nhưng trận vẫn tính là hai người
        for a in ("knockback_resistance", "explosion_knockback_resistance"): s.r(f"attribute A minecraft:{a} base set 1")
        s.mau_toi_da("A", 1000)

    def so(s, lenh):
        m = re.findall(r"(-?\d[\d.]*(?:E-?\d+)?)[fd]?\s*$", s.r(lenh).strip())
        return float(m[0]) if m else None

    def mau(s, ai): return s.so(f"data get entity {ai} Health")

    def mau_toi_da(s, ai, n):
        s.r(f"attribute {ai} minecraft:max_health base set {n}")
        s.n_mau = n
        s.hoi(ai)

    def hoi(s, ai):
        """Máu về đầy; trả số máu đầy. Người chơi không sửa được dữ liệu trực tiếp nên dùng hiệu ứng Hồi Máu.
        Xoá hiệu ứng trước: Warden nào cũng là "tinh anh" của Runeforged, đánh trúng có thể gây runeforged:healing_denial (cấm hồi máu)."""
        day = s.so(f"attribute {ai} minecraft:max_health get")
        for _ in range(40):
            if ai == "A": s.r("effect clear A", "effect give A minecraft:instant_health 1 8 true")
            else: s.r(f"data modify entity {ai} Health set value {day}f")
            time.sleep(0.1)
            if abs(s.mau(ai) - day) < 0.01: return day
        raise RuntimeError(f"khong hoi day mau cho {ai}")

    def giu_quai(s):
        """Quái raid vừa ra sân thì đứng im ở góc chờ tới lượt."""
        if s.raid:
            s.r("execute as @e[tag=dqraid,tag=!giu,type=!player] run data merge entity @s {NoAI:1b}", "tp @e[tag=dqraid,tag=!giu,type=!player] 14 70 -8", "tag @e[tag=dqraid,tag=!giu,type=!player] add giu")

    def don(s, ai, ra_don=None, cho=8.0, nguon=None):
        """Đợi (hoặc gây ra) một đòn vào ai. mat = máu mất thật; có nguon (tên nguồn trong log) thì mat là đòn của nguồn đó, còn máu mất thật (kể cả lửa, đòn phụ) nằm ở mau."""
        day = s.hoi(ai)
        vt = os.path.getsize(LOG)
        if ra_don: ra_don()
        t = time.time()
        while time.time() - t < cho:
            m = s.mau(ai)
            if m is not None and day - m > 0.001:
                time.sleep(0.12) # dòng nguyên tố là đòn riêng ngay sau đòn chính
                x = log_tu(vt)
                truoc = re.findall(r"DAMAGE-DEBUG\] \w+: \w+ raw=([\d.E-]+) calculated=([\d.E-]+) .*?type=([\w.]+)", x)
                sau = re.findall(r"DAMAGE-DEBUG\] \w+ took ([\d.E-]+) damage \(total=([\d.E-]+) .*?source=([\w.]+)", x)
                mat = round(day - s.mau(ai), 4)
                x = {"mat": mat, "truoc": [(float(a), float(b), c) for a, b, c in truoc], "sau": [(float(a), float(b), c) for a, b, c in sau]}
                if not nguon: return x
                chinh = [b for a, b, c in x["sau"] if c == nguon]
                if chinh: return x | {"mat": round(chinh[0], 4), "mau": mat, "truoc": sorted(x["truoc"], key=lambda k: k[2] != nguon)}
                s.hoi(ai) # chỉ là lửa hay đòn phụ: đợi tiếp đòn chính
                vt = os.path.getsize(LOG)
            s.giu_quai()
            time.sleep(0.03)
        return None

    def ghi(s, ten, ds, **them):
        ds = [d for d in ds if d]
        x = {"ten": ten, "n": len(ds), "don": ds, **them}
        if ds:
            m = [d["mat"] for d in ds]
            x |= {"tb": round(statistics.mean(m), 3), "min": min(m), "max": max(m)}
            # chỉ đòn đầu của mỗi lượt: đòn nguyên tố theo sau có dòng riêng
            for i, k in ((0, "goc"), (1, "tinh")):
                v = [d["truoc"][0][i] for d in ds if d["truoc"]]
                if v: x[k] = [min(v), max(v)]
            x["nguon"] = sorted({c for d in ds for *_, c in d["truoc"]})
        s.kq.append(x)
        print(" | ".join(str(v) for v in (ten, x["n"], x.get("tb"), f"{x.get('min')}..{x.get('max')}", "goc", x.get("goc"), "tinh", x.get("tinh"), x.get("nguon"), them)), flush=True)


def dong(*ds):
    """Component dữ liệu của Runeforged cho các dòng này, bậc T1 ở mức cao nhất. Trị thật = min + (max - min) x roll của bậc trong runeforged-affixes.json.
    Kèm số bản cân bằng để mod khỏi coi là đồ bản cũ mà chuyển đổi."""
    a = ",".join(f'{{affix_id:"{i}",tier:"t1",roll:1f}}' for i in ds)
    return f'runeforged:weapon_data={{quality:"rare",affixes:[{a}]}},runeforged:weapon_balance_version="0.1.1"' if ds else ""


O_GIAP = (("head", "helmet"), ("chest", "chestplate"), ("legs", "leggings"), ("feet", "boots"))


O_RIENG = {"chest_physical_damage_reduction_percent": "chest", "dodge_chance": "legs"} # dòng chỉ một món được mang


def mac(s, ai, chat, phep="", them=()):
    for o, mon in O_GIAP:
        if not chat: s.r(f"item replace entity {ai} armor.{o} with air")
        else: s.r(f"item replace entity {ai} armor.{o} with {chat}_{mon}[" + ",".join(x for x in ("unbreakable={}", phep, dong(*(d for d in them if O_RIENG.get(d, o) == o))) if x) + "]")
    time.sleep(1.2)
    return {"giap": s.so(f"attribute {ai} minecraft:armor get"), "do_cung": s.so(f"attribute {ai} minecraft:armor_toughness get")}


def bai_rune():
    bat()
    s = San()
    print("== Nguoi mac giap co dong, xac song danh (Hard)", flush=True)
    s.r('summon zombie 0.5 70 1.7 {Tags:["ke"],PersistenceRequired:1b,NoAI:1b,CanPickUpLoot:0b,Silent:1b}', "item replace entity @n[tag=ke] weapon.mainhand with air")
    sm = s.so("attribute @n[tag=ke] minecraft:attack_damage get")
    s.r("data merge entity @n[tag=ke] {NoAI:0b}") # cùng MỘT con cho mọi bộ giáp
    bo = (("khong dong", ()), ("can chien -16 % moi mon", ("melee_damage_reduction_percent",)), ("can chien -16 % + ao vat ly -15 %", ("melee_damage_reduction_percent", "chest_physical_damage_reduction_percent")),
          ("doi chung: +3 giap moi mon", ("armor",)), ("doi chung: +4 mau moi mon", ("max_health",)), ("khong dong, do lai", ()))
    for ten, them in bo:
        x = mac(s, "A", "iron", them=them)
        x["mau_toi_da"] = s.so("attribute A minecraft:max_health get")
        if them: x["luu"] = s.r("data get entity A equipment.chest.components").split("data: ")[-1][:400]
        s.ghi(f"giap sat, {ten}", [s.don("A") for _ in range(LAP)], suc_danh=sm, **x)
    s.r("data merge entity @n[tag=ke] {NoAI:1b}", "tp @n[tag=ke] 14 70 -8")
    for ten, them in (("khong dong", ()), ("quan ne don 12 %", ("dodge_chance",))):
        mac(s, "A", "iron", them=them)
        s.hoi("A")
        ne = 0
        for _ in range(80):
            time.sleep(0.55) # hết khoảng bất tử sau đòn trước
            ne += "Applied" not in s.r("damage A 1 minecraft:mob_attack by @n[tag=ke]")
        s.kq.append({"ten": f"ne don, {ten}", "n": 80, "ne": ne})
        print(f"giap sat, {ten}: 80 don, ne {ne}", flush=True)
    s.r("kill @e[type=!player]")
    print("== Cac loai don khac (lenh damage, 20 suc)", flush=True)

    def don_lenh(loai):
        time.sleep(0.7)
        s.r(f"damage A 20 minecraft:{loai}")
    for loai, id_dong in (("explosion", "explosion"), ("arrow", "projectile"), ("in_fire", "fire")):
        for ten, them in (("khong dong", ()), (f"{id_dong} -32 % moi mon", (f"{id_dong}_damage_reduction_percent",))):
            mac(s, "A", "iron", them=them)
            s.ghi(f"giap sat, {loai}, {ten}", [s.don("A", lambda: don_lenh(loai)) for _ in range(LAP)])
    mac(s, "A", "")

    print("== Nguoi danh bia (bo 1000 mau, khong giap)", flush=True)
    s.r('summon cow 0.5 70 2.5 {Tags:["bia"],PersistenceRequired:1b,NoAI:1b,Silent:1b,attributes:[{id:"minecraft:max_health",base:1000d}]}')
    b = "@n[tag=bia]"
    s.hoi(b)
    s.r("player A look at 0.5 70.8 2.5")
    kieu = (("khong dong", ()), ("vat ly +2.4", ("physical_damage",)), ("vat ly +30 %", ("physical_damage_percent",)), ("vat ly +2.4 va +30 %", ("physical_damage", "physical_damage_percent")), ("dong kep +1.5 va +25 %", ("physical_damage_compound",)),
            ("doi chung: lua +2.4", ("fire_damage",)), ("khong dong, do lai", ()))

    def cam(mon, them, phep=""):
        s.r(f"item replace entity A weapon.mainhand with {mon}[" + ",".join(x for x in ("unbreakable={}", phep, dong(*them)) if x) + "]")
        time.sleep(1.5)
        return s.r("data get entity A SelectedItem.components").split("data: ")[-1][:330] if them else ""

    def chem():
        time.sleep(1.1) # đầy lực đánh
        s.r("player A attack once")
    for ten, them in kieu:
        luu = cam("diamond_sword", them)
        ds = [s.don(b, chem) for _ in range(LAP)]
        s.ghi(f"kiem kim cuong, {ten}", ds, suc_danh=s.so("attribute A minecraft:attack_damage get"), luu=luu)
        if ten.startswith("doi chung"): time.sleep(6) # lửa của dòng nguyên tố cháy hết đã
    s.r(f"tp {b} 0.5 70 8.5", "player A look at 0.5 70.8 8.5", "item replace entity A weapon.offhand with minecraft:arrow 64")

    def ban(sau):
        def f():
            s.r("item replace entity A weapon.offhand with minecraft:arrow 64", "player A look at 0.5 70.8 8.5", "player A use continuous")
            time.sleep(1.6)
            s.r("player A stop")
            if sau:
                time.sleep(0.15)
                s.r("player A use once")
        return f
    for mon, sau in (("bow", False), ("crossbow", True)):
        for ten, them in kieu[:5]:
            cam(mon, them)
            ds = [s.don(b, ban(sau)) for _ in range(LAP * 2)] # tên bay thẳng luôn chí mạng ngẫu nhiên nên bắn gấp đôi
            s.ghi(f"{mon}, {ten}", ds)
            s.r("kill @e[type=arrow]", "item replace entity A weapon.mainhand with air")
            time.sleep(0.5)
    return s.kq


BV4 = 'enchantments={"minecraft:protection":4}'
BO_GIAP = (("khong giap", ""), ("kim cuong BV4", "diamond"), ("netherite BV4", "netherite"))


def bai_quai(raid):
    bat("trong" if raid else "phang") # có mặt đất phẳng bên dưới thì một phần quái raid ra ở đó, thừa 15 cấp vì sâu
    if raid: dung_raid()
    s = San(raid)
    if raid:
        print(s.r("dqraid trangthai")[:400], flush=True)
        time.sleep(25)
    s.r("fill 5 70 5 9 75 9 minecraft:barrier hollow", "fill 6 70 6 8 74 8 minecraft:air") # chuồng nhốt Warden để nó chỉ thét được
    for kho in ("normal", "hard"):
        s.r(f"difficulty {kho}")
        for ten_giap, chat in BO_GIAP:
            for ai in ("A", "B") if raid else ("A",): x = mac(s, ai, chat, BV4)
            s.r("kill @e[tag=dqraid,type=!player]" if raid else "kill @e[type=!player]") # quái raid nhận hệ số theo giáp người chơi lúc ra sân, nên thả lứa mới
            if raid:
                for _ in range(40):
                    time.sleep(0.25)
                    s.giu_quai()
            for viec in ("xac song", "creeper no cach 1 khoi", "Warden dam", "Warden thet"):
                s.mau_toi_da("A", 1000)
                ds, suc = do_loai(s, raid, viec)
                s.ghi(f"{'raid 6 dot 5' if raid else 'quai thuong'}, {kho}, {ten_giap}, {viec}", ds, suc_danh=suc, mau_nguoi=s.n_mau, **x)
                if viec != "Warden dam": s.r("kill @e[tag=dung]")
    if raid: print(s.r("dqraid trangthai")[:400], flush=True)
    return s.kq


def do_loai(s, raid, viec):
    loai = "zombie" if "song" in viec else "creeper" if "creeper" in viec else "warden"
    nguon = "sonic_boom" if "thet" in viec else "explosion.player" if loai == "creeper" else "mob"
    d = "@e[tag=dung,limit=1]"
    nao = ',Brain:{memories:{"minecraft:dig_cooldown":{value:{},ttl:12000L}}}' if loai == "warden" else "" # gọi bằng lệnh thiếu dòng này thì Warden chui xuống đất ngay

    def lay():
        """Một con quái mới, đứng im, mang thẻ dung. raid: lấy từ đám raid đã thả."""
        for _ in range(160):
            if raid: s.r(f"tag @e[type={loai},tag=giu,limit=1,sort=random] add dung")
            else: s.r(f'summon {loai} 14 70 -8 {{Tags:["dung"],PersistenceRequired:1b,NoAI:1b,CanPickUpLoot:0b{nao}}}')
            if (h := s.mau(d)) is not None and h > 0: return
            s.giu_quai()
            time.sleep(0.25)
        raise RuntimeError(f"khong co {loai}: " + s.r("dqraid trangthai")[:300] + s.r("tick query") + s.r("execute as @e[tag=dqraid] run data get entity @s Tags")[:300])

    suc, net = [], []

    def nhom(n):
        ds = []
        if loai == "creeper":
            for _ in range(n):
                lay()
                suc.append(s.so(f"attribute {d} minecraft:attack_damage get"))
                s.r("tp A 0.5 70 0.5 0 0")
                ds.append(s.don("A", lambda: s.r(f"tp {d} 0.5 70 1.5", f"data merge entity {d} {{ignited:1b}}"), nguon=nguon))
                s.r("kill @e[tag=dung]")
                time.sleep(0.4)
            return ds
        for _ in range(n):
            ds.append(s.don("A", cho=14, nguon=nguon))
            if ds[-1] is None: chocu()
        return ds

    def chocu(): # Warden chỉ đánh người đang làm nó giận
        if loai == "warden": s.r(f"damage {d} 1 minecraft:player_attack by A")

    if loai != "creeper":
        if s.mau(d) is None: lay() # Warden raid mỗi lúc chỉ một con: đấm xong thì chính nó sang chuồng để thét
        s.r(f"item replace entity {d} weapon.mainhand with air", "tp A 0.5 70 0.5 0 0", f"tp {d} " + ("7.5 70 7.5" if "thet" in viec else "0.5 70 2.0"))
        time.sleep(0.3)
        suc.append(s.so(f"attribute {d} minecraft:attack_damage get"))
        if loai == "warden": # Runeforged luôn biến Warden thành tinh anh với 3 nét ngẫu nhiên (có nét cấm hồi máu, có nét thêm đòn lửa, sét): giữ một nét vô hại để mọi ô so được với nhau
            net.append(s.r(f"data get entity {d} UltimateArpgEliteAffixes").split("data: ")[-1].strip(' "\n'))
            s.r(f'data merge entity {d} {{UltimateArpgEliteAffixes:"elemental_resistance"}}')
        s.r(f"data merge entity {d} {{NoAI:0b}}")
        chocu()
    ds = nhom(1)
    # Đo nốt ở đúng 53 máu tối đa khi một đòn không giết được; nặng hơn thì giữ 1000 máu (chết trong raid là Lì Đòn làm sai số)
    if ds[0] and ds[0]["mat"] < 40: s.mau_toi_da("A", 53)
    ds += nhom(LAP - 1)
    return ds, sorted({round(x, 3) for x in suc if x is not None}) + net


def dung_raid():
    """Raid 6 đang ở đợt 5: ghi thẳng sổ raid lúc game tắt, danh sách quái còn phải thả do mình chọn. entry.sh tự bật lại game."""
    lua = ["minecraft:creeper"] * 26 + ["minecraft:zombie"] * 3 + ["minecraft:warden"]
    phien = {"gd": "DANH", "so": 6, "dot": 5, "luat": "", "tuoi": 1, "han": 400000, "oNha": False, "chieu": "minecraft:overworld", "x": 0, "y": 70, "z": 0, "tong": 5000, "daGiet": 0, "hang": lua * 14, "song": [],
             "choDot": 500, "vien": 1800, "nguoi": {}, "chuong": True}
    vt = os.path.getsize(LOG)
    subprocess.run(["pkill", "-9", "java"])
    time.sleep(1)
    f = pathlib.Path("/data/world/quantri/raid.json")
    f.parent.mkdir(parents=True, exist_ok=True)
    f.write_text(json.dumps({"kXong": 0, "soRaid": 6, "tiLe": 1.0, "no": {}, "choLuu": {}, "phien": phien, "ngayXong": 0, "sang": False, "deSau": {}}))
    subprocess.run(["chown", "-R", "minecraft:minecraft", "/data/world/quantri"])
    doi_len(vt)
    print(re.findall(r"\[Raid\] noi lai.*", log_tu(vt)), flush=True)


def trong(bai):
    jar = pathlib.Path(next(pathlib.Path("/mods").glob("the-darkness-*.jar")))
    print(f"== {bai}: {jar.name} sha1 {hashlib.sha1(jar.read_bytes()).hexdigest()}", flush=True)
    if bai == "rune-goc":
        # mod nhà khai bắt buộc có MCEndgame nên phải gỡ cùng; các mod formations sinh công trình bị lỗi khi thiếu bản vá trong mod nhà
        cat = [*pathlib.Path("/mods").glob("MCEndgame-*.jar"), jar, *pathlib.Path("/mods").glob("formations*.jar")]
        goi = pathlib.Path("/datapacks") # datapack nhà nhắc tới đồ của các mod vừa gỡ: để lại là game không lên
        subprocess.run(["mv", *cat, "/tmp/"], check=True)
        goi.rename("/datapacks.cat")
        goi.mkdir()
        try: kq = bai_rune()
        finally:
            goi.rmdir()
            pathlib.Path("/datapacks.cat").rename(goi)
            subprocess.run(["mv", *(f"/tmp/{x.name}" for x in cat), "/mods/"], check=True)
    else: kq = bai_rune() if bai == "rune" else bai_quai(bai == "raid")
    pathlib.Path(f"/tmp/do_don.{bai}.json").write_text(json.dumps(kq, ensure_ascii=False))
    print("XONG", bai, flush=True)


# ---------- Ở máy này ----------
def ngoai(h, bo, jar):
    def m(*a):
        try: return subprocess.run([os.environ.get("GIT_BASH", r"C:\Program Files\Git\bin\bash.exe"), "tools/maythu.sh", *a], capture_output=True, text=True, encoding="utf8", errors="replace", timeout=300).stdout
        except subprocess.TimeoutExpired: return ""
    ra = pathlib.Path(".ai-tmp/do-don")
    ra.mkdir(parents=True, exist_ok=True)
    if jar: print(m("day", h, jar, "/mods/" + pathlib.Path(jar).name))
    m("day", h, "tools/maythu/do_don.py", "/tmp/do_don.py")
    for b in bo:
        m("chay", h, f"setsid nohup python3 -I -X utf8 /tmp/do_don.py trong {b} > /tmp/do_don.{b}.out 2>&1 < /dev/null & sleep 1", "30")
        o = ""
        for _ in range(150):
            time.sleep(12)
            o = m("chay", h, f"cat /tmp/do_don.{b}.out; pgrep -f 'do_don.p[y] trong' > /dev/null || echo HETVIEC", "30")
            if "HETVIEC" in o: break
        print(o, flush=True)
        m("lay", h, f"/tmp/do_don.{b}.json", str(ra / f"{b}.json"))


a = sys.argv[1:]
if not a: sys.exit(pathlib.Path(__file__).read_text(encoding="utf8").split("\nimport")[0])
if a[0] == "trong": trong(a[1])
else: ngoai(a[0], [x for x in a[1:] if x in BO] or BO, next((x[4:] for x in a if x.startswith("jar=")), ""))
