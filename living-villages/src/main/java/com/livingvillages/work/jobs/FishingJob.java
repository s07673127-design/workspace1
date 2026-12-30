package com.livingvillages.work.jobs;

import com.livingvillages.config.VillageConfig;
import com.livingvillages.village.Village;
import com.livingvillages.work.Job;
import com.livingvillages.work.Pose;
import com.livingvillages.work.Role;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.InvWrapper;

/** Goes to the water, fishes, and brings the catch to the barrel at home or to a neighbour. */
public final class FishingJob extends Job {
    private static final String KEY = "Fish";
    private static final int CATCH_PER_TRIP = 4;

    /** Where to stand and where the float lands. */
    public record Spot(BlockPos stand, BlockPos water) {
    }

    private enum Phase {
        GO, FISH, RETURN
    }

    private final Spot spot;
    private final List<ItemStack> basket = new ArrayList<>();
    private Phase phase = Phase.GO;
    private int bite;
    private int waited;
    @Nullable
    private Villager customer;

    public FishingJob(Village village, Villager worker, Spot spot) {
        super(Role.FISHERMAN, village, worker);
        this.spot = spot;
    }

    public static int fishLeft(Villager villager, ServerLevel level) {
        return VillageConfig.FISH_PER_DAY.get() - DailyLimit.used(villager, level, KEY);
    }

    /** Tries a few random places around the villager; finding nothing now simply means asking again later. */
    @Nullable
    public static Spot findSpot(Villager villager, Village village, ServerLevel level) {
        RandomSource random = villager.getRandom();
        BlockPos home = villager.blockPosition();
        for (int i = 0; i < 60; i++) {
            int x = home.getX() + random.nextInt(65) - 32;
            int z = home.getZ() + random.nextInt(65) - 32;
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            BlockPos water = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
            if (!isOpenWater(level, water) || !village.contains(water, 24)) {
                continue;
            }
            Spot spot = shore(level, water);
            if (spot != null) {
                return spot;
            }
        }
        return null;
    }

    private static boolean isOpenWater(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).is(FluidTags.WATER) && level.getFluidState(pos).isSource() && level.getBlockState(pos.above()).isAir();
    }

    /** Dry ground two or three blocks away from the water block. */
    @Nullable
    private static Spot shore(ServerLevel level, BlockPos water) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int far = 1; far <= 4; far++) {
                BlockPos edge = water.relative(d, far);
                if (isOpenWater(level, edge)) {
                    continue;
                }
                for (int up = 0; up <= 1; up++) {
                    BlockPos ground = edge.above(up);
                    if (level.getBlockState(ground).isFaceSturdy(level, ground, Direction.UP)
                            && level.getBlockState(ground.above()).canBeReplaced() && level.getFluidState(ground.above()).isEmpty()
                            && level.getBlockState(ground.above(2)).canBeReplaced()) {
                        // The float lies at most three blocks away from the shore.
                        return new Spot(ground.above(), far > 3 ? water.relative(d, far - 3) : water);
                    }
                }
                break;
            }
        }
        return null;
    }

    @Override
    protected void start() {
        hold(new ItemStack(Items.FISHING_ROD));
    }

    @Override
    protected int maxAge() {
        return 4800;
    }

    @Override
    protected boolean tick() {
        return switch (phase) {
            case GO -> go();
            case FISH -> fish();
            case RETURN -> bringHome();
        };
    }

    private boolean go() {
        switch (walkTo(spot.stand(), 0.9, 1.2)) {
            case FAILED -> {
                return false;
            }
            case ARRIVED -> cast();
            default -> {
            }
        }
        return true;
    }

    private void cast() {
        phase = Phase.FISH;
        waited = 0;
        bite = 200 + worker.getRandom().nextInt(300);
        swing();
        level.playSound(null, worker, SoundEvents.FISHING_BOBBER_THROW, SoundSource.NEUTRAL, 0.5F, 0.8F);
    }

    private boolean fish() {
        if (!isOpenWater(level, spot.water())) {
            phase = Phase.RETURN;
            return true;
        }
        standAt(spot.water());
        waited++;
        if (waited == 10) {
            setPose(Pose.FISH, spot.water());
        }
        Vec3 surface = Vec3.atBottomCenterOf(spot.water()).add(0.0, 0.95, 0.0);
        if (waited > bite - 40 && waited < bite && waited % 4 == 0) {
            level.sendParticles(ParticleTypes.FISHING, surface.x, surface.y, surface.z, 4, 0.2, 0.0, 0.2, 0.02);
        }
        if (waited == bite - 10) {
            level.playSound(null, spot.water(), SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.3F, 1.0F);
            level.sendParticles(ParticleTypes.SPLASH, surface.x, surface.y, surface.z, 12, 0.2, 0.1, 0.2, 0.05);
        }
        if (waited < bite) {
            return true;
        }
        swing();
        level.playSound(null, worker, SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.NEUTRAL, 0.5F, 0.9F);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, surface)
                .withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD))
                .create(LootContextParamSets.FISHING);
        basket.addAll(level.getServer().getLootData().getLootTable(BuiltInLootTables.FISHING_FISH).getRandomItems(params));
        DailyLimit.use(worker, level, KEY);
        setPose(Pose.NONE, null);
        if (basket.size() >= CATCH_PER_TRIP || fishLeft(worker, level) <= 0) {
            phase = Phase.RETURN;
            hold(basket.isEmpty() ? new ItemStack(Items.FISHING_ROD) : basket.get(0));
        } else {
            cast();
        }
        return true;
    }

    private boolean bringHome() {
        if (basket.isEmpty()) {
            return false;
        }
        BlockPos barrel = barrel();
        if (barrel != null) {
            switch (walkTo(barrel, 2.4, 2.5)) {
                case ARRIVED -> {
                    standAt(barrel);
                    swing();
                    store((Container) level.getBlockEntity(barrel));
                    level.playSound(null, barrel, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, 1.0F);
                    return false;
                }
                case FAILED -> {
                    return false;
                }
                default -> {
                    return true;
                }
            }
        }
        return trade();
    }

    /** The fisherman's own workstation is a barrel, which is the village's fish store. */
    @Nullable
    private BlockPos barrel() {
        GlobalPos job = worker.getBrain().getMemory(MemoryModuleType.JOB_SITE).orElse(null);
        if (job == null || job.dimension() != level.dimension() || !level.isLoaded(job.pos())) {
            return null;
        }
        return level.getBlockEntity(job.pos()) instanceof BarrelBlockEntity b
                && ItemHandlerHelper.insertItem(new InvWrapper(b), basket.get(0).copy(), true).isEmpty() ? job.pos() : null;
    }

    private void store(Container container) {
        InvWrapper chest = new InvWrapper(container);
        basket.replaceAll(fish -> ItemHandlerHelper.insertItem(chest, fish, false));
        basket.removeIf(ItemStack::isEmpty);
    }

    /** Without a barrel, or with a full one, a neighbour buys the fish. */
    private boolean trade() {
        if (customer == null || !customer.isAlive()) {
            customer = level.getEntitiesOfClass(Villager.class, worker.getBoundingBox().inflate(24.0), v -> v != worker && v.isAlive()
                            && !v.isSleeping() && !v.isBaby()).stream()
                    .min(java.util.Comparator.comparingDouble(worker::distanceToSqr)).orElse(null);
            if (customer == null) {
                return false;
            }
        }
        switch (walkTo(customer.blockPosition(), 2.4, 2.0)) {
            case ARRIVED -> {
                standAt(customer);
                swing();
                basket.replaceAll(customer.getInventory()::addItem);
                basket.removeIf(ItemStack::isEmpty);
                worker.getInventory().addItem(new ItemStack(Items.EMERALD));
                level.playSound(null, worker, SoundEvents.VILLAGER_TRADE, SoundSource.NEUTRAL, 0.8F, worker.getVoicePitch());
                return false;
            }
            case FAILED -> {
                return false;
            }
            default -> {
                return true;
            }
        }
    }

    /** Fish that could not be handed over stay with the fisherman. Nothing is lost when the job is interrupted. */
    @Override
    protected void stop() {
        for (ItemStack fish : basket) {
            worker.getInventory().addItem(fish);
        }
        basket.clear();
    }
}
