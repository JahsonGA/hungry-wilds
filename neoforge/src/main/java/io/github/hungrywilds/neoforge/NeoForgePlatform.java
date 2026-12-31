package io.github.hungrywilds.neoforge;

import io.github.hungrywilds.platform.Platform;
import io.github.hungrywilds.world.FoodStore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemUtil;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public class NeoForgePlatform implements Platform {

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public List<FoodStore> openStores(BlockEntity blockEntity) {
        if (blockEntity instanceof Container container) {
            return List.of(new FoodStore.OfContainer(container));
        }
        // Some blocks, such as the Farmer's Delight cooking pot, give a different inventory from each side:
        // ingredients from above and the finished meal from below
        Set<ResourceHandler<ItemResource>> handlers = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Direction side : new Direction[]{null, Direction.UP, Direction.DOWN}) {
            ResourceHandler<ItemResource> handler = blockEntity.getLevel().getCapability(Capabilities.Item.BLOCK,
                    blockEntity.getBlockPos(), blockEntity.getBlockState(), blockEntity, side);
            if (handler != null) {
                handlers.add(handler);
            }
        }
        List<FoodStore> stores = new ArrayList<>(handlers.size());
        for (ResourceHandler<ItemResource> handler : handlers) {
            stores.add(new OfItemHandler(handler));
        }
        return stores;
    }

    @Override
    public boolean mayGrief(Mob mob) {
        return mob.level() instanceof ServerLevel level && EventHooks.canEntityGrief(level, mob);
    }

    @Override
    public boolean mayDestroy(Mob mob, BlockPos pos, BlockState state) {
        return mayGrief(mob) && state.canEntityDestroy(mob.level(), pos, mob)
                && EventHooks.onEntityDestroyBlock(mob, pos, state);
    }

    private record OfItemHandler(ResourceHandler<ItemResource> handler) implements FoodStore {
        @Override
        public int size() {
            return handler.size();
        }

        @Override
        public ItemStack peek(int slot) {
            return ItemUtil.getStack(handler, slot);
        }

        @Override
        public ItemStack take(int slot, int count) {
            ItemResource item = handler.getResource(slot);
            if (item.isEmpty() || count <= 0) {
                return ItemStack.EMPTY;
            }
            // Newer versions also have openRoot(), which does the same, but 1.21.9 doesn't
            try (Transaction transaction = Transaction.open(null)) {
                int taken = handler.extract(slot, item, count, transaction);
                transaction.commit();
                return item.toStack(taken);
            }
        }
    }
}
