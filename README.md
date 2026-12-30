# The Darkness

<p align="center"><img src="thuong-hieu/banner.png" alt="The Darkness Modpack" width="760"></p>

<p align="center"><img src="thuong-hieu/logo-512.png" alt="The Darkness logo: a gothic castle in front of a huge moon" width="200"></p>

**English** | [Tiếng Việt](README.vi.md)

A Minecraft **Fabric 26.4.1** modpack built around one custom mod, *The Darkness*, plus about 220 mods by other authors. It adds bosses with their own mechanics, bell-triggered base raids, a shared project board, ready-made farm machines and iron-to-netherite chests, and it ships everything needed to run the pack on a dedicated server, including a setup that hosts the server on Cloudflare Workers + Containers with no VPS and no open port at home.

| | |
|---|---|
| Latest version | **v2.0.1** (pack, custom mod and source). See [Releases](../../releases) |
| Minecraft · Loader | 26.4.1 · Fabric |
| Mods by other authors | 218 on the client, 172 on the server (downloaded from Modrinth at install time) |
| Custom mod | `the-darkness`, one jar for both client and server, about 1,190 Java files |
| Languages in game | Vietnamese (guide book, tooltips, messages) |
| License | [PolyForm Noncommercial 1.0.0](LICENSE.md); commercial use needs a paid licence, see [COMMERCIAL.md](COMMERCIAL.md) |
| Changes per version | [CHANGELOG.md](CHANGELOG.md) |

## What is inside

| Part | What it does |
|---|---|
| Bosses (`dqboss`) | 12 bosses, each with phases, telegraphed attacks and its own arena rules; they get easier after repeated deaths |
| Raids (`dqraid`) | Ring the bell at your base to start a raid; waves scale with the number of players and the raid count |
| Project board (`dqduan`) | A shared list of goals for the whole group, and the **G** key screen "What should I do now?" |
| Farm machines (`dqmay`) | Nine tested farm designs that can be pasted in game; the same designs ship as `.litematic` files |
| Nightfall (`dqkhu`) | 24 dark land cells around the world spawn; clear roots, beat a warden and build a lighthouse to light each one for good. Off by default |
| Spirit (`dqlinh`) | Gear you use a lot earns levels that belong to the player; 12 legendary items can awaken one ability each. Off by default |
| Hearth (`dqmaiam`) | A campfire becomes the hearth of a home: furnish it, raise it through ten tiers, rest there to gain Warmth. Off by default |
| Ancient History (`dqcosu`) | Twelve cases written onto structures that really exist in your world: brush for clues, submit a verdict, find the buried chest. Off by default |
| Chests (`dqruong`) | Iron, gold, diamond and netherite chests |
| Balance (`dqcanbang`, `dqquai`) | Gear tuning across mods, and mobs that grow stronger as in-game days pass |
| Server load (`dqtoiuu`) | Entity selector index, item merging, and guards that keep the server alive when another mod throws |
| Admin and map (`quantri`, `src/`) | Web admin panel, public web map, incremental world backups |
| Player side (`duongham`) | Recipe hints on item tooltips, the **G** key screens. From v1.4.3 the mod built from this repository makes no outbound connection from the player's computer |

### The Darkness Nightfall Lib

`mod-lib/` holds a second, small mod (id `the-darkness-lib`) with its own version numbers and its own `lib-v*` tags. It carries the pack's hand-written data (30 enchantments, villager trade balance, farm machine loot) as ordinary mod data, and it repairs old-format loot tables of other mods in memory, falling back to the original table when the game refuses the repaired one. It does not need the custom mod above, and the custom mod does not need it. Build it with `bash mod-lib/build.sh`: same prerequisites as `mod/build.sh`, plus `client-mods/fabric-api-*.jar` and the pack's jars in `server-mods/`. Its changes are listed at the end of [CHANGELOG.md](CHANGELOG.md).

## Playing

1. Download the `.mrpack` file of release **v2.0.1** from [Releases](../../releases).
2. Import it in a launcher that reads Modrinth packs, such as Modrinth App or Prism Launcher. The launcher downloads every mod from Modrinth.
3. Give the instance more memory than the launcher default: the pack loads about 220 mods.

Releases v1.4.1 to v1.5.0 are source milestones of the custom mod; v1.4.3 to v1.4.7 and v1.5.0 attach the mod jar only, v1.4.8 has no jar. They do change a running server: v1.4.1 changes balance and rewards right away (enhancement up to +10, rune stone affixes working again, boss and raid rewards, a longer wait between raids), and v1.4.3 gives the twelve bosses new lines. Only the systems of the 1.5 line, added from v1.4.3 on, sit behind switches that are off by default. Read [CHANGELOG.md](CHANGELOG.md) before swapping the jar. v1.5.1 unlocks every crafting recipe on join, caps build commands typed by operators and changes how raids pick bosses and themes, all as soon as the jar is swapped. v1.6.0 changes autosave timing, how a stuck connection is removed and how throwing items works right away, and adds new systems that stay off until you switch them on. The higher build limit is a separate datapack you enable yourself. v2.0.0 adds two dimensions as soon as the jar is loaded; every other new system in it stays off until you switch it on. Some parts of it have not been tried by real players yet; the changelog lists them.

What works where:

- **On a dedicated server running this pack**: everything.
- **In singleplayer**: the mods by other authors, the chests and the balance changes. Bosses, raids, farm machines, the project board and day-based mob scaling currently run on a dedicated server only. The systems marked "Off by default" in the table above also load in singleplayer, where `/congtac` (cheats on) switches them on; that has not been tried on a real client yet.

The pack does not contain and does not point to any public server. Server addresses in this repository are placeholders (`example.com`).

## Running your own server

The repository contains the full server side: `Dockerfile` and `entry.sh` (Fabric server in a container), the Cloudflare Worker in `src/` (start on demand, backups to R2, admin panel, web map, download page) and the Windows one-click installer in `cai-dat/`.

From v1.4.3 the client code of the WebSocket tunnel and the pack update check, which the Cloudflare setup in `src/` relies on, is no longer part of this repository (tag `v1.4.0` still has it): hosting behind the Worker needs your own client for that tunnel, while an ordinary server with an open port needs nothing extra.

It is source code to read, change and rebuild, not a one-click product. Needs JDK 25, Python 3.12+, Node 22; Docker and a Cloudflare account with Workers Paid only if you host on Cloudflare.

```bash
python -X utf8 tools/mods.py          # download mods listed in mods.lock.json (first run stops at packaging: the custom jar is not built yet)
bash mod/build.sh                     # builds mod/dist/the-darkness-<version>.jar
python -X utf8 tools/sua_loot.py      # regenerates the loot datapack (not in this repo: derived from other mods)
python -X utf8 tools/mods.py          # run again to build the .zip and .mrpack
python -X utf8 tools/goi_cai.py       # builds tai/ for the download page
npx wrangler deploy                   # game Worker; wrangler.tai.jsonc is the download-page Worker
```

You have to provide yourself, because they cannot be redistributed here:

- `mod/lib`, `mod/clib`: the Minecraft 26.4.1 jars (Mojang, from the official launcher), Fabric Loader and sponge-mixin (from their own sites).
- The Arcana Novum resource pack (`polymer-pack.zip`, generated by that mod on first server start): copy it to `them-client/resourcepacks/dq-hinh-arcana-polymer.zip` before packaging.
- A `seed/` folder: the starting world that the `Dockerfile` copies into the image.
- Optional, `khuon/khuon.zip`: structure templates already upgraded to the current game version, so that the first visit to an old structure does not freeze the server. Without it the image still builds and the game upgrades them on the fly. `khuon/HUONG-DAN.txt` (Vietnamese) explains how to make it.
- A `tai-lieu/` folder: where `tools/phat_hanh.sh` writes its rollback marker.

Every domain is replaced by `example.com`, Worker and bucket names by `your-*`, the account id by `YOUR_CLOUDFLARE_ACCOUNT_ID`; secrets are read from a `.secrets/` folder you create (already in `.gitignore`). Coordinates in configs and self-tests are sample coordinates around (0, 0): change `cauhinh/quantri-vungbaove.json` and the `SPAWN` and `HOME` constants in `mod/src/quantri/DonTheGioi.java` for your world.

The sample server runs without account authentication (`ONLINE_MODE=false`) and without a whitelist: anyone who has the address can join. Turn on a whitelist or authentication before you publish your server address.

Some parts are not in this repository because they are generated from, or edited copies of, files of other mods: `datapacks/sualoot`, `datapacks/bonusloot`, `datapacks/congtrinh` (the tools that generate them are in `tools/`), per-mod overrides in `datapacks/chinhmod`, the fireworks pack and the edited Arcana Novum recipes. The full list is in [NOTICE.md](NOTICE.md). Without them each mod uses its own default data, and New Year's Eve in game has no fireworks.

## Repository layout

| Folder | Content |
|---|---|
| `mod/` | The custom mod: one Java package per part (`dqboss`, `dqraid`, `dqduan`, `dqmay`, `dqruong`, `dqcanbang`, `dqquai`, `dqtoiuu`, `quantri`, `duongham`, `dqkhu`, `dqlinh`, `dqmaiam`, `dqcosu`, `dqchung` shared code) |
| `mod-lib/` | The library mod The Darkness Nightfall Lib: build script with its data gates, the loot-table repair, tests that run outside the game |
| `src/` | Cloudflare Worker: admin panel, web map (`/map`), incremental backups to R2, container start and stop, download page |
| `cai-dat/` | Download page, one-click Windows installer (`.bat` + PowerShell 5.1), guide page and the in-game guide book |
| `datapacks/` | Own datapacks: guide book, new enchantments, trade balance, advancements; `trancao` is optional and raises the build limit to y 1023, read its `README.txt` before enabling. The `Dockerfile` server turns on every folder here, so delete `datapacks/trancao` before the first build if you do not want it: a raised limit cannot be lowered again |
| `cauhinh/`, `them-client/` | Server configs, default client configs, Vietnamese text over one mod, farm blueprints (`.litematic`) |
| `tools/` | Mod downloader (sha512 checked), `.mrpack` and `.zip` packaging, release script, farm builders in Python, test machines on Cloudflare, checkers |
| `mods.lock.json` | Mods by other authors: Modrinth URLs and hashes only, no jar in this repository |

## Contributing

This project has a single author and does not take code contributions or co-maintainers. **Testers are welcome**: if you play the pack and something breaks, open an issue with your launcher, the pack version and `latest.log`.

## License

- Own code: [PolyForm Noncommercial 1.0.0](LICENSE.md). You may read, change, use and share it for **noncommercial** purposes. Making money with it (selling it, paid servers, bundling it in a paid product or service) needs a commercial licence: see [COMMERCIAL.md](COMMERCIAL.md).
- Mods, resource packs and shaders by other authors keep their own licences; this repository only points to their Modrinth pages. See [NOTICE.md](NOTICE.md).
- Not affiliated with Mojang or Microsoft.

Required Notice: Copyright (c) 2026 Nguyễn Vũ Đông Quân (https://github.com/DonQuaan)
