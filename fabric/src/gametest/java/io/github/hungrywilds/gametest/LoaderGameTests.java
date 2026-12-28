package io.github.hungrywilds.gametest;

import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;

import java.util.Collection;

/** Hands the shared tests to Fabric. Tests for Fabric alone can go here too. */
public class LoaderGameTests {

    @GameTestGenerator
    public Collection<TestFunction> tests() {
        return ModGameTests.all();
    }
}
