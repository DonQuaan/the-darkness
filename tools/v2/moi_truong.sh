# Dùng chung cho các script v2: source tệp này. Đặt GOC (worktree), CHINH (kho chính, nơi có lib và mod), NEN (lớp nền), PATH của JDK 25.
GOC="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
CHINH="${CHINH:-$(cd "$GOC/../../.." && pwd)}"
[ -d "$CHINH/mod/lib" ] || CHINH="$GOC"
[ -d "$CHINH/mod/lib" ] || { echo "khong thay mod/lib o kho chinh; dat bien CHINH=<kho chinh>" >&2; exit 2; }
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
KHO_NEN="$GOC/.ai-tmp/nen"
m(){ cygpath -m -a "$1"; }
# in thư mục lớp nền đang dùng; chưa có thì dựng (nhiều agent gọi cùng lúc: một người dựng, người khác chờ)
nen(){
	if [ ! -s "$KHO_NEN/HIEN_TAI" ]; then bash "$GOC/tools/v2/dung_nen.sh" >&2 || return 1; fi
	cat "$KHO_NEN/HIEN_TAI"
}
# đọc log javac (đường dẫn tương đối từ mod/), in các tệp 2.0 đang viết dở được phép bỏ tạm; có lỗi ở tệp khác thì in thêm dòng "!<tệp>"
tep_do_dang(){
	tr '\\' '/' < "$1" | grep -aoE '(rieng/)?src/[^:]+\.java:[0-9]+: error' | sed 's/\.java:.*/.java/' | sort -u | while read -r f; do
		case "$f" in src/dq2nen/*) echo "!$f";; src/dq2*/*|src/dqboss/Dl[A-Z]*|src/dqboss/Md[A-Z]*|src/dqboss/Cp[A-Z]*|src/dqboss/Ls[A-Z]*) echo "$f";; *) echo "!$f";; esac
	done
}
