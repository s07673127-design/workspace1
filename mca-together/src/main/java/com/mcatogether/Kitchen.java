package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/** Cooking with the stove, the pot and the skillet of Farmer's Delight. They are set up for the meal and taken away again. */
public final class Kitchen {
    /** What is cooked, and what goes into it. The first ones in the pot, the others in the skillet. */
    private static final String[][] DISHES = {
            {"farmersdelight:beef_stew", "minecraft:beef", "minecraft:carrot"},
            {"farmersdelight:chicken_soup", "minecraft:chicken", "minecraft:carrot"},
            {"farmersdelight:vegetable_soup", "minecraft:potato", "minecraft:beetroot"},
            {"farmersdelight:fish_stew", "minecraft:cod", "farmersdelight:onion"},
            {"farmersdelight:pumpkin_soup", "farmersdelight:pumpkin_slice", "minecraft:milk_bucket"},
            {"farmersdelight:vegetable_noodles", "farmersdelight:raw_pasta", "farmersdelight:cabbage_leaf"},
            {"farmersdelight:fried_rice", "farmersdelight:rice", "minecraft:egg"},
            {"farmersdelight:ratatouille", "farmersdelight:tomato", "farmersdelight:onion"},
            {"minecraft:cooked_beef", "minecraft:beef", "minecraft:beef"},
            {"minecraft:cooked_mutton", "minecraft:mutton", "minecraft:mutton"},
            {"minecraft:cooked_salmon", "minecraft:salmon", "minecraft:salmon"},
            {"farmersdelight:fried_egg", "minecraft:egg", "minecraft:egg"}};
    private static final int POTS = 8;

    // When what happens; the poses follow the same times.
    public static final int STOVE = 14;
    public static final int POT = 34;
    public static final int FIRST = 54;
    public static final int SECOND = 72;
    public static final int STIR = 84;
    public static final int DONE = 214;
    public static final int POT_AWAY = 236;
    public static final int STOVE_AWAY = 252;

    private Kitchen() {
    }

    /** Whether this is done in the pot; otherwise in the skillet. */
    public static boolean isPot(int detail) {
        return detail < POTS;
    }

    private static Item item(String id) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        return item == null ? Items.AIR : item;
    }

    @Nullable
    private static Block block(String id) {
        Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("farmersdelight", id));
        return block == null || block == Blocks.AIR ? null : block;
    }

    /** Whether Farmer's Delight is installed. */
    public static boolean there() {
        return Config.COOKING.get() && block("stove") != null && block("cooking_pot") != null && item("farmersdelight:skillet") != Items.AIR;
    }

    /** What belongs to somebody who cooks or eats; nobody else can take it. */
    static boolean isSetUp(ServerLevel level, BlockPos pos, BlockState state) {
        return (state.is(Blocks.RED_CANDLE) || state.is(Table.SETTING.get()) || state.is(block("stove") == null ? Table.SETTING.get() : block("stove"))
                || state.is(block("cooking_pot") == null ? Table.SETTING.get() : block("cooking_pot"))) && Litter.of(level).has(pos);
    }

    static ItemStack dish(int detail) {
        ItemStack dish = new ItemStack(item(DISHES[detail][0]));
        return dish.isEmpty() ? new ItemStack(Items.COOKED_BEEF) : dish;
    }

    /** They set it up right here or one step aside; null if there is no room. */
    @Nullable
    public static Scene place(VillagerEntityMCA npc, @Nullable Dinner dinner) {
        ServerLevel level = Mca.level(npc);
        BlockPos here = npc.blockPosition();
        BlockPos[] places = {here, here.north(), here.south(), here.east(), here.west()};
        for (BlockPos stands : places) {
            if (!Errand.isFirm(level, stands) || stands != here && !isEmpty(level, stands, npc)) {
                continue;
            }
            Direction first = npc.getDirection();
            for (Direction side : new Direction[]{first, first.getClockWise(), first.getCounterClockWise(), first.getOpposite()}) {
                BlockPos stove = stands.relative(side);
                if (level.isEmptyBlock(stove) && level.isEmptyBlock(stove.above()) && level.getBlockState(stove.below()).isFaceSturdy(level, stove.below(), Direction.UP)
                        && isEmpty(level, stove, npc) && !isDoorway(level, stove)) {
                    int detail = npc.getRandom().nextInt(DISHES.length);
                    Scene scene = new Scene(Act.COOK, null, npc, npc.position(), Errand.ground(level, stands), 0, side.toYRot(), detail);
                    scene.dish = dish(detail);
                    scene.dinner = dinner;
                    return scene;
                }
            }
        }
        return null;
    }

    private static boolean isEmpty(ServerLevel level, BlockPos pos, VillagerEntityMCA npc) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), other -> other != npc).isEmpty();
    }

    private static boolean isDoorway(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(side)).getBlock() instanceof DoorBlock) {
                return true;
            }
        }
        return false;
    }

    // ---- what happens ----------------------------------------------------------------------------------------------

    static void tick(Scene scene, ServerLevel level) {
        VillagerEntityMCA npc = scene.npc;
        int age = scene.age;
        boolean pot = isPot(scene.detail);
        Direction side = Direction.fromYRot(scene.npcYaw);
        BlockPos stove = BlockPos.containing(scene.npcAt.add(0, 0.1, 0)).relative(side);
        Vec3 top = Vec3.atBottomCenterOf(stove).add(0, pot ? 1.6 : 1.15, 0);
        if (age == 1) {
            scene.hold(new ItemStack(item("farmersdelight:stove")));
        } else if (age == STOVE) {
            set(scene, level, stove, "stove", side.getOpposite());
            scene.hold(new ItemStack(item(pot ? "farmersdelight:cooking_pot" : "farmersdelight:skillet")));
        } else if (age == POT && pot) {
            set(scene, level, stove.above(), "cooking_pot", side.getOpposite());
            scene.hold(new ItemStack(item(DISHES[scene.detail][1])));
        } else if (age == FIRST || age == SECOND && pot) {
            ItemStack what = new ItemStack(item(DISHES[scene.detail][age == FIRST ? 1 : 2]));
            if (!what.isEmpty()) {
                level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, what), top.x, top.y, top.z, 6, 0.08, 0.05, 0.08, 0.04);
            }
            sound(level, top, pot ? null : "block.skillet.add_food", SoundEvents.GENERIC_SPLASH, 0.5F, 1.5F);
            scene.hold(pot ? new ItemStack(age == FIRST ? item(DISHES[scene.detail][2]) : Table.SPOON.get()) : skillet(scene, 0));
        } else if (age == DONE) {
            level.playSound(null, top.x, top.y, top.z, SoundEvents.ARMOR_EQUIP_GENERIC, SoundSource.NEUTRAL, 0.8F, 1.1F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, top.x, top.y + 0.2, top.z, 5, 0.25, 0.15, 0.25, 0);
            scene.hold(scene.dish.copy());
        } else if (age == POT_AWAY && pot) {
            takeAway(scene, level, stove.above());
        } else if (age == STOVE_AWAY) {
            takeAway(scene, level, stove);
        }
        if (age > SECOND && age < DONE) {
            if (age % 5 == 0) {
                level.sendParticles(ParticleTypes.CLOUD, top.x, top.y, top.z, 1, 0.1, 0.05, 0.1, 0.01);
            }
            if (age % 38 == 0) {
                sound(level, top, pot ? "block.cooking_pot.boil_soup" : "block.skillet.sizzle", SoundEvents.CAMPFIRE_CRACKLE, 0.6F, 1);
            }
            if (!pot && (age - STIR) % 40 == 20) {
                scene.hold(skillet(scene, level.getGameTime())); // up it flies, and turns over
                level.sendParticles(ParticleTypes.SMOKE, top.x, top.y + 0.3, top.z, 4, 0.1, 0.1, 0.1, 0.01);
            }
        }
    }

    /** Farmer's Delight draws what is in a skillet in the hand, and how it is tossed. */
    private static ItemStack skillet(Scene scene, long tossed) {
        ItemStack skillet = new ItemStack(item("farmersdelight:skillet"));
        boolean half = scene.age > (STIR + DONE) / 2;
        skillet.addTagElement("Cooking", new ItemStack(item(DISHES[scene.detail][half ? 0 : 1])).save(new CompoundTag()));
        if (tossed > 0) {
            skillet.getOrCreateTag().putLong("FlipTimeStamp", tossed);
        }
        return skillet;
    }

    private static void sound(ServerLevel level, Vec3 at, @Nullable String id, SoundEvent other, float volume, float pitch) {
        SoundEvent sound = id == null ? null : ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("farmersdelight", id));
        level.playSound(null, at.x, at.y, at.z, sound == null ? other : sound, SoundSource.NEUTRAL, volume, pitch);
    }

    private static void set(Scene scene, ServerLevel level, BlockPos pos, String id, Direction facing) {
        Block block = block(id);
        if (block == null) {
            return;
        }
        BlockState state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        }
        if (state.hasProperty(BlockStateProperties.LIT)) {
            state = state.setValue(BlockStateProperties.LIT, true);
        }
        // A little longer than the scene: it goes away even if the game is stopped now.
        if (Litter.of(level).put(level, pos, state, scene.length() + 40)) {
            scene.blanket.add(0, pos);
            level.playSound(null, pos, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8F, 0.9F);
            scene.npc.swing(InteractionHand.OFF_HAND);
        }
    }

    private static void takeAway(Scene scene, ServerLevel level, BlockPos pos) {
        if (scene.blanket.remove(pos)) {
            level.playSound(null, pos, level.getBlockState(pos).getSoundType().getBreakSound(), SoundSource.BLOCKS, 0.5F, 1.1F);
            Litter.of(level).take(level, pos);
        }
    }

    /** Goes on with the meal; called when the scene is over. */
    static void over(Scene scene, boolean finished) {
        if (scene.dinner != null) {
            if (finished) {
                scene.dinner.cooked(scene.dish);
            } else {
                scene.dinner.cancel("disturbed");
            }
        } else if (finished) {
            Everyday.toTable(scene.npc, scene.dish);
        }
    }

    /** The meal stays in the hand on the way. */
    static void carry(VillagerEntityMCA npc, ItemStack dish) {
        if (!ItemStack.isSameItem(npc.getMainHandItem(), dish)) {
            Scene.take(npc, dish.copy());
        }
    }
}
