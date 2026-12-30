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
    /** Shorter trips don't count as travelling, so the leader looks for another place. */
    private static final double SHORTEST_TRIP = 16.0;
    /** Half a minute. The game only asks whether to go on every other tick, so this counts those. */
    private static final int MAX_WALK_CHECKS = 10 * 30;

    /** After this many seconds of trying to follow without getting anywhere, something is in the way. */
    private static final int MAX_STUCK_SECONDS = 5;

    private final PathfinderMob mob;
    /** Livestock stays where it is kept. */
    private final boolean travels;

    /** The animal being followed, or null while leading the herd somewhere. */
    private Mob leader;
    private Vec3 journey;
    /** Where the last journey began, or null. The next one goes on from there instead of straight back. */
    private Vec3 cameFrom;
    private long nextCheck;
    private long nextJourney;
    private int walkChecks;
    private int stuckSeconds;
    private Vec3 lastPosition = Vec3.ZERO;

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
        long later = now + 20L * (60 + mob.getRandom().nextInt(60));
        if (nextJourney == 0) {
            nextJourney = later; // Settle down for a while after appearing
            return false;
        }
        // The game often finds no place, or one close by. Then try again at the next check, a few seconds from now
        Vec3 place = DefaultRandomPos.getPos(mob, TRAVEL_DISTANCE, 7);
        if (place == null || place.closerThan(mob.position(), SHORTEST_TRIP)) {
            return false;
        }
        // Someplace with only one way out, such as a small valley, would keep the herd there. So after a minute, going back is fine
        if (cameFrom != null && now < nextJourney + 20 * 60 && place.closerThan(cameFrom, SHORTEST_TRIP)) {
            return false;
        }
        cameFrom = mob.position();
        nextJourney = later;
        journey = place;
        return true;
    }

    /** Fighting, and following a player who holds out food, come before the herd. */
    private boolean isBusy() {
        return mob.getTarget() != null || mob.isVehicle() || !HungryMob.isWild(mob) || HungryMob.isTempted(mob);
    }

    @Override
    public boolean canContinueToUse() {
        if (++walkChecks > MAX_WALK_CHECKS || stuckSeconds >= MAX_STUCK_SECONDS || isBusy()) {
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
        stuckSeconds = 0;
        lastPosition = mob.position();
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
            stuckSeconds = mob.position().closerThan(lastPosition, 0.5) ? stuckSeconds + 1 : 0;
            lastPosition = mob.position();
        }
    }

    @Override
    public void stop() {
        if (stuckSeconds >= MAX_STUCK_SECONDS) {
            // The leader is probably in another pen. Pushing against the fence all day would keep this one from
            // wandering and eating grass, and sheep need grass to grow their wool back
            nextCheck = mob.level().getGameTime() + 20L * (30 + mob.getRandom().nextInt(30));
        }
        leader = null;
        journey = null;
        mob.getNavigation().stop();
        RangeBoost.clear(mob);
    }
}
