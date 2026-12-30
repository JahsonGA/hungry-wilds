package io.github.hungrywilds.ai;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.platform.Platform;
import io.github.hungrywilds.world.Barriers;
import io.github.hungrywilds.world.FoodFinder;
import io.github.hungrywilds.world.FoodStore;
import io.github.hungrywilds.world.FoodTarget;
import io.github.hungrywilds.world.Foods;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Sends a hungry animal to the nearest food and makes it eat.
 *
 * Every animal eats dropped food and food blocks, and takes food from open containers.
 * Breakers also smash closed containers, and any door in the way. Crop eaters also graze ripe crops.
 */
public class FoodRaidGoal extends Goal {

    private static final double SPEED = 1.15D;
    /** Ticks between bites. */
    private static final int BITE_TICKS = 24;
    /** A raid that takes longer than this is given up, in ticks. */
    private static final int MAX_RAID_TICKS = 20 * 90;
    /** How long food that couldn't be reached is ignored, in ticks. */
    private static final long SKIP_TICKS = 20L * 120;
    /** The same for food with a clear way to it. Some animals from other mods sit down to rest on the way. */
    private static final long SHORT_SKIP_TICKS = 20L * 20;
    private static final int MAX_BARRIERS = 4;
    /** After this many foods in a row that couldn't be reached, such as the crops in a fenced field, take a break. */
    private static final int MAX_FAILURES = 3;
    /** How long that break is, in ticks. */
    private static final int BREAK_TICKS = 20 * 15;
    /** Food this close to some that couldn't be reached is probably behind the same fence, so it is ignored for a while too. */
    private static final double SAME_FENCE_RADIUS = 4.0;
    private static final long SAME_FENCE_TICKS = 20L * 45;

    // How far to look for a path, in blocks. The game searches more ground the higher this is, and searches all of it
    // when there is no way to the food. So it goes by how far the food is, with room to walk around a house
    private static final double PATH_DETOUR = 16.0;
    private static final double MIN_PATH_RANGE = 32.0;
    private static final double MAX_PATH_RANGE = 64.0;

    /** Ticks between looks for a path. */
    private static final int REPATH_TICKS = 20;
    /** The same when the last path only went part of the way. Those are the slowest to find. */
    private static final int SLOW_REPATH_TICKS = 60;
    /** How long to follow a path that leads to the food before looking again, in case there is a better one now. */
    private static final int KEEP_PATH_TICKS = 20 * 5;

    private final PathfinderMob mob;
    private final boolean breaker;
    private final boolean cropEater;

    private FoodTarget target;
    /** The door being smashed on the way, or null. */
    private BlockPos barrier;
    private final Set<BlockPos> triedBarriers = new HashSet<>();
    private final Map<BlockPos, Long> skipUntil = new HashMap<>();
    /** The same for everything around these spots. */
    private final Map<BlockPos, Long> skipAroundUntil = new HashMap<>();

    private int raidTicks;
    private int workTicks;
    private int barriersSmashed;
    private int ticksUntilRepath;
    private int stuckTicks;
    private int failures;
    /** Where the last path was meant to go, and the raid tick it was found on. */
    private BlockPos pathDestination;
    private int pathFoundAt;
    /** The last path was only the first part of a long walk. */
    private boolean firstLeg;
    /** There is no clear path and nothing to smash, so just get as close as possible. */
    private boolean lastTry;
    /** The last path led all the way to the food or door. */
    private boolean wayIsClear;
    private Vec3 lastPosition = Vec3.ZERO;
    private long nextSearch;

    public FoodRaidGoal(PathfinderMob mob, boolean breaker, boolean cropEater) {
        this.mob = mob;
        this.breaker = breaker;
        this.cropEater = cropEater;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    // ---- Starting and stopping ----

    @Override
    public boolean canUse() {
        long now = mob.level().getGameTime();
        if (now < nextSearch || mob.getTarget() != null || !HungryMob.isHungry(mob) || isTempted()) {
            return false;
        }
        // The random part spreads the searches of a herd over several ticks
        nextSearch = now + 100 + mob.getRandom().nextInt(60);
        skipUntil.values().removeIf(until -> until <= now);
        skipAroundUntil.values().removeIf(until -> until <= now);
        target = search();
        return target != null;
    }

    private FoodTarget search() {
        return FoodFinder.find(level(), mob, breaker, eatsCrops(), HungryMob.smellRange(mob), this::isSkipped);
    }

    private boolean isSkipped(BlockPos pos) {
        if (skipUntil.containsKey(pos)) {
            return true;
        }
        for (BlockPos spot : skipAroundUntil.keySet()) {
            if (spot.closerThan(pos, SAME_FENCE_RADIUS)) {
                return true;
            }
        }
        return false;
    }

    /** Large animals are after more than a handful, so they carry on. */
    private boolean isTempted() {
        return !breaker && cropEater && HungryMob.isTempted(mob);
    }

    private boolean eatsCrops() {
        return cropEater && HungryWilds.config().eatCrops;
    }

    @Override
    public boolean canContinueToUse() {
        // Being attacked, or spotting prey, gives the animal a target and ends the raid
        return target != null && raidTicks < MAX_RAID_TICKS && mob.getTarget() == null && HungryMob.wantsMore(mob)
                && !isTempted();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        raidTicks = 0;
        barriersSmashed = 0;
        failures = 0;
        triedBarriers.clear();
        goTo(target);
    }

    @Override
    public void stop() {
        clearCracks();
        if (raidTicks >= MAX_RAID_TICKS && target != null) {
            skip(target.pos(), SKIP_TICKS);
        }
        target = null;
        barrier = null;
        mob.getNavigation().stop();
        RangeBoost.clear(mob);
    }

    private void goTo(FoodTarget next) {
        target = next;
        barrier = null;
        lastTry = false;
        wayIsClear = false;
        pathDestination = null;
        if (next != null) {
            // Doors are looked for around the food, so paths can be longer than the way to it
            double distance = Math.sqrt(mob.blockPosition().distSqr(next.pos()));
            RangeBoost.apply(mob, Math.clamp(distance + PATH_DETOUR, MIN_PATH_RANGE, MAX_PATH_RANGE));
        }
        resetProgress();
    }

    private void resetProgress() {
        workTicks = 0;
        stuckTicks = 0;
        ticksUntilRepath = 0;
        firstLeg = false;
        lastPosition = mob.position();
    }

    private void skip(BlockPos pos, long ticks) {
        skipUntil.put(pos, mob.level().getGameTime() + ticks);
    }

    /** Gives up on this food and looks for something else. */
    private void abandon(long ticks) {
        skip(target.pos(), ticks);
        lookForMore();
    }

    /** Gives up on food with no way to it. Trying a whole fenced field, one plant at a time, would take a lot of paths. */
    private void abandonUnreachable() {
        skipAroundUntil.put(target.pos(), mob.level().getGameTime() + SAME_FENCE_TICKS);
        if (++failures < MAX_FAILURES) {
            abandon(SKIP_TICKS);
            return;
        }
        skip(target.pos(), SKIP_TICKS);
        clearCracks();
        goTo(null);
        nextSearch = mob.level().getGameTime() + BREAK_TICKS;
    }

    private void lookForMore() {
        clearCracks();
        goTo(search());
    }

    // ---- Each tick ----

    @Override
    public void tick() {
        // Minecraft only asks canContinueToUse every other tick, but ticks this goal on every one. So after the
        // last food is gone there can be one more tick with no target, before the goal is stopped
        if (target == null) {
            return;
        }
        raidTicks++;
        if (!isStillThere()) {
            lookForMore();
            return;
        }
        BlockPos destination = barrier != null ? barrier : destination();
        mob.getLookControl().setLookAt(Vec3.atCenterOf(destination));

        if (canTouch(destination)) {
            mob.getNavigation().stop();
            if (barrier != null) {
                smashBarrier();
            } else if (target.item() != null) {
                eatItem(target.item());
            } else {
                workOnBlock(target.pos());
            }
        } else {
            clearCracks();
            workTicks = 0;
            walkTo(destination);
        }
    }

    private BlockPos destination() {
        // Dropped food can be pushed around by water or explosions
        return target.item() != null ? target.item().blockPosition() : target.pos();
    }

    private boolean isStillThere() {
        if (target.item() != null) {
            return target.item().isAlive() && Foods.isFood(target.item().getItem(), eatsCrops());
        }
        // Another animal or player may have got there first. Checking an inventory each tick would be wasteful
        if (raidTicks % 20 != 0) {
            return true;
        }
        BlockState state = level().getBlockState(target.pos());
        BlockEntity blockEntity = level().getBlockEntity(target.pos());
        return Foods.isFoodBlock(state) || eatsCrops() && Foods.isPlantFood(state)
                || blockEntity != null && Foods.hasFood(blockEntity, eatsCrops());
    }

    // ---- Getting there ----

    private void walkTo(BlockPos destination) {
        ticksUntilRepath--;
        // At the end of the first part of a long walk, don't stand around until the next look
        boolean legDone = firstLeg && ticksUntilRepath <= SLOW_REPATH_TICKS - REPATH_TICKS && mob.getNavigation().isDone();
        if ((ticksUntilRepath <= 0 || legDone) && !isOnTheWay(destination)) {
            Path path = findPath(destination);
            wayIsClear = path != null && path.canReach();
            firstLeg = path != null && !wayIsClear && isFirstLeg(path, destination);
            ticksUntilRepath = wayIsClear ? REPATH_TICKS : SLOW_REPATH_TICKS;
            pathDestination = destination;
            pathFoundAt = raidTicks;
            if (path == null) {
                // The game gives no path at all while an animal is in the air, for example after a jump or a hit.
                // That says nothing about the way ahead, so try again shortly. The check below ends it if it lasts
                ticksUntilRepath = 5;
            } else if (!path.canReach() && !lastTry && !firstLeg) {
                findAnotherWay();
                return;
            } else {
                mob.getNavigation().moveTo(path, SPEED);
            }
        }
        // Wide animals stop short of the end of their path. Minecraft does it by up to a block (MC-94054, which only
        // Forge and NeoForge fix), and the big animals in Alex's Mobs by several. That can leave the food just out of
        // reach, so walk the rest straight towards it. The bigger the animal, the longer that last stretch is
        Vec3 goal = Vec3.atBottomCenterOf(destination);
        double lastStretch = mob.getBbWidth() * 2.0 + 2.0;
        if (mob.getNavigation().isDone() && mob.position().closerThan(goal, lastStretch)) {
            mob.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, SPEED);
        }
        // Moving less than half a block in three seconds means something is in the way
        if (mob.position().distanceToSqr(lastPosition) > 0.25) {
            lastPosition = mob.position();
            stuckTicks = 0;
        } else if (++stuckTicks > 60) {
            if (lastTry) {
                if (wayIsClear) {
                    abandon(SHORT_SKIP_TICKS);
                } else {
                    abandonUnreachable();
                }
            } else if (barrier == null && wayIsClear && !mob.position().closerThan(goal, lastStretch)) {
                // It only stopped on the way, maybe to rest, so there is no reason to go and smash a door. Close to
                // the food it can still be a wall: for a wide animal a path counts as clear from the other side of one
                lastTry = true;
                resetProgress();
            } else {
                findAnotherWay();
            }
        }
    }

    /**
     * Whether the animal is already following a good path to this spot, so that there's no need to find another. When a
     * block on the way changes, the game updates the path by itself, and a door that was closed makes it end early.
     */
    private boolean isOnTheWay(BlockPos destination) {
        Path path = mob.getNavigation().getPath();
        return wayIsClear && path != null && path.canReach() && !mob.getNavigation().isDone()
                && destination.equals(pathDestination) && stuckTicks < REPATH_TICKS
                && raidTicks - pathFoundAt < KEEP_PATH_TICKS;
    }

    /**
     * Whether an unfinished path is just the first part of a long walk. The game only searches so much ground at a
     * time, so far from the food a path can end early with nothing in the way. Following it and looking again from
     * there is right as long as it brings the animal a good bit closer.
     */
    private boolean isFirstLeg(Path path, BlockPos destination) {
        double distance = Math.sqrt(mob.blockPosition().distSqr(destination));
        return distance > 16.0 && Math.sqrt(path.getTarget().distSqr(destination)) < 4.0
                && path.getEndNode() != null
                && Math.sqrt(path.getEndNode().asBlockPos().distSqr(destination)) < distance - 6.0;
    }

    /** A path to a spot right next to the destination, or as close as the animal can get. */
    private Path findPath(BlockPos destination) {
        // The game tracks a wide animal by the block at its low x and z corner. Coming from the west or north, that
        // corner is still two or more blocks away when the animal's body already touches a door, a chest or food on the ground.
        // Aiming at the shifted positions as well makes every side count as next to it
        int width = Mth.floor(mob.getBbWidth() + 1.0F); // The same sum the game's pathfinding uses
        Set<BlockPos> spots = new HashSet<>();
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                spots.add(destination.offset(-x, 0, -z));
            }
        }
        return mob.getNavigation().createPath(spots, 1);
    }

    /** Called when the way is blocked. Picks a door to smash, or makes one last try to get close enough. */
    private void findAnotherWay() {
        if (barrier != null) {
            triedBarriers.add(barrier);
            barrier = null;
        }
        if (breaker && HungryWilds.config().breakBarriers && barriersSmashed < MAX_BARRIERS
                && triedBarriers.size() < 8 && Platform.INSTANCE.mayGrief(mob)) {
            barrier = Barriers.find(level(), mob, destination(), triedBarriers);
        }
        lastTry = barrier == null;
        resetProgress();
    }

    /** Whether the animal is next to the block with nothing solid in between, so it can't eat through a wall. */
    private boolean canTouch(BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        double dx = center.x - mob.getX();
        double dz = center.z - mob.getZ();
        double reach = mob.getBbWidth() / 2.0 + 1.6;
        double height = center.y - mob.getY();
        if (dx * dx + dz * dz > reach * reach || height < -1.5 || height > mob.getBbHeight() + 1.5) {
            return false;
        }
        BlockHitResult hit = level().clip(new ClipContext(mob.getEyePosition(), center,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        // The upper half of a door is as good as the lower half
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(pos)
                || hit.getBlockPos().equals(pos.above()) && level().getBlockState(pos.above()).is(HungryTags.BARRIERS);
    }

    // ---- Smashing ----

    private void smashBarrier() {
        if (!level().getBlockState(barrier).is(HungryTags.BARRIERS)) {
            barrier = null; // Someone opened up or broke it first
            resetProgress();
        } else if (crack(barrier)) {
            if (Barriers.smash(level(), mob, barrier)) {
                barriersSmashed++;
                triedBarriers.clear();
            } else {
                triedBarriers.add(barrier);
            }
            barrier = null;
            resetProgress();
        }
    }

    /** One tick of breaking a block, with cracks and noise. Returns true once it gives way. */
    private boolean crack(BlockPos pos) {
        int needed = Math.max(1, (int) (HungryWilds.config().breakSeconds * 20.0));
        if (workTicks % 15 == 0) {
            mob.swingForAttack(InteractionHand.MAIN_HAND);
            level().playSound(null, pos, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 0.8F, 0.8F);
        }
        workTicks++;
        level().destroyBlockProgress(mob.getId(), pos, Math.min(9, workTicks * 10 / needed));
        if (workTicks < needed) {
            return false;
        }
        clearCracks();
        return true;
    }

    private void clearCracks() {
        if (workTicks > 0) {
            // A progress below 0 removes the cracks. The position doesn't matter for that
            level().destroyBlockProgress(mob.getId(), mob.blockPosition(), -1);
        }
    }

    // ---- Eating ----

    private void eatItem(ItemEntity item) {
        if (++workTicks < BITE_TICKS) {
            return;
        }
        workTicks = 0;
        ItemStack eaten = item.getItem().copy();
        eaten.setCount(1);
        ItemStack left = item.getItem().copy();
        left.shrink(1);
        if (left.isEmpty()) {
            item.discard();
        } else {
            item.setItem(left); // A new stack, so that players see the count change
        }
        swallow(eaten);
    }

    private void swallow(ItemStack food) {
        HungryMob.feed(mob, Foods.value(food));
        munch();
        Vec3 mouth = mob.getEyePosition();
        level().sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ItemStackTemplate.fromNonEmptyStack(food)),
                mouth.x, mouth.y, mouth.z, 6, 0.2, 0.1, 0.2, 0.05);
    }

    private void munch() {
        failures = 0; // There is food to be had here after all
        level().playSound(null, mob.blockPosition(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL, 0.8F, 0.8F);
    }

    private void workOnBlock(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        boolean crop = eatsCrops() && Foods.isRipeCrop(state);
        if (crop || Foods.isFoodBlock(state) || eatsCrops() && Foods.isPlantFood(state)) {
            if (++workTicks >= BITE_TICKS) {
                workTicks = 0;
                if (Platform.INSTANCE.mayDestroy(mob, pos, state)) {
                    HungryMob.feed(mob, crop ? Foods.eatCrop(level(), pos, state) : Foods.eatBlock(level(), pos, state));
                    munch();
                } else {
                    abandon(SKIP_TICKS);
                }
            }
            return;
        }
        BlockEntity blockEntity = level().getBlockEntity(pos);
        if (blockEntity == null) {
            lookForMore();
        } else if (state.is(HungryTags.OPEN_CONTAINERS)) {
            if (++workTicks >= BITE_TICKS) {
                workTicks = 0;
                takeOne(blockEntity);
            }
        } else if (!breaker) {
            abandon(SKIP_TICKS);
        } else if (crack(pos)) {
            breakOpen(pos, state, blockEntity);
        }
    }

    /** Eats one item straight out of an open container. */
    private void takeOne(BlockEntity blockEntity) {
        for (FoodStore store : Platform.INSTANCE.openStores(blockEntity)) {
            for (int slot = 0; slot < store.size(); slot++) {
                if (Foods.isFood(store.peek(slot), eatsCrops())) {
                    ItemStack taken = store.take(slot, 1);
                    if (!taken.isEmpty()) {
                        swallow(taken);
                        return;
                    }
                }
            }
        }
        abandon(SKIP_TICKS); // Nothing left, or nothing that can be taken out
    }

    /** Spills the food on the ground, breaks the container, then starts on the food. */
    private void breakOpen(BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (!Platform.INSTANCE.mayDestroy(mob, pos, state)) {
            abandon(SKIP_TICKS);
            return;
        }
        for (FoodStore store : Platform.INSTANCE.openStores(blockEntity)) {
            for (int slot = 0; slot < store.size(); slot++) {
                if (Foods.isFood(store.peek(slot), eatsCrops())) {
                    ItemStack taken = store.take(slot, store.peek(slot).getCount());
                    if (!taken.isEmpty()) {
                        Block.popResource(level(), pos, taken);
                    }
                }
            }
        }
        if (Foods.keepsContents(state)) {
            skip(pos, SKIP_TICKS); // In case it held food that couldn't be taken out
        } else {
            level().destroyBlock(pos, true, mob); // Everything else inside drops as if a player broke it
        }
        workTicks = 0;
        lookForMore();
    }

    private ServerLevel level() {
        // The mixin only adds this goal on the server
        return (ServerLevel) mob.level();
    }
}
