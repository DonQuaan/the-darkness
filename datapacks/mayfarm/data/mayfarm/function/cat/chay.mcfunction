# Chạy mỗi tick khi cần gạt bật; @s = marker của máy
scoreboard players add @s mf_cat 1
execute if score @s mf_cat matches 80.. run function mayfarm:cat/me
execute if block ^ ^10 ^ minecraft:sand run particle minecraft:falling_dust{block_state:"minecraft:sand"} ^ ^7 ^ 0.15 1.2 0.15 0 2
execute if block ^ ^10 ^ minecraft:red_sand run particle minecraft:falling_dust{block_state:"minecraft:red_sand"} ^ ^7 ^ 0.15 1.2 0.15 0 2
execute if block ^ ^10 ^ minecraft:gravel run particle minecraft:falling_dust{block_state:"minecraft:gravel"} ^ ^7 ^ 0.15 1.2 0.15 0 2
