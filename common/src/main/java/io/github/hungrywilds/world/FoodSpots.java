package io.github.hungrywilds.world;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.shorts.ShortArrayList;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Remembers where the food blocks and ripe crops are in each 16x16x16 section of a dimension. Finding them means
 * looking at all 4,096 blocks, so the animals around a farm share the answer instead of each looking for itself.
 *
 * The answer can be a little old. Whoever uses it must check that the block is still food, and a crop that has just
 * ripened may go unnoticed for a few seconds.
 */
final class FoodSpots {

    /** How long an answer is used, in ticks. Long enough for the whole herd, as each animal looks every 5 to 8 seconds. */
    private static final int KEEP_TICKS = 20 * 10;

    /** The spots are block positions within the section, packed by {@link #pack}. */
    private record Found(long at, short[] spots) {
        boolean isOld(long now) {
            return now - at >= KEEP_TICKS || now < at;
        }
    }

    private final Long2ObjectMap<Found> sections = new Long2ObjectOpenHashMap<>();
    private long nextCleanup;

    /** Everything that any animal could eat in the section, whatever it is that this animal eats. */
    short[] in(LevelChunkSection section, long sectionPos, long now) {
        if (now >= nextCleanup || nextCleanup - now > KEEP_TICKS) {
            // Sections nobody asks about anymore, for example because the chunk was unloaded
            nextCleanup = now + KEEP_TICKS;
            sections.values().removeIf(found -> found.isOld(now));
        }
        Found found = sections.get(sectionPos);
        if (found == null || found.isOld(now)) {
            found = new Found(now, look(section));
            sections.put(sectionPos, found);
        }
        return found.spots();
    }

    private static short[] look(LevelChunkSection section) {
        ShortArrayList spots = new ShortArrayList();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    BlockState state = section.getBlockState(x, y, z);
                    if (Foods.isFoodBlock(state) || Foods.isPlantFood(state)) {
                        spots.add(pack(x, y, z));
                    }
                }
            }
        }
        return spots.toShortArray();
    }

    // Four bits for each of the three coordinates

    private static short pack(int x, int y, int z) {
        return (short) (y << 8 | x << 4 | z);
    }

    static int x(short spot) {
        return spot >> 4 & 15;
    }

    static int y(short spot) {
        return spot >> 8 & 15;
    }

    static int z(short spot) {
        return spot & 15;
    }
}
