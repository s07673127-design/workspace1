package com.civilizations.piglin;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.CitizenEvents;
import com.civilizations.citizen.Memory;
import com.civilizations.dialogue.DialogueService;
import com.civilizations.quest.QuestService;
import com.civilizations.quest.Objectives;
import com.civilizations.reputation.Reputation;
import com.civilizations.reputation.ReputationEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Controlled duels between a player and a Piglin Warrior. Nobody dies in one: the last blow only ends the fight, and what
 * happens to a defeated warrior is decided by the player and by nothing else.
 */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class Duels {
    private static final UUID KNEELING = UUID.fromString("4b1f0c3e-6d0a-4c53-9d53-6a1fd2c70a03");
    private static final double ARENA = 32.0;
    private static final int MAX_FIGHT_TICKS = 20 * 180;
    private static final int MAX_DECISION_TICKS = 20 * 300;
    private static final double RELEASE = 12.0;
    private static final double EXECUTE = -15.0;

    private static final Map<UUID, Duel> BY_PLAYER = new HashMap<>();
    private static final Map<UUID, Duel> BY_WARRIOR = new HashMap<>();

    public static final class Duel {
        private final ServerPlayer player;
        private final Piglin warrior;
        private long since;
        private boolean decided;
        private boolean executing;

        private Duel(ServerPlayer player, Piglin warrior) {
            this.player = player;
            this.warrior = warrior;
            this.since = warrior.level().getGameTime();
        }

        /** The fight is over and the player has to choose. */
        public boolean isWon() {
            return decided;
        }

        public Piglin warrior() {
            return warrior;
        }
    }

    private Duels() {
    }

    @Nullable
    public static Duel of(LivingEntity player) {
        return BY_PLAYER.get(player.getUUID());
    }

    @Nullable
    public static Duel ofWarrior(Entity warrior) {
        return BY_WARRIOR.get(warrior.getUUID());
    }

    public static boolean isDuelling(Entity warrior) {
        return BY_WARRIOR.containsKey(warrior.getUUID());
    }

    static boolean mayAttack(Piglin piglin, LivingEntity target) {
        Duel own = ofWarrior(piglin);
        if (own != null) {
            return !own.decided && own.player == target;
        }
        return of(target) == null;
    }

    public static boolean canChallenge(ServerPlayer player, Piglin warrior, Citizen citizen) {
        return citizen.is(BuiltinContent.WARRIOR) && !isDuelling(warrior) && of(player) == null
                && !citizen.remembers(player.getUUID(), Memory.RELEASED_WARRIOR);
    }

    public static void start(ServerPlayer player, Piglin warrior) {
        if (player.isCreative() || player.level().getDifficulty() == Difficulty.PEACEFUL) {
            player.displayClientMessage(Component.translatable("message.civilizations.duel.impossible"), true);
            return;
        }
        Duel duel = new Duel(player, warrior);
        BY_PLAYER.put(player.getUUID(), duel);
        BY_WARRIOR.put(warrior.getUUID(), duel);
        warrior.setHealth(warrior.getMaxHealth());
        warrior.setPersistenceRequired();
        // Gold on the ground would distract even a Warrior.
        warrior.getBrain().eraseMemory(MemoryModuleType.ADMIRING_ITEM);
        warrior.getBrain().setMemoryWithExpiry(MemoryModuleType.ADMIRING_DISABLED, true, MAX_FIGHT_TICKS);
        PiglinRelations.anger(warrior, player);
        warrior.playSound(SoundEvents.PIGLIN_ANGRY, 1.0F, 0.8F);
        player.sendSystemMessage(Component.translatable("message.civilizations.duel.start", warrior.getDisplayName()));
    }

    private static void win(Duel duel) {
        duel.decided = true;
        duel.since = duel.warrior.level().getGameTime();
        PiglinRelations.calm(duel.warrior);
        PiglinRelations.calmNearby(duel.player, ARENA);
        kneel(duel.warrior, true);
        duel.warrior.playSound(SoundEvents.PIGLIN_RETREAT, 1.0F, 0.8F);
        QuestService.advance(duel.player, Objectives.WinDuels.class, objective -> true, duel.warrior.getStringUUID());
        DialogueService.open(duel.player, duel.warrior);
    }

    private static void end(Duel duel, String message) {
        BY_PLAYER.remove(duel.player.getUUID());
        BY_WARRIOR.remove(duel.warrior.getUUID());
        kneel(duel.warrior, false);
        duel.warrior.getBrain().eraseMemory(MemoryModuleType.ADMIRING_DISABLED);
        if (duel.warrior.isAlive()) {
            PiglinRelations.calm(duel.warrior);
            PiglinRelations.calmNearby(duel.player, ARENA);
        }
        duel.player.sendSystemMessage(Component.translatable("message.civilizations.duel." + message,
                duel.warrior.getDisplayName()));
    }

    public static void release(ServerPlayer player, Duel duel) {
        if (!duel.decided || duel.player != player) {
            return;
        }
        end(duel, "released");
        Piglin warrior = duel.warrior;
        warrior.heal(warrior.getMaxHealth() / 2.0F);
        Citizen citizen = Citizen.get(warrior);
        if (citizen != null) {
            citizen.remember(player.getUUID(), Memory.RELEASED_WARRIOR);
        }
        Reputation.add(player, BuiltinContent.PIGLIN, RELEASE);
        Reputation.remember(player, BuiltinContent.PIGLIN, Memory.RELEASED_WARRIOR);
        ReputationEvents.tellImportantWitnesses(warrior, player, Memory.RELEASED_WARRIOR);
        warrior.playSound(SoundEvents.PIGLIN_CELEBRATE, 1.0F, 0.9F);
        PiglinRelations.celebrate(warrior);
    }

    public static void execute(ServerPlayer player, Duel duel) {
        if (!duel.decided || duel.player != player) {
            return;
        }
        Piglin warrior = duel.warrior;
        ReputationEvents.tellImportantWitnesses(warrior, player, Memory.EXECUTED_WARRIOR);
        List<Piglin> witnesses = PiglinRelations.citizensNear(warrior, 16.0);
        Reputation.add(player, BuiltinContent.PIGLIN, EXECUTE);
        Reputation.remember(player, BuiltinContent.PIGLIN, Memory.EXECUTED_WARRIOR);
        warrior.invulnerableTime = 0;
        warrior.setHealth(0.5F);
        // Stays a duel until the warrior is dead, so that the kill is not punished a second time as a murder.
        duel.executing = true;
        warrior.hurt(player.damageSources().playerAttack(player), 1000.0F);
        end(duel, "executed");
        for (Piglin witness : witnesses) {
            Citizen other = Citizen.get(witness);
            boolean fighter = other != null && (other.is(BuiltinContent.GUARD) || other.is(BuiltinContent.WARRIOR));
            if (witness.hasLineOfSight(player) && (fighter || witness.getRandom().nextBoolean())) {
                PiglinRelations.anger(witness, player);
            }
        }
    }

    private static void kneel(Piglin warrior, boolean kneeling) {
        AttributeInstance speed = warrior.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(KNEELING);
            if (kneeling) {
                // Transient: never saved, so a restart cannot leave a paralysed warrior behind.
                speed.addTransientModifier(new AttributeModifier(KNEELING, "Civilizations defeated", -1.0,
                        AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
    }

    // ---- rules -----------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        Duel asWarrior = ofWarrior(event.getEntity());
        if (asWarrior != null && !asWarrior.executing && (asWarrior.decided || attacker != null && attacker != asWarrior.player)) {
            event.setCanceled(true);
        }
        Duel asPlayer = of(event.getEntity());
        if (asPlayer != null && attacker instanceof Piglin && (asPlayer.decided || attacker != asPlayer.warrior)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        LivingEntity entity = event.getEntity();
        if (event.getAmount() < entity.getHealth() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        Duel asWarrior = ofWarrior(entity);
        if (asWarrior != null && !asWarrior.decided) {
            event.setCanceled(true);
            entity.setHealth(1.0F);
            entity.clearFire();
            win(asWarrior);
            return;
        }
        Duel asPlayer = of(entity);
        if (asPlayer != null && !asPlayer.decided && event.getSource().getEntity() == asPlayer.warrior) {
            event.setCanceled(true);
            entity.setHealth(1.0F);
            end(asPlayer, "lost");
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        Duel duel = of(event.getEntity());
        if (duel == null) {
            duel = ofWarrior(event.getEntity());
        }
        if (duel != null && !duel.executing && !event.getEntity().level().isClientSide) {
            end(duel, "ended");
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Duel duel = of(event.getEntity());
        if (duel != null) {
            end(duel, "ended");
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || BY_PLAYER.isEmpty() || event.getServer().getTickCount() % 10 != 0) {
            return;
        }
        for (Duel duel : List.copyOf(BY_PLAYER.values())) {
            long age = duel.warrior.level().getGameTime() - duel.since;
            boolean together = !duel.warrior.isRemoved() && !duel.player.isRemoved()
                    && duel.player.level() == duel.warrior.level() && duel.player.distanceTo(duel.warrior) <= ARENA;
            if (!together || age > (duel.decided ? MAX_DECISION_TICKS : MAX_FIGHT_TICKS)) {
                end(duel, "ended");
            } else if (!duel.decided) {
                PiglinRelations.anger(duel.warrior, duel.player);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        BY_PLAYER.clear();
        BY_WARRIOR.clear();
    }

    /** Frees a tied up Piglin. */
    public static void free(ServerPlayer player, Piglin captive, Citizen citizen) {
        CitizenEvents.free(captive, citizen);
        citizen.remember(player.getUUID(), Memory.FREED_CAPTIVE);
        Reputation.add(player, BuiltinContent.PIGLIN, 8.0);
        Reputation.remember(player, BuiltinContent.PIGLIN, Memory.FREED_CAPTIVE);
        QuestService.advance(player, Objectives.FreeCaptives.class, objective -> true, captive.getStringUUID());
        captive.playSound(SoundEvents.LEASH_KNOT_BREAK, 1.0F, 1.0F);
        PiglinRelations.celebrate(captive);
    }
}
