#!/bin/bash
# Chạy bài thử ngoài game của một gói: mọi mod/test/dq2/<mã gói>/Thu*.java (mã có dấu - thì thư mục giữ nguyên dấu -). Mỗi tệp có main, thoát 0 là đạt.
#   bash tools/v2/chay_thu_goi.sh <mã gói> [tên bài không đuôi]
# Bài thử thấy mã mới nhất trong mod/src (biên dịch kèm), dữ liệu thật ở mod/res/dq2 (System property dq2.res). Chạy trong thư mục riêng của gói.
source "$(dirname "$0")/moi_truong.sh"
MA="$1"; [ -n "$MA" ] || { echo "thieu ma goi" >&2; exit 2; }
T="$GOC/mod/test/dq2/$MA"; RA="$GOC/.ai-tmp/goi/$MA"
ls "$T"/${2:-Thu*}.java > /dev/null 2>&1 || { echo "THU $MA: khong co bai nao trong mod/test/dq2/$MA"; exit 1; }
NEN="$(nen)" || exit 1
rm -rf "$RA/thu"; mkdir -p "$RA/thu" "$RA/chay"
CP="$NEN;$(cat "$KHO_NEN/cp.txt")"
{ echo "-proc:none"; echo "-encoding UTF-8"; echo "--release 25"; echo "-nowarn"; echo "-implicit:class"; echo "-cp \"$CP\""
  echo "-d \"$(m "$RA/thu")\""; } > "$RA/thamso-thu.txt"
ls "$T"/*.java "$GOC"/mod/test/dq2/chung/*.java | while read -r f; do echo "\"$(m "$f")\""; done > "$RA/nguon-thu.txt"
cp "$RA/nguon-thu.txt" "$RA/nguon-thu2.txt"
# mã của chính gói (nếu có trong goi-viec.json) biên dịch kèm; không có thì đọc cả mod/src
python -I -X utf8 "$(m "$GOC/tools/v2/tep_goi.py")" "$MA" .java mod/src/ 2>/dev/null | tr -d '\r' | while read -r f; do echo "\"$(m "$GOC/$f")\""; done >> "$RA/nguon-thu.txt"
mkdir -p "$RA/rong"
{ [ "$(wc -l < "$RA/nguon-thu.txt")" -gt "$(wc -l < "$RA/nguon-thu2.txt")" ] && javac @"$(m "$RA/thamso-thu.txt")" -sourcepath "$(m "$RA/rong")" @"$(m "$RA/nguon-thu.txt")" > "$RA/log-thu.txt" 2>&1; } ||
javac @"$(m "$RA/thamso-thu.txt")" -sourcepath "$(m "$GOC/mod/src")" @"$(m "$RA/nguon-thu.txt")" > "$RA/log-thu.txt" 2>&1 || { grep -v '^Note:' "$RA/log-thu.txt" | head -80; echo "THU $MA: khong bien dich duoc"; exit 1; }
hong=0; cd "$RA/chay"
printf '%s\n' "-Dfile.encoding=UTF-8" "-Ddq2.res=\"$(m "$GOC/mod/res/dq2")\"" "--enable-native-access=ALL-UNNAMED" "--sun-misc-unsafe-memory-access=allow" "-cp \"$(m "$RA/thu");$CP\"" > "$RA/java.txt"
for f in "$T"/${2:-Thu*}.java; do
	lop="$(basename "$f" .java)"; goi="$(sed -n 's/^package \(.*\);.*/\1/p' "$f" | head -1 | tr -d '\r')"
	echo "== $lop"
	timeout 180 java @"$(m "$RA/java.txt")" "${goi:+$goi.}$lop" 2>&1 | grep -v '^WARNING\|^\[.*INFO' ; [ "${PIPESTATUS[0]}" = 0 ] || hong=1
done
[ $hong = 0 ] && echo "THU $MA: DAT" || { echo "THU $MA: HONG"; exit 1; }
