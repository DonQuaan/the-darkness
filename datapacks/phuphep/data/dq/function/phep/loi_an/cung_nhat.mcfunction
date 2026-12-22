# một nhát quét trúng nhiều con thì chỉ một con gọi sét, các con kia cũng mất ấn; hồi chiêu bắt đầu ngay tick này là dấu của cùng một nhát
execute on attacker run scoreboard players operation #hoi dq.t = @s dq.hoi.loi
scoreboard players operation #hoi dq.t -= #gio dq.t
execute if score #hoi dq.t matches 10 run scoreboard players set @s dq.an 0
