package io.github.hungrywilds.world;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.ai.HungryMob;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.Weighted;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * A lot of food in one place draws large animals: those nearby smell it from farther away, and now and then a hungry
 * one turns up. The more food, the more often.
 */
public final class Hoards {

    /** One minute. Counting the food in every container is too slow to do often. */
    private static final int CHECK_TICKS = 20 * 60;
    /** How far around each player to look for stored food, in chunks. */
    private static final int CHUNK_RADIUS = 3;
    /** Containers this close together count as one hoard. */
    private static final int HOARD_RADIUS = 16;
    /** Animals this close to a hoard can smell it. New ones appear between the other two distances. */
    public static final int DRAW_RADIUS = 48;
    private static final int MIN_SPAWN_DISTANCE = 28;
    private static final int MAX_SPAWN_DISTANCE = 42;
    /** Nobody should see an animal appear out of nothing right beside them. */
    private static final int PLAYER_DISTANCE = 24;
    /** The most an animal can smell up or down. A deeper cellar is a safe place for food. */
    private static final int VERTICAL_RANGE = 8;

    private Hoards() {
    }

    /** A container, how many food items are in it, and how many of those are meat. */
    record Store(BlockPos pos, int food, int meat) {
    }

    /** The container with the most food around it, how much that is, and how much of it is meat. */
    public record Hoard(BlockPos pos, int food, int meat) {

        /** Whether enough of it is food for this animal. A pile of steak draws no moose, and bread draws no lions. */
        boolean suits(EntityType<?> type) {
            Diet diet = Diet.of(type);
            int wanted = (diet.meat() ? meat : 0) + (diet.plants() ? food - meat : 0);
            return wanted >= HungryWilds.config().hoardSize;
        }
    }

    /** Called every tick for each dimension. */
    public static void tick(ServerLevel level) {
        HoardScan scan = HungryLevel.memory(level).hoardScan;
        // Each dimension has its own moment in the minute, so that they don't all start on the same tick
        int moment = Math.floorMod(level.dimension().identifier().hashCode(), CHECK_TICKS);
        if (!scan.isRunning() && level.getGameTime() % CHECK_TICKS != moment) {
            return;
        }
        if (!HungryWilds.config().hoardsDrawAnimals || level.players().isEmpty()
                || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            scan.cancel();
            return;
        }
        if (!scan.isRunning()) {
            scan.start(chunksAroundPlayers(level));
        }
        List<Store> stores = scan.step(level);
        if (stores != null) {
            drawAnimals(level, cluster(stores, HungryWilds.config().hoardSize));
        }
    }

    private static void drawAnimals(ServerLevel level, List<Hoard> hoards) {
        for (Hoard hoard : hoards) {
            int nearby = draw(level, hoard);
            double chance = HungryWilds.config().hoardChance(hoard.food(), Seasons.isWinter(level));
            if (nearby < HungryWilds.config().hoardMaxAnimals && level.getRandom().nextDouble() < chance
                    && level.getGameRules().get(GameRules.SPAWN_MOBS)) {
                EntityType<?> type = pickAnimal(level, hoard, level.getRandom());
                if (type != null) {
                    int room = Mth.ceil(HungryWilds.config().hoardMaxAnimals - nearby);
                    spawnGroupNear(level, hoard.pos(), type, room, level.getRandom());
                }
            }
        }
    }

    // ---- Finding hoards ----

    private static LongSet chunksAroundPlayers(ServerLevel level) {
        LongSet chunks = new LongOpenHashSet();
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator()) {
                HoardScan.addAround(chunks, player.chunkPosition(), CHUNK_RADIUS);
            }
        }
        return chunks;
    }

    /** Hoards around one spot, all in one go. */
    public static List<Hoard> find(ServerLevel level, BlockPos center) {
        LongSet positions = new LongOpenHashSet();
        HoardScan.addAround(positions, ChunkPos.containing(center), CHUNK_RADIUS);
        List<Store> stores = new ArrayList<>();
        for (long position : positions) {
            // Only chunks that are already loaded
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(position), ChunkPos.getZ(position));
            if (chunk != null) {
                addStores(level, chunk, stores);
            }
        }
        return cluster(stores, HungryWilds.config().hoardSize);
    }

    /** Adds every container in the chunk that has food in it. */
    static void addStores(ServerLevel level, LevelChunk chunk, List<Store> stores) {
        for (BlockEntity blockEntity : List.copyOf(chunk.getBlockEntities().values())) {
            BlockState state = blockEntity.getBlockState();
            BlockPos pos = blockEntity.getBlockPos();
            // Food that no animal can get at, such as in a very hard block, draws nothing
            if (!blockEntity.isRemoved() && FoodFinder.isBreakable(level, pos, state)) {
                Foods.Count count = Foods.countFood(blockEntity);
                if (count.food() > 0) {
                    stores.add(new Store(pos.immutable(), count.food(), count.meat()));
                }
            }
        }
    }

    /** A container, with the food in it and in the others around it. */
    private static final class Spot {
        final Store store;
        int around;
        int meatAround;
        boolean used;

        Spot(Store store) {
            this.store = store;
        }
    }

    /** Groups containers into hoards of at least this much food, the biggest first. */
    static List<Hoard> cluster(List<Store> stores, double minimum) {
        List<Spot> spots = new ArrayList<>();
        // Cells as wide as a hoard's radius. Whatever is within that radius is in the same cell or one right next to it,
        // so a base with hundreds of containers doesn't need each one compared with all the others
        Long2ObjectMap<List<Spot>> cells = new Long2ObjectOpenHashMap<>();
        for (Store store : stores) {
            Spot spot = new Spot(store);
            spots.add(spot);
            cells.computeIfAbsent(cell(store.pos(), 0, 0, 0), key -> new ArrayList<>()).add(spot);
        }
        for (Spot spot : spots) {
            forEachNear(cells, spot, other -> {
                spot.around += other.store.food();
                spot.meatAround += other.store.meat();
            });
        }
        List<Hoard> hoards = new ArrayList<>();
        while (true) {
            Spot best = null;
            for (Spot spot : spots) {
                if (!spot.used && (best == null || spot.around > best.around)) {
                    best = spot;
                }
            }
            if (best == null || best.around < minimum) {
                return hoards;
            }
            BlockPos found = best.store.pos();
            hoards.add(new Hoard(found, best.around, best.meatAround));
            // The edges of a big storage room mustn't count as hoards of their own
            for (Spot spot : spots) {
                if (!spot.used && spot.store.pos().closerThan(found, HOARD_RADIUS * 2)) {
                    spot.used = true;
                    // Food that belongs to this hoard no longer counts for the containers around it
                    forEachNear(cells, spot, other -> {
                        other.around -= spot.store.food();
                        other.meatAround -= spot.store.meat();
                    });
                }
            }
        }
    }

    /** Every container within a hoard's radius of this one, itself included. */
    private static void forEachNear(Long2ObjectMap<List<Spot>> cells, Spot spot, Consumer<Spot> action) {
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    for (Spot other : cells.getOrDefault(cell(spot.store.pos(), x, y, z), List.of())) {
                        if (other.store.pos().closerThan(spot.store.pos(), HOARD_RADIUS)) {
                            action.accept(other);
                        }
                    }
                }
            }
        }
    }

    private static long cell(BlockPos pos, int x, int y, int z) {
        return BlockPos.asLong(Math.floorDiv(pos.getX(), HOARD_RADIUS) + x, Math.floorDiv(pos.getY(), HOARD_RADIUS) + y,
                Math.floorDiv(pos.getZ(), HOARD_RADIUS) + z);
    }

    // ---- Drawing animals ----

    /** Lets every large wild animal nearby that eats this food smell the hoard. Returns how many there are. */
    public static int draw(ServerLevel level, Hoard hoard) {
        List<Mob> animals = level.getEntitiesOfClass(Mob.class, new AABB(hoard.pos()).inflate(DRAW_RADIUS),
                mob -> mob.is(HungryTags.BREAKERS) && HungryMob.isWild(mob) && hoard.suits(mob.getType()));
        for (Mob mob : animals) {
            // Until a little after the next check, so the scent doesn't come and go
            HungryMob.drawToHoard(mob, CHECK_TICKS + 200);
        }
        return animals.size();
    }

    /** Picks a large animal that lives in this biome anyway and eats this food, or null. No elephants in the snow. */
    private static EntityType<?> pickAnimal(ServerLevel level, Hoard hoard, RandomSource random) {
        // Includes what other mods add to the biome
        MobSpawnSettings spawns = level.environmentAttributes().getValue(EnvironmentAttributes.NATURAL_MOB_SPAWNS, hoard.pos());
        List<Weighted<MobSpawnSettings.SpawnerData>> choices = new ArrayList<>();
        int total = 0;
        for (MobCategory category : MobCategory.values()) {
            if (category == MobCategory.MONSTER) {
                continue;
            }
            for (Weighted<MobSpawnSettings.SpawnerData> choice : spawns.getMobsToSpawn(category).unwrap()) {
                if (HungryTags.is(choice.value().type(), HungryTags.BREAKERS) && hoard.suits(choice.value().type())) {
                    choices.add(choice);
                    total += choice.weight();
                }
            }
        }
        int roll = total > 0 ? random.nextInt(total) : 0;
        for (Weighted<MobSpawnSettings.SpawnerData> choice : choices) {
            roll -= choice.weight();
            if (roll < 0) {
                return choice.value().type();
            }
        }
        return null;
    }

    /** Brings one animal, or two or three if it is a kind that lives in herds. Never more than there is room for. */
    public static List<Mob> spawnGroupNear(ServerLevel level, BlockPos hoard, EntityType<?> type, int room,
                                           RandomSource random) {
        List<Mob> group = new ArrayList<>();
        Mob first = room > 0 ? spawnNear(level, hoard, type, random) : null;
        if (first == null) {
            return group;
        }
        group.add(first);
        boolean herd = HungryTags.is(type, HungryTags.HERDS) && HungryWilds.config().animalsFormHerds;
        int size = herd ? Math.min(room, 2 + random.nextInt(2)) : 1;
        for (int attempt = 0; attempt < 20 && group.size() < size; attempt++) {
            Mob next = spawnAt(level, hoard, type, first.getBlockX() + Mth.nextInt(random, -4, 4),
                    first.getBlockZ() + Mth.nextInt(random, -4, 4));
            if (next != null) {
                group.add(next);
            }
        }
        return group;
    }

    /** Puts a starving animal on the surface some way off. Returns null if there was no good spot this time. */
    public static Mob spawnNear(ServerLevel level, BlockPos hoard, EntityType<?> type, RandomSource random) {
        for (int attempt = 0; attempt < 20; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            int distance = Mth.nextInt(random, MIN_SPAWN_DISTANCE, MAX_SPAWN_DISTANCE);
            Mob mob = spawnAt(level, hoard, type, hoard.getX() + Mth.floor(Math.cos(angle) * distance),
                    hoard.getZ() + Mth.floor(Math.sin(angle) * distance));
            if (mob != null) {
                return mob;
            }
        }
        return null;
    }

    private static Mob spawnAt(ServerLevel level, BlockPos hoard, EntityType<?> type, int x, int z) {
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
            return null;
        }
        BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        if (Math.abs(pos.getY() - hoard.getY()) > VERTICAL_RANGE || !level.isPositionEntityTicking(pos)
                || level.hasNearbyAlivePlayer(x + 0.5, pos.getY(), z + 0.5, PLAYER_DISTANCE)
                || !SpawnPlacementTypes.ON_GROUND.isSpawnPositionOk(level, pos, type)
                || !level.noCollision(type.getSpawnAABB(x + 0.5, pos.getY(), z + 0.5))) {
            return null;
        }
        // Another mod can say no, which gives null here
        if (type.spawn(level, pos, EntitySpawnReason.EVENT) instanceof PathfinderMob mob) {
            mob.setBaby(false); // Some animals are born young at random, and those never raid
            ((HungryMob) mob).hungrywilds$setHunger(100.0F);
            HungryMob.drawToHoard(mob, CHECK_TICKS + 200);
            return mob;
        }
        return null;
    }
}
