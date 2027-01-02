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
            Gas.tick();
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
        Shop.tick(villager);
        if (Config.DOORS.get()) {
            Doors.tick(villager);
        }
        if (villager instanceof VillagerEntityMCA npc) {
            if (Scenes.of(npc) != null) {
                Mca.hold(npc, false);
            }
            Everyday.tick(npc);
            Family.tick(npc);
            Trips.tick(npc);
            Dinner.tick(npc);
            Remarks.tick(npc);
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

    private static final String GAVE = "McaTogetherGave";

    /** The game asks twice for one click; the second time must not open the window of MCA. */
    private static void give(PlayerInteractEvent event, net.minecraft.world.entity.Entity target) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(target instanceof VillagerEntityMCA npc)) {
            return;
        }
        long now = player.level().getGameTime();
        boolean again = player.getPersistentData().contains(GAVE) && now - player.getPersistentData().getLong(GAVE) < 4;
        if (again || Family.handOver(player, npc, event.getItemStack()) || Outfits.give(player, npc, event.getItemStack())) {
            if (!again) {
                player.getPersistentData().putLong(GAVE, now);
            }
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    @SubscribeEvent
    public static void onGive(PlayerInteractEvent.EntityInteract event) {
        give(event, event.getTarget());
    }

    @SubscribeEvent
    public static void onGiveAt(PlayerInteractEvent.EntityInteractSpecific event) {
        give(event, event.getTarget());
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onServer(net.minecraftforge.event.server.ServerAboutToStartEvent event) {
        Shop.build(event.getServer());
    }

    @SubscribeEvent
    public static void onCommands(net.minecraftforge.event.RegisterCommandsEvent event) {
        Trips.register(event.getDispatcher());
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
        Gas.clear();
    }

    // ---- what people see and say something about

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(net.minecraftforge.event.entity.living.LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getAmount() >= 3) {
            Remarks.happened(player, "ouch");
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onKill(LivingDeathEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.monster.Enemy && event.getSource().getEntity() instanceof ServerPlayer player) {
            Remarks.happened(player, "brave");
        }
    }

    @SubscribeEvent
    public static void onLevelUp(net.minecraftforge.event.entity.player.PlayerXpEvent.LevelChange event) {
        if (event.getLevels() > 0 && event.getEntity() instanceof ServerPlayer player) {
            Remarks.happened(player, "level");
        }
    }

    @SubscribeEvent
    public static void onWake(net.minecraftforge.event.entity.player.PlayerWakeUpEvent event) {
        if (!event.wakeImmediately() && event.getEntity() instanceof ServerPlayer player) {
            Remarks.happened(player, "morning");
        }
    }

    /** Whoever says hello gets an answer. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onChat(net.minecraftforge.event.ServerChatEvent event) {
        String said = event.getRawText().toLowerCase(java.util.Locale.ROOT).trim();
        if (said.matches("(hi|hello|hey|good morning|good evening|привет|здравствуй|здравствуйте|добрый день|доброе утро|добрый вечер)([!?., ].{0,30})?")) {
            ServerPlayer player = event.getPlayer();
            player.server.execute(() -> Remarks.happened(player, "hello"));
        }
    }

    @SubscribeEvent
    public static void onExplosion(net.minecraftforge.event.level.ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Remarks.explosion(level, event.getExplosion().getPosition());
        }
    }

    /** The pot of somebody who is cooking is not for others: what is put in would be gone with it. */
    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel() instanceof ServerLevel level && Kitchen.isSetUp(level, event.getPos(), level.getBlockState(event.getPos()))) {
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
        }
    }

    /** The blanket of a picnic is no present, and neither is the kitchen of somebody else. */
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && (event.getState().is(Blocks.RED_CARPET) && Litter.of(level).has(event.getPos()) || Kitchen.isSetUp(level, event.getPos(), event.getState()))) {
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
