package com.realisticlife.gametest;

import com.mojang.authlib.GameProfile;
import com.realisticlife.RealisticLife;
import com.realisticlife.clothing.ClothingItem;
import com.realisticlife.clothing.ClothingType;
import com.realisticlife.clothing.Contamination;
import com.realisticlife.config.CommonConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.registry.ModBlocks;
import com.realisticlife.registry.ModFluids;
import com.realisticlife.registry.ModItems;
import com.realisticlife.toilet.Stream;
import com.realisticlife.toilet.ToiletInteraction;
import com.realisticlife.toilet.ToiletNeed;
import com.realisticlife.toilet.ToiletPose;
import com.realisticlife.world.TemporaryBlocks;
import com.realisticlife.world.WashingTubBlock;
import com.realisticlife.world.WasteBlock;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;
import java.util.UUID;

/** Run with {@code ./gradlew runGameTestServer}. Uses a real server player next to the real MCA and Tough As Nails. */
@GameTestHolder(RealisticLife.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RealisticLifeGameTests {
    private static final BlockPos SPOT = new BlockPos(2, 2, 2);

    // ---- needs -----------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void eatingAndDrinkingRaiseIndependentNeeds(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerLife life = PlayerLife.get(player);
        consume(player, new ItemStack(Items.COOKED_BEEF));
        near(helper, life.need(ToiletNeed.DEFECATION), 8 * 2.5F, "food");
        near(helper, life.need(ToiletNeed.URINATION), 0.0F, "food must not raise urination");
        consume(player, new ItemStack(Items.MILK_BUCKET));
        player.doTick();
        helper.assertTrue(life.need(ToiletNeed.URINATION) >= 5.0F, "drink " + life.need(ToiletNeed.URINATION));
        near(helper, life.need(ToiletNeed.DEFECATION), 20.0F, "drink must not raise defecation");
        life.setNeed(ToiletNeed.URINATION, 9999.0F);
        near(helper, life.need(ToiletNeed.URINATION), 100.0F, "capacity");
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void playerDataSurvivesSaving(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerLife life = PlayerLife.get(player);
        life.setNeed(ToiletNeed.URINATION, 42.0F);
        ItemStack shirt = new ItemStack(ModItems.SHIRT.get());
        Contamination.add(shirt, ToiletNeed.DEFECATION);
        life.clothing().setStackInSlot(ClothingType.SHIRT.ordinal(), shirt);
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        life.setNeed(ToiletNeed.URINATION, 0.0F);
        life.clothing().setStackInSlot(ClothingType.SHIRT.ordinal(), ItemStack.EMPTY);
        player.load(saved);
        near(helper, life.need(ToiletNeed.URINATION), 42.0F, "need");
        ItemStack loaded = life.clothing().getStackInSlot(ClothingType.SHIRT.ordinal());
        helper.assertTrue(loaded.is(ModItems.SHIRT.get()) && Contamination.count(loaded, ToiletNeed.DEFECATION) == 1, "shirt");
        end(helper, player);
    }

    // ---- environment -----------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void collectedWasteIsPlacedLayerByLayer(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(SPOT.below(), Blocks.STONE);
        helper.setBlock(SPOT, Blocks.AIR);
        ItemStack stack = new ItemStack(ModItems.WASTE.get(), 7);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = helper.absolutePos(SPOT.below());
        BlockPos pile = helper.absolutePos(SPOT);
        for (int layer = 1; layer <= 5; layer++) {
            BlockPos target = layer == 1 ? floor : pile;
            stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false)));
            helper.assertBlockProperty(SPOT, WasteBlock.LAYERS, layer);
            helper.assertTrue(stack.getCount() == 7 - layer, "count " + stack.getCount());
        }
        // A full pile stays as it is and nothing can stand on top of it.
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pile), Direction.UP, pile, false)));
        helper.assertBlockProperty(SPOT, WasteBlock.LAYERS, 5);
        helper.assertBlockPresent(Blocks.AIR, SPOT.above());
        helper.assertTrue(stack.getCount() == 2, "the full pile took an item");
        end(helper, player);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void waterSourceTurnsAndComesBackAfterTheConfiguredTime(GameTestHelper helper) {
        BlockPos water = basin(helper, Blocks.WATER.defaultBlockState());
        ServerPlayer player = player(helper);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 3.0, 2.5)));
        use(player, ToiletNeed.URINATION);
        helper.assertBlockPresent(ModBlocks.URINE.get(), SPOT);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.assertBlockPresent(Blocks.GLASS, SPOT.relative(side));
        }
        TemporaryBlocks data = TemporaryBlocks.get(helper.getLevel());
        TemporaryBlocks.Entry entry = data.entries().get(water);
        helper.assertTrue(entry != null && entry.expires() == helper.getLevel().getGameTime() + 180 * 20, "exactly 3 minutes");
        TemporaryBlocks reloaded = TemporaryBlocks.load(data.save(new CompoundTag()));
        helper.assertTrue(entry.equals(reloaded.entries().get(water)), "deadline is not saved");
        player.discard();
        remove(player);
        // The real server clock does the rest, with a deadline two seconds away and nobody around.
        expireIn(helper, water, 40);
        helper.runAfterDelay(30, () -> helper.assertBlockPresent(ModBlocks.URINE.get(), SPOT));
        helper.runAfterDelay(60, () -> {
            helper.assertBlockPresent(Blocks.WATER, SPOT);
            helper.assertTrue(helper.getBlockState(SPOT).getFluidState().isSource(), "not a source");
            helper.assertTrue(!TemporaryBlocks.get(helper.getLevel()).entries().containsKey(water), "entry left");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void buildingsAndPlacedSourcesAreNeverOverwritten(GameTestHelper helper) {
        BlockPos water = basin(helper, Blocks.WATER.defaultBlockState());
        TemporaryBlocks.get(helper.getLevel()).placeSource(helper.getLevel(), water);
        helper.assertBlockPresent(ModBlocks.URINE.get(), SPOT);
        helper.setBlock(SPOT, Blocks.STONE_BRICKS);
        expireIn(helper, water, 20);
        BlockPos other = new BlockPos(2, 4, 2);
        box(helper, other);
        ServerPlayer player = player(helper);
        ((BucketItem) ModFluids.BUCKET.get()).emptyContents(player, helper.getLevel(), helper.absolutePos(other), null);
        helper.assertBlockPresent(ModBlocks.URINE.get(), other);
        helper.assertTrue(!TemporaryBlocks.get(helper.getLevel()).entries().containsKey(helper.absolutePos(other)), "listed");
        helper.runAfterDelay(60, () -> {
            helper.assertBlockPresent(Blocks.STONE_BRICKS, SPOT);
            helper.assertBlockPresent(ModBlocks.URINE.get(), other);
            end(helper, player);
        });
    }

    @GameTest(template = "empty")
    public static void bucketTakesTemporarySourceButLeavesTheWater(GameTestHelper helper) {
        BlockPos water = basin(helper, Blocks.WATER.defaultBlockState());
        TemporaryBlocks.get(helper.getLevel()).placeSource(helper.getLevel(), water);
        ItemStack bucket = ((LiquidBlock) ModBlocks.URINE.get()).pickupBlock(helper.getLevel(), water,
                helper.getLevel().getBlockState(water));
        helper.assertTrue(bucket.is(ModFluids.BUCKET.get()), "no bucket");
        helper.assertBlockPresent(Blocks.WATER, SPOT);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lavaAndWaterloggedBlocksStayUntouched(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockState slab = Blocks.OAK_FENCE.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
        BlockState flowing = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3);
        for (BlockState state : List.of(Blocks.LAVA.defaultBlockState(), slab, flowing)) {
            for (ToiletNeed need : ToiletNeed.values()) {
                basin(helper, state);
                player.setPos(helper.absoluteVec(new Vec3(2.5, 3.0, 2.5)));
                int before = items(helper).size();
                use(player, need);
                helper.assertTrue(helper.getBlockState(SPOT) == state, state + " changed by " + need);
                helper.assertTrue(items(helper).size() == before + (need == ToiletNeed.DEFECATION ? 1 : 0),
                        "items above " + state);
            }
        }
        end(helper, player);
    }

    /** The pile lies below the back of the player, also in the next block, but not in or on a wall. */
    @GameTest(template = "empty")
    public static void thePileLiesBehindThePlayer(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos own = helper.absolutePos(SPOT);
        BlockPos behind = own.north();
        for (BlockPos pos : List.of(own, behind)) {
            helper.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
            helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
        // Looks south.
        player.setYRot(0.0F);
        player.yBodyRot = 0.0F;
        player.setPos(own.getX() + 0.85, own.getY(), own.getZ() + 0.6);
        use(player, ToiletNeed.DEFECATION);
        BlockState pile = helper.getLevel().getBlockState(own);
        helper.assertTrue(pile.is(ModBlocks.WASTE.get()) && pile.getValue(WasteBlock.X) == 2 && pile.getValue(WasteBlock.Z) < 2, "in the own block: " + pile);
        helper.getLevel().setBlockAndUpdate(own, Blocks.AIR.defaultBlockState());
        player.setPos(own.getX() + 0.5, own.getY(), own.getZ() + 0.05);
        use(player, ToiletNeed.DEFECATION);
        pile = helper.getLevel().getBlockState(behind);
        helper.assertTrue(pile.is(ModBlocks.WASTE.get()) && pile.getValue(WasteBlock.X) == 1 && pile.getValue(WasteBlock.Z) == 2, "in the next block: " + pile);
        helper.assertTrue(helper.getLevel().getBlockState(own).isAir(), "nothing in the own block");
        helper.getLevel().setBlockAndUpdate(behind, Blocks.STONE.defaultBlockState());
        use(player, ToiletNeed.DEFECATION);
        helper.assertTrue(helper.getLevel().getBlockState(own).is(ModBlocks.WASTE.get())
                && helper.getLevel().getBlockState(behind.above()).isAir(), "a wall behind the player");
        helper.getLevel().setBlockAndUpdate(behind, Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(own, Blocks.AIR.defaultBlockState());
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void groundGetsPuddleAndFiveLayersThenItems(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        BlockPos floor = SPOT.below();
        helper.setBlock(floor, Blocks.STONE);
        helper.setBlock(SPOT, Blocks.AIR);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        use(player, ToiletNeed.URINATION);
        helper.assertBlockPresent(ModBlocks.PUDDLE.get(), SPOT);
        for (int layer = 1; layer <= 5; layer++) {
            use(player, ToiletNeed.DEFECATION);
            helper.assertBlockProperty(SPOT, WasteBlock.LAYERS, layer);
            helper.assertTrue(items(helper).isEmpty(), "item before the pile is full");
        }
        use(player, ToiletNeed.DEFECATION);
        helper.assertBlockProperty(SPOT, WasteBlock.LAYERS, 5);
        List<ItemEntity> items = items(helper);
        helper.assertTrue(items.size() == 1 && items.get(0).getItem().is(ModItems.WASTE.get()), "no item at stage 5");
        helper.assertBlockPresent(Blocks.STONE, floor);
        List<ItemStack> drops = Block.getDrops(helper.getBlockState(SPOT), helper.getLevel(), helper.absolutePos(SPOT), null);
        helper.assertTrue(drops.size() == 1 && drops.get(0).getCount() == 5, "drops " + drops);
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void maleCharactersAimWithTheirViewDirection(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerLife.get(player).setCharacter(false, true);
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            // The test may be placed rotated, therefore the target is derived from the world direction.
            player.setYRot(direction.toYRot());
            for (int blocks = 1; blocks <= 2; blocks++) {
                BlockPos target = helper.absolutePos(SPOT).relative(direction, blocks);
                player.setXRot(blocks == 1 ? 30.0F : -10.0F);
                use(player, ToiletNeed.URINATION);
                helper.assertTrue(helper.getLevel().getBlockState(target).is(ModBlocks.PUDDLE.get()), blocks + " " + direction);
            }
        }
        helper.assertBlockPresent(Blocks.AIR, SPOT);
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void bikiniIsOnlyForAdultFemaleCharacters(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerLife life = PlayerLife.get(player);
        for (RegistryObject<ClothingItem> item : List.of(ModItems.BIKINI_TOP, ModItems.BIKINI_BOTTOM)) {
            ItemStack stack = new ItemStack(item.get());
            int slot = item.get().type().ordinal();
            life.setCharacter(false, true);
            helper.assertTrue(!life.clothing().isItemValid(slot, stack), "male");
            life.setCharacter(true, false);
            helper.assertTrue(!life.clothing().isItemValid(slot, stack), "child");
            life.setCharacter(true, true);
            helper.assertTrue(life.clothing().insertItem(slot, stack, false).isEmpty(), "female");
        }
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void streamStopsAtWallsAndNeverExceedsItsRange(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerLife.get(player).setCharacter(false, true);
        BlockPos spot = helper.absolutePos(SPOT);
        player.setPos(Vec3.atBottomCenterOf(spot));
        helper.getLevel().setBlockAndUpdate(spot.below(), Blocks.STONE.defaultBlockState());
        player.setYRot(Direction.EAST.toYRot());
        // Over the edge of the only block: it falls down, but not further away.
        for (ToiletPose pose : ToiletPose.values()) {
            for (float pitch = -90.0F; pitch <= 90.0F; pitch += 15.0F) {
                for (Vec3 point : Stream.trace(player, player.position(), player.getYRot(), pitch, pose, true, 2.0, 1.0F).points()) {
                    helper.assertTrue(point.subtract(player.position()).horizontalDistance() <= 2.0001, pose + " " + pitch);
                }
            }
        }
        BlockPos wall = spot.east();
        helper.getLevel().setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
        Stream stream = Stream.trace(player, player.position(), player.getYRot(), -10.0F, ToiletPose.STANDING, true, 2.0, 1.0F);
        helper.assertTrue(stream.hit() != null && stream.hit().getBlockPos().equals(wall)
                && BlockPos.containing(stream.end()).equals(spot), "wall: " + stream.end());
        player.setXRot(-10.0F);
        use(player, ToiletNeed.URINATION);
        helper.assertBlockPresent(ModBlocks.PUDDLE.get(), SPOT);
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void privyLeavesNothingBehind(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        helper.setBlock(SPOT, ModBlocks.PRIVY.get());
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.5, 2.5)));
        for (ToiletNeed need : ToiletNeed.values()) {
            use(player, need);
        }
        helper.assertBlockPresent(ModBlocks.PRIVY.get(), SPOT);
        helper.assertBlockPresent(Blocks.AIR, SPOT.above());
        helper.assertTrue(items(helper).isEmpty(), "item");
        end(helper, player);
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void urineDoesNotReactWithNeighbouringFluids(GameTestHelper helper) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 3; z++) {
                boolean inside = z == 1 && x > 0 && x < 4;
                helper.setBlock(new BlockPos(x, 1, z), Blocks.GLASS);
                helper.setBlock(new BlockPos(x, 2, z), inside ? Blocks.AIR : Blocks.GLASS);
            }
        }
        helper.setBlock(new BlockPos(1, 2, 1), Blocks.WATER);
        helper.setBlock(new BlockPos(3, 2, 1), Blocks.LAVA);
        helper.setBlock(new BlockPos(2, 2, 1), ModBlocks.URINE.get());
        helper.runAfterDelay(100, () -> {
            helper.assertBlockPresent(Blocks.WATER, new BlockPos(1, 2, 1));
            helper.assertBlockPresent(ModBlocks.URINE.get(), new BlockPos(2, 2, 1));
            helper.assertBlockPresent(Blocks.LAVA, new BlockPos(3, 2, 1));
            helper.succeed();
        });
    }

    // ---- interaction -----------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void interactionTakesItsTimeAndCanBeInterrupted(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerLife life = PlayerLife.get(player);
        ToiletInteraction.start(player, ToiletNeed.URINATION, ToiletPose.STANDING);
        helper.assertTrue(life.action() == null, "started without need");
        for (ToiletPose pose : ToiletPose.values()) {
            life.setNeed(ToiletNeed.URINATION, 50.0F);
            ToiletInteraction.start(player, ToiletNeed.URINATION, pose);
            helper.assertTrue(life.action() == ToiletNeed.URINATION && life.pose() == pose, "not started: " + pose);
            for (int tick = 0; tick < 50; tick++) {
                ToiletInteraction.tick(player, life);
            }
            helper.assertTrue(life.action() != null, "ended early");
            player.setPos(player.position().add(1.0, 0.0, 0.0));
            ToiletInteraction.tick(player, life);
            helper.assertTrue(life.action() == null, "walking away must interrupt");
            near(helper, life.need(ToiletNeed.URINATION), 50.0F, "an interrupted interaction must not empty the need");
        }
        ToiletInteraction.start(player, ToiletNeed.URINATION, ToiletPose.SITTING);
        player.setHealth(0.0F);
        ToiletInteraction.tick(player, life);
        helper.assertTrue(life.action() == null, "death must interrupt");
        player.setHealth(20.0F);
        end(helper, player);
    }

    // ---- clothing --------------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void clothingGetsDirtyFallsOffAndCanBeWashed(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerLife life = PlayerLife.get(player);
        helper.setBlock(SPOT, ModBlocks.PRIVY.get());
        player.setPos(helper.absoluteVec(new Vec3(2.5, 2.5, 2.5)));
        for (ToiletNeed need : ToiletNeed.values()) {
            int limit = need == ToiletNeed.URINATION ? 10 : 5;
            life.clothing().setStackInSlot(ClothingType.SHIRT.ordinal(), new ItemStack(ModItems.SHIRT.get()));
            life.clothing().setStackInSlot(ClothingType.TROUSERS.ordinal(), new ItemStack(ModItems.TROUSERS.get()));
            for (int use = 1; use < limit; use++) {
                use(player, need);
                ItemStack worn = life.clothing().getStackInSlot(ClothingType.TROUSERS.ordinal());
                helper.assertTrue(Contamination.count(worn, need) == use && Contamination.stage(worn) < 5, "use " + use);
            }
            use(player, need);
            helper.assertTrue(life.clothing().getStackInSlot(ClothingType.TROUSERS.ordinal()).isEmpty(), "still worn");
            helper.assertTrue(!Contamination.isDirty(life.clothing().getStackInSlot(ClothingType.SHIRT.ordinal())), "shirt");
            List<ItemEntity> dropped = items(helper);
            helper.assertTrue(dropped.size() == 1, "dropped " + dropped);
            ItemStack trousers = dropped.get(0).getItem();
            dropped.get(0).discard();
            helper.assertTrue(trousers.is(ModItems.TROUSERS.get()) && Contamination.count(trousers, need) == limit
                    && Contamination.stage(trousers) == 5, "data lost: " + trousers.getTag());
            helper.assertTrue(!life.canWear(trousers) && !life.clothing().insertItem(1, trousers, true).isEmpty(), "worn again");

            BlockPos station = helper.absolutePos(new BlockPos(1, 2, 1));
            if (need == ToiletNeed.URINATION) {
                helper.setBlock(new BlockPos(1, 2, 1), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            } else {
                helper.setBlock(new BlockPos(1, 2, 1), ModBlocks.WASHING_TUB.get().defaultBlockState().setValue(WashingTubBlock.FILLED, true));
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, trousers);
            helper.getLevel().getBlockState(station).use(helper.getLevel(), player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(station), Direction.UP, station, false));
            ItemStack washed = player.getMainHandItem();
            helper.assertTrue(washed.is(ModItems.TROUSERS.get()) && Contamination.stage(washed) == 1
                    && !washed.hasTag() && life.canWear(washed), "not clean: " + washed.getTag());
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        end(helper, player);
    }

    @GameTest(template = "empty")
    public static void slotsAcceptOnlyTheirOwnKindAndTheBraNeedsAFemaleCharacter(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        PlayerLife life = PlayerLife.get(player);
        helper.assertTrue(life.clothing().getSlots() == 4, "slots");
        for (boolean female : new boolean[]{false, true}) {
            life.setCharacter(female, true);
            for (RegistryObject<ClothingItem> item : ModItems.CLOTHING) {
                for (int slot = 0; slot < 4; slot++) {
                    boolean femaleOnly = item.get().type() == ClothingType.BRA || item == ModItems.BIKINI_BOTTOM;
                    boolean expected = item.get().type().ordinal() == slot && (!femaleOnly || female);
                    helper.assertTrue(life.clothing().isItemValid(slot, new ItemStack(item.get())) == expected,
                            item.getId() + " in " + slot + " female " + female);
                }
            }
        }
        life.setCharacter(true, false);
        helper.assertTrue(!life.clothing().isItemValid(3, new ItemStack(ModItems.BRA.get())), "bra of a child");
        life.setNeed(ToiletNeed.URINATION, 50.0F);
        ToiletInteraction.start(player, ToiletNeed.URINATION, ToiletPose.SITTING);
        helper.assertTrue(life.pose() == ToiletPose.STANDING, "pose of a child");
        helper.assertTrue(!life.clothing().isItemValid(0, new ItemStack(Items.LEATHER_CHESTPLATE)), "armour");
        end(helper, player);
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                new GameProfile(UUID.randomUUID(), "test-player"));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        player.server.getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(2.5, 3.0, 2.5)));
        // Straight down; the tests of male characters switch this off.
        PlayerLife.get(player).setCharacter(true, true);
        return player;
    }

    private static void remove(ServerPlayer player) {
        player.server.getPlayerList().remove(player);
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        remove(player);
        helper.succeed();
    }

    /** One complete interaction, tick by tick. */
    private static void use(ServerPlayer player, ToiletNeed need) {
        PlayerLife life = PlayerLife.get(player);
        life.setNeed(need, 100.0F);
        ToiletInteraction.start(player, need, ToiletPose.SQUATTING);
        for (int tick = 0; tick < CommonConfig.need(need).duration().get() * 20; tick++) {
            if (life.action() == null) {
                throw new IllegalStateException("interaction ended after " + tick + " ticks");
            }
            ToiletInteraction.tick(player, life);
        }
        if (life.action() != null || life.need(need) != 0.0F) {
            throw new IllegalStateException("interaction did not finish");
        }
    }

    private static void consume(ServerPlayer player, ItemStack stack) {
        ForgeEventFactory.onItemUseFinish(player, stack, 0, stack.copy());
    }

    private static BlockPos basin(GameTestHelper helper, BlockState content) {
        box(helper, SPOT);
        helper.getLevel().setBlock(helper.absolutePos(SPOT), content, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return helper.absolutePos(SPOT);
    }

    private static void box(GameTestHelper helper, BlockPos center) {
        for (Direction direction : Direction.values()) {
            if (direction != Direction.UP) {
                helper.setBlock(center.relative(direction), Blocks.GLASS);
            }
        }
    }

    private static List<ItemEntity> items(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(helper.absolutePos(SPOT)).inflate(2.4), item -> item.isAlive());
    }

    /** Shortens one deadline by going through the saved form, as if the server had been restarted later. */
    private static void expireIn(GameTestHelper helper, BlockPos pos, int ticks) {
        TemporaryBlocks data = TemporaryBlocks.get(helper.getLevel());
        CompoundTag tag = data.save(new CompoundTag());
        tag.getList("Blocks", 10).forEach(element -> {
            CompoundTag entry = (CompoundTag) element;
            if (entry.getLong("Pos") == pos.asLong()) {
                entry.putLong("Expires", helper.getLevel().getGameTime() + ticks);
            }
        });
        helper.getLevel().getDataStorage().set("realisticlife_temporary_blocks", TemporaryBlocks.load(tag));
    }

    private static void near(GameTestHelper helper, float value, float expected, String what) {
        helper.assertTrue(Math.abs(value - expected) < 0.01F, what + ": " + value + " instead of " + expected);
    }

    private RealisticLifeGameTests() {
    }
}
