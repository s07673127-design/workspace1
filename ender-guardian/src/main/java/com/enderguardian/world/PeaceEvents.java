package com.enderguardian.world;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.entity.GuardianDragon;
import com.enderguardian.entity.brain.Play;
import com.enderguardian.entity.brain.Protect;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.registry.ModRegistry;
import com.enderguardian.trust.Trust;
import com.enderguardian.trust.TrustLevel;
import com.enderguardian.voice.Emotion;
import com.enderguardian.voice.Voice;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Her reactions to what players do and to what happens to them. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class PeaceEvents {
    private static final int FORGIVE_SECONDS = 300;
    private static final int WARNINGS = 3;
    private static final int REACTION_DISTANCE = 64;
    private static final float SHIELDED_DAMAGE = 0.4F;

    private PeaceEvents() {
    }

    private static long now(ServerPlayer player) {
        return player.level().getGameTime();
    }

    private static boolean isInPeace(ServerPlayer player) {
        return player.level().dimension() == Level.END && GuardianData.get(player.server).mode() == WorldMode.PEACE
                && GuardianData.of(player).hasFlag(PlayerRecord.MET);
    }

    // ---- what the player does --------------------------------------------------------------------------------------

    /** Three blows within five minutes are forgiven, each with a warning. The fourth one means war. */
    public static void onDragonStruck(GuardianDragon dragon, ServerPlayer player) {
        PlayerRecord record = GuardianData.of(player);
        if (!GuardianData.get(player.server).mode().isCalm() || !record.tryCooldown("struck", now(player), 1)) {
            return;
        }
        int warning = 1;
        while (warning <= WARNINGS && !record.isReady("strike." + warning, now(player))) {
            warning++;
        }
        if (warning > WARNINGS) {
            DragonManager.startWar(player, record.level().atLeast(TrustLevel.ACQUAINTANCE) ? "war_betray" : "war_start");
            return;
        }
        // Every new blow keeps the earlier ones in her mind.
        for (int each = 1; each <= warning; each++) {
            record.startCooldown("strike." + each, now(player), FORGIVE_SECONDS);
        }
        record.setFlag(PlayerRecord.GRUDGE);
        Voice.say(player, "hit_" + warning);
        player.displayClientMessage(Component.translatable("message.enderguardian.warning", warning, WARNINGS).withStyle(ChatFormatting.RED), true);
        if (warning > 1) {
            dragon.feelings().set(Emotion.ANGRY, 1200);
            dragon.feel(Emotion.ANGRY, 120);
        }
        Trust.change(player, -8);
        // At the second warning she picks up the culprit and says it to the face.
        if (warning == 2 && player.level() == dragon.level() && !player.isPassenger() && !dragon.isVehicle()) {
            dragon.brain().play().begin(player, Play.Kind.SCOLD, "");
        } else if (warning == 1) {
            dragon.feelings().set(Emotion.ANNOYED, 1200);
        }
    }

    private static void onCrystalStruck(ServerPlayer player, Entity target) {
        if (target instanceof EndCrystal crystal && crystal.showsBottom() && isInPeace(player)) {
            Trust.change(player, -4);
            Voice.warn(player, "crystal_broken", 20);
        }
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            onCrystalStruck(player, event.getTarget());
        }
    }

    @SubscribeEvent
    public static void onProjectile(ProjectileImpactEvent event) {
        Projectile projectile = event.getProjectile();
        if (projectile.getOwner() instanceof ServerPlayer player && event.getRayTraceResult() instanceof EntityHitResult hit) {
            onCrystalStruck(player, hit.getEntity());
        }
    }

    // ---- what happens to the player --------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level().dimension() == Level.END) {
            if (isInPeace(player)) {
                GuardianData.of(player).setFlag(PlayerRecord.DIED);
                GuardianData.changed(player);
                if (Trust.level(player).atLeast(TrustLevel.TRUSTED)) {
                    Voice.say(player, "player_died");
                }
            } else {
                bossSpeaks(player.serverLevel(), "war_kill");
            }
        } else if (event.getEntity() instanceof EnderDragon boss && boss.level() instanceof ServerLevel level) {
            bossSpeaks(level, "war_death");
        } else if (event.getEntity() instanceof EnderMan enderman && event.getSource().getEntity() instanceof ServerPlayer player
                && isInPeace(player) && enderman.getTarget() != player && DragonManager.dragonFor(player) != null) {
            Trust.change(player, -2);
            Voice.warn(player, "enderman_killed", 20);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (SafeSpots.isShielded(player)) {
                event.setAmount(event.getAmount() * SHIELDED_DAMAGE);
            }
            return;
        }
        if (event.getEntity() instanceof EnderDragon boss && boss.level() instanceof ServerLevel level) {
            if (event.getSource().getEntity() instanceof ServerPlayer player) {
                GuardianData.of(player).setFlag(PlayerRecord.FOUGHT);
                GuardianData.of(player).setTrust(0);
                GuardianData.changed(player);
            }
            float before = boss.getHealth() / boss.getMaxHealth();
            float after = (boss.getHealth() - event.getAmount()) / boss.getMaxHealth();
            if (before > 0.66F && after <= 0.66F || before > 0.33F && after <= 0.33F) {
                bossSpeaks(level, "war_hurt");
            }
        }
    }

    private static void bossSpeaks(ServerLevel level, String topic) {
        if (GuardianData.get(level.getServer()).mode() != WorldMode.WAR || level.getDragons().isEmpty()) {
            return;
        }
        EnderDragon boss = level.getDragons().get(0);
        for (ServerPlayer player : level.players()) {
            Voice.sayFrom(boss, player, topic);
        }
    }

    // ---- greetings, warnings and discoveries -----------------------------------------------------------------------

    @SubscribeEvent
    public static void onArrival(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getTo() == Level.END && event.getEntity() instanceof ServerPlayer player) {
            GuardianData.of(player).startCooldown("greeting", now(player), 6);
            player.getPersistentData().putBoolean("enderguardian_greet", true);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            GuardianNetwork.syncProfile(player);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            GuardianNetwork.syncProfile(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.level().dimension() != Level.END
                || !player.isAlive() || player.isSpectator()) {
            return;
        }
        if (player.tickCount % 20 == 0) {
            watchCrystals(player);
        }
        if (!isInPeace(player)) {
            return;
        }
        TrustLevel level = Trust.level(player);
        if (level.atLeast(TrustLevel.TRUSTED) && player.tickCount % 5 == 0) {
            warn(player, level);
        }
        if (player.tickCount % 40 == 0) {
            greet(player, level);
            discover(player);
        }
    }

    private static void greet(ServerPlayer player, TrustLevel level) {
        PlayerRecord record = GuardianData.of(player);
        GuardianDragon dragon = DragonManager.dragonFor(player);
        if (dragon == null || dragon.distanceTo(player) > 45.0F || !record.isReady("greeting", now(player))) {
            return;
        }
        if (player.getPersistentData().getBoolean("enderguardian_greet")) {
            player.getPersistentData().remove("enderguardian_greet");
            boolean mourned = record.clearFlag(PlayerRecord.DIED) && level.atLeast(TrustLevel.TRUSTED);
            Voice.remark(player, mourned ? "player_back" : "greet_" + level.ordinal(), 0);
        }
    }

    private static void warn(ServerPlayer player, TrustLevel level) {
        List<Mob> threats = Protect.threats(player, 16.0);
        if (threats.size() >= 3) {
            Voice.warn(player, "danger_many", 90);
        } else if (!threats.isEmpty() && !level.atLeast(TrustLevel.ALLY)) {
            Voice.warn(player, "danger_warn", 60);
        }
        if (player.getHealth() < player.getMaxHealth() * 0.4F && player.getHealth() > 0.0F) {
            Voice.remark(player, level.atLeast(TrustLevel.ALLY) ? "hurt_3" : "hurt_2", 180);
        }
        softenFall(player, level);
        // A step away from the edge, seen from the direction of the movement.
        Vec3 velocity = SafeSpots.velocity(player);
        if (player.onGround() && !player.isShiftKeyDown() && velocity.horizontalDistance() > 0.18) {
            Vec3 ahead = player.position().add(velocity.multiply(1.0, 0.0, 1.0).normalize().scale(3.0));
            if (isVoidBelow(player.serverLevel(), BlockPos.containing(ahead))) {
                Voice.remark(player, "danger_edge", 240);
            }
        }
    }

    private static boolean isVoidBelow(ServerLevel level, BlockPos from) {
        for (int y = from.getY(); y >= level.getMinBuildHeight(); y--) {
            if (!level.getBlockState(from.atY(y)).isAir()) {
                return false;
            }
        }
        return true;
    }

    /** A deadly fall onto solid ground: her magic slows an ally down. */
    private static void softenFall(ServerPlayer player, TrustLevel level) {
        GuardianDragon dragon = DragonManager.dragonFor(player);
        if (!level.atLeast(TrustLevel.ALLY) || dragon == null || dragon.distanceTo(player) > REACTION_DISTANCE || player.fallDistance < 6.0F
                || player.isFallFlying() || player.onGround() || player.getAbilities().mayfly || player.hasEffect(MobEffects.SLOW_FALLING)
                || SafeSpots.isFallingIntoVoid(player)) {
            return;
        }
        int ground = Mth.floor(player.getY());
        ServerLevel world = player.serverLevel();
        BlockPos.MutableBlockPos below = player.blockPosition().mutable();
        while (ground > world.getMinBuildHeight() && world.getBlockState(below.setY(ground)).getCollisionShape(world, below).isEmpty()) {
            ground--;
        }
        double damage = player.fallDistance + player.getY() - ground - 4.0;
        if (damage >= player.getHealth() && player.getY() - ground < 24.0
                && GuardianData.of(player).tryCooldown("soften", now(player), 60)) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, true));
            dragon.lookAtFor(player, 60);
            Voice.warn(player, "danger_fall", 0);
        }
    }

    private static void discover(ServerPlayer player) {
        PlayerRecord record = GuardianData.of(player);
        ServerLevel level = player.serverLevel();
        BlockPos here = player.blockPosition();
        if (record.level().atLeast(TrustLevel.ACQUAINTANCE)) {
            if (isInside(level, here, BuiltinStructures.END_CITY)) {
                Voice.remark(player, "in_city", 900);
            } else if (sees(player, BuiltinStructures.END_CITY)) {
                Voice.remark(player, "found_city", 1800);
            }
        }
        if (sees(player, ModRegistry.DRAGON_SHRINE)) {
            Voice.remark(player, "found_shrine", 600);
        }
        if (player.onGround() && here.distManhattan(BlockPos.ZERO) > 1000 && record.discover("island:" + (here.getX() >> 9) + ":" + (here.getZ() >> 9))) {
            GuardianData.changed(player);
            Voice.remark(player, "found_island", 900);
        }
        if (record.level().atLeast(TrustLevel.ACQUAINTANCE) && player.getXRot() > 25.0F
                && !level.getEntitiesOfClass(EnderMan.class, player.getBoundingBox().inflate(7.0), mob -> mob.getTarget() == null).isEmpty()) {
            Voice.remark(player, "happy_calm", 2400);
        }
    }

    /** Only reads chunks that are loaded anyway. */
    public static boolean isInside(ServerLevel level, BlockPos pos, ResourceKey<Structure> structure) {
        return level.hasChunk(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()))
                && level.structureManager().getStructureWithPieceAt(pos, structure).isValid();
    }

    private static boolean sees(ServerPlayer player, ResourceKey<Structure> structure) {
        Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
        ServerLevel level = player.serverLevel();
        Structure wanted = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(structure);
        for (int distance = 0; wanted != null && distance <= 64; distance += 16) {
            BlockPos ahead = BlockPos.containing(player.position().add(look.scale(distance)));
            if (level.hasChunk(SectionPos.blockToSectionCoord(ahead.getX()), SectionPos.blockToSectionCoord(ahead.getZ()))
                    && !level.structureManager().startsForStructure(SectionPos.of(ahead), wanted).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static int crystals = -1;

    /** During the war: she notices every crystal that is lost. */
    private static void watchCrystals(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (GuardianData.get(player.server).mode() != WorldMode.WAR || level.getDragonFight() == null || level.getDragons().isEmpty()) {
            crystals = -1;
            return;
        }
        int alive = level.getDragonFight().getCrystalsAlive();
        if (crystals > alive) {
            bossSpeaks(level, "war_crystal");
        }
        crystals = alive;
    }
}
