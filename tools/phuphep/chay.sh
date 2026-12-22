#!/bin/bash
# bật server thử, chạy lệnh tự kiểm, chờ xong, in kết quả; KHÔNG tự tắt
cd "$(dirname "$0")/../.."
A=tools/phuphep; T="bash tools/thu.sh"; export THU_MODS=server-mods-moi; rm -f $A/log.txt
if [ "${1:-}" != lai ]; then
  for l in 1 2 3 4; do
    $T up phuphep moi $A/modthu/dist > $A/up.log 2>&1; m=$?
    grep -q "Done (" $A/up.log && break
    echo "lan $l khong len duoc (ma $m)"; tail -3 $A/up.log | cut -c1-250; [ $l = 4 ] && exit 1
    python -I -c "import time;time.sleep(15)"
  done
fi
$T rcon phuphep "dq-tukiem-phep${LOC:+ $LOC}"
for i in $(seq 1 170); do $T log phuphep > $A/log.txt 2>&1; grep -qaE "XONG:|unexpected exception" $A/log.txt && break; python -I -c "import time;time.sleep(3)"; done
grep -aE ": (HONG|DAT |ERROR|  mod|dao that|chuy|BANG)|XONG|unexpected" $A/log.txt | sed 's/^.*\]: //' | cut -c1-900
