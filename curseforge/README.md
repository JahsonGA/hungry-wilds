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

## Automatic uploads

Once this is set up, every GitHub release is uploaded here too, betas included, with its changes as the changelog.

1. Create the project with the values above. Its **Project ID** is a number on the project's overview page.
2. Make a token on CurseForge's [API tokens page](https://authors.curseforge.com/#/settings/api-tokens). Treat it like a password: it only goes into GitHub's secret below.
3. On GitHub, open the repo's **Settings**, then **Secrets and variables**, then **Actions**:
   - On the **Secrets** tab, add `CURSEFORGE_TOKEN` with the token.
   - On the **Variables** tab, add `CURSEFORGE_PROJECT_ID` with the number.

To upload a release that is already out, open **Actions**, choose **CurseForge**, then **Run workflow**, and enter its tag, such as `v0.1.0`. If one file fails, use **Re-run failed jobs**. Starting the workflow again would upload the others twice.

The linked projects are listed in `gradle.properties`.

## Files

What each file gets. The automatic upload fills this in; use it to check a file, or to upload one by hand from the [releases page](https://github.com/JahsonGA/hungry-wilds/releases).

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
