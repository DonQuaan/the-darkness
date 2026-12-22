execute as @e[type=#dq:phep/muc_tieu,distance=0.01..4,limit=10] run damage @s 5 dq:lua by @s from @p[tag=dq.toi,distance=0..]
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=0.01..4,limit=2] run damage @s 5 dq:lua by @s from @p[tag=dq.toi,distance=0..]
execute rotated ~ 0 run function dq:phep/ve/canh_lua
particle flame ~ ~0.3 ~ 1.00 0.03 0.00 0.28 0
particle flame ~ ~0.3 ~ 0.90 0.03 0.43 0.28 0
particle flame ~ ~0.3 ~ 0.62 0.03 0.78 0.28 0
particle flame ~ ~0.3 ~ 0.22 0.03 0.97 0.28 0
particle flame ~ ~0.3 ~ -0.22 0.03 0.97 0.28 0
particle flame ~ ~0.3 ~ -0.62 0.03 0.78 0.28 0
particle flame ~ ~0.3 ~ -0.90 0.03 0.43 0.28 0
particle flame ~ ~0.3 ~ -1.00 0.03 0.00 0.28 0
particle flame ~ ~0.3 ~ -0.90 0.03 -0.43 0.28 0
particle flame ~ ~0.3 ~ -0.62 0.03 -0.78 0.28 0
particle flame ~ ~0.3 ~ -0.22 0.03 -0.97 0.28 0
particle flame ~ ~0.3 ~ 0.22 0.03 -0.97 0.28 0
particle flame ~ ~0.3 ~ 0.62 0.03 -0.78 0.28 0
particle flame ~ ~0.3 ~ 0.90 0.03 -0.43 0.28 0
playsound minecraft:entity.blaze.shoot player @a[distance=..32] ~ ~ ~ 0.9 0.8
playsound minecraft:entity.phantom.flap player @a[distance=..32] ~ ~ ~ 1 0.6
playsound minecraft:item.firecharge.use player @a[distance=..32] ~ ~ ~ 0.7 1.2
