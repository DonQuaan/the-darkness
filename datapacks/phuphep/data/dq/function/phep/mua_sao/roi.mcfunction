execute as @e[type=#dq:phep/muc_tieu,distance=0.01..3.5,limit=8] run damage @s 3 dq:phep by @s from @p[tag=dq.toi,distance=0..]
execute as @e[type=!#dq:phep/muc_tieu,tag=dqboss,distance=0.01..3.5,limit=2] run damage @s 3 dq:phep by @s from @p[tag=dq.toi,distance=0..]
function dq:phep/ve/sao
