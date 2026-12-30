package io.github.hungrywilds.ai;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.config.HungryWildsConfig;
import io.github.hungrywilds.world.Foods;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;

/** Makes a hungry predator pick the nearest player or prey animal as its target. Its own attack does the rest. */
public class HuntGoal extends TargetGoal {

    /** How much a kill lowers hunger. */
    private static final double KILL_VALUE = 60.0;

    /** A hunt ends after this many ticks without a bite or getting any closer. The prey may be behind a fence. */
    private static final long MAX_IDLE_TICKS = 20L * 30;
    /** How long to leave prey alone after that, in ticks. It gives the animal time to raid a chest instead. */
    private static final int BREAK_TICKS = 20 * 60;

    private LivingEntity quarry;
    private double range = 16.0;
    private long nextSearch;
    /** The closest this hunt has come to the quarry, and when it last got anywhere. */
    private double closest;
    private long lastProgress;
    /** The quarry of the last hunt, by its entity number, and when that hunt ended. */
    private int lastQuarry = -1;
    private long lastEnd;

    public HuntGoal(PathfinderMob mob) {
        super(mob, false);
    }

    @Override
    public boolean canUse() {
        long now = mob.level().getGameTime();
        if (now < nextSearch || mob.getTarget() != null || !HungryMob.isHungry(mob)) {
            return false;
        }
        nextSearch = now + 40 + mob.getRandom().nextInt(20);
        quarry = findQuarry();
        return quarry != null;
    }

    private LivingEntity findQuarry() {
        ServerLevel level = getServerLevel(mob);
        HungryWildsConfig config = HungryWilds.config();
        double base = HungryMob.range(mob, config.huntRange);
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;

        if (config.huntPlayers && level.getDifficulty() != Difficulty.PEACEFUL) {
            // The game never lets a range go below two blocks
            double farthest = Math.max(2.0, base * Math.max(1.0, config.carryingFoodMultiplier));
            for (Player player : level.players()) {
                double distance = mob.distanceToSqr(player);
                // The cheap check comes first. Most players are far too far away to look through their inventory
                if (distance >= bestDistance || distance > farthest * farthest) {
                    continue;
                }
                double reach = Foods.isCarryingFood(player) ? base * config.carryingFoodMultiplier : base;
                // The test leaves out creative and spectator players, and those the animal can't see
                if (TargetingConditions.forCombat().range(reach).test(level, mob, player)) {
                    best = player;
                    bestDistance = distance;
                    range = reach;
                }
            }
        }
        if (config.huntAnimals) {
            TargetingConditions conditions = TargetingConditions.forCombat().range(base);
            for (Mob prey : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(base, 6.0, base),
                    HuntGoal::isPrey)) {
                double distance = mob.distanceToSqr(prey);
                if (prey != mob && distance < bestDistance && conditions.test(level, mob, prey)) {
                    best = prey;
                    bestDistance = distance;
                    range = base;
                }
            }
        }
        return best;
    }

    /** Pets and animals with a name tag are safe, so a favorite cow can be protected. */
    private static boolean isPrey(Mob animal) {
        return animal.getType().is(HungryTags.PREY) && !animal.hasCustomName()
                && !(animal instanceof TamableAnimal pet && pet.isTame());
    }

    @Override
    public void start() {
        RangeBoost.apply(mob, range);
        mob.setTarget(quarry);
        long now = mob.level().getGameTime();
        // Some animals, such as polar bears, drop their target now and then and pick the same one again. That is still
        // the same hunt. Starting the count over each time would let it go on forever
        if (quarry.getId() != lastQuarry || now - lastEnd > MAX_IDLE_TICKS) {
            closest = mob.distanceTo(quarry);
            lastProgress = now;
        }
        lastQuarry = quarry.getId();
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        return HungryMob.wantsMore(mob) && super.canContinueToUse() && !isGettingNowhere();
    }

    private boolean isGettingNowhere() {
        if (quarry == null) {
            return false;
        }
        long now = mob.level().getGameTime();
        double distance = mob.distanceTo(quarry);
        if (distance < closest - 1.0) {
            closest = distance;
            lastProgress = now;
        } else if (quarry.getLastHurtByMob() == mob && quarry.hurtTime > 0) {
            lastProgress = now;
        }
        if (now - lastProgress < MAX_IDLE_TICKS) {
            return false;
        }
        nextSearch = now + BREAK_TICKS + mob.getRandom().nextInt(BREAK_TICKS / 2);
        return true;
    }

    /** Lets prey get a little farther away than where it was spotted before the chase ends. */
    @Override
    protected double getFollowDistance() {
        return range * 1.25;
    }

    @Override
    public void stop() {
        if (quarry != null && quarry.isDeadOrDying() && quarry.getLastHurtByMob() == mob) {
            HungryMob.feed(mob, KILL_VALUE);
        }
        quarry = null;
        lastEnd = mob.level().getGameTime();
        RangeBoost.clear(mob);
        super.stop();
    }
}
