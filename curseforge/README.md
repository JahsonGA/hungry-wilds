# CurseForge listing

What to enter when creating the project at [authors.curseforge.com](https://authors.curseforge.com/#/projects/create/choose-game). Update these files when the page changes.

## Project

| Field | Value |
| --- | --- |
| Game | Minecraft |
| Class | Mods |
| Name | Hungry Wilds |
| Summary | Wild animals get hungry and come for your food: they raid chests, break down doors, and hunt farm animals and players. |
| Description | [description.md](description.md) |
| Logo | [logo.png](logo.png), 400x400 |
| Main category | Mobs (under World Gen) |
| Additional categories | Adventure and RPG, Food |
| License | GNU Lesser General Public License version 3 (LGPLv3) |
| Source, if asked | https://github.com/JahsonGA/hungry-wilds |
| Issues, if asked | https://github.com/JahsonGA/hungry-wilds/issues |

The two GitHub links only work for other people once the repository is public.

## Files

Upload the three jars from the [releases page](https://github.com/JahsonGA/hungry-wilds/releases) as three separate files. All three get:

| Field | Value |
| --- | --- |
| Release type | Beta for a `-beta` jar, Release for a full version |
| Minecraft version | 1.20.1 |
| Environment | Client and Server. Client covers single-player and hosting a world for friends |
| Java, if asked | Java 17 |
| Changelog | The section for the version in [CHANGELOG.md](../CHANGELOG.md) |

Tick only the loader named in the file:

| Jar | Mod loader | Required dependency |
| --- | --- | --- |
| `HungryWilds-forge-...` | Forge | None |
| `HungryWilds-neoforge-...` | NeoForge | None |
| `HungryWilds-fabric-...` | Fabric | `fabric-api` |

Optional dependencies, for all three where the mod exists for that loader: `naturalist`, `alexs-mobs`, `lets-do-wildernature`, `lets-do-meadow`, `critters-n-crawlers`, `faunify`, `serene-seasons`, `farmers-delight`. Environmental and Wildlife are supported too; search for them by name.

The CurseForge app only offers a project to everyone once it has a file of type Release.

## After it is approved

Put the page's address in `link_curseforge` in `gradle.properties` on the `beta` branch. Every later release page then links to it.
