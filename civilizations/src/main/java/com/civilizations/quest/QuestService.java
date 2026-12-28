package com.civilizations.quest;

import com.civilizations.Civilizations;
import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Gender;
import com.civilizations.citizen.Memory;
import com.civilizations.config.CommonConfig;
import com.civilizations.data.CivilizationData;
import com.civilizations.data.PlayerRecord;
import com.civilizations.data.QuestProgress;
import com.civilizations.reputation.Reputation;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** Accepting, counting and completing quests. */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class QuestService {
    /** Every giver has an own small selection, so that visiting another one is worth it. */
    private static final int OFFERS_PER_GIVER = 4;
    private static final int EXPLORE_INTERVAL = 100;

    private QuestService() {
    }

    // ---- lists -----------------------------------------------------------------------------------------------------

    /** What a giver shows to a player: everything that can be handed in here, then the giver's own selection. */
    public static List<QuestView> board(ServerPlayer player, Citizen giver) {
        PlayerRecord record = CivilizationData.of(player);
        List<Quest> running = new ArrayList<>();
        List<Quest> open = new ArrayList<>();
        for (Quest quest : QuestManager.all()) {
            QuestProgress progress = record.quests().get(quest.id());
            if (!isGiver(giver, quest)) {
                continue;
            }
            if (progress != null && progress.active) {
                running.add(quest);
            } else if (matchesGender(giver, quest) && isOpen(record, quest, progress)) {
                open.add(quest);
            }
        }
        open.sort(Comparator.comparingLong(quest -> HashCommon.mix(giver.tradeSeed() ^ HashCommon.mix((long) quest.id().hashCode()))));
        running.addAll(open.subList(0, Math.min(OFFERS_PER_GIVER, open.size())));
        return running.stream().map(quest -> view(player, quest)).sorted(Comparator.comparing(QuestView::state)).toList();
    }

    public static List<QuestView> active(ServerPlayer player) {
        List<QuestView> result = new ArrayList<>();
        CivilizationData.of(player).quests().forEach((id, progress) -> {
            Quest quest = QuestManager.get(id);
            if (progress.active && quest != null) {
                result.add(view(player, quest));
            }
        });
        return result;
    }

    private static boolean isGiver(Citizen giver, Quest quest) {
        return giver.profession() != null && quest.giver().equals(giver.profession().id());
    }

    private static boolean matchesGender(Citizen giver, Quest quest) {
        return quest.gender() == Gender.NONE || giver.gender() == Gender.NONE || quest.gender() == giver.gender();
    }

    private static boolean isOpen(PlayerRecord record, Quest quest, QuestProgress progress) {
        if (progress != null && progress.completions > 0 && !mayRepeat(quest)) {
            return false;
        }
        return quest.requires().stream().allMatch(id -> {
            QuestProgress required = record.quests().get(id);
            return required != null && required.completions > 0;
        });
    }

    private static boolean mayRepeat(Quest quest) {
        return quest.repeatable() && CommonConfig.REPEATABLE_QUESTS.get();
    }

    private static boolean isCoolingDown(ServerPlayer player, Quest quest, QuestProgress progress) {
        return progress.completions > 0
                && player.server.overworld().getGameTime() < progress.completedAt + quest.cooldownMinutes() * 1200L;
    }

    public static QuestView view(ServerPlayer player, Quest quest) {
        PlayerRecord record = CivilizationData.of(player);
        QuestProgress progress = record.quests().getOrDefault(quest.id(), new QuestProgress());
        Civilization civilization = CivilizationsApi.civilization(quest.civilization());
        QuestView.State state;
        if (progress.active) {
            state = isReady(player, quest, progress) ? QuestView.State.READY : QuestView.State.ACTIVE;
        } else if (civilization != null && record.reputation(civilization) < quest.requiredReputation()) {
            state = QuestView.State.LOCKED;
        } else {
            state = isCoolingDown(player, quest, progress) ? QuestView.State.WAITING : QuestView.State.AVAILABLE;
        }
        List<QuestView.Goal> goals = new ArrayList<>();
        for (int i = 0; i < quest.objectives().size(); i++) {
            QuestObjective objective = quest.objectives().get(i);
            goals.add(new QuestView.Goal(objective.description(),
                    progress.active ? objective.progress(player, progress.get(i)) : 0, objective.count()));
        }
        return new QuestView(quest.id(), quest.civilization(), state, quest.title(), quest.description(), goals,
                rewards(quest), experience(quest), (float) (quest.reputation() * CommonConfig.QUEST_REPUTATION.get()),
                quest.requiredReputation(), mayRepeat(quest));
    }

    private static boolean isReady(ServerPlayer player, Quest quest, QuestProgress progress) {
        for (int i = 0; i < quest.objectives().size(); i++) {
            QuestObjective objective = quest.objectives().get(i);
            if (objective.progress(player, progress.get(i)) < objective.count()) {
                return false;
            }
        }
        return true;
    }

    private static List<ItemStack> rewards(Quest quest) {
        return quest.rewards().stream().map(stack -> {
            // Single items such as weapons and tools are never multiplied.
            int count = stack.getMaxStackSize() == 1 ? 1
                    : Math.min(stack.getMaxStackSize(), (int) Math.round(stack.getCount() * CommonConfig.QUEST_ITEMS.get()));
            return CommonConfig.QUEST_ITEMS.get() == 0.0 ? ItemStack.EMPTY : stack.copyWithCount(count);
        }).filter(stack -> !stack.isEmpty()).toList();
    }

    private static int experience(Quest quest) {
        return (int) Math.round(quest.experience() * CommonConfig.QUEST_ITEMS.get());
    }

    // ---- actions of the player -------------------------------------------------------------------------------------

    public static boolean accept(ServerPlayer player, Mob giver, ResourceLocation id) {
        Citizen citizen = Citizen.active(giver);
        Quest quest = QuestManager.get(id);
        if (citizen == null || quest == null || board(player, citizen).stream()
                .noneMatch(view -> view.id().equals(id) && view.state() == QuestView.State.AVAILABLE)) {
            return false;
        }
        long running = active(player).stream().filter(view -> view.civilization().equals(quest.civilization())).count();
        if (running >= CommonConfig.MAX_ACTIVE_QUESTS.get()) {
            player.displayClientMessage(Component.translatable("message.civilizations.quest.limit"), true);
            return false;
        }
        CivilizationData.of(player).quest(id).start();
        CivilizationData.changed(player);
        giver.setPersistenceRequired();
        player.sendSystemMessage(Component.translatable("message.civilizations.quest.accepted", quest.title()));
        return true;
    }

    public static boolean complete(ServerPlayer player, Mob giver, ResourceLocation id) {
        Citizen citizen = Citizen.active(giver);
        Quest quest = QuestManager.get(id);
        QuestProgress progress = CivilizationData.of(player).quests().get(id);
        if (citizen == null || quest == null || progress == null || !progress.active || !isGiver(citizen, quest)
                || !isReady(player, quest, progress)) {
            return false;
        }
        // Two deliveries of the same item must not be paid with the same stack.
        for (QuestObjective objective : quest.objectives()) {
            if (objective instanceof Objectives.Deliver && objective.progress(player, 0) < objective.count()) {
                return false;
            }
            objective.handIn(player);
        }
        progress.stop();
        progress.completions++;
        progress.completedAt = player.server.overworld().getGameTime();
        CivilizationData.changed(player);
        for (ItemStack reward : rewards(quest)) {
            player.getInventory().placeItemBackInInventory(reward.copy());
        }
        player.giveExperiencePoints(experience(quest));
        Reputation.add(player, citizen.civilization(), quest.reputation() * CommonConfig.QUEST_REPUTATION.get());
        Reputation.remember(player, citizen.civilization(), Memory.COMPLETED_QUEST);
        citizen.remember(player.getUUID(), Memory.COMPLETED_QUEST);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.2F);
        player.sendSystemMessage(Component.translatable("message.civilizations.quest.completed", quest.title())
                .withStyle(ChatFormatting.GOLD));
        return true;
    }

    public static void abandon(ServerPlayer player, ResourceLocation id) {
        QuestProgress progress = CivilizationData.of(player).quests().get(id);
        if (progress != null && progress.active) {
            progress.stop();
            CivilizationData.changed(player);
        }
    }

    // ---- counting --------------------------------------------------------------------------------------------------

    /**
     * Reports something that happened to all active quests of a player.
     *
     * @param filter which objectives of the type it counts for
     * @param key    identifies the thing that was found; the same thing counts only once per quest
     */
    public static <T extends QuestObjective> void advance(ServerPlayer player, Class<T> type, Predicate<T> filter, String key) {
        forActive(player, type, (quest, progress, index, objective) -> {
            if (filter.test(objective) && progress.get(index) < objective.count() && progress.seen.add(index + "/" + key)) {
                progress.increase(index);
                CivilizationData.changed(player);
                player.displayClientMessage(Component.translatable("message.civilizations.quest.progress", quest.title(),
                        progress.get(index), objective.count()).withStyle(ChatFormatting.LIGHT_PURPLE), true);
                if (isReady(player, quest, progress)) {
                    player.sendSystemMessage(Component.translatable("message.civilizations.quest.ready", quest.title()));
                }
            }
        });
    }

    private interface Visitor<T> {
        void visit(Quest quest, QuestProgress progress, int index, T objective);
    }

    private static <T extends QuestObjective> void forActive(ServerPlayer player, Class<T> type, Visitor<T> visitor) {
        for (Map.Entry<ResourceLocation, QuestProgress> entry : List.copyOf(CivilizationData.of(player).quests().entrySet())) {
            Quest quest = entry.getValue().active ? QuestManager.get(entry.getKey()) : null;
            if (quest != null) {
                for (int i = 0; i < quest.objectives().size(); i++) {
                    if (type.isInstance(quest.objectives().get(i))) {
                        visitor.visit(quest, entry.getValue(), i, type.cast(quest.objectives().get(i)));
                    }
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getHand() == InteractionHand.MAIN_HAND) {
            Block block = player.level().getBlockState(event.getPos()).getBlock();
            advance(player, Objectives.FindBlock.class, objective -> objective.block == block, event.getPos().toShortString());
        }
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer player) {
            advance(player, Objectives.Kill.class, objective -> objective.type == event.getEntity().getType(),
                    event.getEntity().getStringUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && player.tickCount % EXPLORE_INTERVAL == 0) {
            checkStructures(player);
        }
    }

    /** Structures are only looked up for players who have an active quest that asks for one. */
    public static void checkStructures(ServerPlayer player) {
        List<Objectives.Explore> wanted = new ArrayList<>();
        forActive(player, Objectives.Explore.class, (quest, progress, index, objective) -> wanted.add(objective));
        ServerLevel level = player.serverLevel();
        for (Objectives.Explore explore : wanted) {
            StructureStart start = level.structureManager().getStructureWithPieceAt(player.blockPosition(), explore.structure);
            if (start.isValid()) {
                advance(player, Objectives.Explore.class, objective -> objective.structure == explore.structure,
                        start.getChunkPos().toString());
            }
        }
    }
}
