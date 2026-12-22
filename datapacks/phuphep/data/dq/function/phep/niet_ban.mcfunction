# chạy với người mặc áo vừa trúng đòn (còn sống)
execute store result score #gio dq.t run time query gametime
execute if score @s dq.hoi.niet > #gio dq.t run return 0
execute store result score #mau dq.t run data get entity @s Health 10
execute store result score #nguong dq.t run attribute @s minecraft:max_health get 2.5
execute unless score #mau dq.t matches 1.. run return 0
execute if score #mau dq.t > #nguong dq.t run return 0
function dq:phep/hoi {o:"niet",t:6000}
effect give @s minecraft:regeneration 5 2 true
effect give @s minecraft:fire_resistance 10 0 true
summon marker ~ ~ ~ {Tags:["dq.tam"]}
execute as @e[type=#dq:phep/muc_tieu,distance=..6,limit=12] run damage @s 5 dq:chan by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=..6,limit=2] run damage @s 5 dq:chan by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]
kill @e[type=marker,tag=dq.tam,distance=..1]
tag @s remove dq.toi
execute rotated ~ 0 run function dq:phep/ve/canh_lua
particle flame ~ ~0.4 ~ 1.00 0.03 0.00 0.45 0
particle flame ~ ~0.4 ~ 0.95 0.03 0.31 0.45 0
particle flame ~ ~0.4 ~ 0.81 0.03 0.59 0.45 0
particle flame ~ ~0.4 ~ 0.59 0.03 0.81 0.45 0
particle flame ~ ~0.4 ~ 0.31 0.03 0.95 0.45 0
particle flame ~ ~0.4 ~ 0.00 0.03 1.00 0.45 0
particle flame ~ ~0.4 ~ -0.31 0.03 0.95 0.45 0
particle flame ~ ~0.4 ~ -0.59 0.03 0.81 0.45 0
particle flame ~ ~0.4 ~ -0.81 0.03 0.59 0.45 0
particle flame ~ ~0.4 ~ -0.95 0.03 0.31 0.45 0
particle flame ~ ~0.4 ~ -1.00 0.03 0.00 0.45 0
particle flame ~ ~0.4 ~ -0.95 0.03 -0.31 0.45 0
particle flame ~ ~0.4 ~ -0.81 0.03 -0.59 0.45 0
particle flame ~ ~0.4 ~ -0.59 0.03 -0.81 0.45 0
particle flame ~ ~0.4 ~ -0.31 0.03 -0.95 0.45 0
particle flame ~ ~0.4 ~ -0.00 0.03 -1.00 0.45 0
particle flame ~ ~0.4 ~ 0.31 0.03 -0.95 0.45 0
particle flame ~ ~0.4 ~ 0.59 0.03 -0.81 0.45 0
particle flame ~ ~0.4 ~ 0.81 0.03 -0.59 0.45 0
particle flame ~ ~0.4 ~ 0.95 0.03 -0.31 0.45 0
particle totem_of_undying ~ ~1 ~ 0.4 0.7 0.4 0.35 40
playsound minecraft:item.totem.use player @a[distance=..32] ~ ~ ~ 0.6 1.2
playsound minecraft:entity.blaze.shoot player @a[distance=..32] ~ ~ ~ 1 0.6
title @s actionbar {"text":"Niết Bàn! Từ tro tàn, bạn đứng dậy.","color":"gold"}
