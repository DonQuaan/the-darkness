#!/bin/bash
# khởi động lại game trong cùng container rồi xem còn rác không
cd "$(dirname "$0")/../.."
R(){ echo "> $1"; bash tools/thu.sh rcon phuphep "$1" | cut -c1-260; }
R "forceload add 200 200"
R "summon marker 200 241 200 {Tags:[\"dq.tam\"]}"
R "scoreboard players set NguoiThu dq.hoi.niet 123456"
n0=$(bash tools/thu.sh log phuphep 2>&1 | grep -c "Done (")
R "stop"
n=0; for i in $(seq 1 60); do n=$(bash tools/thu.sh log phuphep 2>&1 | grep -c "Done ("); [ "$n" -gt "$n0" ] && break; python -I -c "import time;time.sleep(4)"; done; echo "so lan len: $n0 -> $n"
python -I -c "import time;time.sleep(5)"
R "scoreboard players get NguoiThu dq.hoi.niet"
R "execute if entity @e[type=marker,tag=dq.tam]"
R "execute if entity @e[tag=dq.toi]"
R "bossbar list"
R "tick query"
R "datapack list enabled"
R "reload"
R "scoreboard objectives list"
bash tools/thu.sh log phuphep 2>&1 | grep -aE "dq:|phuphep" | grep -iE "error|warn|fail|could" | head
