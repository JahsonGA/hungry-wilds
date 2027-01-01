package io.github.hungrywilds;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** The datapack tags that decide who takes part and what they go after. */
public final class HungryTags {

    /** Attack players and prey when hungry. */
    public static final TagKey<EntityType<?>> PREDATORS = entity("predators");
    /** Large animals: they break doors, chests and other containers to get at food. */
    public static final TagKey<EntityType<?>> BREAKERS = entity("breakers");
    /** Smaller animals: they take dropped food, food blocks and food in open containers, but break nothing. */
    public static final TagKey<EntityType<?>> SCAVENGERS = entity("scavengers");
    /** Wild plant eaters: they graze ripe crops as well as taking what scavengers take. Breakers can be both. */
    public static final TagKey<EntityType<?>> CROP_EATERS = entity("crop_eaters");
    /** Livestock: they eat what crop eaters eat, unless that is turned off in the settings. */
    public static final TagKey<EntityType<?>> FARM_ANIMALS = entity("farm_animals");
    /** Eat no meat or fish. Animals in neither this tag nor the next one eat both. */
    public static final TagKey<EntityType<?>> HERBIVORES = entity("herbivores");
    /** Eat nothing but meat and fish. */
    public static final TagKey<EntityType<?>> CARNIVORES = entity("carnivores");
    /** Stay together with others of their kind, as a herd or a pack. */
    public static final TagKey<EntityType<?>> HERDS = entity("herds");
    /** Hunted by predators. */
    public static final TagKey<EntityType<?>> PREY = entity("prey");

    /** Blocks that are food themselves, such as cakes, pies, feasts and crates. */
    public static final TagKey<Block> FOOD_BLOCKS = block("food_blocks");
    /** The food blocks with meat or fish in them, such as a roast chicken. Plant eaters leave those alone. */
    public static final TagKey<Block> MEAT_BLOCKS = block("meat");
    /** Plants that crop eaters graze once ripe, on top of everything that grows like wheat. They need an "age". */
    public static final TagKey<Block> CROPS = block("crops");
    /** Blocks that only plant eaters and farm animals eat, such as hay bales. */
    public static final TagKey<Block> FODDER_BLOCKS = block("fodder");
    /** Doors, gates and trapdoors that breakers smash. */
    public static final TagKey<Block> BARRIERS = block("barriers");
    /** Walls that a wide breaker may knock out beside a door. */
    public static final TagKey<Block> DOORWAY_WALLS = block("doorway_walls");
    /** Containers with no lid, which even scavengers can take food from. */
    public static final TagKey<Block> OPEN_CONTAINERS = block("open_containers");
    /** Containers whose item keeps its contents. Breakers pull the food out but leave the block standing. */
    public static final TagKey<Block> KEEPS_CONTENTS = block("keeps_contents");
    /** Never raided or broken. */
    public static final TagKey<Block> PROTECTED = block("protected");

    /** Items that only plant eaters and farm animals eat, though players can't, such as wheat. */
    public static final TagKey<Item> FODDER = TagKey.create(Registries.ITEM, id("fodder"));
    /** Meat, fish, and meals made with them. Plant eaters leave these alone. */
    public static final TagKey<Item> MEAT = TagKey.create(Registries.ITEM, id("meat"));
    /** Food that animals leave alone. */
    public static final TagKey<Item> IGNORED_FOOD = TagKey.create(Registries.ITEM, id("ignored_food"));

    private HungryTags() {
    }

    /** Whether a kind of animal has a tag. The game only answers that for an animal itself, not for its type. */
    public static boolean is(EntityType<?> type, TagKey<EntityType<?>> tag) {
        return BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type).is(tag);
    }

    private static TagKey<EntityType<?>> entity(String path) {
        return TagKey.create(Registries.ENTITY_TYPE, id(path));
    }

    private static TagKey<Block> block(String path) {
        return TagKey.create(Registries.BLOCK, id(path));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(HungryWilds.MOD_ID, path);
    }
}
