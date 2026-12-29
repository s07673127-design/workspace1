package com.enderguardian.entity.brain;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.entity.DragonAction;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Her garden on the main island: she plants chorus, lets it grow and eats from it. Plants of players are not touched. */
final class Meal implements Behaviour {
    private static final int GARDEN = 6;
    private static final double ISLAND = 150.0;
    private static final double FOUNTAIN = 16.0;
    private static final int TRAVEL_LIMIT = 260;
    private static final int GROW_TIME = 45;
    private static final int EAT_TIME = 110;
    private static final int TALLEST = 24;

    private final GuardianDragon dragon;
    @Nullable
    private ServerPlayer friend;
    @Nullable
    private BlockPos plant;
    private boolean planting;
    @Nullable
    private Vec3 spot;
    private int pause = 700;
    private int travel;
    private int time;

    Meal(GuardianDragon dragon) {
        this.dragon = dragon;
    }

    @Override
    public boolean wantsToRun() {
        if (plant != null) {
            if (friend == null || !friend.isAlive() || friend.isRemoved() || friend.level() != dragon.level() || travel > TRAVEL_LIMIT) {
                plant = null;
            }
            return plant != null;
        }
        if (ServerConfig.MEAL_PAUSE.get() == 0 || dragon.brain().isSleeping() || --pause > 0) {
            return false;
        }
        pause = 200;
        return begin();
    }

    /** Hungry now: the garden is asked first, and if nothing grows near, she plants something. */
    boolean begin() {
        List<ServerPlayer> near = dragon.brain().nearby(48.0);
        ServerLevel level = (ServerLevel) dragon.level();
        GuardianData data = GuardianData.get(level.getServer());
        if (near.isEmpty() || data.mode() != WorldMode.PEACE || GuardianData.of(near.get(0)).hasFlag(PlayerRecord.STAY)) {
            return false;
        }
        friend = near.get(0);
        data.garden().removeIf(pos -> level.isLoaded(pos) && !isChorus(level.getBlockState(pos)));
        List<BlockPos> ripe = data.garden().stream().filter(pos -> level.isLoaded(pos) && pos.closerToCenterThan(friend.position(), 48.0)).toList();
        planting = ripe.isEmpty() || data.garden().size() < GARDEN && dragon.getRandom().nextInt(3) == 0;
        plant = planting ? findBed(level, friend) : ripe.get(dragon.getRandom().nextInt(ripe.size()));
        travel = time = 0;
        spot = null;
        return plant != null;
    }

    private static boolean isChorus(BlockState state) {
        return state.is(Blocks.CHORUS_PLANT) || state.is(Blocks.CHORUS_FLOWER);
    }

    @Nullable
    private BlockPos findBed(ServerLevel level, ServerPlayer near) {
        if (!ServerConfig.PLANT_CHORUS.get()) {
            return null;
        }
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = dragon.getRandom().nextDouble() * Math.PI * 2.0;
            double distance = 11.0 + dragon.getRandom().nextDouble() * 12.0;
            double x = near.getX() + Math.cos(angle) * distance;
            double z = near.getZ() + Math.sin(angle) * distance;
            double from = Math.sqrt(x * x + z * z);
            double ground = dragon.groundAt(x, z);
            if (from < FOUNTAIN || from > ISLAND || Math.abs(ground - near.getY()) > 12.0) {
                continue;
            }
            BlockPos bed = BlockPos.containing(x, ground, z);
            // Only wild ground without anything built around it.
            boolean wild = BlockPos.betweenClosedStream(bed.offset(-3, -1, -3), bed.offset(3, -1, 3)).allMatch(pos -> level.getBlockState(pos).is(Blocks.END_STONE))
                    && BlockPos.betweenClosedStream(bed.offset(-3, 0, -3), bed.offset(3, 9, 3)).allMatch(level::isEmptyBlock);
            if (wild) {
                return bed;
            }
        }
        return null;
    }

    @Override
    public void tick() {
        ServerPlayer watching = friend;
        BlockPos place = plant;
        if (watching == null || place == null) {
            return;
        }
        ServerLevel level = (ServerLevel) dragon.level();
        Vec3 centre = Vec3.atBottomCenterOf(place);
        if (spot == null) {
            Vec3 side = dragon.position().subtract(centre).multiply(1.0, 0.0, 1.0);
            side = side.lengthSqr() < 1.0 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
            spot = centre.add(side.scale(6.0));
        }
        dragon.lookAt(null);
        if (!dragon.landAt(spot, 0.8) || !dragon.isGrounded()) {
            travel++;
            return;
        }
        dragon.turn(centre.subtract(dragon.position()), 6.0F);
        if (planting) {
            plant(level, watching, place);
        } else {
            eat(level, watching, place);
        }
    }

    private void plant(ServerLevel level, ServerPlayer watching, BlockPos place) {
        time++;
        if (time == 1) {
            dragon.act(DragonAction.EAT, GROW_TIME + 20);
            Voice.remark(watching, "plant", 30);
        }
        level.sendParticles(ParticleTypes.PORTAL, place.getX() + 0.5, place.getY() + 0.4, place.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.3);
        if (time == GROW_TIME && level.isEmptyBlock(place)) {
            ChorusFlowerBlock.generatePlant(level, place, level.random, 5);
            level.playSound(null, place, SoundEvents.CHORUS_FLOWER_GROW, dragon.getSoundSource(), 1.5F, 0.8F);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, place.getX() + 0.5, place.getY() + 3.0, place.getZ() + 0.5, 70, 1.2, 2.5, 1.2, 0.05);
            GuardianData data = GuardianData.get(level.getServer());
            data.garden().add(place.immutable());
            data.setDirty();
        }
        if (time > GROW_TIME + 30) {
            done(500);
        }
    }

    private void eat(ServerLevel level, ServerPlayer watching, BlockPos place) {
        time++;
        if (time == 1) {
            dragon.act(DragonAction.EAT, EAT_TIME);
            dragon.feel(Emotion.HAPPY, EAT_TIME);
            Voice.remark(watching, "eat", 30);
        }
        if (time % 9 == 0 && time < EAT_TIME) {
            Vec3 mouth = dragon.face();
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.CHORUS_FRUIT)), mouth.x, mouth.y - 0.4, mouth.z, 7, 0.3, 0.2, 0.3, 0.06);
            level.playSound(null, dragon.blockPosition(), SoundEvents.GENERIC_EAT, dragon.getSoundSource(), 1.4F, 0.55F);
        }
        if (time == EAT_TIME / 2) {
            bite(level, place);
        }
        if (time > EAT_TIME) {
            if (GuardianData.of(watching).level().atLeast(TrustLevel.TRUSTED) && dragon.getRandom().nextInt(2) == 0) {
                Vec3 from = dragon.face();
                Vec3 to = watching.position().subtract(from).scale(0.045);
                ItemEntity fruit = new ItemEntity(level, from.x, from.y, from.z, new ItemStack(Items.CHORUS_FRUIT, 2), to.x, 0.25, to.z);
                fruit.setPickUpDelay(10);
                level.addFreshEntity(fruit);
                Voice.remark(watching, "share", 30);
            }
            int seconds = ServerConfig.MEAL_PAUSE.get();
            done(seconds * 15 + dragon.getRandom().nextInt(seconds * 10 + 1));
        }
    }

    /** The highest part of the plant disappears; what is left grows on by itself. */
    private static void bite(ServerLevel level, BlockPos place) {
        BlockPos highest = null;
        for (BlockPos pos : BlockPos.betweenClosed(place.offset(-5, 0, -5), place.offset(5, TALLEST, 5))) {
            if (isChorus(level.getBlockState(pos)) && (highest == null || pos.getY() > highest.getY())) {
                highest = pos.immutable();
            }
        }
        if (highest != null) {
            level.destroyBlock(highest, false);
        }
    }

    private void done(int ticks) {
        plant = null;
        pause = ticks;
    }

    @Override
    public void stop() {
        if (dragon.action() == DragonAction.EAT) {
            dragon.act(DragonAction.NONE, 0);
        }
        plant = null;
        pause = Math.max(pause, 200);
    }
}
