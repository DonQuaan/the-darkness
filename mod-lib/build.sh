#!/bin/bash
# Dựng The Darkness Nightfall Lib: dữ liệu tự viết (datapacks/phuphep, canbang, mayfarm) đi trong data/ của mod, cộng mã ở src/ và src-loot/.
# Cần JDK 25, mod/lib và mod/clib như khi dựng mod Core, client-mods/fabric-api-*.jar, và server-mods/ (để biết id của mod khác).
# Ra: dist/darkness-lib-<bản>.jar. Tên jar không được khớp the-darkness-*.jar: máy chủ chạy java -cp theo mẫu đó và mod/build.sh xoá theo mẫu đó.
# Biến môi trường: CHI_BIEN_DICH=1 (chỉ biên dịch).
# Biến chỉ để thử các cổng: DATAPACKS (nguồn dàn dữ liệu), TEN_JAR (tên jar ra), THU_THIEU (bỏ một tệp khỏi jar).
# Có một trong ba biến này thì chạy đủ các cổng nhưng không đụng tới dist/.
set -e
[ -n "$DATAPACKS" ] && DATAPACKS=$(cygpath -a "$DATAPACKS")
cd "$(dirname "$0")"
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; mkdir "$T/fa" "$T/mx" "$T/goi" "$T/goi/lib" "$T/ra"
w(){ cygpath -m -a "$@" | tr '\n' ';'; }
py(){ python -I -X utf8 "$@"; }
V=$(py -c "import json,sys;print(json.load(open(sys.argv[1],encoding='utf8'))['version'])" fabric.mod.json | tr -d '\r')
TEN=${TEN_JAR:-darkness-lib-$V.jar}
case "$TEN" in
	the-darkness-*.jar) echo "CONG a: ten jar $TEN khop the-darkness-*.jar, dung lai" >&2; exit 1;;
	darkness-lib-*.jar) ;;
	*) echo "CONG a: ten jar phai la darkness-lib-<ban>.jar, khong phai $TEN" >&2; exit 1;;
esac
RA="$T/goi/lib"

# 1. mã
unzip -q -j ../mod/lib/fabric-loader-*.jar 'META-INF/jars/mixinextras-*.jar' -d "$T/mx"   # chỉ để biên dịch; phải đứng trước sponge-mixin
unzip -q -j ../client-mods/fabric-api-*.jar 'META-INF/jars/*.jar' -d "$T/fa"
CP="$(w "$T"/mx/*.jar)$(w "$T"/fa/*.jar)$(w $(ls ../mod/lib/*.jar | grep -v '/fabric-[a-z-]*-v\?[0-9].*+'))$(w ../mod/clib/client.jar ../mod/clib/mixin.jar)"
NGUON=(src)
[ -d src-loot ] && NGUON+=(src-loot)
# danh sách nguồn ghi đường dẫn tương đối: thư mục tạm của Windows có thể chứa dấu cách
find "${NGUON[@]}" -name '*.java' > "$T/nguon.txt"
javac -proc:none -encoding UTF-8 --release 25 -Xlint:deprecation -cp "$CP" -d "$(cygpath -m "$T/ra")" @"$(cygpath -m "$T/nguon.txt")"
echo "bien dich ${NGUON[*]}: dat"
[ -n "$CHI_BIEN_DICH" ] && exit 0
# móc mixin phải khớp jar game: đây là bằng chứng duy nhất trên máy này rằng nó áp được
bash thu/kiem_moc.sh . "$T/ra"

# 2. dữ liệu
py kiem_du_lieu.py dan "$(cygpath -m -a "${DATAPACKS:-../datapacks}")" "$(cygpath -m "$RA")"

# 3. phần còn lại của jar
cp -r "$T/ra/." "$RA/"
cp ./*.json "$RA/"
cp -r res/. "$RA/"
for d in "${NGUON[@]:1}"; do [ -d "$d/res" ] && cp -r "$d/res/." "$RA/"; done
# tên phù phép: khoá dịch đều là enchantment.dq.*, và gói client (tools/goi_client.py) cũng đặt chúng vào assets/dq/lang
mkdir -p "$RA/assets/dq/lang"
cp ../them-client/lang-phuphep/*.json "$RA/assets/dq/lang/"
# canh cổng trên toàn bộ nội dung đã dàn: data/ lọt vào qua res/ cũng phải qua cổng
py kiem_du_lieu.py kiem "$(cygpath -m "$RA")"
py kiem_du_lieu.py ds "$(cygpath -m "$RA")" "$V" "$(cygpath -m "$RA/dqlib-kiem.json")"

# 4. đóng jar trong thư mục tạm, kiểm xong mới thay jar cũ
(cd "$RA" && find . -type f | sed 's|^\./||' | LC_ALL=C sort) > "$T/dan.txt"
[ -n "$THU_THIEU" ] && rm -f "${RA:?}/${THU_THIEU:?}"
jar --create --file "$(cygpath -m "$T/$TEN")" -C "$(cygpath -m "$RA")" .
jar --list --file "$(cygpath -m "$T/$TEN")" | tr -d '\r' > "$T/ds.txt"
# tệp bắt buộc: khai báo mod, danh sách kiểm, mọi *.mixins.json và từng lớp chúng nêu
MIXIN=$(py -c "
import glob, json
for f in sorted(glob.glob('*.mixins.json')):
    c = json.load(open(f, encoding='utf8'))
    print(f)
    for k in ('mixins', 'client', 'server'):
        for x in c.get(k, []):
            print(c['package'].replace('.', '/') + '/' + x + '.class')
for f in json.load(open('fabric.mod.json', encoding='utf8')).get('mixins', []):
    print(f)
" | tr -d '\r')
[ -n "$MIXIN" ] || { echo "CONG e: khong thay *.mixins.json" >&2; exit 1; }
for f in fabric.mod.json dqlib-kiem.json $MIXIN; do grep -qx "$f" "$T/ds.txt" || { echo "CONG e: jar thieu $f" >&2; exit 1; }; done
grep -v -e '/$' -e '^META-INF/MANIFEST\.MF$' "$T/ds.txt" | LC_ALL=C sort > "$T/trong.txt"
diff "$T/dan.txt" "$T/trong.txt" > "$T/lech.txt" || { echo "CONG e: jar khac thu muc dan:" >&2; head -n 10 "$T/lech.txt" >&2; exit 1; }
if [ -n "$DATAPACKS$TEN_JAR$THU_THIEU" ]; then echo "chay thu: moi cong DAT, khong ghi dist/"; exit 0; fi
mkdir -p dist; rm -f dist/darkness-lib-*.jar
mv "$T/$TEN" "dist/$TEN"
ls -l "dist/$TEN"
