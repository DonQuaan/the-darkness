# chạy với nạn nhân
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/hoi {o:"than",t:80}
execute if score #ok dq.t matches 0 run return 0
damage @s 13 dq:phep by @s from @p[tag=dq.toi,distance=0..]
summon marker ~ ~ ~ {Tags:["dq.tam"]}
execute as @e[type=#dq:phep/muc_tieu,distance=0.01..4.5,limit=8] run damage @s 3 dq:chan by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=0.01..4.5,limit=2] run damage @s 3 dq:chan by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]
kill @e[type=marker,tag=dq.tam,distance=..1]
execute on attacker run effect give @s minecraft:conduit_power 6 0 true
execute on attacker run tag @s remove dq.toi
function dq:phep/ve/set
particle splash ~ ~0.3 ~ 1.00 0.03 0.00 1 0
particle splash ~ ~0.3 ~ 0.87 0.03 0.50 1 0
particle splash ~ ~0.3 ~ 0.50 0.03 0.87 1 0
particle splash ~ ~0.3 ~ 0.00 0.03 1.00 1 0
particle splash ~ ~0.3 ~ -0.50 0.03 0.87 1 0
particle splash ~ ~0.3 ~ -0.87 0.03 0.50 1 0
particle splash ~ ~0.3 ~ -1.00 0.03 0.00 1 0
particle splash ~ ~0.3 ~ -0.87 0.03 -0.50 1 0
particle splash ~ ~0.3 ~ -0.50 0.03 -0.87 1 0
particle splash ~ ~0.3 ~ -0.00 0.03 -1.00 1 0
particle splash ~ ~0.3 ~ 0.50 0.03 -0.87 1 0
particle splash ~ ~0.3 ~ 0.87 0.03 -0.50 1 0
particle falling_water ~2.4 ~1.2 ~ 0.2 0.4 0.2 0 3
particle falling_water ~2.08 ~1.2 ~1.2 0.2 0.4 0.2 0 3
particle falling_water ~1.2 ~1.2 ~2.08 0.2 0.4 0.2 0 3
particle falling_water ~ ~1.2 ~2.4 0.2 0.4 0.2 0 3
particle falling_water ~-1.2 ~1.2 ~2.08 0.2 0.4 0.2 0 3
particle falling_water ~-2.08 ~1.2 ~1.2 0.2 0.4 0.2 0 3
particle falling_water ~-2.4 ~1.2 ~ 0.2 0.4 0.2 0 3
particle falling_water ~-2.08 ~1.2 ~-1.2 0.2 0.4 0.2 0 3
particle falling_water ~-1.2 ~1.2 ~-2.08 0.2 0.4 0.2 0 3
particle falling_water ~ ~1.2 ~-2.4 0.2 0.4 0.2 0 3
particle falling_water ~1.2 ~1.2 ~-2.08 0.2 0.4 0.2 0 3
particle falling_water ~2.08 ~1.2 ~-1.2 0.2 0.4 0.2 0 3
particle nautilus ~ ~1.5 ~ 1 0.8 1 0.4 24
particle bubble_pop ~ ~0.6 ~ 1.4 0.4 1.4 0.03 20
playsound minecraft:item.trident.thunder player @a[distance=..32] ~ ~ ~ 0.9 1.1
playsound minecraft:entity.player.splash.high_speed player @a[distance=..32] ~ ~ ~ 1 0.7
