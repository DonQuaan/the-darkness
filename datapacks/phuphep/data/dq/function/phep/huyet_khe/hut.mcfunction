# Regeneration chạy đúng 1 giây: bậc 2 = 1 máu, bậc 3 = 3 máu. Hồi chiêu 1,5 s (cấp I) hoặc 2,5 s (cấp II) là trần hút máu.
execute store result score #gio dq.t run time query gametime
execute if score @s dq.hoi.huyet > #gio dq.t run return 0
scoreboard players operation @s dq.hoi.huyet = #gio dq.t
execute if items entity @s weapon.mainhand *[minecraft:enchantments~[{enchantments:"dq:huyet_khe",levels:{min:2}}]] run return run function dq:phep/huyet_khe/cap2
scoreboard players add @s dq.hoi.huyet 30
effect give @s minecraft:regeneration 1 2 true
return 1
