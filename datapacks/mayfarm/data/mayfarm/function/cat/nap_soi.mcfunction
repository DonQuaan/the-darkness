# Nạp một mẻ vào nửa rương đầu tiên còn nhận được; đầy hết thì mẻ bị huỷ (đó là đồ thừa)
scoreboard players set #xong mf_cat 0
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^4 ^ ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^4 ^ ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^4 ^ ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^5 ^ ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^5 ^ ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^5 ^ ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^6 ^ ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^6 ^ ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^6 ^ ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^7 ^ ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^7 ^ ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^7 ^ ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^4 ^1 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^4 ^1 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^4 ^1 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^5 ^1 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^5 ^1 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^5 ^1 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^6 ^1 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^6 ^1 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^6 ^1 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^7 ^1 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^7 ^1 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^7 ^1 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^4 ^2 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^4 ^2 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^4 ^2 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^5 ^2 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^5 ^2 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^5 ^2 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^6 ^2 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^6 ^2 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^6 ^2 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^7 ^2 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^7 ^2 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^7 ^2 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^4 ^3 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^4 ^3 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^4 ^3 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^5 ^3 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^5 ^3 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^5 ^3 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^6 ^3 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^6 ^3 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^6 ^3 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^7 ^3 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^7 ^3 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^7 ^3 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^4 ^4 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^4 ^4 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^4 ^4 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^5 ^4 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^5 ^4 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^5 ^4 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^6 ^4 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^6 ^4 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^6 ^4 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 0 store result score #a mf_cat if items block ^7 ^4 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 run loot insert ^7 ^4 ^1 loot mayfarm:cat/soi
execute if score #xong mf_cat matches 0 store result score #b mf_cat if items block ^7 ^4 ^1 container.* minecraft:gravel
execute if score #xong mf_cat matches 0 if score #b mf_cat > #a mf_cat run scoreboard players set #xong mf_cat 1
execute if score #xong mf_cat matches 1 run playsound minecraft:block.gravel.fall block @a ^ ^6 ^ 0.6 0.8
