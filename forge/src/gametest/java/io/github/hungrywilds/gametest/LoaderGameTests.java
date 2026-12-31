package io.github.hungrywilds.gametest;

import io.github.hungrywilds.HungryWilds;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.gametest.GameTestHolder;

import java.util.Collection;

/** Hands the shared tests to Forge. Tests for Forge alone can go here too. */
@GameTestHolder(HungryWilds.MOD_ID)
public class LoaderGameTests {

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        // Forge for 1.21 only loads its server settings for a normal server, and stops the game when it reads one of them
        ConfigTracker.INSTANCE.loadConfigs(ModConfig.Type.SERVER, FMLPaths.CONFIGDIR.get());
        return ModGameTests.all();
    }
}
