# chạy với nạn nhân của đòn chí mạng
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/hoi {o:"chan",t:30}
execute if score #ok dq.t matches 0 run return 0
summon marker ~ ~ ~ {Tags:["dq.tam"]}
execute as @e[type=#dq:phep/muc_tieu,distance=0.01..3.5,limit=6,sort=nearest] run damage @s 3 dq:chan by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=0.01..3.5,limit=2] run damage @s 3 dq:chan by @n[type=marker,tag=dq.tam,distance=..1] from @p[tag=dq.toi,distance=0..]
kill @e[type=marker,tag=dq.tam,distance=..1]
execute as @e[type=#dq:phep/muc_tieu,distance=..3.5,limit=7] run effect give @s minecraft:slowness 2 1 true
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=..3.5,limit=2] run effect give @s minecraft:slowness 2 1 true
execute on attacker run tag @s remove dq.toi
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~1.6 ~0.1 ~ 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~1.29 ~0.1 ~0.94 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~0.49 ~0.1 ~1.52 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~-0.49 ~0.1 ~1.52 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~-1.29 ~0.1 ~0.94 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~-1.6 ~0.1 ~ 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~-1.29 ~0.1 ~-0.94 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~-0.49 ~0.1 ~-1.52 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~0.49 ~0.1 ~-1.52 0.15 0 0.15 0.12 3
particle dust_pillar{block_state:"minecraft:coarse_dirt"} ~1.29 ~0.1 ~-0.94 0.15 0 0.15 0.12 3
particle block{block_state:"minecraft:stone"} ~2.8 ~0.1 ~ 0.2 0.05 0.2 0.1 3
particle block{block_state:"minecraft:stone"} ~1.98 ~0.1 ~1.98 0.2 0.05 0.2 0.1 3
particle block{block_state:"minecraft:stone"} ~ ~0.1 ~2.8 0.2 0.05 0.2 0.1 3
particle block{block_state:"minecraft:stone"} ~-1.98 ~0.1 ~1.98 0.2 0.05 0.2 0.1 3
particle block{block_state:"minecraft:stone"} ~-2.8 ~0.1 ~ 0.2 0.05 0.2 0.1 3
particle block{block_state:"minecraft:stone"} ~-1.98 ~0.1 ~-1.98 0.2 0.05 0.2 0.1 3
particle block{block_state:"minecraft:stone"} ~ ~0.1 ~-2.8 0.2 0.05 0.2 0.1 3
particle block{block_state:"minecraft:stone"} ~1.98 ~0.1 ~-1.98 0.2 0.05 0.2 0.1 3
particle dust_plume ~ ~0.2 ~ 1.2 0.1 1.2 0.05 14
playsound minecraft:item.mace.smash_ground player @a[distance=..32] ~ ~ ~ 0.9 0.8
playsound minecraft:block.deepslate.break player @a[distance=..32] ~ ~ ~ 1 0.6
