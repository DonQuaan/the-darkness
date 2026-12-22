"""Chạy thử MỌI bảng loot đã vá trên server test (container mc-test); lỗi nào cũng in ra và thoát mã 1."""
import pathlib, subprocess, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
DOCKER = ["wsl.exe", "-d", "Ubuntu-24.04", "-u", "root", "--", "docker"]  # docker.exe bản Windows nuốt đầu ra của exec


def rcon(cmd):
    return subprocess.run([*DOCKER, "exec", "mc-test", "rcon-cli", cmd], capture_output=True, text=True, encoding="utf-8",
                          timeout=60, check=False).stdout.strip()


rcon("forceload add 0 0")
tables = [l.split()[1] for l in (ROOT / ".ai-tmp" / "loot-tables.txt").read_text(encoding="utf-8").splitlines() if l]
tables += [f"bonus:{d}/{k}" for d in "one" for k in ("bac1", "bac2", "bac3", "bac4", "hiem", "su_thi", "huyen_thoai")] * 12
bad = []
for i, table in enumerate(tables):
    out = rcon(f"loot spawn 0 200 0 loot {table}")
    if "Dropped" not in out or "Dropped 0 " in out:
        bad.append((table, out[:160]))
    if i % 25 == 0:
        rcon("kill @e[type=item]")
rcon("kill @e[type=item]")
rcon("forceload remove 0 0")
logs = subprocess.run([*DOCKER, "logs", "mc-test"], capture_output=True, text=True, encoding="utf-8", timeout=60)
errors = [l for l in (logs.stdout + logs.stderr).splitlines()
          if "loot" in l.lower() and ("ERROR" in l or "Couldn't parse" in l or "Found validation" in l)]
print("datapack:", "bonusloot" in rcon("datapack list enabled"))
print("loot runs:", len(tables), "failed:", len(bad), "parse errors:", len(errors))
for b in bad[:15]:
    print("FAIL", b)
for e in errors[:15]:
    print("LOG", e[:250])
sys.exit(1 if bad or errors else 0)
