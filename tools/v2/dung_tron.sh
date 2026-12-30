#!/bin/bash
# Dựng trọn mod như lúc phát hành (hai bản riêng và công khai) từ một BẢN CHỤP của worktree, nên gói khác đang ghi dở không làm hỏng lượt dựng.
#   bash tools/v2/dung_tron.sh <tên lượt>            chỉ biên dịch hai bản; tệp 2.0 còn lỗi của gói đang viết dở thì bỏ tạm và in ra
#   bash tools/v2/dung_tron.sh <tên lượt> --chat     có tệp lỗi là HỎNG (dùng ở ghep-3, ghep-cuoi)
#   bash tools/v2/dung_tron.sh <tên lượt> --jar      đóng jar thật vào .ai-tmp/dung/<tên lượt>/jar và jar-cong-khai (luôn --chat)
# Dòng cuối "DUNG TRON <tên>: DAT" và mã thoát 0 là đạt. Không ghi gì vào kho chính.
source "$(dirname "$0")/moi_truong.sh"
TEN="$1"; [ -n "$TEN" ] || { echo "thieu ten luot" >&2; exit 2; }; shift
CHAT=0; JAR=0; for x in "$@"; do case "$x" in --chat) CHAT=1;; --jar) JAR=1; CHAT=1;; esac; done
D="$GOC/.ai-tmp/dung/$TEN"; rm -rf "$D"; mkdir -p "$D/mod"
cp -r "$GOC"/mod/src "$GOC"/mod/res "$GOC"/mod/*.json "$D/mod/"; [ -d "$GOC/mod/rieng" ] && cp -r "$GOC/mod/rieng" "$D/mod/"
for luot in $(seq 12); do
	rc=0
	if [ $JAR = 1 ]; then NGUON="$D/mod" RA="$D/jar" CONGTRINH="$GOC/src/congtrinh.json" bash "$CHINH/mod/build.sh" > "$D/log.txt" 2>&1 || rc=$?
	else NGUON="$D/mod" RA="$D/jar" CONGTRINH="$GOC/src/congtrinh.json" CHI_BIEN_DICH=1 bash "$CHINH/mod/build.sh" > "$D/log.txt" 2>&1 || rc=$?; fi
	[ $rc != 0 ] && [ $CHAT = 0 ] || break
	bo="$(tep_do_dang "$D/log.txt")"
	if [ -z "$bo" ] || printf '%s\n' "$bo" | grep -q '^!'; then break; fi
	printf '%s\n' "$bo" | while read -r f; do echo "BO TAM (dang viet do): mod/$f"; rm -f "$D/mod/$f"; done
done
grep -v '^Note:' "$D/log.txt" | tail -60
rm -rf "$D/mod"
[ $rc = 0 ] && echo "DUNG TRON $TEN: DAT" || { echo "DUNG TRON $TEN: HONG"; exit 1; }
