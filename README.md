# Hungry Wilds

Wild animals get hungry and come looking for food. For Minecraft 1.21.10 on Forge, NeoForge and Fabric.

- **Hunger:** animals go from full to starving in 20 minutes, and twice as fast in winter with Serene Seasons.
- **All hungry animals** eat dropped food, food blocks (cakes, pies, feasts, crates, melons) and food in open containers such as baskets.
- **Diets:** cows, moose, deer and other plant eaters leave meat and fish alone. Wolves and big cats eat nothing else. Bears, pigs, foxes and the rest eat both.
- **Plant eaters** such as moose, deer, elephants and boars also graze ripe crops down to seedlings, and eat wheat and hay bales.
- **Farm animals** get hungry too, and eat the same things as plant eaters. A name tag or a lead stops them, and so does `farmAnimalsEat` in the settings.
- **Large animals** also break doors, gates, trapdoors and closed containers. Iron doors stop them.
- **Hoards** of food, from about two stacks in one place, draw large animals. The more food, the more often one turns up.
- **Herds:** animals such as bison, deer, cattle and wolves stay together. Wild herds and packs travel, and come to a hoard as a group.
- **Predators** attack farm animals and players, and notice players carrying food from farther away.
- **Safe:** pets, babies, and animals on a lead or with a name tag don't raid. Pets and named animals aren't hunted.

Works with animals from Naturalist, Alex's Mobs, Let's Do Wilder Nature and Meadow, Critters n' Crawlers, Environmental, Faunify and Wildlife, as well as the vanilla polar bear, wolf, fox and farm animals. None of these mods is required, and other animals can be added with the tags below.

Only the server, or the player hosting the world, needs the mod.

## Install

Get it on [CurseForge](https://www.curseforge.com/minecraft/mc-mods/hungry-wilds), or download the file for your mod loader from the [latest release](https://github.com/JahsonGA/hungry-wilds/releases/latest) and put it in the `mods` folder. On Fabric, you also need [Fabric API](https://modrinth.com/mod/fabric-api).

Found a problem? [Report it here](https://github.com/JahsonGA/hungry-wilds/issues/new/choose).

## Settings

`config/hungrywilds.json5` holds the numbers, with a comment on each. Restart the game after changing it. `/gamerule mobGriefing false` stops all damage to blocks.

Which animals and blocks take part is set by datapack tags in `data/hungrywilds/tags`:

| Tag | Contents |
| --- | --- |
| `entity_type/predators` | Attack players and prey |
| `entity_type/breakers` | Large animals that break things |
| `entity_type/scavengers` | Small animals that only steal |
| `entity_type/crop_eaters` | Plant eaters that graze ripe crops |
| `entity_type/farm_animals` | Livestock that gets hungry too |
| `entity_type/herbivores` | Animals that eat no meat or fish |
| `entity_type/carnivores` | Animals that eat only meat and fish. Those in neither tag eat both |
| `entity_type/herds` | Animals that stay together |
| `entity_type/prey` | Animals that get hunted |
| `block/food_blocks` | Blocks that are food |
| `block/meat`, `item/meat` | Food with meat or fish in it |
| `block/crops` | Extra plants to graze, besides crops that grow like wheat |
| `block/fodder`, `item/fodder` | Hay bales and wheat, which only plant eaters and farm animals eat |
| `block/open_containers` | Containers any animal can take from |
| `block/barriers`, `block/doorway_walls` | What large animals smash to get in |
| `block/keeps_contents` | Containers emptied but not broken |
| `block/protected` | Never touched |
| `item/ignored_food` | Food animals leave alone |

## Try it

In a copy of a world, with cheats on. The first command makes a starving bear:

```
/summon minecraft:polar_bear ~10 ~ ~ {HungryWildsHunger:100f}
/season set mid_winter
```

## Work on the mod

| Folder | What goes there |
| --- | --- |
| `common` | Nearly everything. It can use Minecraft, but not Forge, NeoForge or Fabric |
| `forge`, `neoforge`, `fabric` | How each loader starts the mod, and its version of `Platform` |
| `common/src/test` | Quick tests that don't need the game |
| `common/src/gametest` | Tests that run in a real world, on all three loaders |

You need Java 21 or newer. Gradle downloads Java 25 by itself, which this Minecraft version needs. On Windows, use `gradlew.bat` instead of `./gradlew`.

| Command | What it does |
| --- | --- |
| `./gradlew build` | Builds the three jars and runs the unit tests. The jars are in `build/libs` in each loader's folder |
| `./gradlew :forge:runGameTest` | Runs the game tests without opening the game. Also `:neoforge:` and `:fabric:` |
| `./gradlew :forge:runClient` | Opens the game with the mod. Also `:neoforge:` and `:fabric:` |

## Releases

This branch is for Minecraft 1.21.10. Its files also run on 1.21.9. The `beta` branch is for 1.20.1. Every Minecraft version is fully released from `main`, which holds the one that was merged last.

| Branch | `mod_version` | Release | File |
| --- | --- | --- | --- |
| `beta-1.21.10` | `1.2.3v4` | Pre-release `v1.2.3v4-1.21.10-beta` | `HungryWilds-forge-1.21.10-1.2.3v4-beta.jar` |
| `main` | `1.2.3` | Full release `v1.2.3-1.21.10` | `HungryWilds-forge-1.21.10-1.2.3.jar` |

1. Work on a branch and open a pull request into `beta-1.21.10`. Write `Fixes #12` in a commit message when it solves an issue.
2. To release a beta, raise the number after the `v` in `mod_version` in `gradle.properties`, and add what changed to `CHANGELOG.md`. Once that is on `beta-1.21.10` and every test passes on all three loaders, the beta is released.
3. When the beta is good, change `mod_version` on `beta-1.21.10` to the full version, such as `1.2.3`. That releases nothing yet.
4. Open a pull request from `beta-1.21.10` into `main` and choose **Create a merge commit**. The tests run again, and then the full release is published. With several Minecraft versions ready, merge the oldest one first: each builds on the one before it, and a version that is skipped doesn't get its release.
5. Start the next version on `beta-1.21.10`, such as `1.2.4v1`.

When a version is fully released, its betas and those of every lower version are marked **[Archived]** on GitHub, with a link to the new version. After `1.0.0`, for example, `0.1.0v6` and `1.0.0v1` are archived, but `1.0.1v1` isn't. The files stay available. CurseForge has no way to do this automatically, so archive the old betas there by hand.

If a test fails on any loader, nothing is released. `main` never takes a beta version: with `1.2.3v4`, the **Version to release** check fails on the pull request, and so does the build on `main`. A release also stops if a file name, or the version inside a jar, is anything but `1.2.3`.

Each release page has the three jars, the changes, the issues solved and reported since the last release, and links. Add your CurseForge, Modrinth, wiki and Discord pages in `gradle.properties`.

The same jars also go to [GitHub Packages](https://github.com/JahsonGA/hungry-wilds/packages), for developers who build another mod against this one. GitHub lists them as `hungrywilds.forge-1.21.10`, and a build script uses `hungrywilds:forge-1.21.10:1.2.3`, with `neoforge` or `fabric` for the other loaders. GitHub asks for a token with `read:packages` to download them. If only the **Packages** job fails, choose **Re-run failed jobs** on that run.

Each release is also uploaded to CurseForge, with its changes as the changelog. [Set it up once](curseforge/README.md#automatic-uploads); until then, that step is skipped.

The **Downloads** workflow saves the total CurseForge downloads every hour, in [`downloads.csv` on the `metrics` branch](https://github.com/JahsonGA/hungry-wilds/blob/metrics/downloads.csv).

The release, CurseForge and downloads logic lives in my private dev-tools repo. The workflows here fetch it while they run.

## Support

Hungry Wilds is free. If you enjoy it, you can [support me on Ko-fi](https://ko-fi.com/jahsonga).

## License

LGPL-3.0-only. See [LICENSE](LICENSE). Build scripts are based on the CC0 [MultiLoader Template](https://github.com/jaredlll08/MultiLoader-Template), by way of [minecraft-mod-template](https://github.com/JahsonGA/minecraft-mod-template).
