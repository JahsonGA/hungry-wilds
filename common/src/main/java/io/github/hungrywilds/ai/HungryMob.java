package io.github.hungrywilds.ai;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.world.Seasons;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;

/** Added to every mob by a mixin. Only animals in the Hungry Wilds tags use it. */
public interface HungryMob {

    /** From 0, full, to 100, starving. */
    float hungrywilds$getHunger();

    void hungrywilds$setHunger(float hunger);

    static float hunger(Mob mob) {
        return ((HungryMob) mob).hungrywilds$getHunger();
    }

    static void feed(Mob mob, double amount) {
        HungryMob hungry = (HungryMob) mob;
        hungry.hungrywilds$setHunger((float) (hungry.hungrywilds$getHunger() - amount));
        mob.heal(1.0F);
    }

    static boolean takesPart(EntityType<?> type) {
        return type.is(HungryTags.PREDATORS) || type.is(HungryTags.BREAKERS) || type.is(HungryTags.SCAVENGERS)
                || type.is(HungryTags.CROP_EATERS);
    }

    /** Whether the animal should start looking for food. */
    static boolean isHungry(Mob mob) {
        return hunger(mob) >= HungryWilds.config().hungryAt && isWild(mob);
    }

    /** Whether an animal that is already looking for food should carry on. */
    static boolean wantsMore(Mob mob) {
        return hunger(mob) > HungryWilds.config().fullAt && isWild(mob);
    }

    /** Pets, babies, and animals on a lead or with a name tag never go after anyone's food. */
    static boolean isWild(Mob mob) {
        return !mob.isBaby() && !mob.isLeashed() && !mob.hasCustomName() && !mob.isNoAi()
                && !(mob instanceof TamableAnimal pet && pet.isTame());
    }

    static double range(Mob mob, double base) {
        return HungryWilds.config().range(base, Seasons.isWinter(mob.level()));
    }
}
