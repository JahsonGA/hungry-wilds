package io.github.hungrywilds.world;

/** What one dimension remembers between ticks, to save work. Nothing here is saved with the world. */
public final class LevelMemory {

    final HoardScan hoardScan = new HoardScan();
    final FoodSpots foodSpots = new FoodSpots();

    // Used by Seasons. The time starts below 0 so that the first question is always asked
    long winterCheckedAt = -Seasons.CACHE_TICKS;
    boolean winter;
}
