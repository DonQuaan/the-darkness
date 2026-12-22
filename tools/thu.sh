#!/bin/bash
# Server thử trong WSL (Docker), chụp lại mod/datapack/cấu hình hiện có nên sửa file sau đó không ảnh hưởng server đang chạy.
#   thu.sh up <tên> [moi] [thư-mục-mod-thêm]   bật ("moi" = thế giới mới cùng seed, bỏ trống = bản sao thế giới đang chơi)
#   thu.sh rcon <tên> "lệnh"  |  thu.sh log <tên>  |  thu.sh cp <tên>:/data/... <đích>  |  thu.sh down <tên>
# THU_ENV="A=1 B=2": thêm biến môi trường cho server. THU_SEED=<thư mục có world/>: dùng thế giới khác thay cho seed/.
# WSL có 12 GB RAM: tối đa 2 server cùng lúc, hết chỗ thì "up" tự chờ (9 phút, sau đó thoát mã 75: gọi lại). Xong việc phải "down".
set -u
export MSYS_NO_PATHCONV=1
W(){ wsl.exe -d Ubuntu-24.04 -u root -e "$@"; }
D(){ W docker "$@"; }
ngu(){ python -I -c "import time;time.sleep($1)"; }
ROOT="$(cd "$(dirname "$0")/.." && pwd)"; V="$(wsl.exe -d Ubuntu-24.04 -u root -e wslpath -a "$(cygpath -m "$ROOT")")"
CMD=${1:?}; T=${2:?}; T=${T%%:*}
[[ "$T" =~ ^[a-z0-9-]+$ ]] || { echo "ten chi gom a-z 0-9 -"; exit 2; }
case "$CMD" in
up)
  MOI=0; [ "${3:-}" = moi ] && { MOI=1; shift; }
  THEM=""; [ -n "${3:-}" ] && THEM="$(W wslpath -a "$(cygpath -ma "$3")")"
  GOC=""; [ -n "${THU_SEED:-}" ] && GOC="$(W wslpath -a "$(cygpath -ma "$THU_SEED")")"
  D rm -f "thu-$T" >/dev/null 2>&1
  for i in $(seq 1 54); do
    W find /tmp/thu.khoa -maxdepth 0 -mmin +6 -exec rmdir {} + 2>/dev/null # khoa bo lai khi lan truoc bi ngat
    if W mkdir /tmp/thu.khoa 2>/dev/null; then
      if [ "$(D ps -q --filter label=mcthu | wc -l)" -lt 2 ]; then OK=1; break; fi
      W rmdir /tmp/thu.khoa
    fi
    ngu 10
  done
  [ "${OK:-0}" = 1 ] || { echo "het cho, goi lai sau"; exit 75; }
  W bash -c 'set -e; d=/opt/thu/$1; r=$2; rm -rf "${d:?}"; mkdir -p "$d"/{mods,seed,datapacks,cauhinh}; cp "$r"/server-mods/*.jar "$r"/bridge/dist/*.jar "$d/mods/"; cp -r "$r"/datapacks/. "$d/datapacks/"; cp -r "$r"/cauhinh/. "$d/cauhinh/"; cp "$r/entry.sh" "$d/"; chmod +x "$d/entry.sh"; [ "$3" = 1 ] || cp -r "${5:-$r/seed}"/. "$d/seed/"; [ -z "$4" ] || cp "$4"/*.jar "$d/mods/"' _ "$T" "$V" "$MOI" "$THEM" "$GOC" || { W rmdir /tmp/thu.khoa; exit 1; }
  E=(); for x in ${THU_ENV:-}; do E+=(-e "$x"); done
  D run -d "${E[@]}" --name "thu-$T" --label mcthu --memory 6g --cpus 6 -e MEMORY=4G -e DIFFICULTY=normal -e SEED=0 -e BRIDGE_TOKEN=local-test-token-000000 \
    -v "/opt/thu/$T/mods:/mods:ro" -v "/opt/thu/$T/datapacks:/datapacks:ro" -v "/opt/thu/$T/cauhinh:/cauhinh:ro" -v "/opt/thu/$T/seed:/seed:ro" -v "/opt/thu/$T/entry.sh:/opt/entry.sh:ro" mc-gen >/dev/null
  W rmdir /tmp/thu.khoa
  for i in $(seq 1 120); do D logs "thu-$T" 2>&1 | grep -qE "Done \(|lan 1$|Failed to start|Incompatible mods" && break; ngu 2; done
  D logs "thu-$T" 2>&1 | grep -E "Done \(|lan [0-9]|Incompatible|/ERROR\]|/FATAL\]" | cut -c1-240 | head -30;;
rcon) D exec "thu-$T" rcon-cli "${3:?}" | sed 's/\x1b\[[0-9;]*m//g';;
log) D logs "thu-$T" 2>&1;;
cp) D cp "thu-$2" "$(W wslpath -a "$(cygpath -ma "${3:?}")")";;
down) D rm -f "thu-$T" >/dev/null; W bash -c 'rm -rf "/opt/thu/${1:?}"' _ "$T"; echo "da tat $T";;
*) echo "khong ro lenh"; exit 2;;
esac
