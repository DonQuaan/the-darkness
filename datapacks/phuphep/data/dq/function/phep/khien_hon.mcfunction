# chạy với người mặc áo vừa trúng đòn
execute store result score #gio dq.t run time query gametime
execute if score @s dq.hoi.khien > #gio dq.t run return 0
execute store result score #mau dq.t run data get entity @s Health 10
execute store result score #nguong dq.t run attribute @s minecraft:max_health get 4
execute unless score #mau dq.t matches 1.. run return 0
execute if score #mau dq.t > #nguong dq.t run return 0
function dq:phep/hoi {o:"khien",t:900}
tag @s remove dq.toi
effect give @s minecraft:absorption 10 1 true
effect give @s minecraft:resistance 4 0 true
particle soul_fire_flame ~1.1 ~1 ~ 0 0.25 0 0.005 2
particle soul_fire_flame ~0.99 ~1 ~0.48 0 0.25 0 0.005 2
particle soul_fire_flame ~0.69 ~1 ~0.86 0 0.25 0 0.005 2
particle soul_fire_flame ~0.24 ~1 ~1.07 0 0.25 0 0.005 2
particle soul_fire_flame ~-0.24 ~1 ~1.07 0 0.25 0 0.005 2
particle soul_fire_flame ~-0.69 ~1 ~0.86 0 0.25 0 0.005 2
particle soul_fire_flame ~-0.99 ~1 ~0.48 0 0.25 0 0.005 2
particle soul_fire_flame ~-1.1 ~1 ~ 0 0.25 0 0.005 2
particle soul_fire_flame ~-0.99 ~1 ~-0.48 0 0.25 0 0.005 2
particle soul_fire_flame ~-0.69 ~1 ~-0.86 0 0.25 0 0.005 2
particle soul_fire_flame ~-0.24 ~1 ~-1.07 0 0.25 0 0.005 2
particle soul_fire_flame ~0.24 ~1 ~-1.07 0 0.25 0 0.005 2
particle soul_fire_flame ~0.69 ~1 ~-0.86 0 0.25 0 0.005 2
particle soul_fire_flame ~0.99 ~1 ~-0.48 0 0.25 0 0.005 2
particle sculk_soul ~0.8 ~0.3 ~ 0 0.1 0 0.04 1
particle sculk_soul ~0.4 ~0.3 ~0.69 0 0.1 0 0.04 1
particle sculk_soul ~-0.4 ~0.3 ~0.69 0 0.1 0 0.04 1
particle sculk_soul ~-0.8 ~0.3 ~ 0 0.1 0 0.04 1
particle sculk_soul ~-0.4 ~0.3 ~-0.69 0 0.1 0 0.04 1
particle sculk_soul ~0.4 ~0.3 ~-0.69 0 0.1 0 0.04 1
particle dust_color_transition{from_color:[0.55,0.95,1.0],to_color:[0.1,0.35,0.55],scale:1.3} ~ ~1 ~ 0.6 0.7 0.6 0 24
playsound minecraft:item.shield.block player @a[distance=..32] ~ ~ ~ 1 0.7
playsound minecraft:block.respawn_anchor.charge player @a[distance=..32] ~ ~ ~ 0.8 1.4
