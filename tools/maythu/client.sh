#!/bin/bash
# Chạy TRONG container máy thử (đẩy vào /opt/client/ cùng thu_client.py): client Minecraft thật trên Xvfb + llvmpipe, vào server thử localhost:25565.
#   client.sh dung                cài gói, tải client chính thức + Fabric vào /opt/cache
#   client.sh chay <tên>          đọc /opt/client/vao/{goi.zip|goi.tar|goi.mrpack, them/*.jar, url.txt, bot.txt, lai-server,
#                                 options.txt|options.mrpack, cauhinh.tar, nhu-that, tu-kiem, giu, ram, jvm}
#   client.sh anh | bam <x> <y> | phim <phím|go:chữ>... | log | tat
#   client.sh nho                 bộ nhớ của client: đỉnh heap trong gc.log, heap còn sống sau GC đầy đủ, RSS
# Mã thoát của "chay": 0 vào được thế giới | 1 lỗi chuẩn bị | 3 server không lên | 4 bị đá/mất nối | 5 crash hoặc client thoát | 6 quá giờ
set -u
while IFS= read -r -d '' e; do case $e in PATH=*|JAVA_HOME=*) export "$e";; esac; done < /proc/1/environ
export DISPLAY=:99
export LC_ALL=C.UTF-8   # locale POSIX thì Java không đọc được tên tệp có dấu §, gói hình bị coi là mất
C=/opt/client; CACHE=/opt/cache; G=$C/game; V=$C/vao
GOI_URL=https://pack.example.com/mods-cho-ban-be.zip
T0=$(date +%s)
moc(){ echo "[$(( $(date +%s) - T0 ))s] $*"; }

cai_goi(){
  command -v xdotool >/dev/null && command -v Xvfb >/dev/null && command -v import >/dev/null && command -v python3 >/dev/null && dpkg -s libegl-mesa0 >/dev/null 2>&1 && return 0
  export DEBIAN_FRONTEND=noninteractive
  { apt-get update -q && apt-get install -y -q --no-install-recommends python3 ca-certificates curl jq unzip xvfb x11-utils xdotool imagemagick procps pciutils mesa-utils libgl1 libglx-mesa0 libgl1-mesa-dri libegl1 libegl-mesa0 libvulkan1 mesa-vulkan-drivers libx11-6 libxext6 libxrandr2 libxcursor1 libxi6 libxinerama1 libxxf86vm1 libxkbcommon0 libxfixes3 libxrender1 libopenal1 fonts-dejavu-core; } > /tmp/apt.log 2>&1 || { tail -15 /tmp/apt.log; return 1; }
  moc "da cai goi"
}
# tải lại chỉ khi bản trên mạng mới hơn
tai_goi(){
  mkdir -p $CACHE
  # tên miền cũ còn trả tệp (không chuyển hướng) cho bộ cài đã phát: dùng làm đường dự phòng
  curl -fsSL -R -z $CACHE/goi.zip -o $CACHE/goi.zip.moi $GOI_URL || curl -fsSL -R -z $CACHE/goi.zip -o $CACHE/goi.zip.moi ${GOI_URL/the-darkness./download.} || { echo "khong tai duoc $GOI_URL"; return 1; }
  [ -s $CACHE/goi.zip.moi ] && mv $CACHE/goi.zip.moi $CACHE/goi.zip
  rm -f $CACHE/goi.zip.moi; [ -s $CACHE/goi.zip ]
}
tai_client(){ [ -f $CACHE/.xong ] && return 0; python3 $C/thu_client.py tai $CACHE && touch $CACHE/.xong && moc "da tai client"; }
dung(){
  cai_goi || return 1
  [ -f $CACHE/.xong ] && [ -f $CACHE/goi.zip ] && return 0
  tai_client & local a=$!
  tai_goi & local b=$!
  wait $a; local ra=$?; wait $b && [ $ra = 0 ]
}

tat(){ pkill -9 -f KnotClient; pkill -9 Xvfb; pkill -9 -f 'thu_client.py relay'; rm -f /tmp/.X99-lock; return 0; }

# options.txt nằm trong .mrpack (tệp .mrpack, hoặc .zip chứa nó): đúng cái người cài mới nhận, gói hình bật sẵn
options_goi(){
  python3 - "$1" "$2" <<'PY'
import io, sys, zipfile
z = zipfile.ZipFile(sys.argv[1])
n = next((n for n in z.namelist() if n.endswith('.mrpack')), None)
if n: z = zipfile.ZipFile(io.BytesIO(z.read(n)))
if 'overrides/options.txt' in z.namelist():
    open(sys.argv[2], 'wb').write(z.read('overrides/options.txt'))
PY
}

chuan_bi(){
  # giu: chạy tiếp trên game của lần trước (options.txt, config) như người chơi mở lại
  local giu=/tmp/giu-game; rm -rf $giu
  if [ -f $V/giu ] && [ -f $G/options.txt ]; then mkdir -p $giu && cp -r $G/options.txt $G/config $giu/ || return 1; fi
  rm -rf $G; mkdir -p $G/logs $G/mods
  if [ -f $V/goi.tar ]; then tar -xf $V/goi.tar -C $G/mods || return 1
  else
    local z=$V/goi.zip
    [ -f $z ] || z=$V/goi.mrpack
    [ -f $z ] || { tai_goi || return 1; z=$CACHE/goi.zip; }
    python3 $C/thu_client.py giainen $z $G || return 1
  fi
  local k u f
  if [ -f $V/bot.txt ]; then
    while read -r k; do [ -n "$k" ] && find $G/mods -maxdepth 1 -iname "*$k*" -printf 'bot %f\n' -delete; done < $V/bot.txt
  fi
  if ls $V/them/*.jar >/dev/null 2>&1; then cp $V/them/*.jar $G/mods/ || return 1; fi
  if [ -f $V/url.txt ]; then
    while read -r u; do
      [ -n "$u" ] || continue
      [[ "$u" == https://cdn.modrinth.com/*.jar ]] || { echo "chi nhan URL https://cdn.modrinth.com/...jar: $u"; return 1; }
      f=$(python3 -c 'import sys,urllib.parse as p;print(p.unquote(sys.argv[1].rsplit("/",1)[1]).replace("/","_"))' "$u")
      curl -fsSL -o "$G/mods/$f" "$u" || { echo "khong tai duoc $u"; return 1; }
      echo "them $f"
    done < $V/url.txt
  fi
  if [ -f $V/cauhinh.tar ]; then mkdir -p $G/config && tar -xf $V/cauhinh.tar -C $G/config || return 1; fi
  rm -f $G/options.txt
  if [ -d $giu ]; then rm -rf $G/config; cp -r $giu/. $G/
  elif [ -f $V/options.txt ]; then cp $V/options.txt $G/options.txt
  elif [ -f $V/options.mrpack ]; then options_goi $V/options.mrpack $G/options.txt
  elif [ -n "${z:-}" ]; then options_goi "$z" $G/options.txt
  fi
  touch $G/options.txt; sed -i -e '$a\' $G/options.txt
  # không có các dòng này client kẹt ở màn chào; tệp đã ghi dòng nào thì giữ dòng đó
  local d
  for d in onboardAccessibility:false skipMultiplayerWarning:true pauseOnLostFocus:false tutorialStep:none joinedFirstServer:true guiScale:2 renderDistance:6; do
    grep -q "^${d%%:*}:" $G/options.txt || echo "$d" >> $G/options.txt
  done
  grep '^resourcePacks:' $G/options.txt | cut -c1-300
}

SL(){ sed 's/\x1b\[[0-9;]*m//g' /data/ra.log; }
ly_do(){
  SL | tail -n +$((${dong0:-0} + 1)) | grep -E "$TEN.*(lost connection|Disconnecting)|Disconnecting .*$TEN" | tail -3 | cut -c1-400 | sed 's/^/server: /'
  grep -hE 'disconnected with reason|Disconnected from server|Failed to connect|Connection (refused|lost)|Incompatible mods|requires .* which is missing|[Uu]nknown registry|[Mm]ismatch' $G/logs/latest.log $C/java.log 2>/dev/null | sort -u | head -8 | cut -c1-400 | sed 's/^/client: /'
}
crash(){ ls $G/crash-reports/*.txt >/dev/null 2>&1; }
ket(){  # <mã> <câu>
  local ma=$1 cau=$2 f
  ly_do
  if crash; then ma=5; f=$(ls -t $G/crash-reports/*.txt | head -1); echo "CRASH REPORT: $f"; grep -m1 -A6 '^Description' "$f"; fi
  [ "$ma" = 0 ] || { echo "--- cuoi log client"; grep -E '/(ERROR|FATAL)\]|Exception' $C/java.log | tail -8 | cut -c1-300; }
  if [ -s $C/hud/fps ]; then echo "fps llvmpipe (tham khao, TB 20 mau cuoi): $(tail -20 $C/hud/fps | awk '{s+=$1}END{printf "%.1f",s/NR}')"; fi
  echo "RAM may: $(free -m | awk '/^Mem/{print $3"/"$2" MB"}'), $(grep '^oom_kill ' /sys/fs/cgroup/memory.events)"
  moc "KET QUA ($ma): $cau"; exit "$ma"
}

chay(){
  TEN=$1
  dung || exit 1
  echo "$TEN" > $C/ten
  tat
  # rcon-cli trả mã 0 cả khi không có server: phải đọc câu trả lời
  if [ -f $V/lai-server ] || ! { grep -qs 'Done (' /data/ra.log && sv.sh r list 2>&1 | grep -q 'players online'; }; then
    # 3G chứ không 5G: đo 23/12, server 5G (RSS 6,3 GB) + client 4G (6,1 GB) lấp kín 12 GiB, máy treo
    sv.sh bat that 3G || exit 3
  fi
  moc "server san sang"
  chuan_bi || exit 1
  moc "client co $(ls $G/mods/*.jar | wc -l) jar"
  Xvfb :99 -screen 0 1280x720x24 +extension GLX +render -noreset -nolisten tcp > $C/xvfb.log 2>&1 < /dev/null &
  for _ in $(seq 1 50); do xdpyinfo >/dev/null 2>&1 && break; sleep 0.2; done
  rm -rf $C/hud; mkdir -p $C/hud
  local ARGS vao=0 pid
  # nhu-that: client nối example.com như ngoài đời, mod đường hầm đi qua relay cục bộ thay cho Worker
  local DC=localhost:25565
  if [ -f $V/nhu-that ]; then
    DC=example.com; export DUONGHAM_URL=ws://127.0.0.1:8765/play
    setsid nohup python3 $C/thu_client.py relay 8765 127.0.0.1:25565 > $C/relay.log 2>&1 < /dev/null &
  fi
  # máy 12 GiB đã có server ~6,4 GB: client không giữ sẵn đủ 4G, nếu không bị OOM killer
  # ram: -Xmx của client (mặc định 4G); jvm: cờ JVM thêm
  mapfile -d '' ARGS < <(XMS=1G JVM_THEM="$(cat $V/jvm 2>/dev/null)" python3 $C/thu_client.py lenh $CACHE $G $DC "$TEN" "$(cat $V/ram 2>/dev/null || echo 4G)")
  [ -f $V/tu-kiem ] && export JAVA_TOOL_OPTIONS=-Dduongham.tukiem=true
  dong0=$(wc -l < /data/ra.log); echo "$dong0" > $C/dong0
  # SDL dùng EGL: với GLX, SDL trên Xvfb báo "Couldn't find matching GLX visual"
  ( cd $G && MALLOC_ARENA_MAX=2 SDL_VIDEO_FORCE_EGL=1 LIBGL_ALWAYS_SOFTWARE=1 LP_NUM_THREADS=4 MESA_SHADER_CACHE_DIR=$CACHE/mesa GALLIUM_HUD=fps GALLIUM_HUD_VISIBLE=false GALLIUM_HUD_DUMP_DIR=$C/hud \
      exec setsid nohup "${ARGS[@]}" > $C/java.log 2>&1 < /dev/null ) &
  pid=$!
  moi(){ tail -n +$((dong0 + 1)) /data/ra.log; }
  hong(){
    kill -0 $pid 2>/dev/null || ket 5 "client thoat"
    crash && ket 5 "client crash"
    grep -qs 'Failed to create window' $G/logs/latest.log && ket 5 "khong tao duoc cua so game"
    grep -qE 'disconnected with reason|Incompatible mods found' $G/logs/latest.log $C/java.log 2>/dev/null && ket 4 "bi da / khong vao duoc"
    moi | grep -qE "$TEN.*lost connection|Disconnecting .*$TEN" && ket 4 "server ngat ket noi"
  }
  for _ in $(seq 1 200); do
    moi | grep -q "$TEN joined the game" && { vao=1; break; }
    hong; sleep 3
  done
  [ $vao = 1 ] || ket 6 "qua 10 phut chua vao duoc"
  moc "server ghi $TEN joined the game; doi 40 giay cho ve canh"
  for _ in $(seq 1 8); do sleep 5; hong; done
  ket 0 "VAO DUOC THE GIOI"
}

case "${1:-}" in
dung) dung || exit 1; moc "dung xong: goi mod $(du -h $CACHE/goi.zip | cut -f1), cache $(du -sh $CACHE | cut -f1)";;
chay) chay "${2:?}";;
anh) import -window root /tmp/anh.png;;
bam) xdotool mousemove "${2:?}" "${3:?}" click 1;;
phim) shift; for k in "$@"; do case $k in go:*) xdotool type --delay 40 "${k#go:}";; *) xdotool key "$k";; esac || exit 1; sleep 0.3; done;;
log)
  TEN=$(cat $C/ten 2>/dev/null || echo Bot1); dong0=$(cat $C/dong0 2>/dev/null || echo 0)
  pgrep -f KnotClient >/dev/null && echo "client: dang chay" || echo "client: khong chay"
  ly_do
  echo "--- loi client"; grep -E '/(ERROR|FATAL)\]' $G/logs/latest.log | tail -15 | cut -c1-300
  crash && { echo "--- crash"; head -30 "$(ls -t $G/crash-reports/*.txt | head -1)"; }
  echo "--- loi server"; sv.sh loi 10;;
nho)  # image chỉ có JRE (không có jcmd): đọc gc.log
  p=$(pgrep -f KnotClient | head -1)
  echo "OutOfMemoryError: $(cat $G/logs/latest.log $C/java.log 2>/dev/null | grep -c OutOfMemoryError)"
  python3 - $G/gc.log <<'PY'
import re, sys
r = []
for l in open(sys.argv[1], errors="replace"):
    m = re.search(r"\[([\d.]+)s\].*?GC\(\d+\) (.*?) (\d+)M->(\d+)M\((\d+)M\)", l)
    if m:
        r.append((float(m[1]), m[2], int(m[3]), int(m[4]), int(m[5])))
if r:
    nap = [x for x in r if x[0] < 120]
    song = [x[3] for x in r if "Remark" in x[1] or "Full" in x[1]]
    sau = [x[3] for x in r if x[0] > r[-1][0] - 120]
    print(f"gc.log ({r[-1][0]:.0f}s): dinh heap luc nap {max((x[2] for x in nap), default=0)} MB, con song cao nhat sau remark/full {max(song, default=0)} MB, "
          f"trong game 2 phut cuoi {min(sau)}-{max(sau)} MB, dinh ca lan {max(x[2] for x in r)} MB, cam ket toi da {max(x[4] for x in r)} MB, {sum('Full' in x[1] for x in r)} full GC")
PY
  [ -n "$p" ] && { grep -E '^Vm(RSS|HWM)' /proc/$p/status | tr '\n' ' '; echo; } || echo "client khong chay";;
tat) tat; echo "da tat client";;
*) sed -n 2,6p "$0"; exit 2;;
esac
