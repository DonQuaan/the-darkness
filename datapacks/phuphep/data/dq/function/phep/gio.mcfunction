# giờ của tick này cho điều kiện hồi chiêu trong các tệp phù phép; hàm chạy trước lúc thế giới tăng giờ nên cộng 1. #han: ấn đóng ngay tick này thì chưa tính
execute store result score #gio dq.t run time query gametime
scoreboard players add #gio dq.t 1
scoreboard players operation #han dq.t = #gio dq.t
scoreboard players add #han dq.t 119
