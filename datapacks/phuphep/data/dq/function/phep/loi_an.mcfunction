# chạy với nạn nhân: đếm ấn, bỏ quá 6 giây thì mất ấn
execute store result score #gio dq.t run time query gametime
# đòn quét của kiếm gọi hàm này vài lần cho cùng một con trong một nhát: chỉ tính lần đầu
scoreboard players operation #hoi dq.t = @s dq.an.t
scoreboard players operation #hoi dq.t -= #gio dq.t
execute if score #hoi dq.t matches 120 run return 0
execute if score @s dq.an.t < #gio dq.t run scoreboard players set @s dq.an 0
scoreboard players operation @s dq.an.t = #gio dq.t
scoreboard players add @s dq.an.t 120
scoreboard players add @s dq.an 1
execute if score @s dq.an matches ..3 run return run function dq:phep/loi_an/an
scoreboard players set #ok dq.t 0
execute on attacker store result score #ok dq.t run function dq:phep/hoi {o:"loi",t:10}
execute if score #ok dq.t matches 0 run return run function dq:phep/loi_an/cung_nhat
scoreboard players set @s dq.an 0
execute as @e[type=#dq:phep/muc_tieu,distance=0.01..5,limit=3,sort=nearest] at @s run function dq:phep/loi_an/nhay
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=0.01..5,limit=2] at @s run function dq:phep/loi_an/nhay
execute on attacker run tag @s remove dq.toi
function dq:phep/ve/set
