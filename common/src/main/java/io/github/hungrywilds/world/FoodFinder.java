package io.github.hungrywilds.world;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Map;
import java.util.function.Predicate;

/** Looks for the nearest food an animal can go after: dropped items, food blocks, crops, and containers. */
public final class FoodFinder {

    /** How far up and down an animal can smell. Enough for a cellar or an upper floor. */
    private static final int VERTICAL_RANGE = 8;

    private final ServerLevel level;
    private final Mob mob;
    private final boolean breaker;
    private final boolean cropEater;
    private final Predicate<BlockPos> skip;

    private FoodTarget best;
    private double bestDistance;

    private FoodFinder(ServerLevel level, Mob mob, boolean breaker, boolean cropEater, double range,
                       Predicate<BlockPos> skip) {
        this.level = level;
        this.mob = mob;
        this.breaker = breaker;
        this.cropEater = cropEater;
        this.skip = skip;
        this.bestDistance = range * range;
    }

    /** Returns null if there is nothing in range. */
    public static FoodTarget find(ServerLevel level, Mob mob, boolean breaker, boolean cropEater, double range,
                                  Predicate<BlockPos> skip) {
        FoodFinder finder = new FoodFinder(level, mob, breaker, cropEater, range, skip);
        finder.searchItems(range);
        // Food blocks, crops and containers are off limits when mobGriefing is off
        if (Platform.INSTANCE.mayGrief(mob)) {
            finder.searchChunks(Mth.ceil(range));
        }
        return finder.best;
    }

    private void searchItems(double range) {
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class,
                mob.getBoundingBox().inflate(range, VERTICAL_RANGE, range), item -> Foods.isFood(item.getItem(), cropEater))) {
            offer(item.blockPosition(), item);
        }
    }

    private void searchChunks(int range) {
        BlockPos center = mob.blockPosition();
        for (int x = center.getX() - range >> 4; x <= center.getX() + range >> 4; x++) {
            for (int z = center.getZ() - range >> 4; z <= center.getZ() + range >> 4; z++) {
                // Only chunks that are already loaded. An animal must never cause the world to load
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) {
                    searchContainers(chunk, center);
                    searchFoodBlocks(chunk, center);
                }
            }
        }
    }

    private void searchContainers(LevelChunk chunk, BlockPos center) {
        for (Map.Entry<BlockPos, BlockEntity> entry : chunk.getBlockEntities().entrySet()) {
            BlockPos pos = entry.getKey();
            BlockEntity blockEntity = entry.getValue();
            // The cheap checks come first, because looking through an inventory is the slow part
            if (Math.abs(pos.getY() - center.getY()) <= VERTICAL_RANGE && isCloser(pos) && !blockEntity.isRemoved()
                    && canRaid(pos, blockEntity.getBlockState()) && Foods.hasFood(blockEntity, cropEater)) {
                offer(pos, null);
            }
        }
    }

    private boolean canRaid(BlockPos pos, BlockState state) {
        if (state.is(HungryTags.PROTECTED)) {
            return false;
        }
        return state.is(HungryTags.OPEN_CONTAINERS) || breaker && isBreakable(level, pos, state);
    }

    private void searchFoodBlocks(LevelChunk chunk, BlockPos center) {
        int minY = Math.max(level.getMinBuildHeight(), center.getY() - VERTICAL_RANGE);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, center.getY() + VERTICAL_RANGE);
        for (int sectionY = SectionPos.blockToSectionCoord(minY);
             sectionY <= SectionPos.blockToSectionCoord(maxY); sectionY++) {
            LevelChunkSection section = chunk.getSection(level.getSectionIndexFromSectionY(sectionY));
            // Most sections hold no food at all, and asking the section that is far quicker than checking each block
            if (section.hasOnlyAir() || !section.maybeHas(this::isEdibleBlock)) {
                continue;
            }
            long sectionPos = SectionPos.asLong(chunk.getPos().x, sectionY, chunk.getPos().z);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (short spot : HungryLevel.memory(level).foodSpots.in(section, sectionPos, level.getGameTime())) {
                int y = (sectionY << 4) + FoodSpots.y(spot);
                if (y < minY || y > maxY) {
                    continue;
                }
                pos.set(chunk.getPos().getMinBlockX() + FoodSpots.x(spot), y,
                        chunk.getPos().getMinBlockZ() + FoodSpots.z(spot));
                if (!isCloser(pos)) {
                    continue;
                }
                // The spots are shared by all animals and can be some seconds old. So look at the block itself:
                // another animal may have eaten it since, or this one doesn't eat that kind of food
                BlockState state = section.getBlockState(FoodSpots.x(spot), y & 15, FoodSpots.z(spot));
                if (isEdibleBlock(state) && !state.is(HungryTags.PROTECTED)) {
                    offer(pos, null);
                }
            }
        }
    }

    private boolean isEdibleBlock(BlockState state) {
        return Foods.isFoodBlock(state) || cropEater && Foods.isPlantFood(state);
    }

    private boolean isCloser(BlockPos pos) {
        return pos.distToCenterSqr(mob.position()) < bestDistance;
    }

    private void offer(BlockPos pos, ItemEntity item) {
        if (isCloser(pos) && !skip.test(pos)) {
            bestDistance = pos.distToCenterSqr(mob.position());
            best = new FoodTarget(pos.immutable(), item);
        }
    }

    /** Whether the block is soft enough for a large animal. Bedrock and similar blocks report a hardness below 0. */
    public static boolean isBreakable(ServerLevel level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        return hardness >= 0.0F && hardness <= HungryWilds.config().maxBreakHardness
                && !state.is(HungryTags.PROTECTED);
    }
}
