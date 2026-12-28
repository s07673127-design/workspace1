package com.civilizations.reputation;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.api.Civilization;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Memory;
import com.civilizations.data.CivilizationData;
import com.civilizations.network.CivNetwork;
import com.civilizations.piglin.Duels;
import com.civilizations.piglin.PiglinRelations;
import com.civilizations.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Turns what players do to citizens and their settlements into reputation. */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class ReputationEvents {
    private static final double ATTACK = -3.0;
    private static final double KILL = -8.0;
    private static final double KILL_IMPORTANT = -20.0;
    private static final double STEAL = -4.0;
    private static final double LOOT_GOLD = -1.0;
    private static final int ATTACK_COOLDOWN = 100;
    private static final double WITNESS_RANGE = 24.0;
    private static final double HOSTILE_RANGE = 16.0;

    /** One fight costs reputation once, not once per hit. */
    private static final Map<UUID, Long> LAST_LOSS = new HashMap<>();

    private ReputationEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Citizen citizen = Citizen.active(mob);
        if (citizen == null || Duels.isDuelling(mob)) {
            return;
        }
        boolean selfDefence = mob.getTarget() == player && !citizen.remembers(player.getUUID(), Memory.ATTACKED);
        if (selfDefence) {
            return;
        }
        citizen.remember(player.getUUID(), Memory.ATTACKED);
        long now = mob.level().getGameTime();
        if (now - LAST_LOSS.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) >= ATTACK_COOLDOWN) {
            LAST_LOSS.put(player.getUUID(), now);
            Reputation.add(player, citizen.civilization(), citizen.isImportant() ? ATTACK * 2.0 : ATTACK);
            Reputation.remember(player, citizen.civilization(), Memory.ATTACKED);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Citizen citizen = Citizen.active(mob);
        // Only the victims of an attack: whoever was attacked by a citizen may defend himself.
        if (citizen != null && !Duels.isDuelling(mob) && citizen.remembers(player.getUUID(), Memory.ATTACKED)) {
            Reputation.add(player, citizen.civilization(), citizen.isImportant() ? KILL_IMPORTANT : KILL);
            Reputation.remember(player, citizen.civilization(), Memory.KILLED);
            tellImportantWitnesses(mob, player, Memory.KILLED);
        }
    }

    /** Important citizens nearby will remember what they saw. */
    public static void tellImportantWitnesses(Mob center, ServerPlayer player, Memory memory) {
        for (Mob witness : center.level().getEntitiesOfClass(Mob.class, center.getBoundingBox().inflate(WITNESS_RANGE))) {
            Citizen citizen = Citizen.active(witness);
            Citizen victim = Citizen.get(center);
            if (citizen != null && victim != null && witness != center && citizen.isImportant()
                    && citizen.civilization() == victim.civilization()) {
                citizen.remember(player.getUUID(), memory);
            }
        }
    }

    // ---- theft -----------------------------------------------------------------------------------------------------

    /** A chest that still has its untouched loot inside a settlement belongs to the settlement. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onOpenChest(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()) {
            BlockEntity chest = player.level().getBlockEntity(event.getPos());
            if (chest != null && chest.saveWithoutMetadata().contains("LootTable")) {
                steal(player, event.getPos(), STEAL);
            }
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && !player.isCreative()
                && event.getState().is(Blocks.GOLD_BLOCK)) {
            steal(player, event.getPos(), LOOT_GOLD);
        }
    }

    private static void steal(ServerPlayer player, BlockPos pos, double amount) {
        ServerLevel level = player.serverLevel();
        if (BuiltinContent.PIGLIN.enabled().getAsBoolean() && isIn(level, pos, BuiltinStructures.BASTION_REMNANT)) {
            List<Piglin> witnesses = level.getEntitiesOfClass(Piglin.class, player.getBoundingBox().inflate(WITNESS_RANGE),
                    piglin -> Citizen.active(piglin) != null && !piglin.isBaby() && piglin.hasLineOfSight(player));
            if (!witnesses.isEmpty()) {
                punish(player, BuiltinContent.PIGLIN, amount);
                for (Piglin witness : witnesses) {
                    Citizen citizen = Citizen.get(witness);
                    if (citizen != null) {
                        citizen.remember(player.getUUID(), Memory.STOLE);
                        if (citizen.is(BuiltinContent.GUARD) || citizen.is(BuiltinContent.WARRIOR)) {
                            PiglinRelations.anger(witness, player);
                        }
                    }
                }
            }
        } else if (BuiltinContent.ENDERMAN.enabled().getAsBoolean() && isIn(level, pos, BuiltinStructures.END_CITY)) {
            punish(player, BuiltinContent.ENDERMAN, amount);
        }
    }

    private static void punish(ServerPlayer player, Civilization civilization, double amount) {
        Reputation.add(player, civilization, amount);
        Reputation.remember(player, civilization, Memory.STOLE);
        player.sendSystemMessage(Component.translatable("message.civilizations.theft", civilization.displayName()));
    }

    private static boolean isIn(ServerLevel level, BlockPos pos, ResourceKey<Structure> structure) {
        return level.structureManager().getStructureWithPieceAt(pos, structure).isValid();
    }

    // ---- once in a while -------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % 10 == 0 && CivilizationData.of(player).takeUnsent()) {
            CivNetwork.syncProfile(player);
        }
        // Citizens cost nothing per tick. Only somebody who made an enemy is looked for by them.
        if (player.tickCount % 40 == 0 && !player.isCreative() && !player.isSpectator()) {
            if (isEnemy(player, BuiltinContent.PIGLIN) && Duels.of(player) == null) {
                for (Piglin piglin : player.level().getEntitiesOfClass(Piglin.class,
                        player.getBoundingBox().inflate(HOSTILE_RANGE), mob -> !mob.isBaby() && mob.hasLineOfSight(player))) {
                    Citizen citizen = Citizen.active(piglin);
                    // Elders leave a way back.
                    if (citizen != null && !citizen.isCaptive() && !citizen.is(BuiltinContent.PIGLIN_ELDER)) {
                        PiglinRelations.anger(piglin, player);
                    }
                }
            }
            if (isEnemy(player, BuiltinContent.ENDERMAN)) {
                for (EnderMan enderman : player.level().getEntitiesOfClass(EnderMan.class,
                        player.getBoundingBox().inflate(HOSTILE_RANGE), mob -> mob.getTarget() == null && mob.hasLineOfSight(player))) {
                    if (Citizen.active(enderman) != null && enderman.getType() != ModRegistry.ENDERMAN_ELDER.get()) {
                        enderman.setTarget(player);
                    }
                }
            }
        }
    }

    private static boolean isEnemy(ServerPlayer player, Civilization civilization) {
        return civilization.enabled().getAsBoolean() && Reputation.level(player, civilization) == 0;
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CivNetwork.syncProfile(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_LOSS.remove(event.getEntity().getUUID());
    }
}
