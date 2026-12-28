package com.enderguardian.quest;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.QuestProgress;
import com.enderguardian.data.WorldMode;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.trust.Trust;
import com.enderguardian.voice.Voice;
import com.enderguardian.world.PeaceEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.List;
import java.util.Objects;

/** Offers, tracks and rewards quests. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class QuestService {
    public static final int MAX_ACTIVE = 3;
    private static final int MAX_OFFERS = 3;
    private static final int HEART_RADIUS = 9;
    private static final int REPEAT_SECONDS = 1200;

    private QuestService() {
    }

    // ---- questions -------------------------------------------------------------------------------------------------

    public static List<Quest> active(ServerPlayer player) {
        return GuardianData.of(player).quests().keySet().stream().map(QuestManager::get).filter(Objects::nonNull).toList();
    }

    /** Lowest level first; what can be repeated only fills up. */
    public static List<Quest> offers(ServerPlayer player) {
        PlayerRecord record = GuardianData.of(player);
        long now = player.level().getGameTime();
        return QuestManager.all().stream()
                .filter(quest -> quest.level() <= record.level().ordinal() && !record.quests().containsKey(quest.id())
                        && (!record.completed().contains(quest.id()) || quest.repeatable() && record.isReady("quest." + quest.id(), now))
                        && record.completed().containsAll(quest.requires()))
                .sorted((a, b) -> a.repeatable() != b.repeatable() ? Boolean.compare(a.repeatable(), b.repeatable())
                        : Integer.compare(a.level(), b.level())).limit(MAX_OFFERS).toList();
    }

    public static int value(ServerPlayer player, Quest quest) {
        PlayerRecord record = GuardianData.of(player);
        QuestProgress progress = record.quests().get(quest.id());
        int value = progress == null ? 0 : progress.value;
        if (quest.objective() instanceof Objective.Deliver deliver) {
            value = player.getInventory().items.stream().filter(deliver.item()).mapToInt(ItemStack::getCount).sum();
        } else if (quest.objective() instanceof Objective.Memory) {
            value = record.memories();
        }
        return Math.min(value, quest.objective().count());
    }

    public static boolean isFinished(ServerPlayer player, Quest quest) {
        return GuardianData.of(player).quests().containsKey(quest.id()) && value(player, quest) >= quest.objective().count();
    }

    public static boolean hasFinished(ServerPlayer player) {
        return active(player).stream().anyMatch(quest -> isFinished(player, quest));
    }

    // ---- changes ---------------------------------------------------------------------------------------------------

    public static boolean accept(ServerPlayer player, Quest quest) {
        PlayerRecord record = GuardianData.of(player);
        if (record.quests().size() >= MAX_ACTIVE || !offers(player).contains(quest)) {
            return false;
        }
        record.quests().put(quest.id(), new QuestProgress());
        GuardianData.changed(player);
        player.displayClientMessage(Component.translatable("message.enderguardian.quest_accepted", quest.title())
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
        GuardianNetwork.syncProfile(player);
        return true;
    }

    public static void abandon(ServerPlayer player, Quest quest) {
        GuardianData.of(player).quests().remove(quest.id());
        GuardianData.changed(player);
        Waves.dismiss(player);
        GuardianNetwork.syncProfile(player);
    }

    public static boolean turnIn(ServerPlayer player, Quest quest) {
        if (!isFinished(player, quest)) {
            return false;
        }
        PlayerRecord record = GuardianData.of(player);
        if (quest.objective() instanceof Objective.Deliver deliver) {
            int left = deliver.count();
            for (ItemStack stack : player.getInventory().items) {
                if (left > 0 && deliver.item().test(stack)) {
                    int taken = Math.min(left, stack.getCount());
                    stack.shrink(taken);
                    left -= taken;
                }
            }
        }
        record.quests().remove(quest.id());
        record.completed().add(quest.id());
        if (quest.repeatable()) {
            record.startCooldown("quest." + quest.id(), player.level().getGameTime(), REPEAT_SECONDS);
        }
        quest.items().forEach(stack -> ItemHandlerHelper.giveItemToPlayer(player, stack.copy()));
        player.giveExperiencePoints(quest.experience());
        player.level().playSound(null, player, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7F, 1.2F);
        Trust.change(player, quest.trust());
        return true;
    }

    static void advance(ServerPlayer player, Quest quest, int amount) {
        QuestProgress progress = GuardianData.of(player).quests().get(quest.id());
        int count = quest.objective().count();
        if (progress == null || progress.value >= count) {
            return;
        }
        progress.value = Math.min(count, progress.value + amount);
        GuardianData.changed(player);
        if (progress.value < count && (count <= 20 || progress.value % 10 == 0)) {
            player.displayClientMessage(Component.translatable("message.enderguardian.quest_progress", quest.title(), progress.value, count), true);
        }
        GuardianNetwork.syncProfile(player);
    }

    // ---- tracking --------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0
                || !player.isAlive() || GuardianData.get(player.server).mode() != WorldMode.PEACE) {
            return;
        }
        PlayerRecord record = GuardianData.of(player);
        if (record.quests().isEmpty()) {
            return;
        }
        for (Quest quest : active(player)) {
            if (player.level().dimension() == Level.END) {
                track(player, quest);
            }
            QuestProgress progress = record.quests().get(quest.id());
            if (progress != null && !progress.announced && isFinished(player, quest)) {
                progress.announced = true;
                GuardianData.changed(player);
                player.displayClientMessage(Component.translatable("message.enderguardian.quest_ready", quest.title())
                        .withStyle(ChatFormatting.LIGHT_PURPLE), false);
                player.level().playSound(null, player, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.0F);
                Voice.remark(player, "quest_ready", 30);
                GuardianNetwork.syncProfile(player);
            }
        }
    }

    private static void track(ServerPlayer player, Quest quest) {
        Objective objective = quest.objective();
        double away = player.position().horizontalDistance();
        if (objective instanceof Objective.Heart && away < HEART_RADIUS
                || objective instanceof Objective.Travel travel && away >= travel.distance() && player.onGround()
                || objective instanceof Objective.Visit visit && PeaceEvents.isInside(player.serverLevel(), player.blockPosition(), visit.structure())) {
            advance(player, quest, 1);
        } else if (objective instanceof Objective.Calm) {
            List<EnderMan> endermen = player.level().getEntitiesOfClass(EnderMan.class, player.getBoundingBox().inflate(12.0));
            if (!endermen.isEmpty() && endermen.stream().allMatch(enderman -> enderman.getTarget() == null)) {
                advance(player, quest, 1);
            }
        } else if (objective instanceof Objective.Defend defend) {
            Waves.tick(player, quest, defend);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (Waves.onDeath(event.getEntity()) || !(event.getSource().getEntity() instanceof ServerPlayer player)
                || player.level().dimension() != Level.END || GuardianData.get(player.server).mode() != WorldMode.PEACE) {
            return;
        }
        for (Quest quest : active(player)) {
            if (quest.objective() instanceof Objective.Kill kill && event.getEntity().getType() == kill.entity()) {
                advance(player, quest, 1);
            }
        }
    }
}
