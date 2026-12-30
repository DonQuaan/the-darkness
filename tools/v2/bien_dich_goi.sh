#!/bin/bash
# Chỉ biên dịch các tệp Java của MỘT gói, dựa vào lớp nền dựng sẵn; các gói chạy song song không đụng nhau.
#   bash tools/v2/bien_dich_goi.sh <mã gói>                     lấy tệp từ "tep_ghi" trong goi-viec.json
#   bash tools/v2/bien_dich_goi.sh <mã gói> --tep a.java b.java nêu thẳng tệp (đường dẫn từ gốc worktree)
# Lượt 1 chỉ dựa vào lớp nền, để mã dở dang của gói khác không làm hỏng mình. Thiếu lớp (gói khác vừa thêm, nền chưa dựng lại) thì lượt 2
# cho javac đọc thêm mã nguồn trong mod/src. Kết quả ở .ai-tmp/goi/<mã>/lop
source "$(dirname "$0")/moi_truong.sh"
MA="$1"; [ -n "$MA" ] || { echo "thieu ma goi" >&2; exit 2; }; shift
RA="$GOC/.ai-tmp/goi/$MA"; mkdir -p "$RA"
cd "$GOC"
if [ "$1" = --tep ]; then shift; printf '%s\n' "$@" > "$RA/tep.txt"
else python -I -X utf8 tools/v2/tep_goi.py "$MA" .java mod/src/ mod/rieng/src/ > "$RA/tep.txt" || exit 2; fi
tr -d '\r' < "$RA/tep.txt" > "$RA/tep2.txt"
[ -s "$RA/tep2.txt" ] || { echo "BIEN DICH $MA: HONG, goi chua co tep Java nao trong mod/src"; exit 1; }
NEN="$(nen)" || { echo "khong co lop nen" >&2; exit 1; }
rm -rf "$RA/lop"; mkdir -p "$RA/lop"
{ echo "-proc:none"; echo "-encoding UTF-8"; echo "--release 25"; echo "-Xlint:deprecation"; echo "-implicit:none"; echo "-Xmaxerrs 60"
  echo "-cp \"$NEN;$(cat "$KHO_NEN/cp.txt")\""; echo "-d \"$(m "$RA/lop")\""; } > "$RA/thamso.txt"
sed 's/.*/"&"/' "$RA/tep2.txt" > "$RA/nguon.txt"
mkdir -p "$RA/rong"
rc=0; javac @"$(m "$RA/thamso.txt")" -sourcepath "$(m "$RA/rong")" @"$(m "$RA/nguon.txt")" > "$RA/log.txt" 2>&1 || rc=$?
if [ $rc != 0 ]; then rc=0; javac @"$(m "$RA/thamso.txt")" -sourcepath "$(m mod/src);$(m mod/rieng/src)" @"$(m "$RA/nguon.txt")" > "$RA/log.txt" 2>&1 || rc=$?; fi
grep -v '^Note:' "$RA/log.txt" | head -150
dong=$(tr '\n' '\0' < "$RA/tep2.txt" | xargs -0 cat | wc -l)
[ $rc = 0 ] && echo "BIEN DICH $MA: DAT, $(wc -l < "$RA/tep2.txt") tep, $dong dong" || { echo "BIEN DICH $MA: HONG"; exit 1; }
