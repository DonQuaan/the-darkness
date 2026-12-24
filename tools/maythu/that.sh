#!/bin/bash
# Client thật với gói tải từ files.example.com, vào thẳng example.com qua đường hầm thật. Chạy TRONG máy thử (standard-3 là đủ), cần client.sh và thu_client.py ở /opt/client:
#   for f in client.sh:maythu/client.sh thu_client.py:thu_client.py; do tools/maythu.sh day h5 tools/${f#*:} /opt/client/${f%%:*}; done; tools/maythu.sh day h5 tools/maythu/that.sh /tmp/that.sh
#   tools/maythu.sh chay h5 'URL_HAM=wss://your-game-worker.your-subdomain.workers.dev.invalid/play bash /tmp/that.sh KiemTraDQ' 900
sed -i "s#http://\(archive\|security\).ubuntu.com#http://azure.archive.ubuntu.com#g" /etc/apt/sources.list /etc/apt/sources.list.d/* 2>/dev/null
sed '/^case "\${1:-}" in/,$d' /opt/client/client.sh > /opt/client/ham.sh; . /opt/client/ham.sh
TEN=$1; XMX=${2:-4G}; echo "$TEN" > $C/ten; mkdir -p $V; rm -rf $V/*
dung || exit 1; tat; chuan_bi || exit 1; moc "client co $(ls $G/mods/*.jar | wc -l) jar: $(ls $G/mods | grep -E 'duongham|immersive' | tr '\n' ' ')"
Xvfb :99 -screen 0 1280x720x24 +extension GLX +render -noreset -nolisten tcp > $C/xvfb.log 2>&1 < /dev/null &
for i in $(seq 1 50); do xdpyinfo >/dev/null 2>&1 && break; sleep 0.2; done
export DUONGHAM_URL=$URL_HAM
mapfile -d '' ARGS < <(XMS=1G python3 $C/thu_client.py lenh $CACHE $G example.com "$TEN" "$XMX")
( cd $G && MALLOC_ARENA_MAX=2 SDL_VIDEO_FORCE_EGL=1 LIBGL_ALWAYS_SOFTWARE=1 LP_NUM_THREADS=4 MESA_SHADER_CACHE_DIR=$CACHE/mesa exec setsid nohup "${ARGS[@]}" > $C/java.log 2>&1 < /dev/null ) &
for i in $(seq 1 120); do
  sleep 4
  crash && { echo CRASH; head -30 $G/crash-reports/*.txt; exit 5; }
  pgrep -f KnotClient > /dev/null || { echo "client thoat"; tail -20 $C/java.log | cut -c1-300; exit 5; }
  grep -qE 'disconnected with reason' $G/logs/latest.log 2>/dev/null && { grep -E 'disconnected' $G/logs/latest.log | cut -c1-400; exit 4; }
  grep -qE 'joined the game|Loaded [0-9]+ advancements' $G/logs/latest.log 2>/dev/null && { moc "da vao"; break; }
done
sleep 25; moc "$(tail -3 $G/logs/latest.log | cut -c1-200)"
