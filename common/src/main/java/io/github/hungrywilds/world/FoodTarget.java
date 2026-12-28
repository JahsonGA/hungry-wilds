package io.github.hungrywilds.world;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * Something to eat.
 *
 * @param pos  where it is
 * @param item the dropped item, or null for a food block or container at {@code pos}
 */
public record FoodTarget(BlockPos pos, ItemEntity item) {
}
