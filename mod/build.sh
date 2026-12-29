#!/bin/bash
# Biên dịch mod The Darkness: MỘT jar cho cả server lẫn máy người chơi. Cần JDK 25.
# lib/: các jar bên trong server-26.4.1.jar + fabric-loader; clib/: client.jar 26.4.1 và sponge-mixin (đều không vào git).
# Mỗi gói Java là một phần: dqchung (dùng chung) dqboss dqraid dqmay dqduan dqquai dqtoiuu quantri chỉ chạy ở server; duongham chỉ ở client; dqruong dqcanbang cả hai.
#
# Một cây mã, hai bản dựng:
#   bản công khai  chỉ src/ và res/. Không có mã nào nối về một server cụ thể. Đây là bản mặc định.
#   bản riêng      thêm rieng/ (phần của một server riêng: đường vào, kiểm gói mod, khoá tên phía người chơi). Chỉ dựng khi có thư mục rieng/.
# Không có rieng/:  dist/the-darkness-<bản>.jar là bản công khai.
# Có rieng/:        dist/the-darkness-<bản>.jar là bản riêng, dist-cong-khai/the-darkness-<bản>.jar là bản công khai
#                   (thư mục riêng, vì mọi công cụ phát hành lấy trọn dist/ làm thư mục mods của server).
# Khi có rieng/, jar công khai dựng từ bản mã đã qua tools/loc_mod.py (không dựng thẳng từ src/); mã thoát 3 = bản lọc còn sót.
# Biến môi trường cho công cụ: NGUON (thư mục mod cần dựng, mặc định thư mục này), RA (thư mục jar ra, mặc định dist),
# CONGTRINH (tệp congtrinh.json), CHI_BIEN_DICH=1 (chỉ biên dịch, không đóng jar).
set -e
# đường dẫn tương đối trong biến môi trường tính từ thư mục người gọi đang đứng
for b in NGUON RA CONGTRINH; do [ -n "${!b}" ] && printf -v "$b" %s "$(cygpath -a "${!b}")"; done
cd "$(dirname "$0")"
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; mkdir "$T/fa" "$T/mx" "$T/mce"
w(){ cygpath -m -a "$@" | tr '\n' ';'; }
unzip -q -j lib/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$T/mx"   # chỉ để biên dịch; phải đứng trước sponge-mixin
unzip -q -j ../client-mods/fabric-api-*.jar 'META-INF/jars/*.jar' -d "$T/fa"
unzip -q -j ../server-mods/MCEndgame-*.jar 'META-INF/jars/maucon-framework-*.jar' 'META-INF/jars/kotlin-*.jar' -d "$T/mce"
S=../server-mods
CP="$(w "$T"/mx/*.jar)$(w "$T"/fa/*.jar)$(w $(ls lib/*.jar | grep -v '/fabric-[a-z-]*-v\?[0-9].*+'))$(w clib/client.jar clib/mixin.jar)$(w "$T"/mce/*.jar)$(w $S/lootr-*.jar $S/hardcorerevival-*.jar $S/waystones-*.jar $S/balm-*.jar $S/trinkets-*.jar $S/runeforged-*.jar)"
N=$(cygpath -a "${NGUON:-.}"); RA=$(cygpath -a "${RA:-dist}"); CT=$(cygpath -a "${CONGTRINH:-../src/congtrinh.json}")
V=$(python -I -c "import json,sys;print(json.load(open(sys.argv[1],encoding='utf8'))['version'])" "$(cygpath -m "$N/fabric.mod.json")" | tr -d '\r')

# dung <tên bản> <jar ra> [thư mục nguồn thêm, tính từ $N]
dung(){
	local ban=$1 jar=$2 them=$3 ra="$T/ra-$1"
	mkdir "$ra"
	# danh sách nguồn ghi đường dẫn tương đối: thư mục tạm của Windows có thể chứa dấu cách
	(cd "$N" && find src ${them:+$them/src} -name '*.java' > "$T/nguon-$ban.txt" \
		&& javac -proc:none -encoding UTF-8 --release 25 -Xlint:deprecation -cp "$CP" -d "$(cygpath -m "$ra")" @"$(cygpath -m "$T/nguon-$ban.txt")")
	cp "$N"/*.json "$ra/"; cp -r "$N/res/." "$ra/"
	cp "$CT" "$ra/"   # bảng công trình dùng chung với trang bản đồ (tên Việt, cờ boss)
	if [ -n "$them" ]; then
		cp -r "$N/$them/res/." "$ra/"; cp "$N/$them"/*.mixins.json "$ra/"
		# fabric.mod.json của bản riêng = bản công khai + phần thêm (mô tả, trang chủ, entrypoint và mixin của phần riêng)
		python -I -c "
import json, sys
goc, them = (json.load(open(p, encoding='utf8')) for p in sys.argv[1:3])
for k, v in them.items():
    if k == 'entrypoints':
        for ben, ds in v.items(): goc[k].setdefault(ben, []).extend(ds)
    elif k == 'mixins': goc[k].extend(v)
    else: goc[k] = v
json.dump(goc, open(sys.argv[1], 'w', encoding='utf8', newline='\n'), ensure_ascii=False, indent=2)
" "$(cygpath -m "$ra/fabric.mod.json")" "$(cygpath -m "$N/$them/fabric.rieng.json")"
	fi
	[ -n "$CHI_BIEN_DICH" ] && { echo "bien dich ban $ban: dat"; return; }
	mkdir -p "$(dirname "$jar")"; rm -f "$(dirname "$jar")"/the-darkness-*.jar   # chỉ dọn jar của chính mod: RA có thể trỏ vào một thư mục mods
	jar --create --file "$(cygpath -m "$jar")" -C "$(cygpath -m "$ra")" .
	# thiếu một trong các tệp này thì game vẫn chạy nhưng không có mod: dừng ngay ở đây
	jar --list --file "$(cygpath -m "$jar")" | tr -d '\r' > "$T/ds-$ban.txt"
	for f in fabric.mod.json congtrinh.json $(cd "$ra" && ls *.mixins.json); do grep -qx "$f" "$T/ds-$ban.txt" || { echo "jar thieu $f" >&2; rm -f "$jar"; exit 1; }; done
	ls -l "$jar"
}

if [ -d "$N/rieng" ]; then
	dung rieng "$RA/the-darkness-$V.jar" rieng
	if [ -z "$CHI_BIEN_DICH" ]; then
		# Jar công khai dựng từ mã ĐÃ LỌC (toạ độ quanh căn cứ thật dời về quanh gốc, như bản xuất công khai): hằng số trong lớp
		# biên dịch không được mang toạ độ thật. Bản lọc còn sót thì KHÔNG dựng jar công khai và xoá jar công khai cũ.
		if python -I -X utf8 ../tools/loc_mod.py "$(cygpath -m "$N")" "$(cygpath -m "$T/loc")"; then
			N="$T/loc"
		else
			rm -f "$RA-cong-khai"/the-darkness-*.jar
			echo "KHONG DUNG jar cong khai: ban loc con sot (xem tren); jar rieng van dung xong" >&2
			exit 3
		fi
	fi
	dung congkhai "$RA-cong-khai/the-darkness-$V.jar"
else
	dung congkhai "$RA/the-darkness-$V.jar"
fi
