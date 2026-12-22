# chạy với người mặc quần vừa trúng đòn
effect give @s minecraft:invisibility 2 0 true
effect give @s minecraft:speed 2 1 true
execute on attacker run effect give @s minecraft:slowness 1 3 true
execute on attacker run effect give @s minecraft:weakness 2 0 true
particle large_smoke ~ ~0.9 ~ 0.25 0.5 0.25 0.01 16
particle squid_ink ~ ~1 ~ 0.25 0.5 0.25 0.02 8
particle dust{color:[0.12,0.08,0.2],scale:1.8} ~ ~0.9 ~ 0.22 0.5 0.22 0 18
playsound minecraft:entity.illusioner.mirror_move player @a[distance=..32] ~ ~ ~ 0.9 1.2
