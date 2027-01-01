package io.github.hungrywilds.world;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import net.minecraft.world.entity.EntityType;

/**
 * What one kind of animal eats. A cow leaves steak alone and a wolf leaves bread alone, while a bear or a pig eats both.
 *
 * @param meat   eats meat and fish, and meals made with them
 * @param plants eats every other food, such as bread, fruit and vegetables
 * @param grazer also eats ripe crops, wheat and hay, which are no food for players
 */
public record Diet(boolean meat, boolean plants, boolean grazer) {

    public static Diet of(EntityType<?> type) {
        boolean herbivore = HungryTags.is(type, HungryTags.HERBIVORES);
        boolean carnivore = HungryTags.is(type, HungryTags.CARNIVORES);
        // Animals in neither tag eat everything. So do those in both, or a datapack mix-up would make them starve
        return new Diet(carnivore || !herbivore, herbivore || !carnivore,
                HungryTags.is(type, HungryTags.CROP_EATERS) || HungryTags.is(type, HungryTags.FARM_ANIMALS));
    }

    /** Whether the animal eats crops and fodder right now. That can be turned off in the settings. */
    public boolean grazes() {
        return grazer && HungryWilds.config().eatCrops;
    }

    /** Whether the animal eats this kind of food. */
    boolean allows(boolean isMeat) {
        return isMeat ? meat : plants;
    }
}
