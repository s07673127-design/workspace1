package com.civilizations.dialogue;

import com.civilizations.Civilizations;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Keeps a citizen standing in front of the player it talks to or trades with. Ends by itself when something happens. */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class Attention {
    private static final UUID STANDING = UUID.fromString("4b1f0c3e-6d0a-4c53-9d53-6a1fd2c70a04");
    private static final double RANGE = 10.0;

    private record Pair(Player player, Mob mob) {
    }

    private static final Map<UUID, Pair> HELD = new HashMap<>();

    private Attention() {
    }

    public static void hold(Player player, Mob mob) {
        release(player);
        HELD.put(player.getUUID(), new Pair(player, mob));
        mob.getNavigation().stop();
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(STANDING);
            speed.addTransientModifier(new AttributeModifier(STANDING, "Civilizations conversation", -1.0,
                    AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        mob.getLookControl().setLookAt(player);
    }

    public static void release(Player player) {
        Pair pair = HELD.remove(player.getUUID());
        if (pair != null && HELD.values().stream().noneMatch(other -> other.mob == pair.mob)) {
            AttributeInstance speed = pair.mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) {
                speed.removeModifier(STANDING);
            }
        }
    }

    public static boolean isHeld(Mob mob) {
        return HELD.values().stream().anyMatch(pair -> pair.mob == mob);
    }

    public static boolean isHeldBy(Mob mob, Player player) {
        Pair pair = HELD.get(player.getUUID());
        return pair != null && pair.mob == mob && isPossible(pair);
    }

    private static boolean isPossible(Pair pair) {
        return pair.mob.isAlive() && pair.player.isAlive() && pair.mob.level() == pair.player.level()
                && pair.mob.distanceTo(pair.player) <= RANGE && pair.mob.getTarget() == null;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !HELD.isEmpty()) {
            for (Pair pair : List.copyOf(HELD.values())) {
                if (isPossible(pair)) {
                    pair.mob.getLookControl().setLookAt(pair.player);
                } else {
                    release(pair.player);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!HELD.isEmpty()) {
            for (Pair pair : List.copyOf(HELD.values())) {
                if (pair.mob == event.getEntity()) {
                    release(pair.player);
                }
            }
        }
    }

    /** An Enderman does not vanish in the middle of a sentence. */
    @SubscribeEvent
    public static void onTeleport(EntityTeleportEvent.EnderEntity event) {
        if (!HELD.isEmpty() && event.getEntityLiving() instanceof Mob mob && isHeld(mob)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        release(event.getEntity());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        HELD.clear();
    }
}
