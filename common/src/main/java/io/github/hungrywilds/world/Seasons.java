package io.github.hungrywilds.world;

import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.platform.Platform;
import net.minecraft.world.level.Level;

import java.lang.reflect.Method;

/** Asks Serene Seasons whether it's winter. Without that mod, it never is. */
public final class Seasons {

    // Serene Seasons is optional, so it's called by reflection rather than being needed to build or run
    private static Method getSeasonState;
    private static Method getSeason;
    private static boolean lookedUp;

    // The season changes over days, so one answer per level and second is plenty
    private static Level cachedLevel;
    private static long cachedAt;
    private static boolean cachedWinter;

    private Seasons() {
    }

    /** Only call this from the server thread. */
    public static boolean isWinter(Level level) {
        long now = level.getGameTime();
        if (level != cachedLevel || now - cachedAt >= 20 || now < cachedAt) {
            cachedLevel = level;
            cachedAt = now;
            cachedWinter = askSereneSeasons(level);
        }
        return cachedWinter;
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
