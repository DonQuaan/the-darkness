FROM itzg/minecraft-server:java25

# Fabric 26.4.1: thế giới (trước chạy Paper) ở định dạng vanilla nên dùng tiếp được. Không hạ phiên bản.
ENV EULA=TRUE TYPE=FABRIC VERSION=26.4.1 \
    USE_AIKAR_FLAGS=true \
    MAX_PLAYERS=10 VIEW_DISTANCE=8 SIMULATION_DISTANCE=6 \
    SYNC_CHUNK_WRITES=false ENABLE_RCON=true TZ=Asia/Ho_Chi_Minh \
    ENABLE_QUERY=false ENABLE_JMX=false \
    DIFFICULTY=easy MODE=survival ALLOW_FLIGHT=true \
    ENABLE_WHITELIST=false ENFORCE_WHITELIST=false SPAWN_PROTECTION=0 ENFORCE_SECURE_PROFILE=false ONLINE_MODE=false \
    REMOVE_OLD_MODS=TRUE PAUSE_WHEN_EMPTY_SECONDS=-1 \
    MOTD="Server ban be"

# Tải sẵn Minecraft + Fabric vào image: lúc bật không phụ thuộc mạng ngoài. Chạy thử một lần với eula=false để launcher tải đủ rồi tự thoát.
RUN mkdir -p /opt/san && cd /opt/san \
 && curl -fsSL -o /opt/fabric.jar https://meta.fabricmc.net/v2/versions/loader/26.4.1/0.20.1/1.1.2/server/jar \
 && echo "eula=false" > eula.txt && java -Xmx1G -jar /opt/fabric.jar nogui \
 && ls -d .fabric libraries versions && rm -rf eula.txt logs server.properties mods
ENV FABRIC_LAUNCHER=/opt/fabric.jar

# Mod tải sẵn từ Modrinth (đã kiểm sha512); itzg chép /mods vào /data/mods mỗi lần chạy.
# Chia bốn lớp: đứt mạng khi đẩy lên chỉ phải gửi lại một phần, đổi vài mod cũng chỉ đẩy lại lớp đó (phat_hanh.sh đếm lại đủ số mod).
COPY server-mods/[A-Ca-c]* /mods/
COPY server-mods/[D-Hd-h]* /mods/
COPY server-mods/[I-Pi-p]* /mods/
COPY server-mods/[Q-Zq-z]* /mods/
# Mod quản trị tự viết (mã nguồn: bridge/)
COPY bridge/dist /mods
# dq-chung là thư viện chung: thiếu nó thì Fabric không bật server
COPY mod/chung/dist /mods
COPY mod/boss/dist /mods
COPY mod/quai/dist /mods
COPY mod/canbang/dist /mods
COPY mod/raid/dist /mods
COPY mod/may/dist /mods
COPY mod/toiuu/dist /mods
COPY mod/duan/dist /mods
COPY mod/ruong/dist /mods
COPY datapacks /datapacks
# Cấu hình mod của mình, đè lên /data/config mỗi lần bật
COPY cauhinh /cauhinh
# Dữ liệu ban đầu (thế giới đang chơi). Chỉ chép vào /data ở lần chạy đầu.
COPY seed /seed
COPY entry.sh /opt/entry.sh
RUN chmod +x /opt/entry.sh
EXPOSE 8080 8081 25565
ENTRYPOINT ["/opt/entry.sh"]
