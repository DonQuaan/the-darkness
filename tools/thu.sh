#!/bin/bash
# Server thử trong WSL (Docker), chụp lại mod/datapack/cấu hình hiện có nên sửa file sau đó không ảnh hưởng server đang chạy.
#   thu.sh up <tên> [moi] [thư-mục-mod-thêm]   bật ("moi" = thế giới mới cùng seed, bỏ trống = bản sao thế giới đang chơi)
#   thu.sh rcon <tên> "lệnh"  |  thu.sh log <tên>  |  thu.sh cp <tên>:/data/... <đích>  |  thu.sh down <tên>
# THU_ENV="A=1 B=2": thêm biến môi trường cho server. THU_SEED=<thư mục có world/>: dùng thế giới khác thay cho seed/.
# THU_MODS=server-mods-moi: dùng bộ mod đang thử (tools/mods.py --thu) thay cho server-mods/.
# THU_NHO=6g THU_HEAP=4G: nới RAM (máy chủ còn ít RAM trống nên mặc định 5g/3G).
# Chỉ 1 server thử cùng lúc (THU_CHO=2 khi máy rảnh), hết chỗ thì "up" tự chờ (9 phút, sau đó thoát mã 75: gọi lại). Xong việc phải "down".
set -u
export MSYS_NO_PATHCONV=1
W(){ wsl.exe -d Ubuntu-24.04 -u root -e "$@"; }
D(){ W docker "$@"; }
ngu(){ python -I -c "import time;time.sleep($1)"; }
# Windows còn đủ bộ nhớ cam kết (MB) cho một server thử không?
du_ram(){ python -I - "${THU_RAM_TRONG:-7000}" <<'P2'
import ctypes, sys
class M(ctypes.Structure):
    _fields_ = [("l", ctypes.c_ulong), ("load", ctypes.c_ulong)] + [(n, ctypes.c_ulonglong) for n in ("tp", "ap", "tpf", "apf", "tv", "av", "x")]
m = M(); m.l = ctypes.sizeof(m); ctypes.windll.kernel32.GlobalMemoryStatusEx(ctypes.byref(m))
sys.exit(0 if m.apf >> 20 >= int(sys.argv[1]) else 1)
P2
}
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; V="$(wsl.exe -d Ubuntu-24.04 -u root -e wslpath -a "$(cygpath -m "$ROOT")")"
CMD=${1:?}; T=${2:?}; T=${T%%:*}
[[ "$T" =~ ^[a-z0-9-]+$ ]] || { echo "ten chi gom a-z 0-9 -"; exit 2; }
case "$CMD" in
up)
  MOI=0; [ "${3:-}" = moi ] && { MOI=1; shift; }
  THEM=""; [ -n "${3:-}" ] && THEM="$(W wslpath -a "$(cygpath -ma "$3")")"
  GOC=""; [ -n "${THU_SEED:-}" ] && GOC="$(W wslpath -a "$(cygpath -ma "$THU_SEED")")"
  D rm -f -v "thu-$T" >/dev/null 2>&1
  for i in $(seq 1 54); do
    W find /tmp/thu.khoa -maxdepth 0 -mmin +6 -exec rmdir {} + 2>/dev/null # khoa bo lai khi lan truoc bi ngat
    if W mkdir /tmp/thu.khoa 2>/dev/null; then
      if [ "$(D ps -q --filter label=mcthu | wc -l)" -lt "${THU_CHO:-1}" ] && du_ram; then OK=1; break; fi
      W rmdir /tmp/thu.khoa
    fi
    ngu 10
  done
  [ "${OK:-0}" = 1 ] || { echo "het cho, goi lai sau"; exit 75; }
  W bash -c 'set -e; d=/opt/thu/$1; r=$2; rm -rf "${d:?}"; mkdir -p "$d"/{mods,seed,datapacks,cauhinh}; cp "$r/${6:-server-mods}"/*.jar "$r"/bridge/dist/*.jar "$d/mods/"; for j in "$r"/mod/*/dist/*.jar; do [ -f "$j" ] && cp "$j" "$d/mods/"; done; cp -r "$r"/datapacks/. "$d/datapacks/"; cp -r "$r"/cauhinh/. "$d/cauhinh/"; cp "$r/entry.sh" "$d/"; chmod +x "$d/entry.sh"; [ "$3" = 1 ] || cp -r "${5:-$r/seed}"/. "$d/seed/"; [ -z "$4" ] || cp "$4"/*.jar "$d/mods/"' _ "$T" "$V" "$MOI" "$THEM" "$GOC" "${THU_MODS:-}" || { W rmdir /tmp/thu.khoa; exit 1; }
  E=(); for x in ${THU_ENV:-}; do E+=(-e "$x"); done
  # Không dùng cờ Aikar khi thử: AlwaysPreTouch chiếm trọn heap ngay lúc bật
  D run -d "${E[@]}" -e USE_AIKAR_FLAGS=false -e JVM_XX_OPTS="-XX:+UseSerialGC -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=25" -e INIT_MEMORY=1G -e MAX_MEMORY="${THU_HEAP:-3G}" --name "thu-$T" --label mcthu --memory "${THU_NHO:-5g}" --cpus 6 -e MEMORY="${THU_HEAP:-3G}" -e DIFFICULTY=normal -e SEED=0 -e BRIDGE_TOKEN=local-test-token-000000 \
    -v "/opt/thu/$T/mods:/mods:ro" -v "/opt/thu/$T/datapacks:/datapacks:ro" -v "/opt/thu/$T/cauhinh:/cauhinh:ro" -v "/opt/thu/$T/seed:/seed:ro" -v "/opt/thu/$T/entry.sh:/opt/entry.sh:ro" mc-gen >/dev/null
  W rmdir /tmp/thu.khoa
  for i in $(seq 1 120); do D logs "thu-$T" 2>&1 | grep -qE "Done \(|lan 1$|Failed to start|Incompatible mods" && break; ngu 2; done
  D logs "thu-$T" 2>&1 | grep -E "Done \(|lan [0-9]|Incompatible|/ERROR\]|/FATAL\]" | cut -c1-240 | head -30;;
rcon) D exec "thu-$T" rcon-cli "${3:?}" | sed 's/\x1b\[[0-9;]*m//g';;
log) D logs "thu-$T" 2>&1;;
cp) D cp "thu-$2" "$(W wslpath -a "$(cygpath -ma "${3:?}")")";;
down) D rm -f -v "thu-$T" >/dev/null; W bash -c 'rm -rf "/opt/thu/${1:?}"' _ "$T"; echo "da tat $T";;
*) echo "khong ro lenh"; exit 2;;
esac
