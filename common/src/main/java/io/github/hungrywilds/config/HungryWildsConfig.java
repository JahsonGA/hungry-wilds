package io.github.hungrywilds.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Every number a player can tune. Which animals, blocks and foods take part is decided by datapack tags instead.
 *
 * This class must not use Minecraft classes, so that the unit tests can run without the game.
 */
public final class HungryWildsConfig {

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    public @interface Comment {
        String value();
    }

    // ---- Hunger ----

    @Comment("Minutes for a fully fed animal to become starving (hunger goes from 0 to 100)")
    public double minutesToStarve = 20.0;

    @Comment("Animals start looking for food at this hunger, from 0 to 100")
    public double hungryAt = 50.0;

    @Comment("Animals stop looking for food once hunger falls to this")
    public double fullAt = 10.0;

    @Comment("How much one point of food nutrition lowers hunger. Bread has 5 points")
    public double hungerPerNutrition = 4.0;

    // ---- Winter (needs Serene Seasons) ----

    @Comment("How many times faster animals get hungry in winter")
    public double winterHungerMultiplier = 2.0;

    @Comment("How many times farther animals search and hunt in winter")
    public double winterRangeMultiplier = 1.5;

    // ---- Raiding food ----

    @Comment("How far away, in blocks, a hungry animal can smell food")
    public double smellRange = 24.0;

    @Comment("Whether plant eaters such as moose and deer graze ripe crops")
    public boolean eatCrops = true;

    @Comment("Whether large animals break doors, gates and trapdoors to reach food")
    public boolean breakBarriers = true;

    @Comment("Whether large animals too wide for a door also break the wooden blocks beside it")
    public boolean widenDoorways = true;

    @Comment("Seconds a large animal needs to break a door or container")
    public double breakSeconds = 5.0;

    @Comment("Large animals can't break blocks harder than this. Chest 2.5, wooden door 3, iron door 5")
    public double maxBreakHardness = 4.0;

    // ---- Hunting ----

    @Comment("Whether hungry predators attack players")
    public boolean huntPlayers = true;

    @Comment("Whether hungry predators attack farm animals and other prey")
    public boolean huntAnimals = true;

    @Comment("How far away, in blocks, a hungry predator notices prey or a player")
    public double huntRange = 16.0;

    @Comment("How many times farther predators notice a player who is carrying food")
    public double carryingFoodMultiplier = 1.5;

    @Comment("Damage dealt by animals that have no attack of their own")
    public double fallbackDamage = 3.0;

    /** Pulls hand-edited values back into a range the game can cope with. */
    public void clamp() {
        minutesToStarve = clamp(minutesToStarve, 0.1, 10_000);
        hungryAt = clamp(hungryAt, 1, 100);
        // An animal must be able to stop being hungry, so this always stays below hungryAt
        fullAt = clamp(fullAt, 0, hungryAt - 1);
        hungerPerNutrition = clamp(hungerPerNutrition, 0.1, 100);
        winterHungerMultiplier = clamp(winterHungerMultiplier, 0, 100);
        winterRangeMultiplier = clamp(winterRangeMultiplier, 0.1, 4);
        // Long ranges make pathfinding expensive
        smellRange = clamp(smellRange, 1, 48);
        breakSeconds = clamp(breakSeconds, 0, 600);
        maxBreakHardness = clamp(maxBreakHardness, 0, 1_000);
        huntRange = clamp(huntRange, 1, 48);
        carryingFoodMultiplier = clamp(carryingFoodMultiplier, 1, 4);
        fallbackDamage = clamp(fallbackDamage, 0, 1_000);
    }

    /** Hunger gained in one second. */
    public float hungerPerSecond(boolean winter) {
        double perSecond = 100.0 / (minutesToStarve * 60.0);
        return (float) (winter ? perSecond * winterHungerMultiplier : perSecond);
    }

    public double range(double base, boolean winter) {
        return winter ? base * winterRangeMultiplier : base;
    }

    private static double clamp(double value, double min, double max) {
        // NaN fails every comparison, so it needs its own check
        return Double.isNaN(value) ? min : Math.max(min, Math.min(max, value));
    }
}
