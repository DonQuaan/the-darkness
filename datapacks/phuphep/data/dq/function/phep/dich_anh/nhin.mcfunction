# từ mắt nạn nhân lần về mắt người chém: vướng khối là đang chém qua khe, song sắt, cửa sổ thì không được dịch sang
execute unless block ~ ~ ~ #dq:phep/trong run return 0
execute if entity @s[distance=..1.7] run return 1
execute unless entity @s[distance=..8] run return 0
execute positioned ^ ^ ^0.4 run return run function dq:phep/dich_anh/nhin
