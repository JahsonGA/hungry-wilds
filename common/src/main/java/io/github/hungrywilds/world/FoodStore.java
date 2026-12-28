package io.github.hungrywilds.world;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** An inventory that an animal can take food from. */
public interface FoodStore {

    int size();

    /** The stack in a slot. Callers must not change it. */
    ItemStack peek(int slot);

    /** Removes up to {@code count} items from a slot and returns them. */
    ItemStack take(int slot, int count);

    /** Chests, barrels, cabinets, baskets and anything else built on the vanilla container. */
    record OfContainer(Container container) implements FoodStore {
        @Override
        public int size() {
            return container.getContainerSize();
        }

        @Override
        public ItemStack peek(int slot) {
            return container.getItem(slot);
        }

        @Override
        public ItemStack take(int slot, int count) {
            ItemStack taken = container.removeItem(slot, count);
            container.setChanged();
            return taken;
        }
    }
}
