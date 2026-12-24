#!/bin/bash
# Chạy TRONG máy thử (đẩy vào /usr/local/bin/bots.sh): người chơi giả (Carpet) và số đo tải.
#   bots.sh sinh <n> <cách nhau>   n người chơi sinh tồn, bất tử, rải quanh gốc toạ độ
#   bots.sh di <n> | dung <n>      cùng chạy về một hướng (sinh chunk mới) | đứng lại
#   bots.sh kich <n> <cách nhau> <dem|mau>   kịch bản chuẩn để so trước/sau: đêm thường hoặc đêm trăng máu, 90 giây rồi đo + soi CPU
#   bots.sh do <giây> <nhãn>       đợi rồi in mspt (50/95/99 %), heap, số entity, CPU
set -u
r() { sv.sh r "$@"; }
case "$1" in
sinh)
  for i in $(seq 1 "$2"); do r "player Bot$i spawn at $(((i % 4) * $3)) 200 $(((i / 4) * $3)) facing 0 0 in minecraft:overworld in survival"; done
  sleep 6
  for i in $(seq 1 "$2"); do r "effect give Bot$i minecraft:resistance infinite 4 true" "effect give Bot$i minecraft:slow_falling infinite 0 true" "effect give Bot$i minecraft:saturation infinite 0 true"; done | tail -1
  r "spreadplayers 0 0 $3 $(($3 * 3)) false @a" "time set 14000" "list";;
di) for i in $(seq 1 "$2"); do r "player Bot$i sprint" "player Bot$i move forward" "player Bot$i jump continuous"; done | tail -1;;
dung) for i in $(seq 1 "$2"); do r "player Bot$i stop"; done | tail -1;;
do)
  sleep "$2"; echo "== $3"; r "tick query" | tail -1; r "execute if entity @e" | tail -1
  p=$(pgrep -x java | head -1)
  jstat -gc "$p" 2>/dev/null | awk 'NR==1{for(i=1;i<=NF;i++)c[$i]=i} NR==2{printf "heap dung %.0f MB, GC tre %s lan %.2fs, GC day %s lan\n",($c["S0U"]+$c["S1U"]+$c["EU"]+$c["OU"])/1024,$c["YGC"],$c["YGCT"],$c["FGC"]}'
  top -b -n2 -d1 -p "$p" | awk '/java/{v="cpu "$9"% ram "$10"%"} END{print v}';;
kich)
  bots.sh sinh "$2" "$3" | tail -1
  if [ "$4" = dem ]; then r "time set 38000"; fi # đêm ngày 0 là trăng máu, đêm ngày 1 là đêm thường
  bots.sh do 90 "$2 nguoi, cach $3, $4"; bots.sh do 20 "lan 2"; soi.sh thucthe; soi.sh cpu 20;;
*) sed -n 2,7p "$0"; exit 2;;
esac
