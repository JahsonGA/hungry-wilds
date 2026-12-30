package io.github.hungrywilds.gametest;

import io.github.hungrywilds.HungryWilds;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Hands the shared tests to Forge. Tests for Forge alone can go here too. */
@Mod.EventBusSubscriber(modid = HungryWilds.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class LoaderGameTests {

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, tests -> ModGameTests.all().forEach(tests::register));
    }
}
