package io.github.hungrywilds.platform;

import io.github.hungrywilds.world.FoodStore;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.file.Path;
import java.util.List;
import java.util.ServiceLoader;

/** The few things that Forge and Fabric do differently. */
public interface Platform {

    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader())
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No Hungry Wilds platform for this mod loader"));

    Path configDir();

    boolean isModLoaded(String modId);

    /** Every inventory in the block. Empty if it has none. */
    List<FoodStore> openStores(BlockEntity blockEntity);

    /** Whether this animal may change blocks at all. Follows the mobGriefing game rule. */
    boolean mayGrief(Mob mob);

    /** Last check before a block goes, so that claim and protection mods can say no. */
    boolean mayDestroy(Mob mob, BlockPos pos, BlockState state);
}
