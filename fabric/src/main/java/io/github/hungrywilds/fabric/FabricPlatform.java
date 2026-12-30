package io.github.hungrywilds.fabric;

import io.github.hungrywilds.platform.Platform;
import io.github.hungrywilds.world.FoodStore;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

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
        if (blockEntity instanceof Container container) {
            return List.of(new FoodStore.OfContainer(container));
        }
        // Some blocks, such as the Farmer's Delight cooking pot, give a different inventory from each side:
        // ingredients from above and the finished meal from below
        Set<Storage<ItemVariant>> storages = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Direction side : new Direction[]{null, Direction.UP, Direction.DOWN}) {
            Storage<ItemVariant> storage = ItemStorage.SIDED.find(blockEntity.getLevel(), blockEntity.getBlockPos(),
                    blockEntity.getBlockState(), blockEntity, side);
            if (storage != null) {
                storages.add(storage);
            }
        }
        List<FoodStore> stores = new ArrayList<>(storages.size());
        for (Storage<ItemVariant> storage : storages) {
            List<StorageView<ItemVariant>> slots = new ArrayList<>();
            storage.iterator().forEachRemaining(slots::add);
            stores.add(new OfItemStorage(slots));
        }
        return stores;
    }

    @Override
    public boolean mayGrief(Mob mob) {
        return mob.level() instanceof ServerLevel level && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    @Override
    public boolean mayDestroy(Mob mob, BlockPos pos, BlockState state) {
        return mayGrief(mob) && !state.is(BlockTags.WITHER_IMMUNE);
    }

    /** An inventory that is only offered through Fabric's own item storage. */
    private record OfItemStorage(List<StorageView<ItemVariant>> slots) implements FoodStore {
        @Override
        public int size() {
            return slots.size();
        }

        @Override
        public ItemStack peek(int slot) {
            StorageView<ItemVariant> view = slots.get(slot);
            return view.isResourceBlank() ? ItemStack.EMPTY
                    : view.getResource().toStack((int) Math.min(view.getAmount(), Integer.MAX_VALUE));
        }

        @Override
        public ItemStack take(int slot, int count) {
            StorageView<ItemVariant> view = slots.get(slot);
            if (view.isResourceBlank() || count <= 0) {
                return ItemStack.EMPTY;
            }
            ItemVariant item = view.getResource();
            // Nothing leaves the slot unless the transaction is committed
            try (Transaction transaction = Transaction.openOuter()) {
                long taken = view.extract(item, count, transaction);
                transaction.commit();
                return taken > 0 ? item.toStack((int) taken) : ItemStack.EMPTY;
            }
        }
    }
}
