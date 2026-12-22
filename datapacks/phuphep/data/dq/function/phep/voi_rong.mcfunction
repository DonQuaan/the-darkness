# chạy với nạn nhân
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/hoi {o:"voi",t:40}
execute if score #ok dq.t matches 0 run return 0
damage @s 10 dq:phep by @s from @p[tag=dq.toi,distance=0..]
execute as @e[type=#dq:phep/muc_tieu,distance=0.01..3.5,limit=7] run damage @s 2 dq:phep by @s from @p[tag=dq.toi,distance=0..]
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=0.01..3.5,limit=2] run damage @s 2 dq:phep by @s from @p[tag=dq.toi,distance=0..]
effect give @e[type=#dq:phep/muc_tieu,distance=..3.5,limit=8] minecraft:levitation 1 7 true
execute on attacker run tag @s remove dq.toi
particle bubble_pop ~0.5 ~ ~ 0.08 0.08 0.08 0.02 4
particle splash ~0.37 ~0.28 ~0.46 0.08 0.08 0.08 0.02 4
particle bubble_pop ~-0.15 ~0.56 ~0.66 0.08 0.08 0.08 0.02 4
particle splash ~-0.7 ~0.84 ~0.33 0.08 0.08 0.08 0.02 4
particle bubble_pop ~-0.77 ~1.12 ~-0.38 0.08 0.08 0.08 0.02 4
particle splash ~-0.2 ~1.4 ~-0.93 0.08 0.08 0.08 0.02 4
particle bubble_pop ~0.66 ~1.68 ~-0.8 0.08 0.08 0.08 0.02 4
particle splash ~1.13 ~1.96 ~0.02 0.08 0.08 0.08 0.02 4
particle bubble_pop ~0.74 ~2.24 ~0.97 0.08 0.08 0.08 0.02 4
particle splash ~-0.32 ~2.52 ~1.27 0.08 0.08 0.08 0.02 4
particle bubble_pop ~-1.28 ~2.8 ~0.58 0.08 0.08 0.08 0.02 4
particle splash ~-1.32 ~3.08 ~-0.68 0.08 0.08 0.08 0.02 4
particle bubble_pop ~-0.31 ~3.36 ~-1.55 0.08 0.08 0.08 0.02 4
particle splash ~1.08 ~3.64 ~-1.27 0.08 0.08 0.08 0.02 4
particle bubble_pop ~1.76 ~3.92 ~0.06 0.08 0.08 0.08 0.02 4
particle splash ~1.1 ~4.2 ~1.49 0.08 0.08 0.08 0.02 4
particle bubble_pop ~-0.5 ~4.48 ~1.87 0.08 0.08 0.08 0.02 4
particle splash ~-1.86 ~4.76 ~0.81 0.08 0.08 0.08 0.02 4
particle falling_water ~ ~3 ~ 0.9 1.2 0.9 0 30
particle cloud ~ ~0.2 ~ 0.8 0.05 0.8 0.04 10
playsound minecraft:item.trident.riptide_2 player @a[distance=..32] ~ ~ ~ 0.8 0.8
playsound minecraft:entity.player.splash.high_speed player @a[distance=..32] ~ ~ ~ 0.9 0.9
