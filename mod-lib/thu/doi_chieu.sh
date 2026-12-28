#!/usr/bin/env bash
# Doi chieu dqlib.LegacyLoot voi datapacks sualoot do tools/sua_loot.py sinh. Khong can chay game.
#   bash mod-lib/thu/doi_chieu.sh                       tu kiem + hai bo mau mac dinh (bo mau nao chua co thu muc thi bo qua, co bao)
# Bo mau 1 can datapacks/sualoot (python -X utf8 tools/sua_loot.py). Bo mau 2 la mot bo mod thieu va goi sualoot dung rieng cho bo do
# (python -X utf8 tools/dung_datapack.py), dat o .ai-tmp/dp/.
#   bash mod-lib/thu/doi_chieu.sh <mods> <sualoot_mau>  mot bo mau
set -u
cd "$(dirname "$0")/../.." || exit 1
JDK="${JDK:-/c/Program Files/Java/jdk-25.0.5/bin}"
RA=.ai-tmp/lib/b
mkdir -p "$RA/lop" "$RA/tam" || exit 1
GSON=mod/lib/gson-2.15.0.jar
"$JDK/javac" --release 25 -encoding UTF-8 -Xlint:all -cp "$GSON" -d "$RA/lop" \
  mod-lib/src-loot/dqlib/LegacyLoot.java mod-lib/thu/DoiChieuLoot.java || exit 1
chay() { "$JDK/java" -Dstdout.encoding=UTF-8 -cp "$RA/lop;$GSON" DoiChieuLoot "$@"; }

if [ $# -eq 2 ]; then
  chay "$1" "$2" "$RA/tam"
  exit
fi
loi=0
echo "== tu kiem"
chay --tu-kiem || loi=1
mau() { # mau <so> <mods> <sualoot>
  if [ -d "$2" ] && [ -d "$3" ]; then
    echo "== mau $1: $2 / $3"
    chay "$2" "$3" "$RA/tam" || loi=1
  else
    echo "== mau $1: BO QUA, chua co $2 hoac $3"
  fi
}
mau 1 server-mods datapacks/sualoot
mau 2 .ai-tmp/dp/mods-thieu .ai-tmp/dp/cf-datapacks/sualoot
echo "== ma thoat: $loi"
exit $loi
