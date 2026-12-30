package io.github.hungrywilds.gametest;

import io.github.hungrywilds.HungryWilds;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Hands the shared tests to NeoForge. Tests for NeoForge alone can go here too. */
@EventBusSubscriber(modid = HungryWilds.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public class LoaderGameTests {

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> ModGameTests.all().forEach(tests::register));
    }
}
