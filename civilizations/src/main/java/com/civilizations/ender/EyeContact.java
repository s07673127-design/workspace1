package com.civilizations.ender;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Memory;
import com.civilizations.config.CommonConfig;
import com.civilizations.dialogue.Attention;
import com.civilizations.reputation.Reputation;
import com.civilizations.trade.TradeMenu;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.EnderManAngerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Trading by looking into the eyes of an Enderman. The gaze has to hit the eyes themselves, not just the Enderman, and
 * only the anger of such an authorised look is suppressed: everybody else, and everything farther away, is vanilla.
 */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class EyeContact {
    private static final int INTERVAL = 4;
    private static final double EYE_HALF_WIDTH = 0.42;
    private static final double EYE_HALF_HEIGHT = 0.16;
    /** Looking away for this long ends the previous conversation. */
    private static final int LOOK_AWAY_TICKS = 16;
    private static final double GRACE_DISTANCE = 4.0;

    private static final class Gaze {
        @Nullable
        private EnderMan enderman;
        private int ticks;
        /** A finished trade does not start again until the player has looked away. */
        private boolean finished;
        private int awayTicks;
    }

    private static final Map<UUID, Gaze> GAZES = new HashMap<>();

    private EyeContact() {
    }

    /** Whether this Enderman accepts the look of this player as a wish to trade. */
    public static boolean isAuthorised(ServerPlayer player, EnderMan enderman) {
        Citizen citizen = Citizen.active(enderman);
        return citizen != null && !player.isSpectator() && enderman.getTarget() == null
                && !citizen.remembers(player.getUUID(), Memory.ATTACKED)
                && Reputation.get(player, BuiltinContent.ENDERMAN) >= CommonConfig.ENDERMAN_TRADE_REPUTATION.get();
    }

    @SubscribeEvent
    public static void onAnger(EnderManAngerEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player
                && player.distanceTo(event.getEntity()) <= CommonConfig.EYE_DISTANCE.get() + GRACE_DISTANCE
                && isAuthorised(player, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && player.tickCount % INTERVAL == 0 && BuiltinContent.ENDERMAN.enabled().getAsBoolean()
                && player.containerMenu == player.inventoryMenu
                && Reputation.get(player, BuiltinContent.ENDERMAN) >= CommonConfig.ENDERMAN_TRADE_REPUTATION.get()) {
            update(player);
        }
    }

    private static void update(ServerPlayer player) {
        EnderMan enderman = findEyes(player);
        Gaze gaze = GAZES.get(player.getUUID());
        if (enderman == null) {
            if (gaze != null) {
                gaze.enderman = null;
                gaze.ticks = 0;
                gaze.awayTicks += INTERVAL;
                if (gaze.awayTicks >= LOOK_AWAY_TICKS) {
                    GAZES.remove(player.getUUID());
                }
            }
            return;
        }
        if (gaze == null) {
            gaze = new Gaze();
            GAZES.put(player.getUUID(), gaze);
        }
        gaze.awayTicks = 0;
        if (gaze.finished || Attention.isHeld(enderman)) {
            return;
        }
        if (gaze.enderman != enderman) {
            gaze.enderman = enderman;
            gaze.ticks = 0;
        }
        // It notices the look and returns it.
        enderman.getNavigation().stop();
        enderman.getLookControl().setLookAt(player, 60.0F, 60.0F);
        // Contact needs both sides, so the time only counts while it looks back.
        gaze.ticks = isFacing(enderman, player) ? gaze.ticks + INTERVAL : 0;
        player.serverLevel().sendParticles(player, ParticleTypes.PORTAL, false, enderman.getX(), enderman.getEyeY() - 0.4,
                enderman.getZ(), 3, 0.25, 0.1, 0.25, 0.05);
        if (gaze.ticks >= CommonConfig.EYE_TICKS.get()) {
            gaze.ticks = 0;
            if (TradeMenu.open(player, enderman, true)) {
                if (EnderVoices.speaker(enderman) == null) {
                    enderman.playSound(SoundEvents.ENDERMAN_AMBIENT, 0.7F, 1.3F);
                } else {
                    EnderVoices.greet(enderman);
                }
            } else {
                gaze.finished = true;
            }
        }
    }

    /** The back of a head has no eyes. */
    private static boolean isFacing(EnderMan enderman, Player player) {
        Vec3 look = Vec3.directionFromRotation(0.0F, enderman.getYHeadRot());
        Vec3 toPlayer = player.position().subtract(enderman.position()).multiply(1.0, 0.0, 1.0).normalize();
        return look.dot(toPlayer) > 0.5;
    }

    /** The nearest Enderman whose eyes are hit by the view ray of the player. */
    @Nullable
    public static EnderMan findEyes(ServerPlayer player) {
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet.is(Items.CARVED_PUMPKIN)) {
            return null;
        }
        double range = CommonConfig.EYE_DISTANCE.get();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getViewVector(1.0F).scale(range + 1.0));
        EnderMan best = null;
        double bestDistance = Double.MAX_VALUE;
        for (EnderMan enderman : player.level().getEntitiesOfClass(EnderMan.class, player.getBoundingBox().inflate(range),
                mob -> mob.isAlive() && mob.distanceTo(player) <= range)) {
            Vec3 hit = eyes(enderman).clip(start, end).orElse(null);
            double distance = hit == null ? Double.MAX_VALUE : hit.distanceToSqr(start);
            if (distance < bestDistance && isAuthorised(player, enderman) && player.level().clip(new ClipContext(start, hit,
                    ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) {
                best = enderman;
                bestDistance = distance;
            }
        }
        return best;
    }

    public static AABB eyes(EnderMan enderman) {
        double scale = enderman.getBbHeight() / 2.9;
        Vec3 center = enderman.getEyePosition();
        double width = EYE_HALF_WIDTH * scale;
        double height = EYE_HALF_HEIGHT * scale;
        return new AABB(center.x - width, center.y - height, center.z - width, center.x + width, center.y + height,
                center.z + width);
    }

    public static void onTradeClosed(Player player) {
        Gaze gaze = GAZES.computeIfAbsent(player.getUUID(), id -> new Gaze());
        gaze.finished = true;
        gaze.awayTicks = 0;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        GAZES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        GAZES.clear();
    }
}
