package io.github.hungrywilds.world;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.Set;

/** Finds and smashes the doors, gates and trapdoors between a large animal and food. */
public final class Barriers {

    /** How far from the food to look for a way in. Covers a fair-sized house. */
    private static final int SEARCH_RADIUS = 10;

    private Barriers() {
    }

    /** The best barrier to smash to reach {@code food}, or null if there is none. */
    public static BlockPos find(ServerLevel level, Mob mob, BlockPos food, Set<BlockPos> tried) {
        BlockPos best = null;
        double bestScore = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(food.offset(-SEARCH_RADIUS, -3, -SEARCH_RADIUS),
                food.offset(SEARCH_RADIUS, 3, SEARCH_RADIUS))) {
            BlockState state = level.getBlockState(pos);
            if (!isInTheWay(level, mob, pos, state) || tried.contains(pos)) {
                continue;
            }
            // Mostly prefer the way in nearest the food, but not one on the far side of the house
            double score = Math.sqrt(pos.distSqr(food)) + Math.sqrt(pos.distToCenterSqr(mob.position()));
            if (score < bestScore) {
                bestScore = score;
                best = pos.immutable();
            }
        }
        return best;
    }

    private static boolean isInTheWay(ServerLevel level, Mob mob, BlockPos pos, BlockState state) {
        if (!state.is(HungryTags.BARRIERS) || !FoodFinder.isBreakable(level, pos, state)) {
            return false;
        }
        // A door is two blocks. Only count the lower one, which is the one an animal walks up to
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
                && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) {
            return false;
        }
        // An open door only stops an animal that is too wide for it
        boolean open = state.hasProperty(BlockStateProperties.OPEN) && state.getValue(BlockStateProperties.OPEN);
        return !open || isWide(mob);
    }

    private static boolean isWide(Mob mob) {
        return mob.getBbWidth() > 1.0F;
    }

    /** Breaks the barrier, and the wall beside it if the animal wouldn't fit. Returns false if that isn't allowed. */
    public static boolean smash(ServerLevel level, Mob mob, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!Platform.INSTANCE.mayDestroy(mob, pos, state)) {
            return false;
        }
        level.destroyBlock(pos, true, mob);
        if (HungryWilds.config().widenDoorways && isWide(mob)
                && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            Direction side = state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
            // One side is enough: animals up to two blocks wide then fit
            if (!widen(level, mob, pos.relative(side))) {
                widen(level, mob, pos.relative(side.getOpposite()));
            }
        }
        return true;
    }

    /** Clears a column two blocks high. Changes nothing unless the whole column can go. */
    private static boolean widen(ServerLevel level, Mob mob, BlockPos lower) {
        BlockPos[] column = {lower, lower.above()};
        for (BlockPos pos : column) {
            BlockState state = level.getBlockState(pos);
            boolean removable = (state.is(HungryTags.DOORWAY_WALLS) || state.is(HungryTags.BARRIERS))
                    && FoodFinder.isBreakable(level, pos, state);
            if (!state.isAir() && !removable) {
                return false;
            }
        }
        for (BlockPos pos : column) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir() && Platform.INSTANCE.mayDestroy(mob, pos, state)) {
                level.destroyBlock(pos, true, mob);
            }
        }
        return true;
    }
}
