# chạy với nạn nhân
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/huyet_khe/hut
execute if score #ok dq.t matches 0 run return 0
particle dust{color:[0.62,0.0,0.04],scale:1.4} ~ ~1.1 ~ 0.25 0.4 0.25 0 14
particle damage_indicator ~ ~1.2 ~ 0.15 0.2 0.15 0.15 2
execute on attacker at @s run particle dust{color:[0.95,0.1,0.15],scale:0.9} ~ ~1.1 ~ 0.3 0.45 0.3 0 8
playsound minecraft:entity.warden.heartbeat player @a[distance=..16] ~ ~ ~ 0.8 1.5
