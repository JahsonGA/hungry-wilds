package io.github.hungrywilds;

import io.github.hungrywilds.config.ConfigFile;
import io.github.hungrywilds.config.HungryWildsConfig;
import io.github.hungrywilds.platform.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

/** Shared start-up code. Both mod loaders call {@link #init()} once. */
public final class HungryWilds {

    public static final String MOD_ID = "hungrywilds";
    public static final Logger LOG = LoggerFactory.getLogger("Hungry Wilds");

    private static volatile HungryWildsConfig config = new HungryWildsConfig();

    private HungryWilds() {
    }

    public static void init() {
        try {
            config = ConfigFile.load(Platform.INSTANCE.configDir().resolve(MOD_ID + ".json5"));
        } catch (IOException e) {
            LOG.error("Using the default settings", e);
        }
    }

    public static HungryWildsConfig config() {
        return config;
    }
}
