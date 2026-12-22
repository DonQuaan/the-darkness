# phần thưởng của advancement ẩn: người mang giày vừa tiếp đất từ 4 khối trở lên
advancement revoke @s only dq:phep/dap_van
scoreboard players set #ok dq.t 0
execute store result score #ok dq.t run function dq:phep/hoi {o:"van",t:40}
execute if score #ok dq.t matches 0 run return 0
summon marker ~ ~ ~ {Tags:["dq.tam"]}
execute as @e[type=#dq:phep/muc_tieu,distance=..4,limit=10] run damage @s 4 dq:chan by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=..4,limit=2] run damage @s 4 dq:chan by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]
kill @e[type=marker,tag=dq.tam,distance=..1]
execute as @e[type=#dq:phep/muc_tieu,distance=..4,limit=10] run effect give @s minecraft:slowness 2 1 true
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=..4,limit=2] run effect give @s minecraft:slowness 2 1 true
tag @s remove dq.toi
particle cloud ~ ~0.15 ~ 1.00 0.03 0.00 0.32 0
particle cloud ~ ~0.15 ~ 0.94 0.03 0.34 0.32 0
particle cloud ~ ~0.15 ~ 0.77 0.03 0.64 0.32 0
particle cloud ~ ~0.15 ~ 0.50 0.03 0.87 0.32 0
particle cloud ~ ~0.15 ~ 0.17 0.03 0.98 0.32 0
particle cloud ~ ~0.15 ~ -0.17 0.03 0.98 0.32 0
particle cloud ~ ~0.15 ~ -0.50 0.03 0.87 0.32 0
particle cloud ~ ~0.15 ~ -0.77 0.03 0.64 0.32 0
particle cloud ~ ~0.15 ~ -0.94 0.03 0.34 0.32 0
particle cloud ~ ~0.15 ~ -1.00 0.03 0.00 0.32 0
particle cloud ~ ~0.15 ~ -0.94 0.03 -0.34 0.32 0
particle cloud ~ ~0.15 ~ -0.77 0.03 -0.64 0.32 0
particle cloud ~ ~0.15 ~ -0.50 0.03 -0.87 0.32 0
particle cloud ~ ~0.15 ~ -0.17 0.03 -0.98 0.32 0
particle cloud ~ ~0.15 ~ 0.17 0.03 -0.98 0.32 0
particle cloud ~ ~0.15 ~ 0.50 0.03 -0.87 0.32 0
particle cloud ~ ~0.15 ~ 0.77 0.03 -0.64 0.32 0
particle cloud ~ ~0.15 ~ 0.94 0.03 -0.34 0.32 0
particle white_ash ~1.5 ~0.4 ~ 0.3 0.2 0.3 0 4
particle white_ash ~0.75 ~0.4 ~1.3 0.3 0.2 0.3 0 4
particle white_ash ~-0.75 ~0.4 ~1.3 0.3 0.2 0.3 0 4
particle white_ash ~-1.5 ~0.4 ~ 0.3 0.2 0.3 0 4
particle white_ash ~-0.75 ~0.4 ~-1.3 0.3 0.2 0.3 0 4
particle white_ash ~0.75 ~0.4 ~-1.3 0.3 0.2 0.3 0 4
particle small_gust ~ ~0.2 ~ 1 0.05 1 0 6
playsound minecraft:entity.wind_charge.wind_burst player @a[distance=..32] ~ ~ ~ 0.7 0.8
playsound minecraft:block.wool.fall player @a[distance=..32] ~ ~ ~ 1 0.7
