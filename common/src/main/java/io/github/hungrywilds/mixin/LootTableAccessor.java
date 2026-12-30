package io.github.hungrywilds.mixin;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads which loot a chest, barrel or shulker box will get when it is first opened. The game keeps that to itself. */
@Mixin(RandomizableContainerBlockEntity.class)
public interface LootTableAccessor {

    /** Null once the container has been opened, or if it never had any loot. */
    @Accessor("lootTable")
    ResourceKey<LootTable> hungrywilds$getLootTable();
}
