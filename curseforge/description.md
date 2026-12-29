Leave bread in a chest by the woods and something will come for it. **Hungry Wilds** gives wild animals a hunger that grows over time. When it gets bad enough, they go looking for food, and your base is where the food is.

**This is an early beta.** Back up your world before adding it.

## What hungry animals do

- **Get hungry:** a fed animal is starving after 20 minutes. They start looking for food at the halfway point.
- **Steal:** they eat dropped food, food blocks such as cakes and melons, and food in open containers.
- **Graze your fields:** moose, deer, elephants, boars and other plant eaters eat ripe crops down to seedlings. The plants grow back, but the harvest is gone. Wheat and hay bales aren't safe either.
- **Farm animals too:** cows, pigs, sheep, goats and chickens get hungry and eat ripe crops, food blocks and dropped food. They never break doors or chests, and they still follow you when you hold out their food.
- **Break in:** large animals, such as bears, boars and elephants, smash wooden doors, gates, trapdoors and closed chests. If a doorway is too narrow, they break the wood beside it.
- **Come for your hoard:** storing two or more stacks of food in one place draws large animals that live in the area. The more you store, the more often one turns up.
- **Move in herds:** bison, deer, elephants, cattle, wolves and others stay together. Wild herds and packs travel, and two or three may come for your hoard at once.
- **Hunt:** wolves, bears, big cats and other predators attack farm animals and players. They notice you from farther away if you're carrying food.
- **Struggle in winter:** with Serene Seasons, animals get hungry twice as fast in winter and search farther.

## How to keep your food safe

- Use iron doors. Animals can't break them.
- Harvest crops as soon as they're ripe, because seedlings are left alone. A fence stops small animals, but large ones break wooden gates and can reach over the edge.
- Split your food between places at least 20 blocks apart, or store it more than 8 blocks below the surface.
- Don't leave food lying on the ground or in open containers.
- Give an animal a name tag or put it on a lead, and it won't raid.
- Pets and baby animals never raid. Pets and named animals aren't hunted.
- Loot chests nobody has opened yet are left alone. Shulker boxes, and placed backpacks from Traveler's Backpack and Sophisticated Backpacks, can be emptied but not destroyed.

## Animals

It works with the vanilla polar bear, wolf, fox and farm animals, and with animals from these mods. All of them are optional:

- Naturalist
- Alex's Mobs
- [Let's Do] WilderNature and [Let's Do] Meadow
- Critters n' Crawlers
- Environmental
- Faunify
- Wildlife

The mod doesn't add any new animals. Datapacks can add animals from other mods, or change which blocks count as food.

## Installing

- For Minecraft 1.20.1. Forge, NeoForge and Fabric each have their own file, so pick the one for your loader.
- On Fabric, you also need Fabric API.
- Only the server, or the player hosting the world, needs the mod. Friends can join without it.

## Settings

`config/hungrywilds.json5` sets how fast animals get hungry, how far they search and hunt, how long breaking in takes and how much food counts as a hoard. You can also turn off attacks on players, eating crops, breaking doors, hungry farm animals, hoards drawing animals, and herds. Restart the game after changing it.

To stop all damage to blocks, use `/gamerule mobGriefing false`.

## Try it

Animals take a while to get hungry. To see it right away, use a copy of your world with cheats on, and make every farm animal within 40 blocks a starving adult:

```
/execute as @e[type=#hungrywilds:farm_animals,distance=..40] run data merge entity @s {HungryWildsHunger:100f,Age:0}
```

Swap `farm_animals` for `crop_eaters`, `breakers` or `predators` to do the same with wild plant eaters, large animals that break in, or hunters.

## Known limits

- Farmer's Delight skillets and stoves aren't raided.
- On Fabric, containers from some other mods aren't noticed.
- Not yet tested in large modpacks, or with every mod listed above. If something breaks, please report it with your `latest.log`.
