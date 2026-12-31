package io.github.hungrywilds.world;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HoardsTest {

    /** The simple way: compare every container with every other one. Slow, but easy to see that it's right. */
    private static List<Hoards.Hoard> simply(List<Hoards.Store> all, double minimum) {
        List<Hoards.Store> stores = new ArrayList<>(all);
        List<Hoards.Hoard> hoards = new ArrayList<>();
        while (true) {
            Hoards.Hoard best = null;
            for (Hoards.Store store : stores) {
                int food = stores.stream().filter(other -> other.pos().closerThan(store.pos(), 16))
                        .mapToInt(Hoards.Store::food).sum();
                if (best == null || food > best.food()) {
                    best = new Hoards.Hoard(store.pos(), food, stores.stream()
                            .filter(other -> other.pos().closerThan(store.pos(), 16)).mapToInt(Hoards.Store::meat).sum());
                }
            }
            if (best == null || best.food() < minimum) {
                return hoards;
            }
            hoards.add(best);
            BlockPos found = best.pos();
            stores.removeIf(store -> store.pos().closerThan(found, 32));
        }
    }

    @Test
    void groupingByCellsFindsTheSameHoards() {
        Random random = new Random(1);
        for (int round = 0; round < 200; round++) {
            int size = 10 + random.nextInt(100); // Around 0, so that positions below 0 are covered too
            List<Hoards.Store> stores = new ArrayList<>();
            for (int i = 0; i < random.nextInt(80); i++) {
                int food = 1 + random.nextInt(200);
                stores.add(new Hoards.Store(new BlockPos(random.nextInt(size) - size / 2, random.nextInt(60) - 30,
                        random.nextInt(size) - size / 2), food, random.nextInt(food + 1)));
            }
            assertEquals(simply(stores, 128), Hoards.cluster(stores, 128));
        }
    }
}
