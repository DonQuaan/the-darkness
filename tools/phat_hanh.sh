#!/bin/bash
# Phát hành Worker game. Chạy hai bước để thời gian tắt server ngắn nhất:
#   phat_hanh.sh chuan-bi   dựng, đếm mod, đẩy image và tải Worker lên (chưa cho chạy); server vẫn chơi bình thường
#   phat_hanh.sh len        khi không còn ai chơi: lưu, tắt, chuyển sang đúng bản đã chuẩn bị, bật, kiểm
#   phat_hanh.sh kiem       chỉ kiểm bản đang chạy
#   phat_hanh.sh lui        quay về bản Worker và bản lưu ghi ở lần "len" gần nhất
# Mã thoát: 0 xong · 1 lỗi khi lên · 2 chưa chuẩn bị · 3 còn người chơi hoặc không chắc · 4 không tắt được
# Bản lưu ngay trước khi lên bản được Worker tự giữ riêng (trường "ban" trong src/index.ts), không bị dọn theo giờ.
D="$(cd "$(dirname "$0")/.." && pwd)"; cd "$D" || exit 1
U=https://your-game-worker.your-subdomain.workers.dev.invalid; T="$D/.ai-tmp/phat-hanh"; mkdir -p "$T"
export DOCKER_HOST=tcp://127.0.0.1:2375
V=$(node -p 'require("./package.json").version')
UUID='^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$'
HDR="$T/.hdr"; HDRW="$(cygpath -m "$HDR")"; DANG=; don(){ rm -f "$HDR"; [ -z "$DANG" ] || echo "!!! DUNG GIUA CHUNG luc: $DANG. Xem trang quan tri: server co the dang tat va autoWake dang tat."; }
trap don EXIT; trap 'exit 130' INT TERM
(umask 077; printf 'x-admin-key: %s\n' "$(tr -d '\r\n' < "$D/.secrets/admin-key.txt")" > "$HDR")
A(){ curl -s -m 280 -H @"$HDRW" "$@"; }
T0=$(date +%s); moc(){ echo "[+$(( $(date +%s) - T0 ))s] $*"; }
J(){ python -I -X utf8 -c "import sys,json;d=json.load(sys.stdin);print($1)" 2>/dev/null | tr -d '\r'; }
cho(){ python -I -c "import time;time.sleep($1)"; }
st(){ curl -s -m 15 "$U/api/status" | J "$1"; }  # rỗng nếu không đọc được
doi(){ local i; for i in $(seq 1 "$3"); do [ "$(st "$1")" = "$2" ] && return 0; cho 3; done; return 1; } # doi <biểu thức> <giá trị> <số lần>
dang_chay(){ npx wrangler deployments list --json 2>/dev/null | J 'd[-1]["versions"][0]["version_id"] if len(d[-1]["versions"])==1 else ""'; }
tu_bat(){ A -d "{\"autoWake\":$1}" "$U/api/settings" | J 'd["autoWake"]'; }
# dấu vết của mọi thứ đi vào image và Worker: đổi một byte là phải chuẩn bị lại
dau(){ find Dockerfile .dockerignore entry.sh server-mods mod/dist datapacks khuon cauhinh seed src wrangler.jsonc package.json package-lock.json tsconfig.json -type f -print0 | sort -z | xargs -0 sha256sum | sha256sum | cut -c1-16; }

kiem(){ # đợi sẵn sàng rồi kiểm; trả về khác 0 nếu có gì sai
  local sai=0 p c
  doi 'd["ready"]' True 100 || { moc "HONG: khong san sang sau 5 phut"; return 1; }
  moc "san sang"; [ "$(st 'd.get("ban")')" = "$V" ] || { echo "HONG: Worker dang chay ban $(st 'd.get("ban")'), can $V"; sai=1; }
  for p in mods members "log?from=-1"; do A "$U/api/$p" > "$T/${p%%\?*}.json"; done
  A -d '{"cmd":"datapack list enabled","silent":true}' "$U/api/cmd" > "$T/datapack.json"
  A -d '{"cmd":"gamerule keep_inventory","silent":true}' "$U/api/cmd" > "$T/rule.json"
  A "$U/api/logfile" > "$T/logfile.txt"
  python -I -X utf8 - "$(cygpath -m "$T")" "$(cat "$T/members.truoc" 2>/dev/null)" <<'P' || sai=1
import glob, json, os, re, sys
t, truoc = sys.argv[1], sys.argv[2]
doc = lambda n: json.load(open(f"{t}/{n}.json", encoding="utf8"))
hong = 0
def kiem(ten, ok, them=""):
    global hong
    hong += not ok
    print("DAT " if ok else "HONG", ten, them)
m = doc("mods"); song = {x["id"]: x["version"] for x in m["data"]}
kiem("danh sach mod la so lieu song", m.get("live") is True, len(song))
for f in ["mod/fabric.mod.json"]:
    x = json.load(open(f, encoding="utf8"))
    kiem("mod " + x["id"], song.get(x["id"]) == x["version"], song.get(x["id"]))
b = doc("members"); n = len(b["data"]["members"])
kiem("thanh vien la so lieu song", b.get("live") is True)
kiem("khong mat thanh vien", not truoc or n >= int(truoc), f"{n} (truoc: {truoc or 'khong ro'})")
d = doc("datapack")["output"]
for x in sorted(os.listdir("datapacks")):
    if os.path.isdir("datapacks/" + x): kiem("datapack " + x, x in d)
f = "datapacks/trancao/data/minecraft/dimension_type/overworld.json"
if os.path.exists(f):
    x = json.load(open(f, encoding="utf8")); muon = f"y {x['min_y']}..{x['min_y'] + x['height'] - 1}"
    co = re.findall(r"\[TranCao\] do cao the gioi: (y -?\d+\.\.\d+)", open(f"{t}/logfile.txt", encoding="utf8", errors="replace").read())
    kiem("chot chong ha tran dang canh " + muon, co[-1:] == [muon], co[-1:] or "KHONG co dong [TranCao] trong log: chot khong chay, dung de ai xay tren y 319")
kiem("giu do khi chet", "true" in doc("rule")["output"], doc("rule")["output"])
QUEN = ("true_ending:other/enter_portal", "Tried to get pref item", "datasync:entitlements", "ExposureJadePlugin")  # lỗi vô hại có sẵn của mod (datasync: hỏi đồ trang trí của tài khoản không bản quyền; Exposure: chú thích Jade của máy ảnh không có trên server)
log = doc("log")["text"].splitlines()
la = [x for x in log if ("/ERROR]" in x or "/FATAL]" in x) and not any(q in x for q in QUEN)]
kiem("log khong co loi la", not la, "\n     ".join([""] + [x[:220] for x in la[:12]]))
print("\n".join(x[:200] for x in log if any(k in x for k in ("Done (", "[CanBang]", "[VungBaoVe]", "[DqBoss]", "lam moi"))))
sys.exit(hong > 0)
P
  # chưa đi thử đường vào thì Worker hỏng vẫn báo xong; thử ba lần vì mạng của máy này chớp một cái không phải là bản lỗi
  for p in 1 2 3; do node tools/thu_vao.mjs "$U" && break; [ "$p" = 3 ] && sai=1 || cho 5; done
  for p in log members cmd settings backups; do c=$(curl -s -o /dev/null -w '%{http_code}' -m 15 "$U/api/$p"); [ "$c" = 401 ] || { echo "HONG: /api/$p khong khoa tra $c"; sai=1; }; done
  return $sai
}
can_docker(){ docker version >/dev/null 2>&1 || { echo "Docker trong WSL chua chay"; exit 2; }; }

case "$1" in
chuan-bi)
  python -I -X utf8 tools/thu_tran_cao.py || exit 2 # datapack trancao bị hạ hay lệch bản game thì bản mới không mở được thế giới
  python -I -X utf8 tools/kiem_jar_tran_cao.py || exit 2 # lên trần mới mà jar chưa có chốt chống hạ trần thì sau này mất datapack là mất khối
  can_docker; npx tsc --noEmit || exit 2
  python -I -X utf8 tools/kiem_bo_mod.py || exit 2 # datapack trỏ tới công trình không mod nào có thì server không lên
  python -I -X utf8 tools/sinh_cach_lam.py --kiem || exit 2 # đổi bộ mod thì mẹo "Làm ở bàn rèn" phải sinh lại
  python -I -X utf8 tools/sua_loot.py --kiem || { echo "bang roi do lech voi bo mod: chay lai python -I -X utf8 tools/sua_loot.py"; exit 2; }
  bash tools/kiem_nhip.sh || exit 2
  bash tools/thu_ham/chay.sh > "$T/ham.log" 2>&1 || { grep -v '^DAT' "$T/ham.log" | tail -20; echo "duong ham truot ban thu"; exit 2; }
  python -I -X utf8 tools/kiem_khuon.py || exit 2 # đổi mod mà quên làm lại kho khuôn thì công trình có thể sinh theo luật cũ
  rm -f "$T/san-sang"; h=$(dau); I="mc-chuan-bi:v$V"
  npx wrangler containers build . -t "$I" > "$T/build.log" 2>&1 || { tail -20 "$T/build.log"; echo "KHONG dung duoc image"; exit 2; }
  can=$(ls server-mods/*.jar mod/dist/*.jar | wc -l)
  # gọi docker trong WSL: docker.exe bản Windows nuốt đầu ra của run
  co=$(MSYS_NO_PATHCONV=1 wsl.exe -d Ubuntu-24.04 -u root -e docker run --rm --pull never --entrypoint sh "$I" -c 'ls /mods/*.jar | wc -l' | tr -cd 0-9)
  echo "mod trong image: $co, can $can"; [ "$co" = "$can" ] || { echo "image thieu mod"; exit 2; }
  id=
  for i in 1 2 3 4 5 6; do # mạng đứt giữa chừng thì chạy lại, lớp đã đẩy xong được bỏ qua
    npx wrangler versions upload --tag "v$V" --message "v$V $h" > "$T/upload.log" 2>&1 && id=$(sed -n 's/.*Version ID: *\([0-9a-f-]\{36\}\).*/\1/p' "$T/upload.log" | tail -1) && break
    moc "lan $i chua xong: $(grep -aE 'failed|ERROR' "$T/upload.log" | tail -1 | cut -c1-200)"
  done
  [[ "$id" =~ $UUID ]] || { tail -20 "$T/upload.log"; echo "KHONG tai duoc ban moi len"; exit 2; }
  [ "$h" = "$(dau)" ] || { echo "file doi trong luc dung, chay lai"; exit 2; }
  echo "$V $h $id" > "$T/san-sang"; moc "da chuan bi v$V, worker $id";;
len)
  read -r v h MOI < "$T/san-sang" 2>/dev/null
  [ "$v" = "$V" ] && [ "$h" = "$(dau)" ] && [[ "$MOI" =~ $UUID ]] || { echo "chua chuan bi dung ban nay: chay phat_hanh.sh chuan-bi"; exit 2; }
  OLD=$(dang_chay); [[ "$OLD" =~ $UUID ]] || { echo "DUNG: khong doc duoc ban dang chay"; exit 2; }
  case "$(st '(d["running"],d["ready"],d["players"],d["saving"])')" in
    "(True, True, 0, False)") A "$U/api/members" | J 'len(d["data"]["members"])' > "$T/members.truoc";;
    "(False, False, 0, False)") : > "$T/members.truoc";;
    *) echo "DUNG: con nguoi choi, dang luu, hoac server dang lag: $(st d)"; exit 3;;
  esac
  T0=$(date +%s); DANG="tat autoWake"
  [ "$(tu_bat false)" = False ] || { echo "DUNG: khong tat duoc autoWake"; DANG=; exit 4; }
  huy(){ echo "autoWake: $(tu_bat true)"; DANG=; }
  DANG="luu va tat"; [ "$(st 'd["running"]')" = False ] || { A -X POST "$U/api/stop"; echo; }
  [ "$(st 'd["running"]')" = False ] || { echo "DUNG: chua tat duoc, ban cu van chay"; huy; exit 4; }
  KEY=$(A "$U/api/backups" | J 'd["current"]'); [[ "$KEY" =~ ^inc/man/[0-9A-Za-z-]+\.gz$ ]] || { echo "DUNG: khong doc duoc ban luu"; A -X POST "$U/api/start"; huy; exit 4; }
  moc "da luu va tat"; echo "$V $OLD $KEY" >> "$D/tai-lieu/moc-lui.txt"; tail -1 "$D/tai-lieu/moc-lui.txt"
  DANG="chuyen ban"
  for i in 1 2 3; do npx wrangler versions deploy "$MOI@100" -y --message "v$V" > "$T/deploy.log" 2>&1; [ "$(dang_chay)" = "$MOI" ] && break; done
  if [ "$(dang_chay)" != "$MOI" ] || ! doi 'd.get("ban")' "$V" 40; then
    tail -15 "$T/deploy.log"; echo "KHONG chuyen duoc ban, quay ve $OLD"
    npx wrangler versions deploy "$OLD@100" -y > "$T/lui.log" 2>&1; echo "dang chay: $(dang_chay)"; cho 5; A -X POST "$U/api/start"; echo; doi 'd["ready"]' True 100 && moc "ban cu da bat lai"; huy; exit 1
  fi
  moc "da chuyen sang ban moi"; [ "$(st 'd["running"]')" = False ] || { echo "LA: container da chay truoc khi bat, tat lai"; A -X POST "$U/api/stop"; echo; }
  DANG="bat ban moi"; A -X POST "$U/api/start" | head -c 300; echo
  if kiem; then huy; moc "XONG v$V, vao choi duoc"
  else DANG=; echo "BAN MOI CO LOI, autoWake DANG TAT. Chay lai tools/phat_hanh.sh kiem truoc: neu dat het thi chi la mang chop, bat lai autoWake o trang quan tri."; echo "Van hong thi bao moi nguoi dung vao, roi chay: tools/phat_hanh.sh lui (mat phan choi tu luc len ban)"; exit 1; fi;;
lui)
  read -r v OLD KEY < <(tail -1 "$D/tai-lieu/moc-lui.txt" 2>/dev/null); [[ "$OLD" =~ $UUID && "$KEY" =~ ^inc/man/ ]] || { echo "khong co moc de lui"; exit 2; }
  echo "lui ve worker $OLD, ban luu $KEY (moi thu choi tu luc len v$v se mat)"; [ "$2" = "chac-chan" ] || { echo "them tu 'chac-chan' de chay that"; exit 2; }
  tu_bat false; A -X POST "$U/api/stop"; echo; [ "$(st 'd["running"]')" = False ] || { echo "chua tat duoc"; exit 4; }
  A -d "{\"action\":\"restore\",\"key\":\"$KEY\"}" "$U/api/backups"; echo
  npx wrangler versions deploy "$OLD@100" -y > "$T/lui.log" 2>&1; [ "$(dang_chay)" = "$OLD" ] || { tail -15 "$T/lui.log"; exit 1; }
  cho 10; A -X POST "$U/api/start"; echo; doi 'd["ready"]' True 100 && moc "ban cu da chay lai"; tu_bat true;;
kiem) kiem;;
*) sed -n 2,8p "$0"; exit 2;;
esac
