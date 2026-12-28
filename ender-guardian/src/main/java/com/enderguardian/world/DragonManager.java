package com.enderguardian.world;

import com.enderguardian.EnderGuardian;
import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.brain.Rescue;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.registry.ModRegistry;
import com.enderguardian.voice.Voice;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Keeps exactly one dragon in the End and moves the world between peace, war and her return. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class DragonManager {
    private static final double ARRIVAL_DISTANCE = 52.0;
    private static final double RESCUE_DISTANCE = 40.0;
    private static final double LOST_DISTANCE = 120.0;
    private static final int ARENA_RADIUS = 192;
    private static final int PATIENCE = 60;
    private static final ChunkPos ORIGIN = new ChunkPos(0, 0);

    @Nullable
    private static GuardianDragon dragon;
    private static int alone;

    private DragonManager() {
    }

    // ---- questions -------------------------------------------------------------------------------------------------

    public static boolean isCalm(ServerLevel level) {
        return GuardianData.get(level.getServer()).mode().isCalm();
    }

    /** She, if she is close enough to matter to this player. */
    @Nullable
    public static GuardianDragon dragonFor(ServerPlayer player) {
        return isPresent() && dragon.level() == player.level() && dragon.distanceTo(player) < 160.0F ? dragon : null;
    }

    private static boolean isPresent() {
        return dragon != null && !dragon.isRemoved();
    }

    public static boolean isBeingSaved(ServerPlayer player) {
        return isPresent() && dragon.brain().rescue().isSaving(player);
    }

    // ---- presence --------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.dimension() != Level.END) {
            return;
        }
        GuardianData data = GuardianData.get(level.getServer());
        List<ServerPlayer> players = level.players().stream().filter(player -> player.isAlive() && !player.isSpectator()).toList();
        if (!data.mode().isCalm()) {
            if (isPresent() && !dragon.brain().warCry().wantsToRun()) {
                leave();
            }
            return;
        }
        if (players.isEmpty()) {
            leave();
            return;
        }
        for (ServerPlayer player : players) {
            if (Rescue.isNeeded(player) && (!isPresent() || dragon.distanceTo(player) > 64.0F) && !isSavingAnybody()) {
                arrive(player, RESCUE_DISTANCE);
                return;
            }
        }
        boolean lost = !isPresent() || players.stream().noneMatch(player -> player.distanceTo(dragon) < LOST_DISTANCE);
        alone = lost ? alone + 1 : 0;
        if (alone > PATIENCE) {
            alone = 0;
            ServerPlayer host = players.get(level.random.nextInt(players.size()));
            arrive(host, ARRIVAL_DISTANCE);
        }
    }

    private static boolean isSavingAnybody() {
        return isPresent() && dragon.isVehicle();
    }

    private static void leave() {
        if (dragon != null) {
            dragon.brain().rescue().finish();
            dragon.discard();
            dragon = null;
        }
    }

    /** She comes flying from behind the player, so that she is never seen appearing. */
    public static boolean arrive(ServerPlayer player, double distance) {
        ServerLevel level = player.serverLevel();
        Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0);
        Vec3 behind = look.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : look.normalize().scale(-1.0);
        for (double reach = distance; reach > 10.0; reach -= 14.0) {
            Vec3 place = player.position().add(behind.scale(reach));
            if (!level.isPositionEntityTicking(BlockPos.containing(place))) {
                continue;
            }
            leave();
            GuardianDragon arriving = ModRegistry.GUARDIAN_DRAGON.get().create(level);
            if (arriving == null) {
                return false;
            }
            double height = Math.max(player.getY() + 18.0, arriving.standingHeight(place.x, place.z) + 6.0);
            boolean urgent = SafeSpots.isFallingIntoVoid(player);
            arriving.moveTo(place.x, urgent ? Math.max(player.getY(), level.getMinBuildHeight() - 20.0) : Math.min(height, player.getY() + 60.0),
                    place.z, player.getYRot(), 0.0F);
            dragon = arriving;
            return level.addFreshEntity(arriving);
        }
        return false;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        dragon = null;
        alone = 0;
    }

    /** Runs before the player is saved. */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (isPresent() && event.getEntity() instanceof ServerPlayer player) {
            dragon.brain().rescue().onLogout(player);
        }
    }

    // ---- the vanilla fight -----------------------------------------------------------------------------------------

    /** @return true if the vanilla fight must not run now */
    public static boolean restFight(EndDragonFight fight) {
        boolean calm = isCalm(fight.level);
        if (!calm && !(isPresent() && dragon.brain().warCry().wantsToRun())) {
            return false;
        }
        if (!fight.dragonEvent.getPlayers().isEmpty()) {
            fight.dragonEvent.removeAllPlayers();
        }
        if (calm) {
            prepare(fight);
        }
        return true;
    }

    /** Finds the fountain as the vanilla fight does, once, and opens the ways out after peace was made. */
    private static void prepare(EndDragonFight fight) {
        ServerLevel level = fight.level;
        if (level.getGameTime() % 20 != 0) {
            return;
        }
        if (fight.needsStateScanning) {
            boolean near = level.players().stream().anyMatch(player -> player.position().horizontalDistance() < ARENA_RADIUS);
            if (near) {
                level.getChunkSource().addRegionTicket(TicketType.DRAGON, ORIGIN, EndDragonFight.ARENA_TICKET_LEVEL, Unit.INSTANCE);
                if (fight.isArenaLoaded()) {
                    scan(fight);
                }
            }
            return;
        }
        GuardianData data = GuardianData.get(level.getServer());
        if (data.mode() == WorldMode.PEACE && !data.isWayOpened() && ServerConfig.OPEN_THE_WAY.get()) {
            data.setWayOpened(true);
            if (!fight.dragonKilled) {
                fight.spawnExitPortal(true);
                fight.spawnNewGateway();
                for (ServerPlayer player : level.players()) {
                    if (GuardianData.of(player).hasFlag(PlayerRecord.MET)) {
                        Voice.queue(player, "peace_way");
                    }
                }
            }
        }
    }

    private static void scan(EndDragonFight fight) {
        fight.scanState();
        fight.needsStateScanning = false;
        fight.level.getChunkSource().removeRegionTicket(TicketType.DRAGON, ORIGIN, EndDragonFight.ARENA_TICKET_LEVEL, Unit.INSTANCE);
    }

    /** From words to claws. The state of the fight is set at once, the boss appears after the war cry. */
    public static void startWar(ServerPlayer enemy, String topic) {
        MinecraftServer server = enemy.server;
        GuardianData data = GuardianData.get(server);
        ServerLevel level = server.getLevel(Level.END);
        EndDragonFight fight = level == null ? null : level.getDragonFight();
        if (!data.mode().isCalm() || fight == null) {
            return;
        }
        data.setMode(WorldMode.WAR);
        PlayerRecord record = GuardianData.of(enemy);
        record.setFlag(PlayerRecord.MET);
        record.setFlag(PlayerRecord.FOUGHT);
        record.setTrust(0);
        data.records().forEach(each -> {
            each.quests().clear();
            each.clearFlag(PlayerRecord.ESCORT);
        });
        DialogueService.closeAll(server);
        if (fight.needsStateScanning) {
            scan(fight);
        }
        fight.dragonKilled = false;
        fight.dragonUUID = null;
        if (data.isWayOpened() || fight.hasActiveExitPortal()) {
            fight.spawnExitPortal(false);
            data.setWayOpened(false);
        }
        if (isPresent()) {
            dragon.brain().warCry().begin(enemy);
        }
        Voice.say(enemy, topic);
        server.getPlayerList().getPlayers().forEach(GuardianNetwork::syncProfile);
    }

    /** The character makes room for the boss, at the same place if the arena is near. Otherwise the fight creates it. */
    public static void unleash(GuardianDragon guardian) {
        ServerLevel level = (ServerLevel) guardian.level();
        EndDragonFight fight = level.getDragonFight();
        if (fight != null && guardian.position().horizontalDistance() < ARENA_RADIUS) {
            EnderDragon boss = EntityType.ENDER_DRAGON.create(level);
            if (boss != null) {
                boss.setDragonFight(fight);
                boss.setFightOrigin(BlockPos.ZERO);
                boss.getPhaseManager().setPhase(EnderDragonPhase.HOLDING_PATTERN);
                boss.moveTo(guardian.getX(), guardian.getY(), guardian.getZ(), guardian.getYRot() + 180.0F, 0.0F);
                level.addFreshEntity(boss);
                fight.dragonUUID = boss.getUUID();
            }
        }
        leave();
    }

    /** Called at the end of the vanilla method that handles her death. */
    public static void onSlain(EndDragonFight fight) {
        GuardianData data = GuardianData.get(fight.level.getServer());
        if (fight.dragonKilled && data.mode() == WorldMode.WAR) {
            data.setMode(WorldMode.SLAIN);
            fight.level.getServer().getPlayerList().getPlayers().forEach(GuardianNetwork::syncProfile);
        }
    }

    /** Stored or revived boss dragons do not enter a world in which she is a character. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof EnderDragon boss) || !(event.getLevel() instanceof ServerLevel level)
                || level.dimension() != Level.END) {
            return;
        }
        GuardianData data = GuardianData.get(level.getServer());
        if (data.mode().isCalm()) {
            // One that was summoned by a command is none of her business.
            if (event.loadedFromDisk() || boss.getDragonFight() != null) {
                event.setCanceled(true);
            }
        } else if (data.mode() == WorldMode.SLAIN && !event.loadedFromDisk() && boss.getDragonFight() != null) {
            event.setCanceled(true);
            data.setMode(WorldMode.UNDECIDED);
            data.setWayOpened(false);
            data.records().forEach(PlayerRecord::meetAgain);
            level.getServer().getPlayerList().getPlayers().forEach(GuardianNetwork::syncProfile);
        }
    }

    /** For commands: puts the world into a calm state again. */
    public static void reset(MinecraftServer server, WorldMode mode) {
        GuardianData.get(server).setMode(mode);
        ServerLevel level = server.getLevel(Level.END);
        if (level != null && mode.isCalm()) {
            level.getDragons().forEach(EnderDragon::discard);
        }
        server.getPlayerList().getPlayers().forEach(GuardianNetwork::syncProfile);
    }
}
