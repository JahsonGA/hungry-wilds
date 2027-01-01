package io.github.hungrywilds.ai;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.world.Hoards;
import io.github.hungrywilds.world.Seasons;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;

/** Added to every mob by a mixin. Only animals in the Hungry Wilds tags use it. */
public interface HungryMob {

    /** From 0, full, to 100, starving. */
    float hungrywilds$getHunger();

    void hungrywilds$setHunger(float hunger);

    /** Game time until which the animal smells a hoard of food. Not saved, because hoards are checked every minute. */
    long hungrywilds$getDrawnUntil();

    void hungrywilds$setDrawnUntil(long gameTime);

    static void drawToHoard(Mob mob, int ticks) {
        ((HungryMob) mob).hungrywilds$setDrawnUntil(mob.level().getGameTime() + ticks);
    }

    /**
     * Whether a player close by is holding out food this animal follows, such as wheat for a cow. Without this, a
     * hungry herd couldn't be led anywhere.
     */
    static boolean isTempted(Mob mob) {
        if (!(mob instanceof Animal animal)) {
            return false;
        }
        Player player = mob.level().getNearestPlayer(mob, 10.0);
        return player != null && (animal.isFood(player.getMainHandItem()) || animal.isFood(player.getOffhandItem()));
    }

    /** How far the animal smells food right now, in blocks. */
    static double smellRange(Mob mob) {
        double range = range(mob, HungryWilds.config().smellRange);
        boolean drawn = mob.level().getGameTime() < ((HungryMob) mob).hungrywilds$getDrawnUntil();
        return drawn ? Math.max(range, Hoards.DRAW_RADIUS) : range;
    }

    static float hunger(Mob mob) {
        return ((HungryMob) mob).hungrywilds$getHunger();
    }

    static void feed(Mob mob, double amount) {
        HungryMob hungry = (HungryMob) mob;
        hungry.hungrywilds$setHunger((float) (hungry.hungrywilds$getHunger() - amount));
        mob.heal(1.0F);
    }

    static boolean takesPart(EntityType<?> type) {
        return HungryTags.is(type, HungryTags.PREDATORS) || HungryTags.is(type, HungryTags.BREAKERS)
                || HungryTags.is(type, HungryTags.SCAVENGERS) || HungryTags.is(type, HungryTags.CROP_EATERS)
                || HungryTags.is(type, HungryTags.FARM_ANIMALS);
    }

    /** Whether the settings let this kind of animal look for food. */
    static boolean mayEat(Mob mob) {
        return HungryWilds.config().farmAnimalsEat || !mob.getType().is(HungryTags.FARM_ANIMALS);
    }

    /** Whether the animal should start looking for food. */
    static boolean isHungry(Mob mob) {
        return hunger(mob) >= HungryWilds.config().hungryAt && isWild(mob) && mayEat(mob);
    }

    /** Whether an animal that is already looking for food should carry on. */
    static boolean wantsMore(Mob mob) {
        return hunger(mob) > HungryWilds.config().fullAt && isWild(mob);
    }

    /** Farm animals count too. Pets, babies, and animals on a lead or with a name tag never go after anyone's food. */
    static boolean isWild(Mob mob) {
        return !mob.isBaby() && !mob.isLeashed() && !mob.hasCustomName() && !mob.isNoAi()
                && !(mob instanceof TamableAnimal pet && pet.isTame());
    }

    static double range(Mob mob, double base) {
        return HungryWilds.config().range(base, Seasons.isWinter(mob.level()));
    }
}
