#!/bin/bash
# Chạy TRONG máy thử đã dong_bo.sh: client Minecraft thật đi qua đường hầm mạng xấu. Cần /tmp/ham_xau.cjs (cách dựng ở đầu tools/thu_ham/ham_xau.ts).
#   mang_xau.sh chunk     kiểu đường hầm cũ, [KB=300] bóp băng thông, bay 33 khối/giây ra đất mới: so công tắc toiuu.nhipchunk tắt và bật, hai lượt xen kẽ
#   mang_xau.sh noilai    kiểu mới: kẹt kết nối, mất mạng 40 giây, cắt ngang; người chơi phải còn trong game
TEN=KiemTraDQ; H=http://127.0.0.1:8767; V=/opt/client/vao
h(){ curl -s "$H$1"; }
con(){ sv.sh r list | grep -q $TEN && echo "con trong game" || echo "DA ROT"; }
command -v node >/dev/null || { apt-get update -q; apt-get install -y -q --no-install-recommends nodejs; } > /tmp/apt-node.log 2>&1
node --version || { tail -5 /tmp/apt-node.log; exit 1; }
vao(){ # <cu|moi>
  client.sh tat; pkill -f ham_xau.cjs; sleep 1
  setsid nohup node /tmp/ham_xau.cjs $1 > /tmp/ham-$1.log 2>&1 < /dev/null &
  mkdir -p $V/them; touch $V/nhu-that; echo the-darkness > $V/bot.txt; rm -f $V/them/the-darkness*; cp /mods/the-darkness*.jar $V/them/
  client.sh chay $TEN | tail -12
  sv.sh r "gamemode creative $TEN" "effect give $TEN minecraft:resistance infinite 4 true" "time set noon" > /dev/null
}
bay(){ # <x> <z> <giây>
  local t0=$(date +%s%N) t
  while t=$(( ($(date +%s%N) - t0) / 1000000 )); [ $t -lt $(($3 * 1000)) ]; do sv.sh r "tp $TEN $(($1 + 33 * t / 1000)) 200 $2" > /dev/null; sleep 0.2; done
}
case "${1:-}" in
chunk) vao cu; [ "$(con)" = "con trong game" ] || exit 4
  for luot in 1 2; do for ct in tat bat; do
    sv.sh r "congtac toiuu.nhipchunk $ct" > /dev/null; h "/tocdo?kb=0" > /dev/null
    n=$((n + 1)); X=60000; Z=$((60000 + n * 1500))
    sv.sh r "tp $TEN $X 200 $Z" > /dev/null; sleep 25
    h "/tocdo?kb=${2:-300}" > /dev/null; h /so > /dev/null; bay $X $Z 45
    echo "luot $luot nhipchunk $ct: $(h /so) | $(con)"
    h "/tocdo?kb=0" > /dev/null; sleep 8
  done; done;;
noilai) vao moi; [ "$(con)" = "con trong game" ] || exit 4
  h /kep; sleep 50; echo "ket noi kep 50 giay: $(con)"
  h "/mat?giay=40"; sleep 65; echo "mat mang 40 giay: $(con)"
  for i in 1 2 3; do h /cat > /dev/null; sleep 5; done; echo "cat ngang 3 lan: $(con)"
  grep -h 'noi lai\|mat lien lac' /opt/client/java.log | tail -8;;
*) sed -n 3,4p "$0"; exit 2;;
esac
grep -E "$TEN.*(lost connection|Disconnecting)" /data/ra.log | tail -4 | sed 's/\x1b\[[0-9;]*m//g' | cut -c1-200
for f in /tmp/ham-*.log; do tail -n 4 $f | cut -c1-200; done
