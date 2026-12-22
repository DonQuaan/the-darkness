#!/bin/bash
# chép datapack + mod thử mới nhất vào container đang chạy rồi bật lại trọn container (entry.sh chép datapack vào thế giới); so từng tệp cho chắc
cd "$(dirname "$0")/../.."; export MSYS_NO_PATHCONV=1
W(){ wsl.exe -d Ubuntu-24.04 -u root -e "$@"; }
V="$(W wslpath -a "$(cygpath -m "$PWD")" | tr -d '\r')"
W bash -c 'rm -rf /opt/thu/phuphep/datapacks/phuphep && cp -r "$1/datapacks/phuphep" /opt/thu/phuphep/datapacks/ && cp "$1"/tools/phuphep/modthu/dist/*.jar /opt/thu/phuphep/mods/' _ "$V"
n0=$(bash tools/thu.sh log phuphep 2>&1 | grep -c "Done (")
bash tools/thu.sh rcon phuphep "save-all flush" | head -2; W docker restart -t 1 thu-phuphep
for i in $(seq 1 80); do n=$(bash tools/thu.sh log phuphep 2>&1 | grep -c "Done ("); [ "$n" -gt "$n0" ] && break; python -I -c "import time;time.sleep(4)"; done; echo "so lan len: $n0 -> $n"
a=$(W docker exec thu-phuphep sh -c 'cd /data/world/datapacks/phuphep && find . -type f | LC_ALL=C sort | xargs md5sum | md5sum'); b=$(W bash -c 'cd "$1/datapacks/phuphep" && find . -type f | LC_ALL=C sort | xargs md5sum | md5sum' _ "$V")
[ "$a" = "$b" ] && echo "datapack trong the gioi giong ban moi" || { echo "KHAC NHAU"; exit 1; }
