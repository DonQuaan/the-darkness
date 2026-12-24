"""Chạy thử MỌI bảng loot đã vá trên server thử (container thu-<tên> của thu.sh) và mô phỏng tỷ lệ ra đồ xịn.

Dùng: python -I tools/test_loot.py <tên> [số rương mô phỏng mỗi nhóm=600] [quet_o.json quet_n.json quet_e.json]
      python -I tools/test_loot.py --tinh     chỉ kiểm tệp datapack đã sinh (không cần server): bậc 1-2 không còn đồ kim cương
  <tên>: tên đã dùng ở "thu.sh up <tên>". Có các tệp của quet_cong_trinh.py thì bảng được chọn theo số rương đo được ở mỗi bậc
  và in thêm số rương một người cần để đủ giáp kim cương+ / để có huyền thoại (đo thật).
Thoát mã 1 nếu có bảng lỗi hoặc log có lỗi loot. Cần bảng giap:sach/ngau_nhien (datapack canbang).
"""
import collections, json, pathlib, random, re, subprocess, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))  # -I bỏ thư mục của tệp khỏi sys.path
import loot  # noqa: E402

NAME = sys.argv[1]  # "--tinh": không đụng tới container
RUNS = int(next((a for a in sys.argv[2:] if a.isdigit()), 600))
QUET = [a for a in sys.argv[2:] if a.endswith(".json")]
BOX = "thu-" + NAME
DOCKER = ["wsl.exe", "-d", "Ubuntu-24.04", "-u", "root", "--", "docker"]  # docker.exe bản Windows nuốt đầu ra của exec
PIECES = "helmet chestplate leggings boots".split()
TOOLS = "sword pickaxe axe shovel".split()
OTHER = {"táo phép": "minecraft:enchanted_golden_apple", "totem": "minecraft:totem_of_undying", "elytra": "minecraft:elytra"}
LEGEND = "{Item:{components:{'minecraft:custom_data':{huyen_thoai:1b}}}}"
GOAL = ("60-100", ">= 400")  # số rương một người cần (Lootr: mỗi người một phần rương riêng): đủ giáp kim cương+, một món huyền thoại


# liệt kê riêng, không lấy loot.GEAR: regex gọt mà sót một món thì bài kiểm phải bắt được
DO_KC = {"minecraft:diamond_" + k for k in [*PIECES, *TOOLS, "hoe", "spear"]}


def kim_cuong_bac_thap():
    """Loot gốc của mod mới ở bậc 1-2 (kể cả bảng con nó gọi) không được còn đồ kim cương. Trả (số bảng đã soi, [(bảng, món)] sai)."""
    def tep(tid):
        ns, path = tid.split(":", 1)
        return loot.PACK / "data" / ns / "loot_table" / f"{path}.json"

    def mon(node):
        if isinstance(node, dict):
            if node.get("type", "").removeprefix("minecraft:") == "item" and node.get("name") in DO_KC:
                yield node["name"]
            for v in node.values():
                yield from mon(v)
        elif isinstance(node, list):
            for v in node:
                yield from mon(v)

    dong = [l.split() for l in (ROOT / ".ai-tmp" / "loot-tables.txt").read_text(encoding="utf-8").splitlines() if l]
    cho, xong, sai = [t for k, t in dong if int(k[1]) <= 2 and t.split(":")[0] in loot.NEW], set(), []
    while cho:
        tid = cho.pop()
        if tid in xong or not tep(tid).exists():
            continue
        xong.add(tid)
        bang = json.loads(tep(tid).read_text(encoding="utf-8"))
        sai += [(tid, m) for m in sorted(set(mon(bang)))]
        # bảng gắn thẳng vào rương (DIRECT) có bậc riêng, không tính theo bảng gọi nó
        cho += [r for r in loot.referenced(bang) if r.split(":")[0] in loot.NEW and r not in loot.DIRECT]
    return len(xong), sai


def sh(script, timeout=1800):
    """Chạy script bash trong container; đưa qua stdin để khỏi dính chuyện escape của wsl.exe."""
    # gửi dạng byte: chế độ text của Windows đổi \n thành \r\n làm tên bảng dính ký tự thừa
    r = subprocess.run([*DOCKER, "exec", "-i", BOX, "bash", "-s"], input=script.encode("utf-8"), capture_output=True, timeout=timeout, check=False)
    return r.stdout.decode("utf-8", "replace")


def rcon(cmd):
    return sh(f'rcon-cli "{cmd}"\n').strip()


def count(nbt):
    m = re.search(r"count: (\d+)", rcon(f"execute if entity @e[type=item,nbt={nbt}]"), re.I)
    return int(m[1]) if m else 0


def spawn(tables):
    """Gọi lần lượt các bảng (mỗi lần = một rương); trả về văn bản đầu ra của server."""
    return sh("while read -r t; do rcon-cli \"loot spawn 0 200 0 loot $t\"; done <<'EOF'\n" + "\n".join(tables) + "\nEOF\n")


def sample(picks):
    """Gọi các bảng trong `picks`, đếm món xịn rơi ra. Trả (số rương, Counter)."""
    rcon("kill @e[type=item]")
    tally = collections.Counter()
    for i in range(0, len(picks), 100):  # gom 100 rương rồi đếm, tránh nghẽn thực thể
        out = spawn(picks[i:i + 100])
        tally["lỗi"] += out.count("Unknown") + out.count("rror")
        for mat in ("diamond", "netherite"):
            for k in PIECES + TOOLS:
                tally[f"{mat}:{k}"] += count(f"{{Item:{{id:'minecraft:{mat}_{k}'}}}}")
        for label, item in OTHER.items():
            tally[label] += count(f"{{Item:{{id:'{item}'}}}}")
        tally["huyền thoại"] += count(LEGEND)
        rcon("kill @e[type=item]")
    return len(picks), tally


def row(label, n, t):
    per = lambda *ks: sum(t[k] for k in ks) / n * 100
    print(f"{label:<14}{per(*[f'diamond:{k}' for k in PIECES]):>8.1f}{per(*[f'diamond:{k}' for k in TOOLS]):>7.1f}"
          f"{per(*[f'netherite:{k}' for k in PIECES]):>8.1f}{per(*[f'netherite:{k}' for k in TOOLS]):>7.1f}"
          f"{per('táo phép', 'totem', 'elytra'):>12.1f}{per('huyền thoại'):>8.2f}")


def main():
    soi, sai = kim_cuong_bac_thap()
    print(f"bậc 1-2 của mod mới: soi {soi} bảng, còn đồ kim cương: {len(sai)}")
    for s in sai[:15]:
        print("FAIL", s)
    if NAME == "--tinh":
        sys.exit(1 if sai or not soi else 0)
    names = [l.split() for l in (ROOT / ".ai-tmp" / "loot-tables.txt").read_text(encoding="utf-8").splitlines() if l]
    rcon("forceload add 0 0")
    bonus = [f"bonus:{d}/{k}" for d in "one" for k in ("bac1", "bac2", "bac3", "bac4", "hiem", "su_thi", "huyen_thoai", "kha",
                                                      "mod_kha", "mod_hiem", "mod_su_thi")] * 5
    runs = [t for _, t in names] + bonus  # mọi bảng đã vá một lần, bảng thưởng 5 lần
    bad = []
    for start in range(0, len(runs), 120):  # chia gói để lệnh không quá dài
        out = sh("while read -r t; do echo \"== $t\"; rcon-cli \"loot spawn 0 200 0 loot $t\"; n=$((n+1)); "
                 "[ $((n % 25)) = 0 ] && rcon-cli \"kill @e[type=item]\" >/dev/null; done <<'EOF'\n" + "\n".join(runs[start:start + 120]) + "\nEOF\n")
        for block in out.split("== ")[1:]:
            table, _, result = block.partition("\n")
            if "Dropped" not in result or "Dropped 0 " in result:
                bad.append((table, result.strip()[:160]))
    rcon("kill @e[type=item]")
    logs = subprocess.run([*DOCKER, "logs", BOX], capture_output=True, text=True, encoding="utf-8", timeout=60)
    errors = [l for l in (logs.stdout + logs.stderr).splitlines()
              if re.search(r"loot.?table", l, re.I) and ("ERROR" in l or "WARN" in l or "Couldn't parse" in l or "validation" in l or "Missing" in l)]
    print("datapack:", "bonusloot" in rcon("datapack list enabled"))
    print("loot runs:", len(runs), "failed:", len(bad), "parse errors:", len(errors))
    for b in bad[:15]:
        print("FAIL", b)
    for e in errors[:15]:
        print("LOG", e[:250])

    # mô phỏng: mỗi (thế giới, bậc) gọi RUNS rương từ các bảng thật (chọn theo số rương đo được), rồi các bảng thưởng riêng lẻ
    counts = loot.mixes(QUET) if QUET else {}  # chỉ thế giới có đo: khoá rỗng tự sinh ra làm lệch DIM_SHARE trong loot.solve
    rng = random.Random(7)
    by = collections.defaultdict(list)
    for key, table in names:
        by[key].append(table)
    print(f"\nmô phỏng {RUNS} rương/nhóm; số món trên 100 rương (KC = kim cương, NT = netherite):")
    print(f"{'nhóm':<14}{'KC giáp':>8}{'KC đồ':>7}{'NT giáp':>8}{'NT đồ':>7}{'táo/tot/ely':>12}{'H.thoại':>8}")
    measured = {}
    for key in sorted(by):
        weights = [counts.get(key[0], {}).get(t, 0) + (0 if QUET else 1) for t in by[key]]
        n, t = sample(rng.choices(by[key], weights, k=RUNS) if sum(weights) else rng.choices(by[key], k=RUNS))
        row(key, n, t)
        measured[(key[0], int(key[1]))] = ({k: (t[f"diamond:{k}"] + t[f"netherite:{k}"]) / n for k in PIECES}, t["huyền thoại"] / n)
    for table in (f"bonus:{d}/bac{b}" for d in "one" for b in "1234"):
        row(table[6:], *sample([table] * (RUNS * 2 if table.endswith("4") else RUNS)))
    if QUET:
        zero = ({k: 0.0 for k in PIECES}, 0.0)
        need, leg, _ = loot.solve(lambda d, table: measured.get((d, loot.place_of(table)[1]), zero), counts)
        print(f"đo thật: đủ 4 mảnh giáp kim cương+ ~{need:.0f} rương/người (mục tiêu {GOAL[0]}); "
              f"1 món huyền thoại ~{leg:.0f} rương/người (mục tiêu {GOAL[1]})")
    sys.exit(1 if bad or errors or sai else 0)


if __name__ == "__main__":
    main()
