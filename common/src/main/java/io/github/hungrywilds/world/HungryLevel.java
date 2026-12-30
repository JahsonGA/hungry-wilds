package io.github.hungrywilds.world;

import net.minecraft.server.level.ServerLevel;

/** Added to every dimension on the server by a mixin, so that each one remembers its own things. */
public interface HungryLevel {

    LevelMemory hungrywilds$memory();

    static LevelMemory memory(ServerLevel level) {
        return ((HungryLevel) level).hungrywilds$memory();
    }
}
