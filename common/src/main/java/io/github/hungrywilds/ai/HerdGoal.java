package io.github.hungrywilds.ai;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Keeps animals of one kind together. The oldest one around leads and the others stay close to it.
 * Wild leaders set off for a new place now and then, which makes the whole herd or pack travel.
 */
public class HerdGoal extends Goal {

    private static final double SPEED = 1.0D;
    /** How far away an animal notices others of its kind. */
    private static final double HERD_RANGE = 32.0;
    /** Followers come closer when the leader is farther away than this. */
    private static final double TOO_FAR = 10.0;
    /** Close enough. Leaves room, so a herd doesn't push itself into a heap. */
    private static final double CLOSE_ENOUGH = 5.0;
    /** How far a herd travels at a time. */
    private static final int TRAVEL_DISTANCE = 24;
    /** Half a minute. The game only asks whether to go on every other tick, so this counts those. */
    private static final int MAX_WALK_CHECKS = 10 * 30;

    private final PathfinderMob mob;
    /** Livestock stays where it is kept. */
    private final boolean travels;

    /** The animal being followed, or null while leading the herd somewhere. */
    private Mob leader;
    private Vec3 journey;
    private long nextCheck;
    private long nextJourney;
    private int walkChecks;

    public HerdGoal(PathfinderMob mob) {
        this.mob = mob;
        this.travels = !mob.getType().is(HungryTags.FARM_ANIMALS);
        setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        long now = mob.level().getGameTime();
        if (now < nextCheck || !HungryWilds.config().animalsFormHerds || isBusy()) {
            return false;
        }
        // The random part spreads the searches of a herd over several ticks
        nextCheck = now + 60 + mob.getRandom().nextInt(60);
        leader = null;
        journey = null;

        boolean alone = true;
        Mob oldest = mob;
        for (Mob other : mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(HERD_RANGE, 8.0, HERD_RANGE),
                other -> other != mob && other.getType() == mob.getType() && HungryMob.isWild(other))) {
            alone = false;
            // Everyone has to agree on the leader without talking. The game numbers animals as they appear
            if (other.getId() < oldest.getId()) {
                oldest = other;
            }
        }
        if (oldest != mob) {
            leader = oldest;
            return !mob.closerThan(leader, TOO_FAR);
        }
        if (alone || !travels || now < nextJourney) {
            return false;
        }
        boolean first = nextJourney == 0;
        nextJourney = now + 20L * (60 + mob.getRandom().nextInt(60));
        if (first) {
            return false; // Settle down for a while after appearing
        }
        journey = DefaultRandomPos.getPos(mob, TRAVEL_DISTANCE, 7);
        return journey != null;
    }

    /** Fighting, and following a player who holds out food, come before the herd. */
    private boolean isBusy() {
        return mob.getTarget() != null || mob.isVehicle() || !HungryMob.isWild(mob) || HungryMob.isTempted(mob);
    }

    @Override
    public boolean canContinueToUse() {
        if (++walkChecks > MAX_WALK_CHECKS || isBusy()) {
            return false;
        }
        if (leader != null) {
            return leader.isAlive() && !mob.closerThan(leader, CLOSE_ENOUGH);
        }
        return !mob.getNavigation().isDone();
    }

    @Override
    public void start() {
        walkChecks = 0;
        RangeBoost.apply(mob, HERD_RANGE + 8.0);
        if (leader == null) {
            mob.getNavigation().moveTo(journey.x, journey.y, journey.z, SPEED);
        }
    }

    @Override
    public void tick() {
        // The leader moves too, so look for a new way every second
        if (leader != null && walkChecks % 10 == 1) {
            mob.getNavigation().moveTo(leader, SPEED);
        }
    }

    @Override
    public void stop() {
        leader = null;
        journey = null;
        mob.getNavigation().stop();
        RangeBoost.clear(mob);
    }
}
