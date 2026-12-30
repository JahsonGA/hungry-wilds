package io.github.hungrywilds.fabric;

import io.github.hungrywilds.platform.Platform;
import io.github.hungrywilds.world.FoodStore;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

import java.nio.file.Path;
import java.util.List;

public class FabricPlatform implements Platform {

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public List<FoodStore> openStores(BlockEntity blockEntity) {
        return blockEntity instanceof Container container
                ? List.of(new FoodStore.OfContainer(container)) : List.of();
    }

    @Override
    public boolean mayGrief(Mob mob) {
        return mob.level() instanceof ServerLevel level && level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    @Override
    public boolean mayDestroy(Mob mob, BlockPos pos, BlockState state) {
        return mayGrief(mob) && !state.is(BlockTags.WITHER_IMMUNE);
    }
}
