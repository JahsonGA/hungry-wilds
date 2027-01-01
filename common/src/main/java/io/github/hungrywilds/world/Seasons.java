package io.github.hungrywilds.world;

import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.platform.Platform;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;

/** Asks Serene Seasons whether it's winter. Without that mod, it never is. */
public final class Seasons {

    // Serene Seasons is optional, so it's called by reflection rather than being needed to build or run
    private static Method getSeasonState;
    private static Method getSeason;
    private static boolean lookedUp;

    /** The season changes over days, so one answer per dimension and second is plenty. */
    static final int CACHE_TICKS = 20;

    private Seasons() {
    }

    /** Only call this from the server thread. */
    public static boolean isWinter(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return askSereneSeasons(level);
        }
        // Each dimension keeps its own answer. With one for all of them, animals in two dimensions at once would
        // replace each other's answer every time
        LevelMemory memory = HungryLevel.memory(serverLevel);
        long now = level.getGameTime();
        if (now - memory.winterCheckedAt >= CACHE_TICKS || now < memory.winterCheckedAt) {
            memory.winterCheckedAt = now;
            memory.winter = askSereneSeasons(level);
        }
        return memory.winter;
    }

    private static boolean askSereneSeasons(Level level) {
        if (!lookedUp) {
            lookedUp = true;
            if (Platform.INSTANCE.isModLoaded("sereneseasons")) {
                try {
                    getSeasonState = Class.forName("sereneseasons.api.season.SeasonHelper")
                            .getMethod("getSeasonState", Level.class);
                    getSeason = Class.forName("sereneseasons.api.season.ISeasonState").getMethod("getSeason");
                } catch (ReflectiveOperationException e) {
                    getSeasonState = null;
                    HungryWilds.LOG.warn("This Serene Seasons version isn't supported, so winter has no effect", e);
                }
            }
        }
        if (getSeasonState == null) {
            return false;
        }
        try {
            Object season = getSeason.invoke(getSeasonState.invoke(null, level));
            return season instanceof Enum<?> value && value.name().equals("WINTER");
        } catch (ReflectiveOperationException e) {
            getSeasonState = null; // Don't fill the log with the same error every second
            HungryWilds.LOG.warn("Could not read the season, so winter has no effect", e);
            return false;
        }
    }
}
