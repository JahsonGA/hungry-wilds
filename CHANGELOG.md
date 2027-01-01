# Changelog

<!--
What each version changes, for players. The release page shows the section for its version, for betas too.
Without a section, it lists the commit messages instead. The heading is the version without the vW: ## 1.2.3
-->

## 1.0.2

First version for Minecraft 1.21.1. The same file also works on 1.21. It needs Java 21, which the launcher installs by itself.

Naturalist's own moose, kangaroos, raccoons and skunks now take part too. Alex's Mobs and Faunify have no 1.21.1 version yet.

Animals now eat what suits them. Until now, a hungry cow would eat a steak.

- Cows, sheep, goats, moose, deer and other plant eaters leave meat and fish alone, and meals made with them.
- Wolves, big cats, crocodiles and other pure hunters eat only meat and fish. They no longer go after bread or vegetables.
- Pigs, chickens, bears, foxes and raccoons still eat everything.
- A hoard only draws animals that eat what is in it.
- Datapacks can change this with the new `herbivores`, `carnivores` and `meat` tags.

Hungry animals should put less load on the server, mostly around bases with a lot of chests or crops.

- Looking for food, checking chests and finding hoards all take less work, and hoard checks are spread out over time.
- Animals give up sooner on food they can't reach, such as crops behind a fence, and look for something else.
- A crop that has just ripened can take up to 10 seconds longer to be noticed.
- Wild herds and packs travel more reliably. Before, they often stayed put for minutes.
- Farm animals no longer keep pushing against a fence to reach a herd in another pen, which also kept sheep from growing their wool back.
- Predators give up on prey they can't reach after half a minute, and look for other food.
- A large animal that stops to rest on its way to food in the open no longer goes and breaks a nearby door.
- Food in a Farmer's Delight cooking pot no longer counts twice toward a hoard.
- On Fabric, animals also find food in Farmer's Delight cooking pots and on cutting boards, and in other mods' containers that only use Fabric's own item storage.
- Environmental's yaks eat crops, wheat and hay.
- Loot in decorated pots is no longer decided before a player gets to it.

## 1.0.1

No changes to the mod itself. Its page on jahsonga-dev.com now lists it with the other game mods, with download buttons for CurseForge and GitHub.

## 1.0.0

First full version.

- Wild animals get hungry over 20 minutes, and twice as fast in winter with Serene Seasons.
- Hungry animals eat dropped food, food blocks, and food in open containers.
- Plant eaters such as moose, deer, elephants and boars graze ripe crops down to seedlings, which grow back. They also eat wheat and hay bales.
- Large animals also break chests, wooden doors, gates and trapdoors to reach food. Iron doors stop them.
- Cows, pigs, sheep, goats and chickens get hungry too, and eat ripe crops, food blocks and dropped food. This can be turned off.
- Storing a lot of food in one place draws large animals that live in the area. The more food, the more often one turns up.
- Animals such as bison, deer, elephants, cattle and wolves stay together as a herd or pack. Wild ones travel, and come to a hoard as a group.
- Hungry predators hunt farm animals and players, and notice players carrying food from farther away.
- Pets, babies, and animals with a name tag or on a lead don't take part.
- Works with animals from Naturalist, Alex's Mobs, Let's Do Wilder Nature and Meadow, Critters n' Crawlers, Environmental, Faunify and Wildlife. None of them is required.
