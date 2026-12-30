package io.github.hungrywilds.gametest;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

/** Hands the shared tests to Fabric. Tests for Fabric alone can go here too. */
public class LoaderGameTests implements ModInitializer {

    @Override
    public void onInitialize() {
        ModGameTests.all().forEach((name, test) -> Registry.register(BuiltInRegistries.TEST_FUNCTION, name, test));
    }
}
