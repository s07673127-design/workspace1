package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** One running interaction on the server. */
public final class Scene {
    /** In the data of the NPC: what they really hold while they hold something for the scene. */
    static final String HAND = "McaTogetherHand";
    static final double BESIDE = 0.85;
    private static final int WALK_IN = 10;

    final Act act;
    @Nullable
    final ServerPlayer player;
    final VillagerEntityMCA npc;
    final Vec3 playerAt;
    final Vec3 npcAt;
    final float playerYaw;
    final float npcYaw;
    final int detail;
    int age;
    /** TAG: whether the player has to catch. SNOWBALLS: hits. */
    boolean playerCatches = true;
    int playerPoints;
    int npcPoints;
    /** MUSIC: the song has begun. */
    boolean playing;
    /** What the NPC holds during the scene; villagers like to empty their hands on their own. */
    private ItemStack held = ItemStack.EMPTY;
    private final Vec3 from;
    private int pause;
    private int apart;

    Scene(Act act, @Nullable ServerPlayer player, VillagerEntityMCA npc, Vec3 playerAt, Vec3 npcAt, float playerYaw, float npcYaw, int detail) {
        this.act = act;
        this.player = player;
        this.npc = npc;
        this.playerAt = playerAt;
        this.npcAt = npcAt;
        this.playerYaw = playerYaw;
        this.npcYaw = npcYaw;
        this.detail = detail;
        from = npc.position();
    }

    int length() {
        return act == Act.PEE || act == Act.POOP ? Config.TOILET_SECONDS.get() * 20 : act.ticks;
    }

    Net.Show show() {
        return new Net.Show(act, player == null ? -1 : player.getId(), npc.getId(), age, length(), playerAt, npcAt, playerYaw, npcYaw, detail);
    }

    void begin() {
        switch (act) {
            case TOAST -> hold(new ItemStack(Items.HONEY_BOTTLE));
            case SNOWBALLS -> {
                hold(new ItemStack(Items.SNOWBALL));
                if (player.getInventory().countItem(Items.SNOWBALL) < 8) {
                    player.getInventory().add(new ItemStack(Items.SNOWBALL, 8));
                }
            }
            case MEAL -> {
                ItemStack food = player.getMainHandItem();
                hold(food.copyWithCount(1));
                if (!player.getAbilities().instabuild) {
                    food.shrink(1);
                }
            }
            case MUSIC -> Music.begin(this);
            case TAG -> Mca.say(npc, player, "tag.start");
            default -> {
            }
        }
    }

    /** Puts something into the hand of the NPC. What was there is kept in their data, so that nothing is lost even if the game stops now. */
    void hold(ItemStack stack) {
        CompoundTag data = npc.getPersistentData();
        if (!data.contains(HAND)) {
            data.put(HAND, npc.getMainHandItem().save(new CompoundTag()));
        }
        npc.setItemInHand(InteractionHand.MAIN_HAND, stack);
        held = stack;
    }

    static void giveBack(VillagerEntityMCA npc) {
        CompoundTag data = npc.getPersistentData();
        if (data.contains(HAND)) {
            npc.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.of(data.getCompound(HAND)));
            data.remove(HAND);
        }
    }

    /** @return false when it is over */
    boolean tick() {
        age++;
        if (!npc.isAlive() || npc.isRemoved() || npc.hurtTime > 0 && act != Act.SNOWBALLS
                || player != null && (!player.isAlive() || player.hasDisconnected() || player.level() != npc.level() || player.hurtTime > 0 && act != Act.SNOWBALLS)) {
            return false;
        }
        if (length() > 0 && age >= length()) {
            return false;
        }
        if (!held.isEmpty() && npc.getMainHandItem() != held) {
            npc.setItemInHand(InteractionHand.MAIN_HAND, held);
        }
        Mca.hold(npc, act != Act.TAG && act != Act.SNOWBALLS);
        if (act.moves()) {
            return move();
        }
        // Everybody at their place.
        double way = Mth.clamp(age / (double) WALK_IN, 0, 1);
        Vec3 at = from.lerp(npcAt, way);
        npc.setDeltaMovement(Vec3.ZERO);
        npc.fallDistance = 0;
        npc.setPos(at.x, at.y, at.z);
        turn(npc, npcYaw);
        if (player != null && (player.isShiftKeyDown() && age > 15 || player.position().distanceToSqr(playerAt) > (act == Act.SLEEP_HUG ? 2.5 : 0.5) && age > 5)) {
            return false;
        }
        if (act == Act.SLEEP_HUG && age > 5 && !player.isSleeping()) {
            return false;
        }
        effects();
        return true;
    }

    private static void turn(LivingEntity who, float yaw) {
        who.setYRot(yaw);
        who.setYBodyRot(yaw);
        who.setYHeadRot(yaw);
        who.setXRot(0);
    }

    private void effects() {
        ServerLevel level = Mca.level(npc);
        RandomSource random = npc.getRandom();
        switch (act) {
            case FOREHEAD_KISS -> {
                if (age == 36) {
                    hearts(level, 5);
                }
            }
            case LIFT, SLOW_DANCE, LIE_HUG, SLEEP_HUG -> {
                if (age % 50 == 20) {
                    hearts(level, 1);
                }
                if (act == Act.SLOW_DANCE && age % 20 == 0) {
                    level.sendParticles(ParticleTypes.NOTE, npc.getX(), npc.getY() + 2.1, npc.getZ(), 1, 0.4, 0.1, 0.4, 1);
                    // A slow waltz: one low note, two high ones.
                    int beat = age / 20;
                    float[] low = {0.53F, 0.71F, 0.6F, 0.79F};
                    level.playSound(null, npc.blockPosition(), SoundEvents.NOTE_BLOCK_HARP.value(), SoundSource.RECORDS, 0.5F,
                            low[beat / 3 % 4] * (beat % 3 == 0 ? 1 : beat % 3 == 1 ? 1.5F : 1.89F));
                }
            }
            case MEAL, EAT -> {
                if (age > 20 && age % 8 == 0 && age < length() - 15) {
                    ItemStack food = npc.getMainHandItem();
                    bite(level, npc, food);
                    if (player != null) {
                        bite(level, player, food);
                    }
                }
            }
            case TOAST -> {
                if (age == 24) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1, 1.6F);
                } else if (age > 45 && age < 75 && age % 8 == 0) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.5F, 1);
                }
            }
            case ROCK_PAPER_SCISSORS -> {
                if (age == 15 || age == 25 || age == 35) {
                    level.playSound(null, npc.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1, 1);
                } else if (age == 46) {
                    result();
                }
            }
            case STARGAZE -> {
                if (age % 400 == 100) {
                    Mca.say(npc, player, "stars." + (1 + random.nextInt(4)));
                }
            }
            case PINKY_PROMISE -> {
                if (age == 40) {
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, (npc.getX() + player.getX()) / 2, npc.getY() + 1.1, (npc.getZ() + player.getZ()) / 2, 8, 0.2, 0.2, 0.2, 0);
                }
            }
            case PEE, POOP -> Toilet.effects(this, level);
            default -> {
            }
        }
    }

    private void hearts(ServerLevel level, int count) {
        level.sendParticles(ParticleTypes.HEART, (npc.getX() + player.getX()) / 2, npc.getY() + (act.lies() ? 0.8 : 1.9), (npc.getZ() + player.getZ()) / 2, count, 0.3, 0.15, 0.3, 0);
    }

    private static void bite(ServerLevel level, LivingEntity who, ItemStack food) {
        if (food.isEmpty()) {
            return;
        }
        Vec3 mouth = who.position().add(Vec3.directionFromRotation(0, who.getYRot()).scale(0.35)).add(0, who.getBbHeight() * 0.75, 0);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, food), mouth.x, mouth.y, mouth.z, 3, 0.05, 0.05, 0.05, 0.02);
        level.playSound(null, who.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.5F, 0.9F + who.getRandom().nextFloat() * 0.2F);
    }

    /** detail holds both choices: player + 3 * NPC; 0 rock, 1 paper, 2 scissors. */
    private void result() {
        int mine = detail % 3;
        int theirs = detail / 3;
        int won = Math.floorMod(mine - theirs, 3);
        Component result = Component.translatable("chat.mcatogether.rps." + (won == 0 ? "draw" : won == 1 ? "player" : "npc"),
                Component.translatable("chat.mcatogether.rps." + mine), Component.translatable("chat.mcatogether.rps." + theirs));
        player.sendSystemMessage(Component.translatable("chat.mcatogether.says", npc.getDisplayName(), result));
        if (won != 0) {
            (won == 1 ? player : npc).playSound(SoundEvents.PLAYER_LEVELUP, 0.4F, 1.6F);
        }
    }

    // Those in which both walk

    private boolean move() {
        double distance = npc.distanceTo(player);
        switch (act) {
            case HOLD_HANDS -> {
                if (distance > 8 || player.isShiftKeyDown() && age > 15 || player.isPassenger() || player.getAbilities().flying) {
                    return false;
                }
                float yaw = player.getYRot();
                Vec3 right = Vec3.directionFromRotation(0, yaw + 90);
                Vec3 goal = player.position().add(right.scale(BESIDE));
                Vec3 step = goal.subtract(npc.position());
                npc.setMaxUpStep(1.1F);
                double far = step.horizontalDistance();
                if (far > 0.02) {
                    double most = Math.min(far, far > 1.5 ? 0.45 : 0.36);
                    npc.move(MoverType.SELF, new Vec3(step.x / far * most, npc.isInWater() ? 0.05 : 0, step.z / far * most));
                }
                npc.setDeltaMovement(0, npc.getDeltaMovement().y, 0);
                turn(npc, yaw);
                // Hangs behind a wall: gives up after a while.
                apart = far > 2 ? apart + 1 : 0;
                if (age % 200 == 100) {
                    hearts(Mca.level(npc), 1);
                }
                return apart < 60;
            }
            case MUSIC -> {
                if (distance > 10) {
                    return false;
                }
                npc.setDeltaMovement(0, npc.getDeltaMovement().y, 0);
                npc.getLookControl().setLookAt(player);
                return Music.goesOn(this);
            }
            case HELP -> {
                if (distance > 7) {
                    return false;
                }
                npc.setDeltaMovement(0, npc.getDeltaMovement().y, 0);
                if (age % 20 == 0) {
                    work();
                }
                return true;
            }
            case TAG -> {
                return tag(distance);
            }
            default -> {
                return snowballs(distance);
            }
        }
    }

    private boolean tag(double distance) {
        if (distance > 32) {
            return false;
        }
        pause = Math.max(0, pause - 1);
        if (age % 5 == 0 && npc.onGround()) {
            if (playerCatches) {
                if (distance < 9) {
                    Vec3 away = DefaultRandomPos.getPosAway(npc, 10, 5, player.position());
                    if (away != null) {
                        goal = away;
                    }
                }
            } else {
                goal = pause > 0 ? null : player.position();
            }
        }
        if (goal != null) {
            npc.getNavigation().moveTo(goal.x, goal.y, goal.z, playerCatches ? 0.85 : 0.95);
        }
        if (!playerCatches && pause == 0 && distance < 1.5) {
            npcPoints++;
            caught(true);
        }
        return true;
    }

    @Nullable
    private Vec3 goal;

    /** Somebody was touched: now the other one runs. */
    void caught(boolean playerNext) {
        playerCatches = playerNext;
        pause = 50;
        goal = null;
        npc.swing(InteractionHand.MAIN_HAND);
        Mca.level(npc).playSound(null, npc.blockPosition(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1, playerNext ? 0.8F : 1.4F);
        player.displayClientMessage(Component.translatable("chat.mcatogether.tag." + (playerNext ? "you" : "they"), playerPoints, npcPoints), true);
    }

    boolean mayTouch() {
        return pause == 0;
    }

    private boolean snowballs(double distance) {
        if (distance > 32) {
            return false;
        }
        npc.getLookControl().setLookAt(player, 60, 60);
        if (age % 12 == 0 && (distance < 5 || distance > 11)) {
            Vec3 place = distance < 5 ? DefaultRandomPos.getPosAway(npc, 7, 3, player.position()) : player.position();
            goal = place;
        }
        if (goal != null && (distance < 5 || distance > 11)) {
            npc.getNavigation().moveTo(goal.x, goal.y, goal.z, 0.7);
        }
        if (age > 30 && --pause <= 0 && npc.hasLineOfSight(player)) {
            pause = 20 + npc.getRandom().nextInt(20);
            npc.swing(InteractionHand.MAIN_HAND);
            Snowball ball = new Snowball(npc.level(), npc);
            Vec3 way = player.getEyePosition().subtract(ball.position());
            ball.shoot(way.x, way.y - 0.3 + way.horizontalDistance() * 0.12, way.z, 1.1F, 6);
            npc.level().addFreshEntity(ball);
            npc.playSound(SoundEvents.SNOWBALL_THROW, 0.6F, 0.5F);
        }
        return true;
    }

    /** A snowball of one of the two has met the other one. */
    void snowballHit(Entity thrower) {
        if (thrower == player) {
            playerPoints++;
        } else {
            npcPoints++;
        }
        Entity hit = thrower == player ? npc : player;
        Mca.level(npc).sendParticles(ParticleTypes.ITEM_SNOWBALL, hit.getX(), hit.getY() + 1.2, hit.getZ(), 12, 0.2, 0.3, 0.2, 0.1);
        hit.playSound(SoundEvents.SNOW_BREAK, 1, 1);
        player.displayClientMessage(Component.translatable("chat.mcatogether.snowballs.score", playerPoints, npcPoints), true);
    }

    /** The everyday work of this villager goes faster with four hands. */
    private void work() {
        ServerLevel level = Mca.level(npc);
        npc.swing(InteractionHand.MAIN_HAND);
        level.playSound(null, npc.blockPosition(), SoundEvents.VILLAGER_WORK_FARMER, SoundSource.NEUTRAL, 0.5F, 1);
        if (farms()) {
            List<BlockPos> crops = new ArrayList<>();
            for (BlockPos at : BlockPos.betweenClosed(npc.blockPosition().offset(-6, -1, -6), npc.blockPosition().offset(6, 1, 6))) {
                if (level.getBlockState(at).getBlock() instanceof CropBlock crop && crop.isValidBonemealTarget(level, at, level.getBlockState(at), false)) {
                    crops.add(at.immutable());
                }
            }
            if (!crops.isEmpty()) {
                BlockPos at = crops.get(npc.getRandom().nextInt(crops.size()));
                ((BonemealableBlock) level.getBlockState(at).getBlock()).performBonemeal(level, level.random, at, level.getBlockState(at));
                level.levelEvent(1505, at, 0);
            }
        }
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, npc.getX(), npc.getY() + 1, npc.getZ(), 3, 0.5, 0.5, 0.5, 0);
    }

    private boolean farms() {
        VillagerProfession job = npc.getProfession();
        return job == VillagerProfession.FARMER || job == VillagerProfession.NONE;
    }

    void end(boolean finished) {
        giveBack(npc);
        npc.setMaxUpStep(0.6F);
        if (npc.isAlive()) {
            npc.getNavigation().stop();
        }
        if (player == null) {
            if (act == Act.EAT) {
                npc.heal(4);
            }
            return;
        }
        if (act == Act.HELP && finished && !farms()) {
            npc.restock();
        }
        if (act == Act.SNOWBALLS || act == Act.TAG) {
            player.displayClientMessage(Component.translatable("chat.mcatogether.score", playerPoints, npcPoints), false);
        }
        if (act == Act.MEAL && finished) {
            player.getFoodData().eat(3, 0.6F);
            npc.heal(4);
        }
        // Hearts only for things done properly: to the end, or at least ten seconds long.
        if ((finished || length() == 0 && age > 200) && npc.isAlive() && Scenes.givesHearts(npc, act)) {
            Mca.reward(npc, player, act == Act.HELP ? 6 : act.who == Act.Who.PARTNER ? 5 : 4);
        }
    }

    static ItemStack item(String id) {
        return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)));
    }
}
