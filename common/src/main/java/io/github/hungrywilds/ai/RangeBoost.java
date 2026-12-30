package io.github.hungrywilds.ai;

import io.github.hungrywilds.HungryWilds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;

/**
 * Pathfinding gives up beyond an animal's follow range, which is often only 16 blocks.
 * This raises it while a hungry goal runs. It isn't left on, because it would also make animals angry from farther away.
 */
final class RangeBoost {

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(HungryWilds.MOD_ID, "range");

    /** The game counts every animal's range as at least this much when it looks for a path. */
    private static final double LEAST_PATH_RANGE = 16.0;

    private RangeBoost() {
    }

    static void apply(Mob mob, double wanted) {
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range == null) {
            return;
        }
        range.removeModifier(ID);
        if (range.getValue() < wanted) {
            range.addTransientModifier(new AttributeModifier(ID,
                    wanted - range.getValue(), AttributeModifier.Operation.ADD_VALUE));
        }
        limitSearch(mob, range);
    }

    /**
     * Keeps the amount of ground the game searches for a path the same as without the boost. The game raises it along
     * with the range, so a herd with no way to its food would take several times as long to find that out.
     */
    private static void limitSearch(Mob mob, AttributeInstance range) {
        PathNavigation navigation = mob.getNavigation();
        // The game does this by itself, but only at the end of the tick, and the first path is needed before that
        navigation.updatePathfinderMaxVisitedNodes();
        navigation.setMaxVisitedNodesMultiplier(
                (float) (range.getBaseValue() / Math.max(LEAST_PATH_RANGE, range.getValue())));
    }

    static void clear(Mob mob) {
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) {
            range.removeModifier(ID);
            mob.getNavigation().updatePathfinderMaxVisitedNodes();
            mob.getNavigation().resetMaxVisitedNodesMultiplier();
        }
    }
}
