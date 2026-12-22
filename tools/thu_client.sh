#!/bin/bash
# Thử client thật không cửa sổ: Minecraft 26.4.1 + Fabric 0.20.1 trong container (Xvfb + Mesa llvmpipe), nối vào server thử của thu.sh.
#   thu_client.sh build                            dựng image mcthu-client (một lần)
#   thu_client.sh tai                              tải client chính thức + Fabric vào /opt/mcthu-cache (kiểm sha1)
#   thu_client.sh chay <tên> <server-thử> [phút=3] [ram=4G]   bật client, chờ vào thế giới, đứng yên, đo RAM, gom log/ảnh, tắt
#   thu_client.sh khoi <tên> <server-thử> [ram]    chỉ bật client (để tự chụp ảnh / bấm nút bằng anh, bam)
#   thu_client.sh anh <tên> <tệp>                  chụp màn hình -> .ai-tmp/client/<tên>/<tệp>.png
#   thu_client.sh bam <tên> <x> <y>                bấm chuột trái tại điểm (x,y) của màn hình 1280x720
#   thu_client.sh gom <tên> <server-thử>           chép log/crash/options về .ai-tmp/client/<tên>/
#   thu_client.sh cho <tên> <server-thử>           chờ (tối đa 9 phút) server thử báo "Done"
#   thu_client.sh doi <tên>                        chờ (tối đa 9 phút) client <tên> thật sự bắt đầu chạy java (dùng sau "chay" chạy nền)
#   thu_client.sh down <tên>                       tắt container + xoá thư mục tạm
# <server-thử> là tên đã bật bằng "thu.sh up <tên> moi" (ONLINE_MODE=false). Chỉ nối vào IP của container, KHÔNG nối example.com thật.
# Biến môi trường:
#   GOI=zip (mặc định mods-cho-ban-be.zip)   LOAI="waystones sodium" (xoá jar có tên chứa các chữ này: thử thiếu mod)
#   OPTIONS=file options.txt đặt sẵn         DQ=1: vào bằng tên example.com, mod duongham chuyển qua relay WebSocket cục bộ tới server thử
#   MEM=6g: trần bộ nhớ của container client
#   EGL=1: SDL dùng EGL thay GLX (Xvfb thiếu visual GLX thì cần)
#   GOIJSON=thư-mục có goi.json: dựng bằng http server tạm, duongham so mod với đó (thử màn hình "Thiếu N mod")
# Luật chung: tối đa 2 container nhãn mcthu cho mọi lượt chạy (server + client của mình là 2), client cần >= 5,5 GB RAM trống.
# Hết chỗ thì chờ 9 phút (CHO=số lần 2 giây) rồi thoát mã 75. Lệnh "chay" mất vài phút, nên chạy nền.
set -u
export MSYS_NO_PATHCONV=1
W(){ wsl.exe -d Ubuntu-24.04 -u root -e "$@"; }
D(){ W docker "$@"; }
ngu(){ python -I -c "import time;time.sleep($1)"; }
CACHE=/opt/mcthu-cache
IMG=mcthu-client

# ---------- phần chạy TRONG container ----------
if [ "${1:-}" = _trong ]; then
  export DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 LP_NUM_THREADS=4 MESA_SHADER_CACHE_DIR=/tmp/mesa
  Xvfb :99 -screen 0 1280x720x24 +extension GLX +render -noreset -nolisten tcp > /out/xvfb.log 2>&1 &
  for _ in $(seq 1 50); do xdpyinfo -display :99 >/dev/null 2>&1 && break; sleep 0.2; done
  if [ "${DQ:-0}" = 1 ]; then  # đường hầm: duongham -> WebSocket cục bộ -> server thử
    python3 /tools/thu_client.py relay 8765 "$TARGET" > /out/relay.log 2>&1 &
    export DUONGHAM_URL=ws://127.0.0.1:8765/play ADDR=example.com
  else
    export ADDR="$TARGET"
  fi
  if [ -f /goi/goi.json ]; then
    python3 -m http.server 8766 --bind 127.0.0.1 --directory /goi > /out/goi-http.log 2>&1 &
    export DUONGHAM_GOI=http://127.0.0.1:8766/goi.json
  fi
  mapfile -d '' ARGS < <(python3 /tools/thu_client.py lenh /cache /game "$ADDR" "$TEN" "$RAM")
  mkdir -p /game/logs; date +%s > /out/t0
  cd /game && "${ARGS[@]}" > /out/java.log 2>&1
  echo $? > /out/exit; date +%s > /out/t1
  exit 0
fi
if [ "${1:-}" = _rss ]; then  # lấy mẫu bộ nhớ của tiến trình java: giây,RSS MB,đỉnh RSS MB
  p=$(pgrep -f KnotClient | head -1); [ -n "$p" ] || exit 1
  awk -v t=$(( $(date +%s) - $(cat /out/t0) )) '/VmRSS/{r=$2}/VmHWM/{h=$2}END{printf "%d,%d,%d\n",t,r/1024,h/1024}' /proc/$p/status
  exit 0
fi

ROOT="$(cd "$(dirname "$0")/.." && pwd)"; V="$(wsl.exe -d Ubuntu-24.04 -u root -e wslpath -a "$(cygpath -m "$ROOT")")"
CMD=${1:?}
T=${2:-}
[[ -z "$T" || "$T" =~ ^[a-z0-9-]+$ ]] || { echo "ten chi gom a-z 0-9 -"; exit 2; }
GAME="/opt/thu/$T-client/game"; OUT="/opt/thu/$T-client/out"
OUTW="$ROOT/.ai-tmp/client/$T"; OUTV="$V/.ai-tmp/client/$T"
CHAY(){ [ "$(D inspect -f '{{.State.Running}}' "mcthu-$T" 2>/dev/null | tr -d '\r\n')" = true ] && ! W test -f "$OUT/exit"; }
SLOG(){ D logs "thu-$1" 2>&1 | sed 's/\x1b\[[0-9;]*m//g'; }
anh(){ D exec -e DISPLAY=:99 "mcthu-$T" import -window root "/out/$1.png" && W cp "$OUT/$1.png" "$OUTV/$1.png"; }
gom(){
  SLOG "$1" > "$OUTW/server.log"
  W bash -c 'cp -r "$1/logs" "$3/" 2>/dev/null; cp -r "$1/crash-reports" "$3/" 2>/dev/null; cp "$1/options.txt" "$1/gc.log" "$1/servers.dat" "$3/" 2>/dev/null; cp "$2"/* "$3/" 2>/dev/null; true' _ "$GAME" "$OUT" "$OUTV"
  D stats --no-stream --format '{{.MemUsage}} {{.CPUPerc}}' "mcthu-$T" > "$OUTW/docker-stats.txt" 2>&1
}
khoi(){
  local S=$1 RAM=${2:-4G} GOI=${GOI:-$ROOT/mods-cho-ban-be.zip} LOAI=${LOAI:-}
  D inspect -f '{{.State.Running}}' "thu-$S" 2>/dev/null | grep -q true || { echo "server thu-$S chua chay (thu.sh up $S moi)"; exit 3; }
  local IP; IP=$(D inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "thu-$S" | tr -d '\r\n')
  [ -n "$IP" ] || { echo "khong lay duoc IP server"; exit 3; }
  D image inspect "$IMG" >/dev/null 2>&1 || { echo "chua co image: chay build"; exit 3; }
  W test -f "$CACHE/versions/26.4.1/26.4.1.jar" || { echo "chua tai client: chay tai"; exit 3; }
  rm -rf "$OUTW"; mkdir -p "$OUTW"
  W bash -c 'rm -rf "/opt/thu/$1-client"; mkdir -p "/opt/thu/$1-client/game" "/opt/thu/$1-client/out"' _ "$T"
  W python3 "$V/tools/thu_client.py" giainen "$(W wslpath -a "$(cygpath -ma "$GOI")")" "$GAME" || exit 1
  for k in $LOAI; do W bash -c 'find "$1/mods" -maxdepth 1 -iname "*$2*" -print -delete' _ "$GAME" "$k"; done
  [ -n "${OPTIONS:-}" ] && W cp "$(W wslpath -a "$(cygpath -ma "$OPTIONS")")" "$GAME/options.txt"
  local MOUNT=()
  [ -n "${GOIJSON:-}" ] && MOUNT=(-v "$(W wslpath -a "$(cygpath -ma "$GOIJSON")"):/goi:ro")
  # chờ chỗ: <2 container nhãn mcthu và đủ RAM trống
  for i in $(seq 1 ${CHO:-270}); do  # mỗi 2 giây một lần: chỗ trống giữa hai lượt của lượt chạy khác chỉ kéo dài vài giây
    if W mkdir /tmp/thu.khoa 2>/dev/null; then
      if [ "$(D ps -q --filter label=mcthu | wc -l)" -lt 2 ] && [ "$(W awk '/MemAvailable/{print int($2/1024)}' /proc/meminfo | tr -d '\r')" -ge 5500 ]; then OK=1; break; fi
      W rmdir /tmp/thu.khoa
    fi
    ngu 2
  done
  [ "${OK:-0}" = 1 ] || { echo "het cho/het RAM, goi lai sau"; exit 75; }
  D rm -f -v "mcthu-$T" >/dev/null 2>&1
  D run -d --name "mcthu-$T" --label mcthu --memory "${MEM:-5g}" --memory-swap "${MEM:-5g}" --cpus 4 --entrypoint bash \
    -e TARGET="$IP:25565" -e TEN="ThuClient" -e RAM="$RAM" -e DQ="${DQ:-0}" -e SDL_VIDEO_FORCE_EGL="${EGL:-0}" \
    -v "$CACHE:/cache" -v "$GAME:/game" -v "$OUT:/out" -v "$V/tools:/tools:ro" "${MOUNT[@]}" "$IMG" /tools/thu_client.sh _trong >/dev/null
  W rmdir /tmp/thu.khoa
  echo "client chay, server $IP:25565, DQ=${DQ:-0}, $(W bash -c 'ls "$1/mods" | wc -l' _ "$GAME") jar trong mods, ram $RAM"
}

case "$CMD" in
build)
  # Cùng nền với server (Ubuntu 24.04 + Temurin 25) cho khỏi tải thêm; thêm Xvfb + Mesa (GL llvmpipe, Vulkan lavapipe) + công cụ chụp ảnh
  printf '%s\n' 'FROM itzg/minecraft-server:java25' \
    'RUN apt-get update && apt-get install -y --no-install-recommends xvfb x11-utils xdotool imagemagick procps pciutils mesa-utils vulkan-tools libgl1 libglx-mesa0 libgl1-mesa-dri libegl1 libvulkan1 mesa-vulkan-drivers libx11-6 libxext6 libxrandr2 libxcursor1 libxi6 libxinerama1 libxxf86vm1 libxkbcommon0 libxfixes3 libxrender1 libopenal1 fonts-dejavu-core && rm -rf /var/lib/apt/lists/*' \
    'ENTRYPOINT []' | W docker build -q -t "$IMG" -;;
tai) W python3 "$V/tools/thu_client.py" tai "$CACHE";;
khoi) khoi "${3:?}" "${4:-4G}";;
anh) mkdir -p "$OUTW"; anh "${3:?}";;
bam) D exec -e DISPLAY=:99 "mcthu-$T" xdotool mousemove "${3:?}" "${4:?}" click 1;;
gom) gom "${3:?}";;
doi) for i in $(seq 1 54); do W test -f "$OUT/t0" && { echo "client $T da chay java"; exit 0; }; ngu 10; done; echo "client $T chua chay"; exit 75;;
cho) for i in $(seq 1 54); do SLOG "${3:?}" | grep -q "Done (" && { echo "server $3 san sang"; exit 0; }; ngu 10; done; echo "server $3 chua san sang"; exit 75;;
down) D rm -f -v "mcthu-$T" >/dev/null 2>&1; W bash -c 'rm -rf "/opt/thu/${1:?}-client"' _ "$T"; echo "da tat client $T";;
chay)
  S=${3:?}; PHUT=${4:-3}; RAM=${5:-4G}
  khoi "$S" "$RAM" || exit $?
  # 1) chờ vào được thế giới (tối đa 10 phút)
  VAO=0
  for i in $(seq 1 150); do
    SLOG "$S" | grep -q "ThuClient joined the game" && { VAO=1; break; }
    CHAY || break
    ngu 4
  done
  t0=$(W cat "$OUT/t0" | tr -d '\r\n'); now=$(W date +%s | tr -d '\r\n')
  echo "vao the gioi: $VAO sau $((now - t0)) giay ke tu luc bat java"
  if [ "$VAO" = 1 ]; then
    ngu 30; anh anh1
    # 2) đứng yên đủ số phút, lấy mẫu RAM mỗi 15 giây
    echo "giay,rss_mb,hwm_mb" > "$OUTW/rss.csv"
    for i in $(seq 1 $((PHUT * 4))); do
      D exec "mcthu-$T" /tools/thu_client.sh _rss >> "$OUTW/rss.csv" 2>/dev/null
      CHAY || break
      ngu 15
    done
    CHAY && anh anh2
  fi
  SONG=0; CHAY && SONG=1
  gom "$S"
  { echo "client con song sau ${PHUT} phut: $SONG (1 = con)"; echo "vao the gioi: $VAO"
    echo "so dong server ghi roi-ket-noi: $(grep -c 'ThuClient lost connection\|ThuClient left the game' "$OUTW/server.log")"
    tail -n 1 "$OUTW/rss.csv" 2>/dev/null | sed 's/^/rss cuoi (giay,rss_mb,hwm_mb): /'; cat "$OUTW/docker-stats.txt"; } | tee "$OUTW/tom-tat.txt"
  # trả chỗ cho lượt chạy khác
  D rm -f -v "mcthu-$T" >/dev/null 2>&1; echo "da tat container client (thu muc tam /opt/thu/$T-client con lai de xem; 'down' de xoa)";;
*) echo "khong ro lenh"; exit 2;;
esac
