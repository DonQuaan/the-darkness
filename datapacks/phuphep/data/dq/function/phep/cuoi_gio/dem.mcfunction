# mỗi giây một lần khi đang đeo cánh
scoreboard players add @s dq.gio 0
execute if score @s dq.gio matches 1 run playsound minecraft:block.amethyst_block.chime player @s ~ ~ ~ 0.6 1.8
execute if score @s dq.gio matches 1.. run scoreboard players remove @s dq.gio 1
