#!/bin/bash
# Dựng lớp nền: biên dịch trọn mod/src + mod/rieng/src vào một thư mục MỚI rồi mới trỏ HIEN_TAI sang, nên agent đang javac không bị giật lớp.
# Chạy lại khi lõi đổi (sau mỗi đợt). Khoảng 12 giây. bash tools/v2/dung_nen.sh [--ep] [--chat]
# Gói khác đang viết dở (tệp 2.0 còn lỗi) thì bỏ tạm tệp ấy ra khỏi lớp nền và in "BO TAM"; --chat: có tệp lỗi là HỎNG, dùng khi mọi gói đã xong.
set -e
source "$(dirname "$0")/moi_truong.sh"
mkdir -p "$KHO_NEN"
if ! mkdir "$KHO_NEN/khoa" 2>/dev/null; then
	echo "dang co nguoi dung nen, cho toi da 120 giay"
	for i in $(seq 120); do [ -d "$KHO_NEN/khoa" ] || break; sleep 1; done
	[ -s "$KHO_NEN/HIEN_TAI" ] && [ "$1" != --ep ] && exit 0
	mkdir "$KHO_NEN/khoa" 2>/dev/null || { echo "khoa ket: xoa $KHO_NEN/khoa roi chay lai" >&2; exit 1; }
fi
trap 'rmdir "$KHO_NEN/khoa" 2>/dev/null' EXIT
J="$KHO_NEN/jar"
if [ ! -s "$KHO_NEN/cp.txt" ]; then
	mkdir -p "$J/mx" "$J/fa" "$J/mce"
	cd "$CHINH/mod"
	unzip -q -o -j lib/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$J/mx"
	unzip -q -o -j ../client-mods/fabric-api-*.jar 'META-INF/jars/*.jar' -d "$J/fa"
	unzip -q -o -j ../server-mods/MCEndgame-*.jar 'META-INF/jars/maucon-framework-*.jar' 'META-INF/jars/kotlin-*.jar' -d "$J/mce"
	w(){ cygpath -m -a "$@" | tr '\n' ';'; }; S=../server-mods
	# đúng thứ tự của mod/build.sh
	CP="$(w "$J"/mx/*.jar)$(w "$J"/fa/*.jar)$(w $(ls lib/*.jar | grep -v '/fabric-[a-z-]*-v\?[0-9].*+'))$(w clib/client.jar clib/mixin.jar)$(w "$J"/mce/*.jar)$(w $S/lootr-*.jar $S/hardcorerevival-*.jar $S/waystones-*.jar $S/balm-*.jar $S/trinkets-*.jar $S/runeforged-*.jar)"
	printf '%s' "$CP" > "$KHO_NEN/cp.txt"
fi
CP="$(cat "$KHO_NEN/cp.txt")"
B="$KHO_NEN/lop-$(date +%m%d-%H%M%S)-$$"; mkdir -p "$B"
cd "$GOC/mod"
find src rieng/src -name '*.java' > "$B.nguon.txt"
{ echo "-proc:none"; echo "-encoding UTF-8"; echo "--release 25"; echo "-nowarn"; echo "-cp \"$CP\""; echo "-d \"$(m "$B")\""; } > "$B.thamso.txt"
CHAT=0; for x in "$@"; do [ "$x" = --chat ] && CHAT=1; done
: > "$B.bo.txt"
for luot in $(seq 12); do
	rc=0; javac @"$(m "$B.thamso.txt")" @"$(m "$B.nguon.txt")" > "$B.log.txt" 2>&1 || rc=$?
	[ $rc != 0 ] && [ $CHAT = 0 ] || break
	do_dang="$(tep_do_dang "$B.log.txt")"
	if [ -z "$do_dang" ] || printf '%s\n' "$do_dang" | grep -q '^!'; then break; fi
	printf '%s\n' "$do_dang" >> "$B.bo.txt"
	grep -vxFf "$B.bo.txt" "$B.nguon.txt" > "$B.nguon2.txt" || true; mv -f "$B.nguon2.txt" "$B.nguon.txt"
done
[ $rc = 0 ] || grep -v '^Note:' "$B.log.txt" | head -120 >&2 || true
sed 's/^/BO TAM (dang viet do): mod\//' "$B.bo.txt"
[ $rc = 0 ] || { echo "NEN HONG: giu lop nen cu" >&2; rm -rf "$B" "$B".*.txt; exit 1; }
printf '%s' "$(m "$B")" > "$KHO_NEN/HIEN_TAI.moi" && mv -f "$KHO_NEN/HIEN_TAI.moi" "$KHO_NEN/HIEN_TAI"
rm -f "$B".*.txt
echo "NEN DAT: $(find "$B" -name '*.class' | wc -l) lop, $(m "$B")"
