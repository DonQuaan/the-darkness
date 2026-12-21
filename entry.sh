#!/bin/bash
# Khởi động: (0) nạp thế giới lần đầu, (1) cổng trạng thái cho Worker, (2) playit tunnel nếu có khóa, (3) Minecraft.
set -u

# Chờ Worker đổ bản lưu từ R2 vào /data (nếu có) rồi mới khởi động
if [ "${WAIT_RESTORE:-}" = "1" ]; then
  for _ in $(seq 1 600); do [ -f /tmp/restore-done ] && break; sleep 1; done
  [ -f /tmp/restore-done ] || { echo "khong nhan duoc ban luu, dung"; exit 1; }
  rm -f /tmp/restore-done
fi

# Lần chạy đầu: nạp thế giới có sẵn. Khi đã khôi phục từ R2, /data đã có world nên bỏ qua.
if [ ! -d /data/world ]; then
  mkdir -p /data && cp -a /seed/. /data/
fi

# Datapack của mình luôn lấy bản mới nhất trong image
mkdir -p /data/world/datapacks && rm -rf /data/world/datapacks/bonusloot && cp -a /datapacks/. /data/world/datapacks/

# Trạng thái + số người chơi (Prometheus) tại :8080/metrics
mc-monitor export-for-prometheus -servers localhost:25565 -port 8080 &

# Đường truyền ra ngoài có MTU hẹp hơn card mạng: gói lớn bị rơi im lặng làm người chơi "Timed out"
for IF in $(ls /sys/class/net | grep -v '^lo$'); do ip link set dev "$IF" mtu 1280 2>&1 | sed 's/^/[mang] /'; done
sysctl -w net.ipv4.tcp_mtu_probing=1 net.ipv4.tcp_base_mss=1024 >/dev/null 2>&1
{ ip -br link; ip -br addr; ip route; ip -6 route | head -8; } 2>&1 | sed 's/^/[mang] /'
for V in 4 6; do curl -$V -s -m 8 -o /dev/null -w "[mang] ipv$V http=%{http_code} connect=%{time_connect}s\n" https://www.cloudflare.com/cdn-cgi/trace || echo "[mang] ipv$V loi"; done

if [ -n "${PLAYIT_SECRET:-}" ]; then
  # Khóa nằm trong biến môi trường của container (Worker secret), không ghi ra log/đĩa
  ip -6 route del default 2>/dev/null   # chỉ dùng IPv4 cho đường hầm
  PLAYIT_LOG=info /opt/playit/playit --secret "$PLAYIT_SECRET" --platform_docker --stdout &
fi

# Ghi vị trí máy chủ vào log (để biết server đang đặt ở đâu)
(curl -s -m 10 https://www.cloudflare.com/cdn-cgi/trace | grep -E "^(colo|loc)=" | tr "\n" " " | sed "s/^/[vi-tri] /"; echo) &

exec /start
