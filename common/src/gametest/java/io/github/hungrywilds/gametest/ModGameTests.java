package io.github.hungrywilds.gametest;

import com.google.common.util.concurrent.Uninterruptibles;
import com.mojang.authlib.GameProfile;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.ai.HerdGoal;
import io.github.hungrywilds.ai.HungryMob;
import io.github.hungrywilds.world.Diet;
import io.github.hungrywilds.world.Foods;
import io.github.hungrywilds.world.Hoards;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Tests that run in a real world. Every test here runs on Forge, NeoForge and Fabric. */
public final class ModGameTests {

    private static final BlockPos MIDDLE = new BlockPos(12, 2, 12);

    /** Chests from earlier tests. An animal could smell the food in them from the next test area. */
    private static final List<BlockPos> CHESTS = new ArrayList<>();

    private ModGameTests() {
    }

    /**
     * Add new tests to this list. Each also needs two small files under src/gametest/resources/data/hungrywilds:
     * test_instance, which says how many ticks it may take, and test_environment. Tests with the same environment run at
     * the same time, so one of its own keeps each test away from the mobs and blocks of the others.
     */
    public static Map<ResourceLocation, Consumer<GameTestHelper>> all() {
        Map<ResourceLocation, Consumer<GameTestHelper>> tests = new LinkedHashMap<>();
        add(tests, "bear_breaks_chest", ModGameTests::bearBreaksChest);
        add(tests, "bear_smashes_door_on_west", helper -> bearSmashesDoor(helper, true));
        add(tests, "bear_smashes_door_on_east", helper -> bearSmashesDoor(helper, false));
        add(tests, "bear_goes_around_to_door", ModGameTests::bearGoesAroundToDoor);
        add(tests, "resting_bear_leaves_door_alone", ModGameTests::restingBearLeavesDoorAlone);
        add(tests, "bear_gives_up_on_pig_out_of_reach", ModGameTests::bearGivesUpOnPigOutOfReach);
        add(tests, "iron_door_holds", ModGameTests::ironDoorHolds);
        add(tests, "pack_runs_out_of_food", ModGameTests::packRunsOutOfFood);
        add(tests, "rabbit_eats_ripe_crops", ModGameTests::rabbitEatsRipeCrops);
        for (EntityType<? extends Mob> type : List.of(EntityType.COW, EntityType.PIG, EntityType.SHEEP,
                EntityType.GOAT, EntityType.CHICKEN)) {
            String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
            add(tests, name + "_eats_crop_and_melon", helper -> farmAnimalEats(helper, type));
        }
        add(tests, "cow_eats_wheat_and_hay", ModGameTests::cowEatsWheatAndHay);
        // Bears eat both, wolves only meat, and cows none
        add(tests, "cow_leaves_meat_alone", helper -> eatsOnly(helper, EntityType.COW, Items.BREAD, Items.COOKED_BEEF));
        add(tests, "cow_leaves_fish_alone", helper -> eatsOnly(helper, EntityType.COW, Items.APPLE, Items.COOKED_COD));
        add(tests, "wolf_leaves_bread_alone", helper -> eatsOnly(helper, EntityType.WOLF, Items.COOKED_BEEF, Items.BREAD));
        add(tests, "bear_eats_meat_and_plants", ModGameTests::bearEatsMeatAndPlants);
        add(tests, "bear_breaks_chest_of_meat", ModGameTests::bearBreaksChestOfMeat);
        add(tests, "meat_hoard_draws_bears", ModGameTests::meatHoardDrawsBears);
        add(tests, "cow_follows_wheat_first", ModGameTests::cowFollowsWheatFirst);
        add(tests, "cow_gives_up_on_fenced_crops", ModGameTests::cowGivesUpOnFencedCrops);
        add(tests, "bear_ignores_crops", ModGameTests::bearIgnoresCrops);
        add(tests, "hoard_brings_a_bear", helper -> withLandAround(helper, ModGameTests::hoardBringsABear));
        add(tests, "small_store_is_no_hoard", ModGameTests::smallStoreIsNoHoard);
        add(tests, "unopened_loot_chest_is_left_alone", ModGameTests::unopenedLootChestIsLeftAlone);
        add(tests, "unopened_loot_pot_is_left_alone", ModGameTests::unopenedLootPotIsLeftAlone);
        add(tests, "cows_come_together", helper -> comeTogether(helper, EntityType.COW));
        add(tests, "wolves_come_together", helper -> comeTogether(helper, EntityType.WOLF));
        add(tests, "stuck_cow_stops_following", ModGameTests::stuckCowStopsFollowing);
        add(tests, "wolf_pack_travels", helper -> withLandAround(helper, ModGameTests::wolfPackTravels));
        add(tests, "herds_come_to_hoards_as_a_group",
                helper -> withLandAround(helper, ModGameTests::herdsComeToHoardsAsAGroup));
        add(tests, "wolf_hunts_pig", ModGameTests::wolfHuntsPig);
        add(tests, "wolf_attacks_player", ModGameTests::wolfAttacksPlayer);
        add(tests, "named_bear_does_nothing", ModGameTests::namedBearDoesNothing);
        add(tests, "tame_wolf_does_nothing", ModGameTests::tameWolfDoesNothing);
        add(tests, "hunger_is_saved", ModGameTests::hungerIsSaved);
        return tests;
    }

    // ---- Raiding ----

    private static void bearBreaksChest(GameTestHelper helper) {
        prepare(helper);
        chest(helper, MIDDLE, 1);
        Mob bear = hungry(helper, EntityType.POLAR_BEAR, new BlockPos(4, 2, 4));
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(Blocks.CHEST, MIDDLE);
            assertAte(helper, bear);
        });
    }

    private static void bearSmashesDoor(GameTestHelper helper, boolean west) {
        prepare(helper);
        chest(helper, MIDDLE, 4);
        BlockPos door = house(helper, Blocks.OAK_PLANKS, Blocks.OAK_DOOR, west);
        hungry(helper, EntityType.POLAR_BEAR, new BlockPos(west ? 3 : 20, 2, 12));
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(Blocks.OAK_DOOR, door);
            helper.assertBlockNotPresent(Blocks.CHEST, MIDDLE);
        });
    }

    /** The bear starts right behind the chest, with a wall between. It mustn't think that it has reached the food. */
    private static void bearGoesAroundToDoor(GameTestHelper helper) {
        prepare(helper);
        BlockPos chest = new BlockPos(14, 2, 12);
        chest(helper, chest, 4);
        BlockPos door = house(helper, Blocks.OAK_PLANKS, Blocks.OAK_DOOR, true);
        Mob bear = hungry(helper, EntityType.POLAR_BEAR, new BlockPos(20, 2, 12));
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(Blocks.OAK_DOOR, door);
            helper.assertBlockNotPresent(Blocks.CHEST, chest);
            assertAte(helper, bear);
        });
    }

    /** Some animals from other mods sit down on the way. The food is out in the open, so the door is none of its business. */
    private static void restingBearLeavesDoorAlone(GameTestHelper helper) {
        prepare(helper);
        wall(helper);
        BlockPos door = house(helper, Blocks.STONE, Blocks.OAK_DOOR, true);
        BlockPos melon = new BlockPos(6, 2, 8);
        helper.setBlock(melon, Blocks.MELON);
        Mob bear = hungry(helper, EntityType.POLAR_BEAR, new BlockPos(3, 2, 21));
        AttributeInstance speed = bear.getAttribute(Attributes.MOVEMENT_SPEED);
        double normal = speed.getBaseValue();
        helper.runAfterDelay(20, () -> speed.setBaseValue(0));
        helper.runAfterDelay(110, () -> speed.setBaseValue(normal));
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.OAK_DOOR, door);
            helper.assertBlockNotPresent(Blocks.MELON, melon);
        });
    }

    /** It can see the pig but never get to it, and there is a chest with bread nearby. */
    private static void bearGivesUpOnPigOutOfReach(GameTestHelper helper) {
        prepare(helper);
        wall(helper);
        for (int y = 2; y < 6; y++) {
            helper.setBlock(new BlockPos(12, y, 12), Blocks.STONE);
        }
        Mob pig = calm(helper, EntityType.PIG, new BlockPos(12, 6, 12));
        pig.setNoAi(true); // So that it stays up there
        BlockPos chest = new BlockPos(4, 2, 20);
        chest(helper, chest, 16);
        hungry(helper, EntityType.POLAR_BEAR, new BlockPos(4, 2, 12));
        helper.succeedWhen(() -> {
            check(helper, pig.isAlive(), "The bear got to the pig");
            helper.assertBlockNotPresent(Blocks.CHEST, chest);
        });
    }

    private static void ironDoorHolds(GameTestHelper helper) {
        prepare(helper);
        chest(helper, MIDDLE, 4);
        BlockPos door = house(helper, Blocks.STONE_BRICKS, Blocks.IRON_DOOR, true);
        hungry(helper, EntityType.POLAR_BEAR, new BlockPos(3, 2, 12));
        helper.runAfterDelay(1600, () -> {
            helper.assertBlockPresent(Blocks.IRON_DOOR, door);
            helper.assertBlockPresent(Blocks.CHEST, MIDDLE);
            helper.succeed();
        });
    }

    /** Goes on well after the last bite, because running out of food used to crash the game. */
    private static void packRunsOutOfFood(GameTestHelper helper) {
        prepare(helper);
        for (int i = 0; i < 6; i++) {
            hungry(helper, EntityType.FOX, new BlockPos(4 + i, 2, 4));
        }
        for (int i = 0; i < 8; i++) {
            helper.spawnItem(Items.BREAD, 6 + i, 2, 12);
        }
        helper.runAfterDelay(800, () -> {
            helper.assertItemEntityNotPresent(Items.BREAD, MIDDLE, 12);
            helper.succeed();
        });
    }

    /** Ripe plants are grazed down to seedlings. Young ones are left to grow. */
    private static void rabbitEatsRipeCrops(GameTestHelper helper) {
        prepare(helper);
        BlockPos wheat = MIDDLE;
        BlockPos berries = MIDDLE.east(3);
        BlockPos young = MIDDLE.west(2);
        plant(helper, wheat, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        plant(helper, berries, Blocks.GRASS_BLOCK,
                Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
        plant(helper, young, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3));
        Mob rabbit = hungry(helper, EntityType.RABBIT, new BlockPos(7, 2, 12));
        helper.succeedWhen(() -> {
            helper.assertBlockState(wheat, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) < 3,
                    state -> Component.literal("The wheat wasn't grazed down to a seedling"));
            helper.assertBlockState(berries, state -> state.is(Blocks.SWEET_BERRY_BUSH)
                    && state.getValue(SweetBerryBushBlock.AGE) < 3,
                    state -> Component.literal("The berries weren't eaten"));
            helper.assertBlockState(young, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) >= 3,
                    state -> Component.literal("The young wheat was eaten too"));
            assertAte(helper, rabbit);
        });
    }

    /** Farm animals eat crops and food blocks, but they break nothing. */
    private static void farmAnimalEats(GameTestHelper helper, EntityType<? extends Mob> type) {
        prepare(helper);
        BlockPos melon = MIDDLE.east(3);
        BlockPos chest = MIDDLE.south(4);
        plant(helper, MIDDLE, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        helper.setBlock(melon, Blocks.MELON);
        chest(helper, chest, 4);
        Mob animal = hungry(helper, type, new BlockPos(7, 2, 10));
        helper.succeedWhen(() -> {
            helper.assertBlockState(MIDDLE, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) < 7,
                    state -> Component.literal("The wheat wasn't eaten"));
            helper.assertBlockNotPresent(Blocks.MELON, melon);
            helper.assertBlockPresent(Blocks.CHEST, chest);
            assertAte(helper, animal);
        });
    }

    /** Wheat and hay aren't food for players, so the game itself doesn't call them edible. */
    private static void cowEatsWheatAndHay(GameTestHelper helper) {
        prepare(helper);
        helper.setBlock(MIDDLE, Blocks.HAY_BLOCK);
        helper.spawnItem(Items.WHEAT, 14, 2, 14);
        Mob cow = hungry(helper, EntityType.COW, new BlockPos(5, 2, 5));
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(Blocks.HAY_BLOCK, MIDDLE);
            helper.assertItemEntityNotPresent(Items.WHEAT, MIDDLE, 12);
            assertAte(helper, cow);
        });
    }

    /** The food it doesn't eat lies closer, so an animal that wanted it would take it first. */
    private static void eatsOnly(GameTestHelper helper, EntityType<? extends Mob> type, Item wanted, Item unwanted) {
        prepare(helper);
        helper.spawnItem(unwanted, 9, 2, 12);
        helper.spawnItem(wanted, 16, 2, 12);
        Mob animal = hungry(helper, type, new BlockPos(5, 2, 12));
        helper.runAfterDelay(600, () -> {
            helper.assertItemEntityNotPresent(wanted, MIDDLE, 12);
            helper.assertItemEntityPresent(unwanted, MIDDLE, 12);
            assertAte(helper, animal);
            helper.succeed();
        });
    }

    private static void bearEatsMeatAndPlants(GameTestHelper helper) {
        prepare(helper);
        helper.spawnItem(Items.COOKED_BEEF, 10, 2, 12);
        helper.spawnItem(Items.CARROT, 16, 2, 12);
        Mob bear = hungry(helper, EntityType.POLAR_BEAR, new BlockPos(5, 2, 12));
        helper.succeedWhen(() -> {
            helper.assertItemEntityNotPresent(Items.COOKED_BEEF, MIDDLE, 12);
            helper.assertItemEntityNotPresent(Items.CARROT, MIDDLE, 12);
            assertAte(helper, bear);
        });
    }

    /** Meat in a chest is food for a bear, just like bread. */
    private static void bearBreaksChestOfMeat(GameTestHelper helper) {
        prepare(helper);
        chest(helper, MIDDLE, Items.COOKED_BEEF, 4);
        Mob bear = hungry(helper, EntityType.POLAR_BEAR, new BlockPos(4, 2, 4));
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(Blocks.CHEST, MIDDLE);
            assertAte(helper, bear);
        });
    }

    /** The hoard has to know how much of it is meat, because that decides which animals come. */
    private static void meatHoardDrawsBears(GameTestHelper helper) {
        prepare(helper);
        chest(helper, MIDDLE, Items.COOKED_BEEF, 64);
        chest(helper, MIDDLE.east(3), Items.COOKED_COD, 64);
        chest(helper, MIDDLE.west(3), 64);
        ServerLevel level = helper.getLevel();
        List<Hoards.Hoard> hoards = Hoards.find(level, helper.absolutePos(MIDDLE));
        check(helper, hoards.size() == 1 && hoards.get(0).food() == 192 && hoards.get(0).meat() == 128,
                "Found " + hoards);
        hungry(helper, EntityType.POLAR_BEAR, new BlockPos(4, 2, 4));
        check(helper, Hoards.draw(level, hoards.get(0)) == 1, "The bear wasn't drawn to the hoard");
        helper.succeed();
    }

    /** A hungry cow must still follow a player who holds out wheat, or herds couldn't be led. */
    private static void cowFollowsWheatFirst(GameTestHelper helper) {
        prepare(helper);
        plant(helper, MIDDLE, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        ServerPlayer player = player(helper, new BlockPos(6, 2, 6));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WHEAT));
        Mob cow = hungry(helper, EntityType.COW, new BlockPos(10, 2, 10));
        helper.runAfterDelay(400, () -> {
            helper.assertBlockState(MIDDLE, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 7,
                    state -> Component.literal("The cow ate the crop instead of following the player"));
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
            helper.succeedWhen(() -> assertAte(helper, cow)); // With the player gone, it goes and eats
        });
    }

    private static void cowGivesUpOnFencedCrops(GameTestHelper helper) {
        prepare(helper);
        wall(helper); // The floor is raised. A cow that wanders off it may not find a way back up to the melon
        for (int x = 5; x <= 13; x++) {
            for (int z = 5; z <= 13; z++) {
                BlockPos pos = new BlockPos(x, 2, z);
                if (x == 5 || x == 13 || z == 5 || z == 13) {
                    helper.setBlock(pos, Blocks.OAK_FENCE);
                } else if (x > 6 && x < 12 && z > 6 && z < 12) { // Too far from the fence to reach over it
                    plant(helper, pos, Blocks.FARMLAND, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
                }
            }
        }
        BlockPos melon = new BlockPos(18, 2, 18);
        helper.setBlock(melon, Blocks.MELON);
        hungry(helper, EntityType.COW, new BlockPos(3, 2, 3));
        helper.succeedWhen(() -> helper.assertBlockNotPresent(Blocks.MELON, melon));
    }

    private static void bearIgnoresCrops(GameTestHelper helper) {
        prepare(helper);
        plant(helper, MIDDLE, Blocks.FARMLAND, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        helper.setBlock(MIDDLE.east(3), Blocks.HAY_BLOCK);
        helper.spawnItem(Items.WHEAT, 10, 2, 8);
        hungry(helper, EntityType.POLAR_BEAR, new BlockPos(8, 2, 12));
        helper.runAfterDelay(600, () -> {
            helper.assertBlockPresent(Blocks.HAY_BLOCK, MIDDLE.east(3));
            helper.assertItemEntityPresent(Items.WHEAT, new BlockPos(10, 2, 8), 3);
            helper.assertBlockState(MIDDLE, state -> state.is(Blocks.WHEAT) && state.getValue(CropBlock.AGE) == 7,
                    state -> Component.literal("The bear ate the wheat"));
            helper.succeed();
        });
    }

    // ---- Hoards ----

    /** The bear appears farther away than animals normally smell food, and still has to find its way to the chest. */
    private static void hoardBringsABear(GameTestHelper helper) {
        prepare(helper);
        chest(helper, MIDDLE, 64);
        chest(helper, MIDDLE.east(3), 64);
        steps(helper);
        ServerLevel level = helper.getLevel();
        List<Hoards.Hoard> hoards = Hoards.find(level, helper.absolutePos(MIDDLE));
        check(helper, hoards.size() == 1 && hoards.get(0).food() == 128, "Found " + hoards);
        BlockPos hoard = hoards.get(0).pos();
        Mob bear = Hoards.spawnNear(level, hoard, EntityType.POLAR_BEAR, level.getRandom());
        // The areas of other tests are close by. In a pen or on a roof there, the bear would have no way out
        int ground = helper.absolutePos(BlockPos.ZERO).getY() - 2; // Test areas are two blocks above the ground
        for (int i = 0; i < 50 && (bear == null || bear.getBlockY() != ground); i++) {
            if (bear != null) {
                bear.discard();
            }
            bear = Hoards.spawnNear(level, hoard, EntityType.POLAR_BEAR, level.getRandom());
        }
        check(helper, bear != null && bear.getBlockY() == ground, "No bear came");
        Mob visitor = bear;
        double distance = Math.sqrt(bear.distanceToSqr(Vec3.atCenterOf(hoard)));
        check(helper, distance > 24, "The bear appeared only " + distance + " blocks away");
        check(helper, Hoards.draw(level, hoards.get(0)) == 1, "The bear isn't counted as near the hoard");
        helper.succeedWhen(() -> {
            check(helper, !helper.getBlockState(MIDDLE).is(Blocks.CHEST)
                    || !helper.getBlockState(MIDDLE.east(3)).is(Blocks.CHEST), "Both chests are still there, bear at "
                    + helper.relativePos(visitor.blockPosition()) + ", hunger " + HungryMob.hunger(visitor));
            assertAte(helper, visitor);
        });
    }

    private static void smallStoreIsNoHoard(GameTestHelper helper) {
        prepare(helper);
        chest(helper, MIDDLE, 64);
        List<Hoards.Hoard> hoards = Hoards.find(helper.getLevel(), helper.absolutePos(MIDDLE));
        check(helper, hoards.isEmpty(), "One stack of bread counted as a hoard: " + hoards);
        helper.succeed();
    }

    // ---- Herds ----

    /** Looking inside would create the loot, so the chest must still have its loot table at the end. */
    /** Looking for hoards mustn't decide what is in a pot, for example in a trial chamber, before a player breaks it. */
    private static void unopenedLootPotIsLeftAlone(GameTestHelper helper) {
        prepare(helper);
        helper.setBlock(MIDDLE, Blocks.DECORATED_POT);
        DecoratedPotBlockEntity pot = (DecoratedPotBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(MIDDLE));
        pot.setLootTable(BuiltInLootTables.SIMPLE_DUNGEON, 1L);
        check(helper, Foods.countFood(pot).food() == 0 && !Foods.hasFood(pot, Diet.of(EntityType.POLAR_BEAR)),
                "It counted food in an unopened pot");
        check(helper, pot.getLootTable() != null, "The pot's loot was decided early");
        helper.succeed();
    }

    private static void unopenedLootChestIsLeftAlone(GameTestHelper helper) {
        prepare(helper);
        helper.setBlock(MIDDLE, Blocks.CHEST);
        CHESTS.add(helper.absolutePos(MIDDLE));
        ChestBlockEntity chest = helper.getBlockEntity(MIDDLE, ChestBlockEntity.class);
        chest.setLootTable(BuiltInLootTables.VILLAGE_PLAINS_HOUSE, 1L); // Always has some food in it
        hungry(helper, EntityType.POLAR_BEAR, new BlockPos(4, 2, 4));
        helper.runAfterDelay(600, () -> {
            helper.assertBlockPresent(Blocks.CHEST, MIDDLE);
            check(helper, chest.saveWithoutMetadata(helper.getLevel().registryAccess()).contains("LootTable"), "Something looked inside the chest");
            helper.succeed();
        });
    }

    /** Four animals in the corners, about 20 blocks apart, gather around the leader and stay there. */
    private static void comeTogether(GameTestHelper helper, EntityType<? extends Mob> type) {
        prepare(helper);
        wall(helper);
        List<Mob> herd = new ArrayList<>();
        for (BlockPos corner : List.of(new BlockPos(2, 2, 2), new BlockPos(21, 2, 2), new BlockPos(2, 2, 21),
                new BlockPos(21, 2, 21))) {
            herd.add(calm(helper, type, corner));
        }
        helper.succeedWhen(() -> assertTogether(helper, herd, 11));
    }

    /**
     * A cow that can't get to its leader, for example from the pen next door, has to do other things too.
     * This one has no speed, so it never gets anywhere. The test runs the goal by itself, the way the game would.
     */
    private static void stuckCowStopsFollowing(GameTestHelper helper) {
        prepare(helper);
        Mob leader = calm(helper, EntityType.COW, new BlockPos(3, 2, 3)); // Older, so this one leads
        leader.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        Mob cow = calm(helper, EntityType.COW, new BlockPos(20, 2, 20));
        cow.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        HerdGoal goal = new HerdGoal((PathfinderMob) cow);
        boolean[] running = {false};
        int[] checks = {0, 0}; // All of them, and those with the goal running
        helper.onEachTick(() -> {
            if (helper.getTick() % 2 != 0) {
                return; // The game only looks at goals on every other tick
            }
            if (running[0] && !goal.canContinueToUse()) {
                goal.stop();
                running[0] = false;
            }
            if (!running[0] && goal.canUse()) {
                goal.start();
                running[0] = true;
            }
            if (running[0]) {
                goal.tick();
                checks[1]++;
            }
            checks[0]++;
        });
        helper.runAfterDelay(800, () -> {
            check(helper, checks[1] > 0, "It never tried to follow");
            check(helper, checks[1] * 3 < checks[0], "It tried to follow " + checks[1] + " times out of " + checks[0]);
            helper.succeed();
        });
    }

    /**
     * The pack goes somewhere by itself, and nobody is left behind. The others stop once they are near the leader, so
     * only the leader has to go the whole way. They start next to it, so they can't be near it without having moved too.
     */
    private static void wolfPackTravels(GameTestHelper helper) {
        prepare(helper);
        steps(helper);
        List<Mob> pack = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            pack.add(calm(helper, EntityType.WOLF, MIDDLE.east(i * 2)));
        }
        Vec3 start = pack.get(0).position();
        helper.succeedWhen(() -> {
            for (Mob wolf : pack) {
                ((HungryMob) wolf).hungrywilds$setHunger(0); // So that it isn't looking for food that moves them
            }
            check(helper, !pack.get(0).position().closerThan(start, 15), "The leader is still where it started");
            assertTogether(helper, pack, 11);
        });
    }

    private static void herdsComeToHoardsAsAGroup(GameTestHelper helper) {
        prepare(helper);
        ServerLevel level = helper.getLevel();
        BlockPos hoard = helper.absolutePos(MIDDLE);
        List<Mob> wolves = Hoards.spawnGroupNear(level, hoard, EntityType.WOLF, 3, level.getRandom());
        check(helper, wolves.size() == 2 || wolves.size() == 3, wolves.size() + " wolves came");
        assertTogether(helper, wolves, 8);
        int one = Hoards.spawnGroupNear(level, hoard, EntityType.WOLF, 1, level.getRandom()).size();
        check(helper, one == 1, "Room for one, but " + one + " came");
        int bears = Hoards.spawnGroupNear(level, hoard, EntityType.POLAR_BEAR, 3, level.getRandom()).size();
        check(helper, bears == 1, "Bears live alone, but " + bears + " came");
        helper.succeed();
    }

    private static void assertTogether(GameTestHelper helper, List<Mob> herd, double distance) {
        for (Mob mob : herd) {
            double away = mob.distanceTo(herd.get(0));
            check(helper, away <= distance, "One is " + away + " blocks from the leader");
        }
    }

    // ---- Hunting ----

    private static void wolfHuntsPig(GameTestHelper helper) {
        prepare(helper);
        Mob wolf = hungry(helper, EntityType.WOLF, new BlockPos(5, 2, 5));
        Mob pig = helper.spawn(EntityType.PIG, MIDDLE);
        helper.succeedWhen(() -> {
            check(helper, pig.isDeadOrDying(), "The pig is still alive");
            check(helper, HungryMob.hunger(wolf) < 60, "The kill didn't feed the wolf");
        });
    }

    private static void wolfAttacksPlayer(GameTestHelper helper) {
        prepare(helper);
        ServerPlayer player = player(helper, MIDDLE);
        hungry(helper, EntityType.WOLF, new BlockPos(6, 2, 12));
        helper.succeedWhen(() -> {
            check(helper, player.getHealth() < player.getMaxHealth(), "The player wasn't hurt");
            // Otherwise the player would stay in the world and draw animals away in later tests
            helper.getLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        });
    }

    // ---- Animals that don't take part ----

    private static void namedBearDoesNothing(GameTestHelper helper) {
        prepare(helper);
        chest(helper, MIDDLE, 4);
        hungry(helper, EntityType.POLAR_BEAR, new BlockPos(6, 2, 6)).setCustomName(Component.literal("Bob"));
        helper.runAfterDelay(800, () -> {
            helper.assertBlockPresent(Blocks.CHEST, MIDDLE);
            helper.succeed();
        });
    }

    private static void tameWolfDoesNothing(GameTestHelper helper) {
        prepare(helper);
        Wolf wolf = hungry(helper, EntityType.WOLF, new BlockPos(6, 2, 6));
        wolf.setTame(true, false);
        Mob pig = helper.spawn(EntityType.PIG, MIDDLE);
        ((HungryMob) pig).hungrywilds$setHunger(0); // Or the pig might eat the bread itself
        helper.spawnItem(Items.BREAD, 8, 2, 8);
        helper.runAfterDelay(800, () -> {
            check(helper, pig.isAlive(), "A pet killed the pig");
            helper.assertItemEntityPresent(Items.BREAD, new BlockPos(8, 2, 8), 3);
            helper.succeed();
        });
    }

    // ---- Saving ----

    private static void hungerIsSaved(GameTestHelper helper) {
        prepare(helper);
        Mob bear = helper.spawn(EntityType.POLAR_BEAR, new BlockPos(6, 2, 6));
        ((HungryMob) bear).hungrywilds$setHunger(73);
        Mob loaded = EntityType.POLAR_BEAR.create(helper.getLevel(), EntitySpawnReason.LOAD);
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess());
        bear.saveWithoutId(saved);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(),
                saved.buildResult()));
        check(helper, HungryMob.hunger(loaded) == 73, "Hunger was " + HungryMob.hunger(loaded) + " after loading");
        helper.succeed();
    }

    // ---- Building the test areas ----

    /** Clears away what earlier tests left behind and lays a stone floor. */
    private static void prepare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        assertNoneMissing(helper);
        for (BlockPos pos : CHESTS) {
            level.removeBlockEntity(pos); // First, so the contents don't drop
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        CHESTS.clear();
        List<Entity> leftovers = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof Mob || entity instanceof ItemEntity) {
                leftovers.add(entity);
            }
        }
        leftovers.forEach(Entity::discard);
        for (int x = 0; x < 24; x++) {
            for (int z = 0; z < 24; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /**
     * The game only loads the test area itself, and shuts it in with invisible barriers. This opens it up and loads the
     * land around it, for animals that come or go far.
     */
    private static void withLandAround(GameTestHelper helper, Consumer<GameTestHelper> test) {
        ServerLevel level = helper.getLevel();
        // The block that stands for the test is just outside the corner of its area
        BlockPos testBlock = helper.absolutePos(BlockPos.ZERO).offset(0, -1, -1);
        ((TestInstanceBlockEntity) level.getBlockEntity(testBlock)).removeBarriers();
        ChunkPos center = new ChunkPos(helper.absolutePos(MIDDLE));
        List<ChunkPos> chunks = ChunkPos.rangeClosed(center, 4).toList();
        chunks.forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, true));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    boolean loaded = chunks.stream().allMatch(
                            chunk -> level.isPositionEntityTicking(chunk.getWorldPosition()));
                    if (!loaded) {
                        // Land loads in the background, and the test server runs ticks as fast as it can. Without a
                        // pause, all the ticks a test may take could be over before the land is there
                        Uninterruptibles.sleepUninterruptibly(20, TimeUnit.MILLISECONDS);
                    }
                    check(helper, loaded, "The land around isn't loaded");
                })
                .thenExecute(() -> {
                    growGrass(helper, chunks);
                    test.accept(helper);
                });
    }

    /** The test world is bare sandstone. Animals like to walk on grass, and in a real world that's what they'd have. */
    private static void growGrass(GameTestHelper helper, List<ChunkPos> chunks) {
        ServerLevel level = helper.getLevel();
        int top = helper.absolutePos(BlockPos.ZERO).getY() - 2;
        for (ChunkPos chunk : chunks) {
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    BlockPos pos = chunk.getBlockAt(x, top, z);
                    if (level.getBlockState(pos).is(Blocks.SANDSTONE)) {
                        level.setBlockAndUpdate(pos, Blocks.GRASS_BLOCK.defaultBlockState());
                    }
                }
            }
        }
    }

    /** The test floor is a few blocks above the ground around it. This makes a way up on every side. */
    private static void steps(GameTestHelper helper) {
        for (int down = 1; down <= 4; down++) {
            for (int x = -down; x < 24 + down; x++) {
                for (int z = -down; z < 24 + down; z++) {
                    BlockPos pos = new BlockPos(x, 1 - down, z);
                    boolean edge = x == -down || z == -down || x == 23 + down || z == 23 + down;
                    if (edge && helper.getBlockState(pos).isAir()) {
                        helper.setBlock(pos, Blocks.STONE);
                    }
                }
            }
        }
    }

    private static void plant(GameTestHelper helper, BlockPos pos, Block soil, BlockState crop) {
        helper.setBlock(pos.below(), soil);
        helper.setBlock(pos, crop);
    }

    private static void chest(GameTestHelper helper, BlockPos pos, int bread) {
        chest(helper, pos, Items.BREAD, bread);
    }

    private static void chest(GameTestHelper helper, BlockPos pos, Item food, int count) {
        helper.setBlock(pos, Blocks.CHEST);
        helper.getBlockEntity(pos, ChestBlockEntity.class).setItem(0, new ItemStack(food, count));
        CHESTS.add(helper.absolutePos(pos));
    }

    /** A roofed house around the middle, seven blocks wide. Returns the position of its door. */
    private static BlockPos house(GameTestHelper helper, Block wall, Block door, boolean west) {
        for (int x = 9; x <= 15; x++) {
            for (int z = 9; z <= 15; z++) {
                helper.setBlock(new BlockPos(x, 5, z), wall);
                if (x == 9 || x == 15 || z == 9 || z == 15) {
                    for (int y = 2; y < 5; y++) {
                        helper.setBlock(new BlockPos(x, y, z), wall);
                    }
                }
            }
        }
        BlockPos pos = new BlockPos(west ? 9 : 15, 2, 12);
        BlockState lower = door.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        helper.setBlock(pos, lower);
        helper.setBlock(pos.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        return pos;
    }

    private static <T extends Mob> T hungry(GameTestHelper helper, EntityType<T> type, BlockPos pos) {
        T mob = helper.spawn(type, pos);
        mob.setBaby(false); // Some animals spawn as babies at random, and those never raid
        ((HungryMob) mob).hungrywilds$setHunger(100);
        return mob;
    }

    /** A grown animal that isn't hungry. */
    private static Mob calm(GameTestHelper helper, EntityType<? extends Mob> type, BlockPos pos) {
        Mob mob = hungry(helper, type, pos);
        ((HungryMob) mob).hungrywilds$setHunger(0);
        return mob;
    }

    /** A wall around the test floor, so that animals can't fall off. */
    private static void wall(GameTestHelper helper) {
        for (int i = 0; i < 24; i++) {
            for (int y = 2; y < 4; y++) {
                for (BlockPos pos : List.of(new BlockPos(i, y, 0), new BlockPos(i, y, 23), new BlockPos(0, y, i),
                        new BlockPos(23, y, i))) {
                    helper.setBlock(pos, Blocks.STONE);
                }
            }
        }
    }

    /** A player in survival mode. The game has its own stand-in for tests, but Forge can't log that one in. */
    private static ServerPlayer player(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "tester"),
                ClientInformation.createDefault());
        // Nobody is on the other end, so messages to this player just pile up unsent
        new ServerGamePacketListenerImpl(level.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false));
        player.setGameMode(GameType.SURVIVAL);
        BlockPos spot = helper.absolutePos(pos);
        player.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
        level.addNewPlayer(player);
        return player;
    }

    /** Fails the test with a message if something isn't so. */
    private static void check(GameTestHelper helper, boolean isSo, String message) {
        helper.assertTrue(isSo, Component.literal(message));
    }

    private static void assertAte(GameTestHelper helper, Mob mob) {
        check(helper, HungryMob.hunger(mob) < 90, "It didn't eat, hunger is " + HungryMob.hunger(mob));
    }

    /** A test without its file in test_instance would be left out, and nobody would notice. */
    private static void assertNoneMissing(GameTestHelper helper) {
        TreeSet<ResourceLocation> missing = new TreeSet<>(all().keySet());
        missing.removeAll(helper.getLevel().registryAccess().lookupOrThrow(Registries.TEST_INSTANCE).keySet());
        check(helper, missing.isEmpty(), "No file in test_instance for " + missing);
    }

    private static void add(Map<ResourceLocation, Consumer<GameTestHelper>> tests, String name,
                            Consumer<GameTestHelper> test) {
        tests.put(ResourceLocation.fromNamespaceAndPath(HungryWilds.MOD_ID, name), test);
    }
}
