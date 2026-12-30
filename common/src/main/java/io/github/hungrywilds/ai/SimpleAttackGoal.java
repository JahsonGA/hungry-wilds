package io.github.hungrywilds.ai;

import io.github.hungrywilds.HungryWilds;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;

/** A bite for animals that can't normally attack. The vanilla goal would crash for them, as they have no damage value. */
public class SimpleAttackGoal extends MeleeAttackGoal {

    public SimpleAttackGoal(PathfinderMob mob) {
        super(mob, 1.25D, true);
    }

    @Override
    protected void checkAndPerformAttack(LivingEntity target) {
        if (canPerformAttack(target)) {
            resetAttackCooldown();
            mob.swingForAttack(InteractionHand.MAIN_HAND);
            target.hurtServer(getServerLevel(mob), mob.damageSources().mobAttack(mob),
                    (float) HungryWilds.config().fallbackDamage);
        }
    }
}
