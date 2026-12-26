# WynnPath

> ⚠️ **Work in progress, use at your own risk.** The mod follows the public Wynncraft rules as we read them, but it has **not** been
> approved by the Wynncraft moderators, and most recent features have not been confirmed in the game yet.

**Your path through Wynncraft.** A client-side Fabric mod that tells you what to wear, what to skill and where to go next,
written for players who are new to the server and useful for those who are not.

Minecraft 26.4 · Fabric Loader 0.20.1 or newer · Java 25 · needs [Fabric API](https://modrinth.com/mod/fabric-api) and
[Wynntils](https://modrinth.com/mod/wynntils) (both installed separately)

## What it does
| Area | Features |
|---|---|
| **Builds** | 167 calculated builds for all five classes with gear for every level range, build editor with damage, powders, ability tree and tomes, short codes for sharing |
| **Gear** | Compares an item with what you wear and with your build, and rates its rolls |
| **Prices** | Price of the item you look at: from your own market visits, or from WynnVentory with your own key |
| **Map** | Own map and minimap, waypoints, farm spots, boss altars, waypoint packs you can share |
| **Storage** | A searchable book of the bank pages you have opened yourself |
| **Raids, wars, professions** | Raid times and loot, war timers, crafting calculator, feeding plan for mounts |
| **Trades** | Which sales and purchases are finished and wait for you in the trade market |
| **Look** | One block-style look for the mod and for the Wynntils windows; can be switched off |

Languages: English, German, French, Spanish, Italian.

## What it does not do
- It never clicks through menus, sorts, loots, drinks or fights for you. Skill points and abilities are set only after your
  click, through the loadout function of Wynntils.
- No entity, mob or chest radar, no spawn or drop alerts, no cave maps.
- It never scans the trade market. It reads what you have opened.

## Privacy
WynnPath itself sends requests to two services only: the official Wynncraft API, and WynnVentory if you enter a key of your
own. Your key and your settings stay in `config/wynnpath.json` on your computer. There is no tracking.

## Installing
**[Download the latest version](https://github.com/ParanormX/WynnPath/releases/latest)**, or build it yourself (see below).

1. Install Fabric Loader for Minecraft 26.4.
2. Put Fabric API, Wynntils and `wynnpath-<version>.jar` into the `mods` folder. Keep only **one** WynnPath version there.
3. In the game, type `/wynnpath` or click the icon next to your inventory.

## Building from source
Windows, Python 3.12, and Minecraft 26.4 with Fabric Loader, Fabric API and Wynntils (5.0.0-beta.4 or newer) installed through the
official launcher. The script uses the Java 25 that comes with the launcher; no Gradle needed.

```powershell
python -I build.py
python -X utf8 tools/run_test.py
```

The first command writes `wynnpath-<version>.jar`, the second runs all tests (about 30 seconds).

Documents for developers are in German: [PROJEKT.md](PROJEKT.md) (structure, rules, pitfalls), [TODO.md](TODO.md) (open tasks),
[PRUEFLISTE.md](PRUEFLISTE.md) (what to check in the game), [wissen/](wissen/README.md) (research with sources).
Please open an issue before you start on something, and read the rules in PROJEKT.md, section 3, first.

## Do not trust us, check it yourself
You do not know us, so do not run anything here just because we say it is safe.

| Question | Where to look |
|---|---|
| Who does the mod talk to? | Search `src` for `HttpClient`: only `Lookup`, `Anni` (both `api.wynncraft.com`) and `Prices` (`wynnventory.com`, only with your own key) |
| Which files does it write? | Search for `Files.` and `ImageIO.write`: its own settings and storage book in `config`, and item pictures (clipboard on Windows, `screenshots` elsewhere) |
| Does it touch my account? | Search for `getAccessToken` or `getSessionId`: no hits, the mod never reads your login |
| Does it start programs or load code? | Search for `ProcessBuilder`, `Runtime.getRuntime`, `URLClassLoader`: no hits |
| What does the build script do? | Read `build.py` first, it is under 100 lines and only calls the Java compiler |

**Safest way:** download the source here, read it, build the mod yourself and use only your own file. If you were given a finished
JAR, compare it with your own build before you use it. The tool only reads both files:

```powershell
python -I tools/compare_jar.py downloaded.jar wynnpath-0.30.0.jar
```

`SAME CONTENT` means it was made from the source you see here. Get Fabric API and Wynntils only from their official pages.

## Limits
Damage numbers and "better or worse" are estimates; major IDs and aspects are not fully calculated. Farm levels are
approximate. Some boss altars have no documented height, the tooltip says so.

## License and credits
Copyright (c) 2026 WynnPath. Code and our own files: [MIT License](LICENSE), you may use, change and share them.
The license does not cover names, items and texts that belong to Wynncraft or Mojang. Item and map data: official Wynncraft API;
place names, coordinates and levels partly from the [Wynncraft Wiki](https://wynncraft.wiki.gg). WynnPath is an unofficial mod, not affiliated with Wynncraft, Mojang or Microsoft.
