#!/bin/bash
# chờ chỗ trống rồi chạy chay.sh và lai.sh; tối đa ~2 giờ
cd "$(dirname "$0")"; export MSYS_NO_PATHCONV=1
for v in $(seq 1 40); do
  for i in $(seq 1 200); do [ -z "$(wsl.exe -d Ubuntu-24.04 -u root -e docker ps -q --filter label=mcthu)" ] && break; python -I -c "import time;time.sleep(1.5)"; done
  rm -f log.txt
  THU_MODS=server-mods-moi bash ../../tools/thu.sh up phuphep moi modthu/dist > up.log 2>&1; m=$?
  grep -q "Done (" up.log && { bash chay.sh lai; exit; }
  echo "lan $v chua len (ma $m): $(tail -1 up.log | cut -c1-200)"
  [ $m = 75 ] || exit 1
done
