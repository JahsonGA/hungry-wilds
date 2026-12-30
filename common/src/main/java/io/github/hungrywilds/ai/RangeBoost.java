package io.github.hungrywilds.ai;

import io.github.hungrywilds.HungryWilds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Pathfinding gives up beyond an animal's follow range, which is often only 16 blocks.
 * This raises it while a hungry goal runs. It isn't left on, because it would also make animals angry from farther away.
 */
final class RangeBoost {

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(HungryWilds.MOD_ID, "range");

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
    }

    static void clear(Mob mob) {
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) {
            range.removeModifier(ID);
        }
    }
}
