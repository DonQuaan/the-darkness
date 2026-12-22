# chạy với nạn nhân của cú nện từ 3 khối trở lên
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/hoi {o:"thach",t:20}
execute if score #ok dq.t matches 0 run return 0
execute as @e[type=#dq:phep/muc_tieu,distance=0.01..4,limit=8] run damage @s 4 dq:lua by @s from @p[tag=dq.toi,distance=0..]
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=0.01..4,limit=2] run damage @s 4 dq:lua by @s from @p[tag=dq.toi,distance=0..]
execute on attacker run tag @s remove dq.toi
particle flame ~ ~0.2 ~ 1.00 0.03 0.00 0.32 0
particle flame ~ ~0.2 ~ 0.92 0.03 0.38 0.32 0
particle flame ~ ~0.2 ~ 0.71 0.03 0.71 0.32 0
particle flame ~ ~0.2 ~ 0.38 0.03 0.92 0.32 0
particle flame ~ ~0.2 ~ 0.00 0.03 1.00 0.32 0
particle flame ~ ~0.2 ~ -0.38 0.03 0.92 0.32 0
particle flame ~ ~0.2 ~ -0.71 0.03 0.71 0.32 0
particle flame ~ ~0.2 ~ -0.92 0.03 0.38 0.32 0
particle flame ~ ~0.2 ~ -1.00 0.03 0.00 0.32 0
particle flame ~ ~0.2 ~ -0.92 0.03 -0.38 0.32 0
particle flame ~ ~0.2 ~ -0.71 0.03 -0.71 0.32 0
particle flame ~ ~0.2 ~ -0.38 0.03 -0.92 0.32 0
particle flame ~ ~0.2 ~ -0.00 0.03 -1.00 0.32 0
particle flame ~ ~0.2 ~ 0.38 0.03 -0.92 0.32 0
particle flame ~ ~0.2 ~ 0.71 0.03 -0.71 0.32 0
particle flame ~ ~0.2 ~ 0.92 0.03 -0.38 0.32 0
particle lava ~1.6 ~0.3 ~ 0.2 0 0.2 0 1
particle lava ~0.8 ~0.3 ~1.39 0.2 0 0.2 0 1
particle lava ~-0.8 ~0.3 ~1.39 0.2 0 0.2 0 1
particle lava ~-1.6 ~0.3 ~ 0.2 0 0.2 0 1
particle lava ~-0.8 ~0.3 ~-1.39 0.2 0 0.2 0 1
particle lava ~0.8 ~0.3 ~-1.39 0.2 0 0.2 0 1
particle dust_pillar{block_state:"minecraft:magma_block"} ~2.2 ~0.1 ~ 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~1.78 ~0.1 ~1.29 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~0.68 ~0.1 ~2.09 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~-0.68 ~0.1 ~2.09 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~-1.78 ~0.1 ~1.29 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~-2.2 ~0.1 ~ 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~-1.78 ~0.1 ~-1.29 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~-0.68 ~0.1 ~-2.09 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~0.68 ~0.1 ~-2.09 0.15 0 0.15 0.15 3
particle dust_pillar{block_state:"minecraft:magma_block"} ~1.78 ~0.1 ~-1.29 0.15 0 0.15 0.15 3
particle explosion ~ ~0.5 ~ 0.6 0.2 0.6 0 3
particle large_smoke ~ ~0.4 ~ 1.2 0.2 1.2 0.03 16
particle flash{color:[1.0,0.55,0.2,1.0]} ~ ~0.6 ~ 0 0 0 0 1
playsound minecraft:entity.generic.explode player @a[distance=..32] ~ ~ ~ 0.7 0.8
playsound minecraft:item.firecharge.use player @a[distance=..32] ~ ~ ~ 0.8 0.7
