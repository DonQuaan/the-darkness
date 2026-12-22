# chạy với nạn nhân
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/hoi {o:"hoang",t:60}
execute if score #ok dq.t matches 0 run return 0
function dq:phep/phuong_hoang/no
execute on attacker run tag @s remove dq.toi
