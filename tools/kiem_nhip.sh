#!/bin/bash
# Hai thứ bài tự kiểm trong game không canh được (phat_hanh.sh chuan-bi gọi; chỉ cần JDK, vài giây). Mã 0 đạt, 2 trượt.
#   1. Mọi van bớt tải phải đọc SuatTai.nhipNs. Số của riêng game (getAverageTickTimeNanos) không gồm việc các hệ làm ở cuối nhịp, nên server nặng mà van không biết.
#   2. Luật gửi chunk cho mạng yếu (toiuu.nhipchunk) qua đủ các ca mô phỏng.
cd "$(dirname "$0")/.." || exit 2
export PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH"
la=$(grep -rnE 'getAverageTickTimeNanos' "${1:-mod/src}" --include='*.java' | grep -vE '/(SuatTai|TuKiem[A-Za-z0-9]*)\.java:|:[0-9]+:[[:space:]]*(//|\*)') # dòng chỉ có chú thích thì không tính
[ -z "$la" ] || { echo "HONG: van bot tai doc so cua rieng game, doi sang SuatTai.nhipNs:"; echo "$la"; exit 2; }
grep -q 'nhipNs' mod/src/dqchung/SuatTai.java || { echo "HONG: khong thay SuatTai.nhipNs"; exit 2; }
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; W=$(cygpath -m "$T")
javac -encoding UTF-8 -d "$W" mod/src/dqtoiuu/NhipChunk.java tools/thu_ham/ThuNhipChunk.java || exit 2
java -Dstdout.encoding=UTF-8 -cp "$W" ThuNhipChunk > "$T/ra.txt" || { cat "$T/ra.txt"; echo "HONG: luat gui chunk truot ca mo phong"; exit 2; }
echo "kiem_nhip: dat"
