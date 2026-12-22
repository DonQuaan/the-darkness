# Chạy mỗi lần nạp datapack (minecraft:load). Chỉnh cân bằng boss của datapack khác.
# True Ending: máu rồng mặc định 300 (vanilla 200) -> 1000 để nhóm 3-4 người giáp kim cương/netherite phải đánh vài lần.
# Mod gốc chỉ đặt 300 khi chưa có giá trị (unless score), nên đặt lại ở đây là đủ; thêm objective phòng khi mod gốc nạp sau.
scoreboard objectives add trueEnding_settings dummy
scoreboard players set dragonhealth trueEnding_settings 1000

# Fighting Styles: kỹ năng kiếm/đấm phá khối thuộc tag svm_fs:sword_destroys (fill ... air destroy). Tắt để không phạt nhầm farm/nhà.
scoreboard objectives add svm_ep.gamerule dummy
scoreboard players set doBlocksDestroy svm_ep.gamerule 0
# Fighting Styles: 3 % zombie/skeleton... được gắn "style kiếm" lúc sinh (quái khác vanilla trong farm) -> 0
scoreboard players set swordsmenMobSpawnPercent svm_ep.gamerule 0
