#!/bin/bash
# Chạy TRONG container máy thử (đẩy vào /opt/sv.sh). Bật server y như bản thật: cùng entry.sh, mod, datapack, cờ JVM; thêm Carpet để có người chơi giả.
#   sv.sh bat <that|phang|trong> [RAM]   that = thế giới mới cùng hạt giống với server thật; phang = siêu phẳng; trong = hư không (chỉ một bệ đá)
#   sv.sh r "<lệnh>" ["<lệnh>"...]       gửi lệnh, mỗi lệnh in một dòng trả lời
#   sv.sh doi                            đợi tới lúc sẵn sàng (tối đa 5 phút)   |  sv.sh loi  xem lỗi trong log  |  sv.sh tat
# Người giả Carpet bị Nycto/StrawberryLib đá vì "client thiếu mod": đẩy tools/litematic/thu.py thành /opt/thu.py trước khi bat, lúc bat sẽ tự vá jar
# trong /mods (chỉ máy thử, không gỡ mod). Bộ duan: sv.sh r dqduan-tukiem (lúc chưa ai online), sau đó sv.sh r "player A spawn at 0 100 0", "dqduan-thu <việc>", "dqduan-xem A".
set -u
case "$1" in
bat)
  sv.sh tat >/dev/null 2>&1; rm -rf /data; mkdir -p /data
  if ! ls /mods/fabric-carpet* >/dev/null 2>&1; then
    read -r u h f < <(curl -s 'https://api.modrinth.com/v2/project/carpet/version?game_versions=%5B%2226.4.1%22%5D&loaders=%5B%22fabric%22%5D' | jq -r '.[0].files[0] | "\(.url) \(.hashes.sha512) \(.filename)"')
    curl -s -o "/tmp/$f" "$u" && echo "$h  /tmp/$f" | sha512sum -c --quiet && mv "/tmp/$f" /mods/ || { echo "khong tai duoc Carpet"; exit 1; }
  fi
  case "$2" in
  that) W=(SEED=0);;
  phang) W=(LEVEL_TYPE=minecraft:flat SEED=1);;
  trong) W=(LEVEL_TYPE=minecraft:flat SEED=1 'GENERATOR_SETTINGS={"biome":"minecraft:plains","layers":[],"structure_overrides":[]}');;
  *) echo "that | phang | trong"; exit 2;;
  esac
  if [ -f /opt/thu.py ]; then python3 -I /opt/thu.py __va__ || exit 1; fi
  mkdir -p /data/world # có sẵn thư mục thì entry.sh không chép thế giới mẫu
  mapfile -d '' -t GOC < /proc/1/environ # exec không mang theo ENV của image
  env -i "${GOC[@]}" "${W[@]}" EULA=TRUE MEMORY="${3:-8G}" INIT_MEMORY="${3:-8G}" DIFFICULTY=hard MAX_PLAYERS=20 KEEP_INVENTORY=true BRIDGE_TOKEN=local-test-token-000000 \
    RCON_PASSWORD=thu OPS= MAX_TICK_TIME=-1 setsid nohup /opt/entry.sh > /data/ra.log 2>&1 < /dev/null &
  sv.sh doi;;
doi) for _ in $(seq 1 150); do grep -q 'Done (' /data/ra.log 2>/dev/null && { grep -o 'Done ([^)]*)' /data/ra.log | tail -1; exit 0; }; grep -qE 'lan 3$|Incompatible mods' /data/ra.log 2>/dev/null && break; sleep 2; done; echo "CHUA LEN"; tail -15 /data/ra.log; exit 1;;
r) shift; for c in "$@"; do rcon-cli --password thu "$c" | sed 's/\x1b\[[0-9;]*m//g'; done;;
loi) grep -E '/(ERROR|FATAL)\]' /data/ra.log | grep -vE 'true_ending:other/enter_portal|Tried to get pref item' | tail -"${2:-20}" | cut -c1-300;;
tat) pkill -9 -f entry.sh; pkill -9 java; pkill -9 mc-monitor; sleep 1; echo "da tat";;
*) sed -n 2,9p "$0"; exit 2;;
esac
