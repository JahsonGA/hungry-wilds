package io.github.hungrywilds.world;

import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

/** One look for hoards in a dimension, a few chunks each tick, so that a big base doesn't cause a stutter every minute. */
final class HoardScan {

    private static final int CHUNKS_PER_TICK = 4;
    /** With many players spread out, more chunks are done each tick, so that a scan never takes longer than this. */
    private static final int MAX_TICKS = 100;

    private long[] chunks = {};
    private int next;
    private final List<Hoards.Store> stores = new ArrayList<>();

    /** Starts over with these chunks. A set, because players in one base stand in the same chunks. */
    void start(LongSet positions) {
        cancel();
        chunks = positions.toLongArray();
    }

    void cancel() {
        chunks = new long[0];
        next = 0;
        stores.clear();
    }

    boolean isRunning() {
        return next < chunks.length;
    }

    /** Looks through the next few chunks. Returns all the stored food once the last chunk is done, and null before that. */
    List<Hoards.Store> step(ServerLevel level) {
        int end = Math.min(chunks.length, next + Math.max(CHUNKS_PER_TICK, (chunks.length + MAX_TICKS - 1) / MAX_TICKS));
        for (; next < end; next++) {
            // Only chunks that are still loaded. This one may have been unloaded since the scan started
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(chunks[next]), ChunkPos.getZ(chunks[next]));
            if (chunk != null) {
                Hoards.addStores(level, chunk, stores);
            }
        }
        if (isRunning()) {
            return null;
        }
        List<Hoards.Store> found = List.copyOf(stores);
        cancel();
        return found;
    }

    /** The chunks in a square around one chunk. */
    static void addAround(LongSet positions, ChunkPos center, int radius) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                positions.add(ChunkPos.pack(center.x() + x, center.z() + z));
            }
        }
    }
}
