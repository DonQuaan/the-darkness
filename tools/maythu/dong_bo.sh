#!/bin/bash
# Đưa đúng bộ mod, datapack, cấu hình đang có trong cây này lên một máy thử đã bật (image máy thử thường cũ hơn).
#   CUM=3 tools/maythu/dong_bo.sh h5     chỉ gửi jar khác sha1, xoá jar thừa; kèm sv.sh, client.sh, thu_client.py, thu.py, soatmixin.jar (cả server lẫn client)
set -e
cd "$(dirname "$0")/../.."; H=${1:?h1..h7}; M=tools/maythu.sh; T=.ai-tmp/dong-bo-$H; rm -rf "$T"; mkdir -p "$T/mods" "$T/client/them"
trap 'rm -rf "$T" "$T.tgz"' EXIT
"$M" chay "$H" 'cd /mods && sha1sum *.jar' 120 > "$T/co.txt"
find server-mods bridge/dist mod/*/dist -name '*.jar' -print0 | xargs -0 sha1sum > "$T/can.txt"
python -I -X utf8 - "$T" <<'P'
import re, shutil, sys
t = sys.argv[1]
doc = lambda n: {m[2].strip().rsplit("/", 1)[-1]: (m[1], m[2].strip()) for m in re.finditer(r"^\\?([0-9a-f]{40}) [ *](.+\.jar)\s*$", open(f"{t}/{n}", encoding="utf8").read(), re.M)}
co, can = doc("co.txt"), doc("can.txt")
if len(can) < 100: sys.exit("doc thieu danh sach jar")
gui = [n for n in can if co.get(n, "")[:1] != can[n][:1]]
bo = [n for n in co if n not in can and not n.startswith(("fabric-carpet", "carpet"))]
for n in gui: shutil.copy(can[n][1], f"{t}/mods/")
open(f"{t}/bo.txt", "w", newline="\n").write("".join(n + "\n" for n in bo))
print(f"gui {len(gui)} jar, bo {len(bo)}: {bo}")
P
PATH="/c/Program Files/Java/jdk-25.0.5/bin:$PATH" bash tools/maythu/soatmixin/build.sh "$(cygpath -m "$PWD/$T/mods/soatmixin.jar")"; cp "$T/mods/soatmixin.jar" "$T/client/them/"
cp -r datapacks cauhinh entry.sh tools/maythu/sv.sh "$T/"; cp tools/litematic/thu.py "$T/thu.py"; cp tools/maythu/client.sh tools/thu_client.py "$T/client/"
tar -C "$T" -czf "$T.tgz" .
"$M" day "$H" "$T.tgz" /tmp/dong-bo.tgz
"$M" chay "$H" 'set -e; rm -rf /tmp/g; mkdir -p /tmp/g /opt/client/vao/them; tar -xzf /tmp/dong-bo.tgz -C /tmp/g; cd /tmp/g
while read -r f; do rm -f "/mods/$f"; done < bo.txt
cp mods/*.jar /mods/; rm -rf /datapacks /cauhinh; cp -r datapacks cauhinh /; cp entry.sh sv.sh thu.py /opt/; cp client/*.sh client/*.py /opt/client/; cp client/them/* /opt/client/vao/them/
chmod +x /opt/*.sh /opt/client/client.sh; ln -sf /opt/sv.sh /usr/local/bin/sv.sh; ln -sf /opt/client/client.sh /usr/local/bin/client.sh
sed -i "s#http://\(archive\|security\).ubuntu.com#http://azure.archive.ubuntu.com#g" /etc/apt/sources.list /etc/apt/sources.list.d/* 2>/dev/null || true # kho chính hay treo
rm -rf /tmp/g /tmp/dong-bo.tgz; ls /mods/*.jar | wc -l'
