# Nạp một mẻ vào nửa rương đầu tiên còn nhận được; đầy hết thì mẻ bị huỷ (đó là đồ thừa)
scoreboard players set #xong mf_cat 0
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^-1 ^ ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^-1 ^ ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^-1 ^ ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^ ^ ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^ ^ ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^ ^ ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^1 ^ ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^1 ^ ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^1 ^ ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^2 ^ ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^2 ^ ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^2 ^ ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^-1 ^1 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^-1 ^1 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^-1 ^1 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^ ^1 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^ ^1 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^ ^1 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^1 ^1 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^1 ^1 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^1 ^1 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^2 ^1 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^2 ^1 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^2 ^1 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^-1 ^2 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^-1 ^2 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^-1 ^2 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^ ^2 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^ ^2 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^ ^2 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^1 ^2 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^1 ^2 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^1 ^2 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^2 ^2 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^2 ^2 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^2 ^2 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^-1 ^3 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^-1 ^3 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^-1 ^3 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^ ^3 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^ ^3 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^ ^3 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^1 ^3 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^1 ^3 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^1 ^3 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^2 ^3 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^2 ^3 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^2 ^3 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^-1 ^4 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^-1 ^4 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^-1 ^4 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^ ^4 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^ ^4 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^ ^4 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^1 ^4 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^1 ^4 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^1 ^4 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^2 ^4 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 run loot insert ^2 ^4 ^1 loot mayfarm:cat/do
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^2 ^4 ^1 container.* minecraft:red_sand
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 1 run playsound minecraft:block.sand.fall block @a ^ ^6 ^ 0.6 0.8
