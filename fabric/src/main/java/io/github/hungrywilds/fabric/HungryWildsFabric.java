package io.github.hungrywilds.fabric;

import io.github.hungrywilds.HungryWilds;
import net.fabricmc.api.ModInitializer;

public class HungryWildsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        HungryWilds.init();
    }
}
