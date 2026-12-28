# Hungry Wilds

Wild animals get hungry and come looking for food. For Minecraft 1.20.1 on Forge and Fabric. Early version, not yet tested in a full game.

- **Hunger:** animals go from full to starving in 20 minutes, and twice as fast in winter with Serene Seasons.
- **All hungry animals** eat dropped food, food blocks (cakes, pies, feasts, crates, melons) and food in open containers such as baskets.
- **Large animals** also break doors, gates, trapdoors and closed containers. Iron doors stop them.
- **Predators** attack farm animals and players, and notice players carrying food from farther away.
- **Safe:** pets, babies, and animals on a lead or with a name tag don't raid. Pets and named animals aren't hunted.

Works with animals from Naturalist, Alex's Mobs, Let's Do Wilder Nature and Meadow, Critters n' Crawlers, Environmental, Faunify and Wildlife, as well as the vanilla polar bear, wolf, fox and farm animals. None of these mods is required, and other animals can be added with the tags below.

Only the server, or the player hosting the world, needs the mod.

## Settings

`config/hungrywilds.json5` holds the numbers, with a comment on each. Restart the game after changing it. `/gamerule mobGriefing false` stops all damage to blocks.

Which animals and blocks take part is set by datapack tags in `data/hungrywilds/tags`:

| Tag | Contents |
| --- | --- |
| `entity_types/predators` | Attack players and prey |
| `entity_types/breakers` | Large animals that break things |
| `entity_types/scavengers` | Small animals that only steal |
| `entity_types/prey` | Animals that get hunted |
| `blocks/food_blocks` | Blocks that are food |
| `blocks/open_containers` | Containers any animal can take from |
| `blocks/barriers`, `blocks/doorway_walls` | What large animals smash to get in |
| `blocks/keeps_contents` | Containers emptied but not broken |
| `blocks/protected` | Never touched |
| `items/ignored_food` | Food animals leave alone |

## Try it

In a copy of a world, with cheats on. The first command makes a starving bear:

```
/summon minecraft:polar_bear ~10 ~ ~ {HungryWildsHunger:100f}
/season set mid_winter
```

## Build

Needs Java 17. Run `./gradlew build` (`gradlew.bat build` on Windows). The jars are in `forge/build/libs` and `fabric/build/libs`.

## License

LGPL-3.0-only. See [LICENSE](LICENSE). Build scripts are based on the CC0 [MultiLoader Template](https://github.com/jaredlll08/MultiLoader-Template).
