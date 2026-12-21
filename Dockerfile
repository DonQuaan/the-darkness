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

# Mod tải sẵn từ Modrinth (đã kiểm sha512); itzg chép /mods vào /data/mods mỗi lần chạy.
COPY server-mods /mods
COPY datapacks /datapacks
# Dữ liệu ban đầu (thế giới đang chơi). Chỉ chép vào /data ở lần chạy đầu.
COPY seed /seed
ADD https://github.com/playit-cloud/playit-agent/releases/download/v0.15.26/playit-linux-amd64 /opt/playit/playit
RUN chmod +x /opt/playit/playit
COPY entry.sh /opt/entry.sh
RUN chmod +x /opt/entry.sh
EXPOSE 8080 25565
ENTRYPOINT ["/opt/entry.sh"]
