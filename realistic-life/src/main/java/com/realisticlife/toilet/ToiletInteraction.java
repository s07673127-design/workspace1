package com.realisticlife.toilet;

import com.realisticlife.clothing.ClothingType;
import com.realisticlife.clothing.Contamination;
import com.realisticlife.config.CommonConfig;
import com.realisticlife.life.PlayerLife;
import com.realisticlife.registry.ModBlocks;
import com.realisticlife.registry.ModItems;
import com.realisticlife.world.TemporaryBlocks;
import com.realisticlife.world.WasteBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import org.joml.Vector3f;

/** Runs toilet interactions on the server: start, cancellation, result, effect on the world and on clothing. */
public final class ToiletInteraction {
    private static final double MAX_MOVEMENT = 0.75;
    private static final DustParticleOptions DROPS = new DustParticleOptions(new Vector3f(0.90F, 0.80F, 0.30F), 0.5F);

    /** Ticks until the pose is reached and the stream starts. */
    public static final int STREAM_DELAY = 8;
    public static final int LUMPS = 7;
    /** Ticks in which a lump comes out, and then falls. */
    public static final int EMERGE_TICKS = 18;
    public static final int FALL_TICKS = 18;
    /** Three pushes with two or three lumps each, as parts of the time up to the last lump. */
    private static final float[] LUMP_TIMES = {0.0F, 0.13F, 0.24F, 0.50F, 0.62F, 0.88F, 1.0F};

    private ToiletInteraction() {
    }

    public static void start(ServerPlayer player, ToiletNeed need, ToiletPose pose) {
        PlayerLife life = PlayerLife.get(player);
        if (life == null || life.action() != null || !isPossible(player)) {
            return;
        }
        if (life.need(need) <= 0.0F || life.level(need) < CommonConfig.MINIMUM_NEED.get()) {
            player.displayClientMessage(Component.translatable("message.realisticlife.no_need"), true);
            return;
        }
        life.begin(need, life.isAdult() ? pose : ToiletPose.STANDING, CommonConfig.need(need).duration().get() * 20, player.position(),
                player.yBodyRot);
    }

    /** When a lump begins to come out; the last one has come to rest shortly before the interaction ends. */
    public static int lumpTick(int lump, int duration) {
        int first = Math.min(STREAM_DELAY + 8, duration / 6);
        int last = Math.max(first, duration - EMERGE_TICKS - FALL_TICKS - 8);
        return first + Math.round((last - first) * LUMP_TIMES[lump]);
    }

    public static void cancel(ServerPlayer player) {
        PlayerLife life = PlayerLife.get(player);
        if (life != null && life.action() != null) {
            life.end();
            player.displayClientMessage(Component.translatable("message.realisticlife.cancelled"), true);
        }
    }

    private static boolean isPossible(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isPassenger()
                && !player.isFallFlying();
    }

    public static void tick(ServerPlayer player, PlayerLife life) {
        ToiletNeed need = life.action();
        if (need == null) {
            return;
        }
        if (!isPossible(player) || player.hurtTime > 0
                || player.position().distanceToSqr(life.actionStart()) > MAX_MOVEMENT * MAX_MOVEMENT) {
            cancel(player);
            return;
        }
        int ticks = life.advance();
        if (need == ToiletNeed.URINATION && ticks > STREAM_DELAY + 6 && ticks % 4 == 0) {
            splash(player, life);
        }
        if (need == ToiletNeed.DEFECATION) {
            for (int lump = 0; lump < LUMPS; lump++) {
                if (ticks == lumpTick(lump, life.actionDuration())) {
                    sound(player, player.position(), player.getRandom().nextInt(3) == 0 ? "fart" : "squelch", SoundEvents.SLIME_BLOCK_STEP, 0.4F, 1.0F);
                }
                if (ticks == lumpTick(lump, life.actionDuration()) + EMERGE_TICKS + FALL_TICKS) {
                    boolean toilet = ToiletSurface.find(player, need, life.isFemale()).kind() == ToiletSurface.Kind.TOILET;
                    sound(player, player.position(), toilet ? "plop" : "thud", SoundEvents.SLIME_BLOCK_FALL, 0.4F, 0.9F + lump % 3 * 0.08F);
                }
            }
        }
        if (ticks >= life.actionDuration()) {
            life.end();
            life.setNeed(need, 0.0F);
            ToiletSurface surface = ToiletSurface.find(player, need, life.isFemale());
            if (need == ToiletNeed.URINATION) {
                urinate(player, surface);
            } else {
                defecate(player, surface);
            }
            contaminate(player, life, need);
        }
    }

    private static void splash(ServerPlayer player, PlayerLife life) {
        ServerLevel level = player.serverLevel();
        Stream stream = Stream.trace(player, player.position(), player.getYRot(), player.getXRot(), life.pose(),
                !life.isFemale(), CommonConfig.STREAM_RANGE.get(), 1.0F);
        if (stream.hit() == null) {
            return;
        }
        Vec3 end = stream.end();
        level.sendParticles(DROPS, end.x, end.y, end.z, 3, 0.07, 0.02, 0.07, 0.0);
        if (level.getFluidState(stream.hit().getBlockPos()).is(FluidTags.LAVA)) {
            level.sendParticles(ParticleTypes.SMOKE, end.x, end.y, end.z, 2, 0.1, 0.05, 0.1, 0.01);
        }
        if (recorded("stream_ground") == null) {
            level.playSound(null, end.x, end.y, end.z, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.PLAYERS, 0.4F, 1.4F);
        } else if (life.action() != null && player.tickCount % 20 < 4) {
            // Pieces of a second and a half that overlap.
            boolean wet = ToiletSurface.find(player, ToiletNeed.URINATION, life.isFemale()).kind() != ToiletSurface.Kind.GROUND;
            sound(player, end, wet ? "stream_bowl" : "stream_ground", SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 0.5F, 1.0F);
        }
    }

    /** The recordings of MCA Together, which is part of Wildcrown Tweaks; without it a sound of the game. */
    @org.jetbrains.annotations.Nullable
    private static net.minecraft.sounds.SoundEvent recorded(String name) {
        return net.minecraftforge.registries.ForgeRegistries.SOUND_EVENTS.getValue(new net.minecraft.resources.ResourceLocation("mcatogether", "toilet." + name));
    }

    private static void sound(ServerPlayer player, Vec3 at, String name, net.minecraft.sounds.SoundEvent otherwise, float volume, float pitch) {
        net.minecraft.sounds.SoundEvent sound = recorded(name);
        player.serverLevel().playSound(null, at.x, at.y, at.z, sound == null ? otherwise : sound, SoundSource.PLAYERS, volume, pitch);
    }

    // ---- results ---------------------------------------------------------------------------------------------------

    private static void urinate(ServerPlayer player, ToiletSurface surface) {
        ServerLevel level = player.serverLevel();
        if (surface.kind() == ToiletSurface.Kind.WATER) {
            if (mayChange(player, surface.pos())) {
                TemporaryBlocks.get(level).placeSource(level, surface.pos());
            }
        } else if (surface.kind() == ToiletSurface.Kind.GROUND && level.getBlockState(surface.pos()).isAir()
                && mayChange(player, surface.pos())) {
            TemporaryBlocks.get(level).placePuddle(level, surface.pos());
        }
    }

    private static void defecate(ServerPlayer player, ToiletSurface surface) {
        PlayerLife life = PlayerLife.get(player);
        ServerLevel level = player.serverLevel();
        if (surface.kind() == ToiletSurface.Kind.TOILET) {
            return;
        }
        if (surface.kind() == ToiletSurface.Kind.GROUND && mayChange(player, surface.pos())
                && addLayer(level, surface.pos(), ToiletSurface.rear(player.position(), life))) {
            level.playSound(null, surface.pos(), SoundEvents.SLIME_BLOCK_PLACE, SoundSource.PLAYERS, 0.5F, 0.8F);
            return;
        }
        // At the player, not at the surface: nothing falls into lava.
        ItemEntity item = new ItemEntity(level, player.getX(), player.getY() + 0.2, player.getZ(),
                new ItemStack(ModItems.WASTE.get()));
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    /** @return false if the place is taken or already holds the maximum number of layers */
    public static boolean addLayer(ServerLevel level, BlockPos pos, Vec3 place) {
        BlockState state = level.getBlockState(pos);
        BlockState result;
        if (state.getBlock() instanceof WasteBlock) {
            int layers = state.getValue(WasteBlock.LAYERS);
            if (layers >= CommonConfig.MAX_LAYERS.get()) {
                return false;
            }
            result = state.setValue(WasteBlock.LAYERS, layers + 1);
        } else if (state.isAir() || state.is(ModBlocks.PUDDLE.get())) {
            result = ModBlocks.WASTE.get().at(pos, place);
        } else {
            return false;
        }
        return level.setBlock(pos, result, Block.UPDATE_ALL);
    }

    /** Respects spawn protection, adventure mode and claims of protection mods. */
    private static boolean mayChange(ServerPlayer player, BlockPos pos) {
        return player.mayBuild() && player.level().mayInteract(player, pos) && !ForgeEventFactory.onBlockPlace(player,
                BlockSnapshot.create(player.level().dimension(), player.level(), pos), Direction.UP);
    }

    private static void contaminate(ServerPlayer player, PlayerLife life, ToiletNeed need) {
        for (ClothingType type : ClothingType.VALUES) {
            ItemStack stack = life.clothing().getStackInSlot(type.ordinal());
            if (stack.isEmpty() || !CommonConfig.need(need).contaminates().get().contains(type.id())) {
                continue;
            }
            ItemStack changed = stack.copy();
            Contamination.add(changed, need);
            if (Contamination.isRuined(changed)) {
                life.clothing().setStackInSlot(type.ordinal(), ItemStack.EMPTY);
                player.drop(changed, false);
                player.displayClientMessage(Component.translatable("message.realisticlife.removed",
                        changed.getHoverName()), true);
            } else {
                life.clothing().setStackInSlot(type.ordinal(), changed);
            }
        }
    }
}
