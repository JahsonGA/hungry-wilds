package io.github.hungrywilds.world;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.mixin.LootTableAccessor;
import io.github.hungrywilds.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.Collections;
import java.util.Set;

/** Decides what counts as food, and handles food that is a block. */
public final class Foods {

    /** Backpack mods whose placed blocks keep their contents when broken, whatever the block is called. */
    private static final Set<String> BACKPACK_MODS = Set.of("travelersbackpack", "sophisticatedbackpacks");

    /** Nutrition of one bite or serving, about the same as a slice of pie. */
    private static final int BITE_NUTRITION = 4;
    /** Nutrition of one crop plant. A starving animal clears about eight of them. */
    private static final int CROP_NUTRITION = 3;
    /** Nutrition of a whole block with no bites, such as a crate of carrots. */
    private static final int WHOLE_BLOCK_NUTRITION = 15;

    private Foods() {
    }

    // ---- Items ----

    public static boolean isFood(ItemStack stack) {
        return !stack.isEmpty() && stack.isEdible() && !stack.is(HungryTags.IGNORED_FOOD);
    }

    /** The same for one kind of animal. Plant eaters also want fodder, which isn't food for players. */
    public static boolean isFood(ItemStack stack, Diet diet) {
        return isFood(stack) && diet.allows(isMeat(stack))
                || diet.grazes() && stack.is(HungryTags.FODDER) && !stack.is(HungryTags.IGNORED_FOOD);
    }

    /** Whether this is meat or fish, or a meal with some in it. */
    private static boolean isMeat(ItemStack stack) {
        FoodProperties food = stack.getItem().getFoodProperties();
        // Most mods mark their meat the way the game does. The tag adds fish, and meals such as a beef stew
        return food != null && food.isMeat() || stack.is(HungryTags.MEAT);
    }

    /** How much one of this item lowers an animal's hunger. */
    public static double value(ItemStack stack) {
        if (!stack.isEdible() && stack.is(HungryTags.FODDER)) {
            // A hay bale is nine wheat, so it fills an animal like any other whole block of food
            int fodder = stack.getItem() instanceof BlockItem ? WHOLE_BLOCK_NUTRITION : CROP_NUTRITION;
            return fodder * HungryWilds.config().hungerPerNutrition;
        }
        FoodProperties food = stack.getItem().getFoodProperties();
        // Some mods work their nutrition out later, so anything edible counts for at least one point
        int nutrition = food == null ? 1 : Math.max(1, food.getNutrition());
        return nutrition * HungryWilds.config().hungerPerNutrition;
    }

    public static boolean isCarryingFood(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (isFood(stack)) {
                return true;
            }
        }
        return isFood(player.getOffhandItem());
    }

    // ---- Containers ----

    /**
     * Whether this is a loot chest that nobody has opened. Looking inside would create its loot early, so animals
     * ignore those. This runs for every container near a hungry animal, so it only looks at that one value.
     */
    private static boolean isUnopenedLoot(BlockEntity blockEntity) {
        return blockEntity instanceof LootTableAccessor container && container.hungrywilds$getLootTable() != null;
    }

    public static boolean hasFood(BlockEntity blockEntity, Diet diet) {
        if (isUnopenedLoot(blockEntity)) {
            return false;
        }
        for (FoodStore store : Platform.INSTANCE.openStores(blockEntity)) {
            for (int slot = 0; slot < store.size(); slot++) {
                if (isFood(store.peek(slot), diet)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** How many food items there are, and how many of those are meat. */
    public record Count(int food, int meat) {
        static final Count NONE = new Count(0, 0);
    }

    /** Counts the food inside. Like hasFood, it leaves unopened loot chests alone. */
    public static Count countFood(BlockEntity blockEntity) {
        if (isUnopenedLoot(blockEntity)) {
            return Count.NONE;
        }
        // Some blocks open up differently on each side, and a Farmer's Delight cooking pot shows all of its food on
        // every one of them. Adding those up would count the same food twice, so go by the fullest
        Count most = Count.NONE;
        for (FoodStore store : Platform.INSTANCE.openStores(blockEntity)) {
            int count = 0;
            int meat = 0;
            for (int slot = 0; slot < store.size(); slot++) {
                ItemStack stack = store.peek(slot);
                if (isFood(stack)) {
                    count += stack.getCount();
                    meat += isMeat(stack) ? stack.getCount() : 0;
                }
            }
            if (count > most.food()) {
                most = new Count(count, meat);
            }
        }
        return most;
    }

    /** Whether breaking the block would leave its contents inside the item, out of the animal's reach. */
    public static boolean keepsContents(BlockState state) {
        return state.is(HungryTags.KEEPS_CONTENTS)
                || BACKPACK_MODS.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace());
    }

    // ---- Food blocks ----

    /** Whether there is anything left to eat. A Farmer's Delight feast stays behind as an empty plate or bones. */
    public static boolean isFoodBlock(BlockState state) {
        if (!state.is(HungryTags.FOOD_BLOCKS)) {
            return false;
        }
        IntegerProperty servings = property(state, "servings");
        return servings == null || state.getValue(servings) > 0;
    }

    /** Whether one kind of animal can eat this block: a food block it likes, or for plant eaters a crop or fodder. */
    public static boolean isFoodBlock(BlockState state, Diet diet) {
        return isFoodBlock(state) && diet.allows(state.is(HungryTags.MEAT_BLOCKS)) || diet.grazes() && isPlantFood(state);
    }

    /**
     * Eats one bite of a food block, or all of it if it doesn't come in bites.
     *
     * @return how much hunger that takes away
     */
    public static double eatBlock(Level level, BlockPos pos, BlockState state) {
        // Feasts count servings down
        IntegerProperty servings = property(state, "servings");
        if (servings != null) {
            level.setBlockAndUpdate(pos, state.setValue(servings, state.getValue(servings) - 1));
            return BITE_NUTRITION * HungryWilds.config().hungerPerNutrition;
        }
        // Cakes and pies count bites up, and the last one removes the block
        IntegerProperty bites = property(state, "bites");
        if (bites != null) {
            if (state.getValue(bites) < Collections.max(bites.getPossibleValues())) {
                level.setBlockAndUpdate(pos, state.setValue(bites, state.getValue(bites) + 1));
            } else {
                level.removeBlock(pos, false);
            }
            return BITE_NUTRITION * HungryWilds.config().hungerPerNutrition;
        }
        level.destroyBlock(pos, false);
        return WHOLE_BLOCK_NUTRITION * HungryWilds.config().hungerPerNutrition;
    }

    // ---- Crops and fodder ----

    /** Whether a plant eater can eat this block, besides the food blocks. */
    public static boolean isPlantFood(BlockState state) {
        return state.is(HungryTags.FODDER_BLOCKS) || isRipeCrop(state);
    }

    /**
     * Whether this is a crop worth eating. Seedlings aren't, so a field that was just grazed or planted is left to grow.
     * Nearly every crop, from other mods too, is a CropBlock like wheat. The tag adds plants that aren't.
     */
    public static boolean isRipeCrop(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state) && property(state, "age") != null;
        }
        if (!state.is(HungryTags.CROPS)) {
            return false;
        }
        IntegerProperty age = property(state, "age");
        return age != null && state.getValue(age).equals(Collections.max(age.getPossibleValues()));
    }

    /**
     * Grazes a ripe crop down to a seedling. The harvest is lost, but the plant grows back.
     *
     * @return how much hunger that takes away
     */
    public static double eatCrop(Level level, BlockPos pos, BlockState state) {
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        IntegerProperty age = property(state, "age");
        // Changing only the age keeps the rest of the plant as it was, such as the rope a tomato vine climbs
        level.setBlockAndUpdate(pos, state.setValue(age, Collections.min(age.getPossibleValues())));
        return CROP_NUTRITION * HungryWilds.config().hungerPerNutrition;
    }

    /** Finds a property by name, so that blocks from other mods work without depending on them. */
    private static IntegerProperty property(BlockState state, String name) {
        for (Property<?> property : state.getProperties()) {
            if (property instanceof IntegerProperty number && property.getName().equals(name)) {
                return number;
            }
        }
        return null;
    }
}
