package io.github.hungrywilds.ai;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;

/**
 * Pathfinding gives up beyond an animal's follow range, which is often only 16 blocks.
 * This raises it while a hungry goal runs. It isn't left on, because it would also make animals angry from farther away.
 */
final class RangeBoost {

    private static final UUID ID = UUID.fromString("6f0c1a52-6b0e-4a53-9a40-0c2f6f3c7d11");

    private RangeBoost() {
    }

    static void apply(Mob mob, double wanted) {
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range == null) {
            return;
        }
        range.removeModifier(ID);
        if (range.getValue() < wanted) {
            range.addTransientModifier(new AttributeModifier(ID, "Hungry Wilds range",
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
