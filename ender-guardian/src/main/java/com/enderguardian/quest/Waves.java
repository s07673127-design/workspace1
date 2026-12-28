package com.enderguardian.quest;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.QuestProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Attackers of the defence quests. They belong to one player and come back if they get lost. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
final class Waves {
    private static final String OWNER = "enderguardian_owner";
    private static final String QUEST = "enderguardian_quest";
    private static final double AREA = 72.0;
    private static final int PAUSE_SECONDS = 8;
    private static final int CHECK_SECONDS = 10;

    private Waves() {
    }

    /** Once per second. */
    static void tick(ServerPlayer player, Quest quest, Objective.Defend defend) {
        QuestProgress progress = GuardianData.of(player).quests().get(quest.id());
        if (progress == null || progress.value >= defend.count() || player.isSpectator()) {
            return;
        }
        long now = player.level().getGameTime();
        List<Objective.Group> wave = defend.waves().get(progress.value);
        if (progress.left == 0) {
            if (GuardianData.of(player).isReady("wave", now) && player.onGround()) {
                progress.left = wave.stream().mapToInt(Objective.Group::count).sum();
                if (spawn(player, quest, wave, progress.left) == 0) {
                    progress.left = 0;
                    return;
                }
                GuardianData.of(player).startCooldown("wave.check", now, CHECK_SECONDS);
                GuardianData.changed(player);
                player.displayClientMessage(Component.translatable("message.enderguardian.wave", progress.value + 1, defend.count()), true);
                player.level().playSound(null, player, SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 0.7F, 0.6F);
            }
        } else if (GuardianData.of(player).tryCooldown("wave.check", now, CHECK_SECONDS)) {
            // Lost in the void without a trace, left behind or unloaded: the missing ones come again.
            int alive = mobs(player).size();
            if (alive < progress.left) {
                spawn(player, quest, wave, progress.left - alive);
            }
        }
    }

    private static List<Mob> mobs(ServerPlayer player) {
        return player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(AREA), mob -> mob.isAlive() && owns(player, mob));
    }

    private static boolean owns(ServerPlayer player, Entity mob) {
        CompoundTag data = mob.getPersistentData();
        return data.hasUUID(OWNER) && data.getUUID(OWNER).equals(player.getUUID());
    }

    static void dismiss(ServerPlayer player) {
        mobs(player).forEach(Entity::discard);
    }

    /** The strongest group is listed last, so that missing creatures are taken from the end. @return number created */
    private static int spawn(ServerPlayer player, Quest quest, List<Objective.Group> wave, int amount) {
        List<Objective.Group> all = new ArrayList<>();
        wave.forEach(group -> {
            for (int i = 0; i < group.count(); i++) {
                all.add(group);
            }
        });
        int created = 0;
        for (Objective.Group group : all.subList(all.size() - amount, all.size())) {
            if (spawn(player, quest, group)) {
                created++;
            }
        }
        return created;
    }

    private static boolean spawn(ServerPlayer player, Quest quest, Objective.Group group) {
        ServerLevel level = player.serverLevel();
        if (!(group.entity().create(level) instanceof Mob mob)) {
            return false;
        }
        boolean flies = mob instanceof Phantom;
        BlockPos place = place(player, flies);
        if (place == null) {
            return false;
        }
        mob.moveTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
        ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(place), MobSpawnType.EVENT, null, null);
        if (mob instanceof Phantom phantom && group.size() > 0) {
            phantom.setPhantomSize(group.size());
        }
        if (group.health() > 0 && mob.getAttribute(Attributes.MAX_HEALTH) != null) {
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(group.health());
            mob.setHealth(group.health());
        }
        if (!group.name().isEmpty()) {
            mob.setCustomName(Component.translatable(group.name()));
            mob.setCustomNameVisible(true);
        }
        mob.setPersistenceRequired();
        mob.getPersistentData().putUUID(OWNER, player.getUUID());
        mob.getPersistentData().putString(QUEST, quest.id().toString());
        mob.setTarget(player);
        level.sendParticles(ParticleTypes.PORTAL, mob.getX(), mob.getY() + 0.5, mob.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
        return level.addFreshEntity(mob);
    }

    @Nullable
    private static BlockPos place(ServerPlayer player, boolean flies) {
        ServerLevel level = player.serverLevel();
        for (int attempt = 0; attempt < 30; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0;
            double distance = 9.0 + level.random.nextDouble() * 9.0;
            BlockPos beside = BlockPos.containing(player.getX() + Math.cos(angle) * distance, player.getY(), player.getZ() + Math.sin(angle) * distance);
            if (flies) {
                return beside.above(10 + level.random.nextInt(8));
            }
            BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, beside);
            if (Math.abs(ground.getY() - player.getY()) < 10.0 && ground.getY() > level.getMinBuildHeight() + 1) {
                return ground;
            }
        }
        return null;
    }

    /** @return true if it was an attacker of a quest */
    static boolean onDeath(LivingEntity victim) {
        CompoundTag data = victim.getPersistentData();
        if (!data.hasUUID(OWNER) || !(victim.level() instanceof ServerLevel level)) {
            return false;
        }
        UUID owner = data.getUUID(OWNER);
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        Quest quest = QuestManager.all().stream().filter(each -> each.id().toString().equals(data.getString(QUEST))).findFirst().orElse(null);
        QuestProgress progress = player == null || quest == null ? null : GuardianData.of(player).quests().get(quest.id());
        if (progress != null && progress.left > 0 && --progress.left == 0) {
            GuardianData.of(player).startCooldown("wave", level.getGameTime(), PAUSE_SECONDS);
            QuestService.advance(player, quest, 1);
        }
        return true;
    }

    /** After a restart new attackers are created for whoever still needs them, stored ones would be too many. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getLevel().dimension() == Level.END && event.getEntity().getPersistentData().hasUUID(OWNER)) {
            event.setCanceled(true);
        }
    }
}
