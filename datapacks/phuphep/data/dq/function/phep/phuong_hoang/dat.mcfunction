# chạy với mũi tên vừa cắm vào khối
# khối đỡ tên thay đổi (piston, đào mất) là tên rơi rồi cắm lại: mỗi mũi chỉ nổ một lần
execute if entity @s[tag=dq.no] run return 0
tag @s add dq.no
scoreboard players set #ok dq.t 0
execute on origin store result score #ok dq.t run function dq:phep/hoi {o:"hoang",t:60}
execute if score #ok dq.t matches 0 run return 0
function dq:phep/phuong_hoang/no
execute on origin run tag @s remove dq.toi
