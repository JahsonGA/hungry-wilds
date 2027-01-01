package io.github.hungrywilds.gametest;

import io.github.hungrywilds.HungryWilds;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.neoforge.gametest.GameTestHolder;

import java.util.Collection;

/** Hands the shared tests to NeoForge. Tests for NeoForge alone can go here too. */
@GameTestHolder(HungryWilds.MOD_ID)
public class LoaderGameTests {

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return ModGameTests.all();
    }
}
