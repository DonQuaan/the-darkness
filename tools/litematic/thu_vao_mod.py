#!/usr/bin/env python3
"""Thử máy đã đưa vào mod dqmay (vao_mod.py) bằng chính lệnh /dqmay, trên máy thử, thế giới "that" cùng hạt giống với server thật.
    python tools/litematic/thu_vao_mod.py h7 [ten ...] [--giu] [--khoi-lai]
    --giu: không gỡ máy cuối, để xem. --khoi-lai: khởi động lại server lúc máy đang chạy.
(Đũa xây và TNT: xem dqmay-tukiem trong mod.)
Mỗi máy: chụp nền, xem thử, đặt, so khối, lúc mới đặt đứng yên, bật có đồ, tắt thì dừng, cột dịch chuyển, gỡ rồi so nền cũ.
Máy thử phải có jar dq-may mới trong /mods trước khi bật server."""
import json
import re
import sys
import time
from pathlib import Path

DAY = Path(__file__).resolve().parent
sys.path.insert(0, str(DAY))
import thu
from build import doc, doc_nbt

RES = DAY.parent.parent / "mod" / "may" / "res" / "data" / "dqmay" / "may"
KIEM = 'netherite_sword[enchantments={"minecraft:sharpness":5,"minecraft:looting":3,"minecraft:sweeping_edge":3}]'
# goc: góc máy (y None = lấy theo mặt đất, cộng dy). do: món đếm sản lượng. it: ít nhất bao nhiêu món mỗi giờ. tick: đo bao lâu. tu_doi: rêu, đá, cây trong máy tự đổi khối nên chỉ đếm, không chấm
CHO = {
    "da": {"goc": (3000, 60, 3000), "do": ["cobblestone"], "it": 35000, "tick": 24000},
    "cat": {"goc": (3000, None, 3100), "do": ["sand", "red_sand", "gravel"], "it": 55000, "tick": 12000},
    "blaze": {"goc": (3000, 20, 3200), "do": ["blaze_rod"], "it": 1800, "tick": 24000, "tay": KIEM, "nhin": (6.5, 10.9, 6.5), "lam": ["attack interval 12"]},
    "ngoc": {"goc": (3000, None, 3300), "do": ["pumpkin"], "it": 380, "tick": 36000},
    "sach": {"goc": (3000, None, 3400), "dy": -1, "do": [], "it": 0, "tick": 0},
    "may-quai": {"goc": (0, 63, 0), "do": None, "it": 11000, "tick": 24000},
    "slime": {"goc": (12, -33, -66), "do": ["slime_ball"], "it": 5000, "tick": 24000},
    "go": {"goc": (3000, None, 3500), "do": ["bamboo"], "it": 4000, "tick": 18000, "tu_doi": True},
    "bot-xuong": {"goc": (3000, None, 3600), "do": ["bone_meal"], "it": 7000, "tick": 18000, "tu_doi": True},
}
NEN_SC = """__config() -> {'scope' -> 'global'};
_g(ten, v) -> (delete_file(ten, 'text'); write_file(ten, 'text', encode_json(v)); length(v));
nen(ten, x1, y1, z1, x2, y2, z2) -> (o = []; volume(x1, y1, z1, x2, y2, z2, if(!air(_), d = block_data(_); o += [_x, _y, _z, str(_), str(block_state(_)), if(d, str(d), null)])); _g(ten, o));
// bỏ con đứng im ở chunk ngoài tầm mô phỏng (tuổi 0) và lính tiền đồn (công trình được miễn)
quai(x, y, z) -> (n = {'slime' -> 0, 'khac' -> 0}; for(filter(entity_list('monster'), query(_, 'age') > 0 && query(_, 'type') != 'pillager'), p = pos(_); if((p:0 - x) ^ 2 + (p:1 - y) ^ 2 + (p:2 - z) ^ 2 <= 16384, k = if(query(_, 'type') == 'slime', 'slime', 'khac'); n:k += 1)); str('slime=%d khac=%d', n:'slime', n:'khac'));
dat_xuong(x, z) -> top('terrain', x, 0, z);
"""


class Hong(list):
    def cham(self, dk, ghi):
        print(("ĐẠT  " if dk else "HỎNG ") + ghi, flush=True)
        if not dk:
            self.append(ghi)


class DqMay:
    def __init__(self, may):
        self.m = may
        may.day_chu(NEN_SC, "/data/world/scripts/nen.sc")
        may.r("script unload nen", "script load nen")

    def lenh(self, *a):
        ra = self.m.r("dqmay " + " ".join(map(str, a)))
        return json.loads(ra[ra.index("{"):])

    def cua(self, id):
        return next((x for x in self.lenh("ds")["may"] if x["id"] == id), None)

    def doi(self, dk, han=300):
        """Đợi lệnh đặt hoặc gỡ chạy nền xong."""
        t0 = time.time()
        for _ in range(han):
            self.m.viec([["ngu", 1]])
            if dk():
                return round(time.time() - t0, 1)
        raise TimeoutError(self.lenh("ds"))

    def nen(self, ten, lo, hi):
        ra = self.m.r(f"script in nen run nen('{ten}',{','.join(map(str, (*lo, *hi)))})")
        if not ra.lstrip().startswith("="):
            raise RuntimeError("chụp nền hỏng: " + ra)

    def khac_nen(self, a, b, lo, hi):
        """So hai lần chụp ngay trong container (tệp lớn), trả vài khác biệt đầu."""
        ma = f"""python3 - <<'E'
import json
a, b = ({{tuple(k[:3]): k[3:] for k in json.load(open('/data/world/scripts/nen.data/%s.txt' % t))}} for t in ('{a}', '{b}'))
chay = lambda k: k is None or k[0] in ('water', 'lava') and k[1] != '{{level: 0}}' or k[0].endswith(('_leaves', 'vine', 'cocoa'))
lo, hi = {[v + 2 for v in lo]}, {[v - 2 for v in hi]}
# ngoài hộp: nước đang chảy tự đổi mức, lá, dây leo, ca cao tự mọc và rụng; đất trống tự mọc cỏ
d = [(p, a.get(p), b.get(p)) for p in sorted(set(a) | set(b)) if a.get(p) != b.get(p) and (a.get(p, [''])[0], b.get(p, [''])[0]) != ('dirt', 'grass_block') and (all(lo[i] <= p[i] <= hi[i] for i in range(3)) or not chay(a.get(p)) or not chay(b.get(p)))]
print('KHAC', len(d), len(a)); [print('  ', str(x)[:300]) for x in d[:25]]
E"""
        ra = self.m.sh(ma, 120)
        return int(re.search(r"KHAC (\d+)", ra)[1]), ra


def so_ban_ve(ban, khi):
    """So khối với bản vẽ, trừ cột dịch chuyển; ô bản vẽ không nói tới là đất cũ nên bỏ qua."""
    trong = lambda d: tuple(int(v) for v in d[1:d.index(")")].split(",")) in khi
    return [d for d in ban.so_khoi() if "waystones:" not in d and "littlejoys:" not in d and ("thừa" not in d or trong(d))]


def khoi_lai(m):
    """Tắt êm rồi bật lại server, giữ nguyên /data. entry.sh tự bật lại khi java dừng nên tắt nó trước."""
    m.r("save-all flush")
    ra = m.sh("P=$(pgrep -f /opt/entry.sh | tail -1); mapfile -d '' -t E < /proc/$P/environ; pkill -9 -f /opt/entry.sh; pkill -9 mc-monitor; "
              "rcon-cli --password thu stop; for i in $(seq 1 90); do pgrep java >/dev/null || break; sleep 2; done; "
              "env -i \"${E[@]}\" setsid nohup /opt/entry.sh > /data/ra.log 2>&1 < /dev/null & sv.sh doi")
    print("     khởi động lại:", ra.strip()[-200:], flush=True)
    m.r("script load thu", "script load nen")


def chi_slime(m, dq, ban, id, cho, goc, hong):
    """Máy chạy và có người đứng: quanh đó không còn quái khác. Người đi xa hoặc gạt tắt: quái khác sinh lại ngay."""
    x, y, z = (g + v for g, v in zip(goc, cho))
    dem = lambda: int(re.search(r"khac=(\d+)", m.r(f"script in nen run quai({x},{y},{z})"))[1])
    ban.sprint(2400)
    co = dem()
    ban.bo_bot()
    ban.bot("Dung", (cho[0] + 40, cho[1], cho[2]), bat_tu=True)  # rơi xuống đất
    ban.sprint(1200)
    xa = dem()
    ban.bo_bot()
    ban.bot("Dung", cho, bat_tu=True)
    ban.sprint(2400)
    ve = dem()
    dq.lenh("tat", id)
    ban.sprint(1200)
    hong.cham(co <= 3 and xa >= 10 and ve < xa / 2 and dem() >= 10, f"quái khác slime trong 128 khối: đứng gần {co}, đi xa 40 khối {xa}, quay lại {ve}, gạt tắt {dem()}")


def thu_khoi_lai(m, dq, ban, id, ch, loc, hong):
    """Khởi động lại server lúc máy đang chạy: vẫn còn trong sổ, cần vẫn bật, vẫn ra đồ."""
    truoc = dq.cua(id)
    ban.bo_bot()
    khoi_lai(m)
    ban.bot("Dung", json.loads((RES / f"{truoc['ten']}.json").read_text(encoding="utf-8"))["cho"], nhin=ch.get("nhin"), tay=ch.get("tay"), lam=ch.get("lam", ()), bat_tu=True)
    sau = dq.cua(id)
    ban.sprint(1200)
    a = ban.dem()
    ban.sprint(6000)
    so = loc(ban.dem().kho) - loc(a.kho)
    hong.cham(sau == truoc and sau["congTac"] == "bat" and so > 0, f"khởi động lại: sổ giữ nguyên {sau == truoc}, cần {sau['congTac']}, 6.000 tick ra {so} món")


def thu_may(m, ten, hong, giu=False):
    print(f"\n===== {ten}", flush=True)
    ch, tt, b = CHO[ten], json.loads((RES / f"{ten}.json").read_text(encoding="utf-8")), doc(RES / f"{ten}.nbt")
    b.name = ten
    tho = doc_nbt(RES / f"{ten}.nbt")
    khi = {tuple(int(v) for v in k["pos"]) for k in tho["blocks"]}
    size, dq = [int(v) for v in tho["size"]], DqMay(m)
    x, y, z = ch["goc"]
    vung = f"{x - 32} {z - 32} {x + size[0] + 32} {z + size[2] + 32}"
    m.r("kill @a[name=!DungGa]", "forceload remove all", f"forceload add {vung}", "gamerule spawn_radius 0")
    m.viec([["cho_nap", "minecraft:overworld", [[a, 60, c] for a in thu._moc(x - 3, x + size[0] + 3) for c in thu._moc(z - 3, z + size[2] + 3)]]])
    if y is None:
        y = int(m.r(f"script in nen run dat_xuong({x + size[0] // 2},{z + size[2] // 2})").split("=")[1].split("(")[0]) + ch.get("dy", 0)
    goc = (x, y, z)
    if ten == "slime":
        sai = dq.lenh("thu", ten, "minecraft:overworld", x + 3, y, z)
        hong.cham(not sai["ok"] and sai.get("saiCho") and "goiY" in sai, f"đặt lệch slime chunk thì báo và chỉ chỗ gần nhất: {sai}")
        goc = tuple(sai["goiY"])
        if goc != (x, y, z):
            CHO["slime"] = {**ch, "goc": goc}
            m.r("forceload remove all")
            return thu_may(m, ten, hong, giu)
    lo, hi = tuple(v - 2 for v in goc), tuple(g + s + 1 for g, s in zip(goc, size))
    dq.nen("truoc", lo, hi)
    xem = dq.lenh("thu", ten, "minecraft:overworld", *goc)
    print("     xem thử:", xem)
    ra = dq.lenh("dat", ten, "minecraft:overworld", *goc, *(() if xem["ok"] else ("ep",)))
    if not ra["ok"]:
        return hong.cham(False, f"{ten}: không đặt được {ra}")
    id = ra["id"]
    giay = dq.doi(lambda: (dq.cua(id) or {}).get("trangThai") == "xong")
    ds = dq.lenh("ds")
    ban = thu.Ban(m, b, tuple(goc), "overworld")
    ban.goc_ve = (0, 0, 0)
    ban.hi = tuple(g + s - 1 for g, s in zip(goc, size))
    khac = so_ban_ve(ban, khi)
    hong.cham((not khac or ch.get("tu_doi")) and not ds.get("loiCuoi"), f"đặt xong trong {giay} giây ở {goc}, {len(khac)}/{len(b.o)} ô khác bản vẽ {khac[:8]} {ds.get('loiCuoi', '')}")
    d = ban.dem()
    can = len(b.ent)
    co = sum(v for k, v in d.thuc_the.items() if k.removeprefix("minecraft:") in {e["id"].removeprefix("minecraft:") for e in b.ent})
    hong.cham(co == can, f"thực thể của máy: {co}/{can}, đồ rơi lúc đặt: {dict(d.roi)}")
    cua = dq.cua(id)
    hong.cham(cua["congTac"] == ("tat" if tt["canGat"] else "khong-co"), f"mới đặt thì nghỉ: {cua['congTac']}")
    cx, cy, cz = (g + v for g, v in zip(goc, tt["cot"]))
    hong.cham("waystone" in ban.khoi(tt["cot"])[0] and cua.get("cot") == [cx, cy, cz], f"cột dịch chuyển ở {cua.get('cot')}")

    p = tt["cho"]
    ban.bot("Dung", (p[0], p[1], p[2]), nhin=ch.get("nhin"), tay=ch.get("tay"), lam=ch.get("lam", ()), bat_tu=True)
    m.r("forceload remove all", "time set 1000")
    loc = lambda kho: sum(v for k, v in kho.items() if ch["do"] is None or k in ch["do"])
    if tt["canGat"]:
        ban.sprint(1800)
        a = ban.dem()
        ban.sprint(1800)
        c = ban.dem()
        hong.cham(abs(loc(c.kho) - loc(a.kho)) <= 2, f"chưa bật: 1.800 tick ra {loc(c.kho) - loc(a.kho)} món")
        ra = dq.lenh("bat", id)
        hong.cham(ra["ok"] and dq.cua(id)["congTac"] == "bat", f"bật bằng lệnh: {ra}")
        for gio, luc in ((("ngày", 1000), ("đêm", 14000)) if ten in ("slime", "may-quai") else (("", None),)):
            if luc:
                m.r(f"time set {24000 * 5 + luc}", "gamerule advance_time false")
            kq = ban.nang_suat(ch["tick"], 2400)
            so = sum(v for k, v in kq["moi_gio"].items() if ch["do"] is None or k in ch["do"])
            hong.cham(so >= ch["it"], f"bật {gio}: {so} món/giờ trong {kq['tick']} tick; {kq['moi_gio']}; thực thể {kq['thuc_the']}; {kq['sprint']['log']}")
        m.r("gamerule advance_time true")
        if "--khoi-lai" in sys.argv:
            thu_khoi_lai(m, dq, ban, id, ch, loc, hong)
        if ten == "slime":
            chi_slime(m, dq, ban, id, p, goc, hong)
        dq.lenh("tat", id)
        ban.sprint(3600)
        a = ban.dem()
        ban.sprint(3600)
        c = ban.dem()
        hong.cham(abs(loc(c.kho) - loc(a.kho)) <= max(3, ch["it"] // 20 // 100), f"tắt rồi: 3.600 tick ra thêm {loc(c.kho) - loc(a.kho)} món")
        khac = [k for k in so_ban_ve(ban, khi) if "power" not in k]
        hong.cham(not khac or ch.get("tu_doi"), f"chạy xong, tắt: {len(khac)} ô khác bản vẽ {khac[:8]}")
    if giu:
        return ban, id
    ban.bo_bot()
    m.r(f"forceload add {vung}")
    m.viec([["cho_nap", "minecraft:overworld", [[a, 60, c] for a in thu._moc(lo[0], hi[0]) for c in thu._moc(lo[2], hi[2])]]])
    ra = dq.lenh("go", id)
    giay = dq.doi(lambda: dq.cua(id) is None)
    dq.nen("sau", lo, hi)
    n, chu = dq.khac_nen("truoc", "sau", lo, hi)
    hong.cham(n == 0, f"gỡ trong {giay} giây: {n} ô khác nền cũ (tính cả 2 ô quanh hộp)\n{chu if n else ''}")
    m.r("forceload remove all")


if __name__ == "__main__":
    for s in (sys.stdout, sys.stderr):
        s.reconfigure(encoding="utf-8", errors="replace")
    ten = [a for a in sys.argv[2:] if not a.startswith("--")] or [p.stem for p in sorted(RES.glob("*.nbt"))]
    m, hong = thu.May(sys.argv[1]).san_sang("that"), Hong()
    for t in ten:
        try:
            thu_may(m, t, hong, "--giu" in sys.argv and t == ten[-1])
        except (RuntimeError, TimeoutError) as e:
            hong.cham(False, f"{t}: {type(e).__name__} {e}")
    print("\nHỎNG:", *(hong or ["không có"]), sep="\n  ")
    print(m.log_loi(8))
    sys.exit(bool(hong))
