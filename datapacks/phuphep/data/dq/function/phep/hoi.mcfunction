# Hồi chiêu dùng chung, chạy với người dùng phép: trả 1 và gắn thẻ dq.toi nếu được phép, trả 0 nếu còn chờ.
execute store result score #gio dq.t run time query gametime
$execute if score @s dq.hoi.$(o) > #gio dq.t run return 0
$scoreboard players operation @s dq.hoi.$(o) = #gio dq.t
$scoreboard players add @s dq.hoi.$(o) $(t)
tag @s add dq.toi
return 1
