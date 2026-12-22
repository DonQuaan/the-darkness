# chạy với nạn nhân, hướng nhìn của nạn nhân; sát thương thêm đã nằm trong nhát chém
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/hoi {o:"anh",t:120}
execute if score #ok dq.t matches 0 run return 0
execute on attacker run tag @s remove dq.toi
effect give @s minecraft:slowness 1 4 true
effect give @s minecraft:blindness 2 0 true
scoreboard players set #thong dq.t 0
execute anchored eyes positioned ^ ^ ^ anchored feet on attacker facing entity @s eyes store result score #thong dq.t run function dq:phep/dich_anh/nhin
execute if score #thong dq.t matches 1 rotated ~ 0 if block ^0.25 ^0.1 ^-0.3 #dq:phep/trong if block ^0.25 ^1.1 ^-0.3 #dq:phep/trong if block ^-0.25 ^0.1 ^-0.3 #dq:phep/trong if block ^-0.25 ^1.1 ^-0.3 #dq:phep/trong if block ^0.25 ^0.1 ^-0.6 #dq:phep/trong if block ^0.25 ^1.1 ^-0.6 #dq:phep/trong if block ^-0.25 ^0.1 ^-0.6 #dq:phep/trong if block ^-0.25 ^1.1 ^-0.6 #dq:phep/trong if block ^0.25 ^0.1 ^-0.9 #dq:phep/trong if block ^0.25 ^1.1 ^-0.9 #dq:phep/trong if block ^-0.25 ^0.1 ^-0.9 #dq:phep/trong if block ^-0.25 ^1.1 ^-0.9 #dq:phep/trong if block ^0.25 ^0.1 ^-1.2 #dq:phep/trong if block ^0.25 ^1.1 ^-1.2 #dq:phep/trong if block ^-0.25 ^0.1 ^-1.2 #dq:phep/trong if block ^-0.25 ^1.1 ^-1.2 #dq:phep/trong if block ^0.25 ^0.1 ^-1.5 #dq:phep/trong if block ^0.25 ^1.1 ^-1.5 #dq:phep/trong if block ^-0.25 ^0.1 ^-1.5 #dq:phep/trong if block ^-0.25 ^1.1 ^-1.5 #dq:phep/trong positioned ^ ^ ^-1.5 unless block ~ ~-0.6 ~ #dq:phep/trong unless block ~ ~-0.6 ~ #dq:phep/nguy_hiem run return run function dq:phep/dich_anh/toi
function dq:phep/dich_anh/khoi
