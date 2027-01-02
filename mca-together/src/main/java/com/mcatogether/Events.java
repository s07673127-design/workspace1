package com.mcatogether;

import forge.net.conczin.mca.entity.VillagerEntityMCA;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class Events {
    private Events() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            Scenes.tick();
        }
    }

    @SubscribeEvent
    public static void onLevel(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel level) {
            Litter.of(level).tick(level);
        }
    }

    @SubscribeEvent
    public static void onLiving(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof AbstractVillager villager) || villager.level().isClientSide) {
            return;
        }
        if (Config.DOORS.get()) {
            Doors.tick(villager);
        }
        if (villager instanceof VillagerEntityMCA npc) {
            if (Scenes.of(npc) != null) {
                Mca.hold(npc, false);
            }
            Everyday.tick(npc);
            Family.tick(npc);
            if (Config.BEDS.get()) {
                Beds.tick(npc);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayer(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
            Family.tick(player);
        }
    }

    @SubscribeEvent
    public static void onGive(PlayerInteractEvent.EntityInteract event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof VillagerEntityMCA npc
                && Family.handOver(player, npc, event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    /** Whoever comes near later sees it too. */
    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof VillagerEntityMCA npc && event.getEntity() instanceof ServerPlayer player) {
            if (Config.TOILET.get() && Mca.isAdult(npc)) {
                Net.to(player, Everyday.needs(npc));
            }
            Net.to(player, new Net.Belly(npc.getId(), Family.progress(npc)));
            if (Scenes.of(npc) != null) {
                Net.to(player, Scenes.of(npc).show());
            }
        }
    }

    /** The game was stopped in the middle of something: give back what the NPC had in their hand. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof VillagerEntityMCA npc && Scenes.of(npc) == null) {
            Scene.giveBack(npc);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        Scene scene = Scenes.of(event.getEntity());
        if (scene != null) {
            Scenes.end(scene, false);
        }
        if (!event.getEntity().level().isClientSide && event.getEntity() instanceof VillagerEntityMCA npc) {
            Family.onDeath(npc);
        }
    }

    @SubscribeEvent
    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Scenes.stop(player);
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppingEvent event) {
        Scenes.clear();
    }

    /** The blanket of a picnic is no present. */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getState().is(Blocks.RED_CARPET) && Litter.of(level).has(event.getPos())) {
            event.setCanceled(true);
            Litter.of(level).take(level, event.getPos());
        }
    }

    /** A touch in a game of tag is not a blow. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onTouch(AttackEntityEvent event) {
        Scene scene = Scenes.of(event.getTarget());
        if (scene != null && scene.player == event.getEntity() && !event.getEntity().level().isClientSide) {
            event.setCanceled(true);
            if (scene.act == Act.TAG && scene.playerCatches && scene.mayTouch()) {
                scene.playerPoints++;
                scene.caught(false);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSnowball(ProjectileImpactEvent event) {
        if (event.getProjectile() instanceof Snowball ball && event.getRayTraceResult() instanceof EntityHitResult hit && !ball.level().isClientSide) {
            Scene scene = Scenes.of(hit.getEntity());
            if (scene != null && scene.act == Act.SNOWBALLS && ball.getOwner() != hit.getEntity() && (ball.getOwner() == scene.player || ball.getOwner() == scene.npc)) {
                event.setImpactResult(ProjectileImpactEvent.ImpactResult.STOP_AT_CURRENT_NO_DAMAGE);
                scene.snowballHit(ball.getOwner());
                ball.discard();
            }
        }
    }
}
