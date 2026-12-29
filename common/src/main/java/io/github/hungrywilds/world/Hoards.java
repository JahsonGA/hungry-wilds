package io.github.hungrywilds.world;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.ai.HungryMob;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

    /** A container and how many food items are in it. */
    private record Store(BlockPos pos, int food) {
    }

    /** The container with the most food around it, and how much that is. */
    public record Hoard(BlockPos pos, int food) {
    }

    /** Called every tick for each dimension. */
    public static void tick(ServerLevel level) {
        if (level.getGameTime() % CHECK_TICKS != 0 || !HungryWilds.config().hoardsDrawAnimals
                || level.players().isEmpty() || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }
        for (Hoard hoard : find(level)) {
            int nearby = draw(level, hoard.pos());
            double chance = HungryWilds.config().hoardChance(hoard.food(), Seasons.isWinter(level));
            if (nearby < HungryWilds.config().hoardMaxAnimals && level.random.nextDouble() < chance
                    && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) {
                EntityType<?> type = pickAnimal(level, hoard.pos(), level.random);
                if (type != null) {
                    int room = Mth.ceil(HungryWilds.config().hoardMaxAnimals - nearby);
                    spawnGroupNear(level, hoard.pos(), type, room, level.random);
                }
            }
        }
    }

    // ---- Finding hoards ----

    private static List<Hoard> find(ServerLevel level) {
        Set<LevelChunk> chunks = new HashSet<>(); // A set, because players in one base stand in the same chunks
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator()) {
                chunks.addAll(chunksAround(level, player.blockPosition()));
            }
        }
        return find(level, chunks);
    }

    /** Hoards around one spot. */
    public static List<Hoard> find(ServerLevel level, BlockPos center) {
        return find(level, chunksAround(level, center));
    }

    private static Set<LevelChunk> chunksAround(ServerLevel level, BlockPos center) {
        Set<LevelChunk> chunks = new HashSet<>();
        for (int x = -CHUNK_RADIUS; x <= CHUNK_RADIUS; x++) {
            for (int z = -CHUNK_RADIUS; z <= CHUNK_RADIUS; z++) {
                // Only chunks that are already loaded
                LevelChunk chunk = level.getChunkSource().getChunkNow((center.getX() >> 4) + x, (center.getZ() >> 4) + z);
                if (chunk != null) {
                    chunks.add(chunk);
                }
            }
        }
        return chunks;
    }

    private static List<Hoard> find(ServerLevel level, Set<LevelChunk> chunks) {
        List<Store> stores = new ArrayList<>();
        for (LevelChunk chunk : chunks) {
            for (BlockEntity blockEntity : List.copyOf(chunk.getBlockEntities().values())) {
                BlockState state = blockEntity.getBlockState();
                BlockPos pos = blockEntity.getBlockPos();
                // Food that no animal can get at, such as in a very hard block, draws nothing
                if (!blockEntity.isRemoved() && FoodFinder.isBreakable(level, pos, state)) {
                    int food = Foods.countFood(blockEntity);
                    if (food > 0) {
                        stores.add(new Store(pos.immutable(), food));
                    }
                }
            }
        }
        List<Hoard> hoards = new ArrayList<>();
        while (true) {
            Hoard best = null;
            for (Store store : stores) {
                int food = 0;
                for (Store other : stores) {
                    if (other.pos().closerThan(store.pos(), HOARD_RADIUS)) {
                        food += other.food();
                    }
                }
                if (best == null || food > best.food()) {
                    best = new Hoard(store.pos(), food);
                }
            }
            if (best == null || best.food() < HungryWilds.config().hoardSize) {
                return hoards;
            }
            hoards.add(best);
            // The edges of a big storage room mustn't count as hoards of their own
            BlockPos found = best.pos();
            stores.removeIf(store -> store.pos().closerThan(found, HOARD_RADIUS * 2));
        }
    }

    // ---- Drawing animals ----

    /** Lets every large wild animal nearby smell the hoard. Returns how many there are. */
    public static int draw(ServerLevel level, BlockPos hoard) {
        List<Mob> animals = level.getEntitiesOfClass(Mob.class, new AABB(hoard).inflate(DRAW_RADIUS),
                mob -> mob.getType().is(HungryTags.BREAKERS) && HungryMob.isWild(mob));
        for (Mob mob : animals) {
            // Until a little after the next check, so the scent doesn't come and go
            HungryMob.drawToHoard(mob, CHECK_TICKS + 200);
        }
        return animals.size();
    }

    /** Picks a large animal that lives in this biome anyway, or null if there is none. No elephants in the snow. */
    private static EntityType<?> pickAnimal(ServerLevel level, BlockPos pos, RandomSource random) {
        List<MobSpawnSettings.SpawnerData> choices = new ArrayList<>();
        int total = 0;
        for (MobCategory category : MobCategory.values()) {
            if (category == MobCategory.MONSTER) {
                continue;
            }
            for (MobSpawnSettings.SpawnerData data
                    : level.getBiome(pos).value().getMobSettings().getMobs(category).unwrap()) {
                if (data.type.is(HungryTags.BREAKERS)) {
                    choices.add(data);
                    total += data.getWeight().asInt();
                }
            }
        }
        int roll = total > 0 ? random.nextInt(total) : 0;
        for (MobSpawnSettings.SpawnerData data : choices) {
            roll -= data.getWeight().asInt();
            if (roll < 0) {
                return data.type;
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
        boolean herd = type.is(HungryTags.HERDS) && HungryWilds.config().animalsFormHerds;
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
                || !NaturalSpawner.isSpawnPositionOk(SpawnPlacements.Type.ON_GROUND, level, pos, type)
                || !level.noCollision(type.getAABB(x + 0.5, pos.getY(), z + 0.5))) {
            return null;
        }
        // Another mod can say no, which gives null here
        if (type.spawn(level, pos, MobSpawnType.EVENT) instanceof PathfinderMob mob) {
            mob.setBaby(false); // Some animals are born young at random, and those never raid
            ((HungryMob) mob).hungrywilds$setHunger(100.0F);
            HungryMob.drawToHoard(mob, CHECK_TICKS + 200);
            return mob;
        }
        return null;
    }
}
