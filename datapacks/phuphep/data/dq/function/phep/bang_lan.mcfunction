# chạy với nạn nhân; is_freezing nên quái lửa đứng gần đau gấp năm
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/hoi {o:"bang",t:40}
execute if score #ok dq.t matches 0 run return 0
effect give @s minecraft:slowness 3 2 true
effect give @s minecraft:freezing 6 0 true
execute as @e[type=#dq:phep/muc_tieu,distance=0.01..4,limit=8] at @s run function dq:phep/bang_lan/lan
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=0.01..4,limit=2] at @s run function dq:phep/bang_lan/lan
execute on attacker run tag @s remove dq.toi
particle snowflake ~ ~0.5 ~ 1.00 0.03 0.00 0.35 0
particle snowflake ~ ~0.5 ~ 0.90 0.03 0.43 0.35 0
particle snowflake ~ ~0.5 ~ 0.62 0.03 0.78 0.35 0
particle snowflake ~ ~0.5 ~ 0.22 0.03 0.97 0.35 0
particle snowflake ~ ~0.5 ~ -0.22 0.03 0.97 0.35 0
particle snowflake ~ ~0.5 ~ -0.62 0.03 0.78 0.35 0
particle snowflake ~ ~0.5 ~ -0.90 0.03 0.43 0.35 0
particle snowflake ~ ~0.5 ~ -1.00 0.03 0.00 0.35 0
particle snowflake ~ ~0.5 ~ -0.90 0.03 -0.43 0.35 0
particle snowflake ~ ~0.5 ~ -0.62 0.03 -0.78 0.35 0
particle snowflake ~ ~0.5 ~ -0.22 0.03 -0.97 0.35 0
particle snowflake ~ ~0.5 ~ 0.22 0.03 -0.97 0.35 0
particle snowflake ~ ~0.5 ~ 0.62 0.03 -0.78 0.35 0
particle snowflake ~ ~0.5 ~ 0.90 0.03 -0.43 0.35 0
particle block{block_state:"minecraft:blue_ice"} ~1.1 ~0.15 ~ 0.15 0.1 0.15 0.05 3
particle block{block_state:"minecraft:blue_ice"} ~0.78 ~0.15 ~0.78 0.15 0.1 0.15 0.05 3
particle block{block_state:"minecraft:blue_ice"} ~ ~0.15 ~1.1 0.15 0.1 0.15 0.05 3
particle block{block_state:"minecraft:blue_ice"} ~-0.78 ~0.15 ~0.78 0.15 0.1 0.15 0.05 3
particle block{block_state:"minecraft:blue_ice"} ~-1.1 ~0.15 ~ 0.15 0.1 0.15 0.05 3
particle block{block_state:"minecraft:blue_ice"} ~-0.78 ~0.15 ~-0.78 0.15 0.1 0.15 0.05 3
particle block{block_state:"minecraft:blue_ice"} ~ ~0.15 ~-1.1 0.15 0.1 0.15 0.05 3
particle block{block_state:"minecraft:blue_ice"} ~0.78 ~0.15 ~-0.78 0.15 0.1 0.15 0.05 3
particle snowflake ~ ~1 ~ 0.5 0.7 0.5 0.03 16
particle item{item:"minecraft:ice"} ~ ~1 ~ 0.2 0.3 0.2 0.18 10
playsound minecraft:block.glass.break player @a[distance=..32] ~ ~ ~ 0.8 1.4
playsound minecraft:entity.player.hurt_freeze player @a[distance=..32] ~ ~ ~ 0.9 1.2
