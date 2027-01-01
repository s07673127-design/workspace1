package com.civilizations.dialogue;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.citizen.Citizen;
import com.civilizations.citizen.Gender;
import com.civilizations.citizen.Memory;
import com.civilizations.config.CommonConfig;
import com.civilizations.data.CivilizationData;
import com.civilizations.ender.EnderVoices;
import com.civilizations.network.CivNetwork;
import com.civilizations.piglin.Crafts;
import com.civilizations.piglin.Duels;
import com.civilizations.piglin.PiglinRelations;
import com.civilizations.quest.Objectives;
import com.civilizations.quest.QuestService;
import com.civilizations.reputation.Reputation;
import com.civilizations.trade.TradeMenu;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.LeadItem;
import net.minecraft.world.item.NameTagItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Conversations. The server writes every sentence and checks every answer. */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class DialogueService {
    private static final double TALK_RANGE = 8.0;
    private static final int VARIANTS = 2;
    private static final String GIFT = "gift";

    private DialogueService() {
    }

    // ---- starting --------------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getTarget() instanceof Mob mob)
                || event.getEntity().isSpectator()) {
            return;
        }
        Citizen citizen = Citizen.active(mob);
        ItemStack held = event.getItemStack();
        // Bartering with gold ingots, name tags, leads and spawn eggs keep working as in vanilla.
        if (citizen == null || mob.isBaby() || citizen.civilization() == BuiltinContent.PIGLIN && held.isPiglinCurrency()
                || held.getItem() instanceof NameTagItem || held.getItem() instanceof LeadItem
                || held.getItem() instanceof SpawnEggItem) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getEntity() instanceof ServerPlayer player) {
            open(player, mob);
        }
    }

    public static void open(ServerPlayer player, Mob mob) {
        Citizen citizen = Citizen.active(mob);
        if (citizen == null) {
            return;
        }
        Duels.Duel duel = Duels.ofWarrior(mob);
        if (duel != null) {
            if (duel == Duels.of(player) && duel.isWon()) {
                send(player, mob, citizen, DialogueView.Kind.DUEL_DECISION, List.of(line(citizen, "duel_defeated")));
            }
            return;
        }
        if (!isWilling(player, mob, citizen)) {
            player.displayClientMessage(Component.translatable("message.civilizations.refuses", citizen.name()), true);
            EnderVoices.say(mob, EnderVoices.Kind.IDLE);
            return;
        }
        if (citizen.customer() != null && citizen.customer() != player) {
            player.displayClientMessage(Component.translatable("message.civilizations.busy"), true);
            return;
        }
        citizen.restock(mob.level().getGameTime());
        Attention.hold(player, mob);
        QuestService.advance(player, Objectives.Visit.class,
                objective -> objective.isFor(citizen.profession()), mob.getStringUUID());
        send(player, mob, citizen, DialogueView.Kind.TALK, greeting(player, citizen));
        EnderVoices.greet(mob);
    }

    private static boolean isWilling(ServerPlayer player, Mob mob, Citizen citizen) {
        if (mob.getTarget() != null || mob instanceof Piglin piglin && PiglinRelations.isAngryAt(piglin, player)) {
            return false;
        }
        // Elders, and captives who need help, even speak to an enemy.
        return Reputation.level(player, citizen.civilization()) > 0 || citizen.isCaptive()
                || citizen.is(BuiltinContent.PIGLIN_ELDER) || citizen.is(BuiltinContent.ENDER_ELDER);
    }

    // ---- sentences -------------------------------------------------------------------------------------------------

    private static Component line(Citizen citizen, String key, Object... arguments) {
        return Component.translatable("dialogue." + citizen.civilization().key() + "." + key, arguments);
    }

    private static String variant(ServerPlayer player, String key) {
        return key + "." + player.getRandom().nextInt(VARIANTS);
    }

    private static List<Component> greeting(ServerPlayer player, Citizen citizen) {
        List<Component> lines = new ArrayList<>();
        if (citizen.isCaptive()) {
            return List.of(line(citizen, "captive"));
        }
        lines.add(line(citizen, variant(player, "greeting." + Reputation.level(player, citizen.civilization())),
                player.getGameProfile().getName()));
        if (CommonConfig.MEMORY_DIALOGUE.get()) {
            Component memory = memoryLine(player, citizen);
            if (memory != null) {
                lines.add(memory);
            }
        }
        return lines;
    }

    /** Own memories first, then what the whole civilization talks about. */
    private static Component memoryLine(ServerPlayer player, Citizen citizen) {
        UUID id = player.getUUID();
        for (Memory memory : List.of(Memory.RELEASED_WARRIOR, Memory.FREED_CAPTIVE, Memory.EXECUTED_WARRIOR, Memory.KILLED,
                Memory.ATTACKED, Memory.STOLE, Memory.COMPLETED_QUEST, Memory.TRADED)) {
            if (citizen.remembers(id, memory)) {
                boolean own = memory == Memory.RELEASED_WARRIOR && citizen.is(BuiltinContent.WARRIOR)
                        || memory == Memory.FREED_CAPTIVE;
                return line(citizen, (own ? "memory_own." : "memory.") + memory.id());
            }
        }
        if (citizen.isImportant()) {
            var known = CivilizationData.of(player).memories(citizen.civilization());
            for (Memory memory : List.of(Memory.KILLED, Memory.EXECUTED_WARRIOR, Memory.RELEASED_WARRIOR,
                    Memory.COMPLETED_QUEST)) {
                if (known.containsKey(memory)) {
                    return line(citizen, "rumour." + memory.id());
                }
            }
        }
        return null;
    }

    private static List<Component> smallTalk(ServerPlayer player, Citizen citizen) {
        List<Component> choices = new ArrayList<>();
        if (citizen.profession() != null) {
            String name = citizen.profession().id().getPath();
            choices.add(line(citizen, variant(player, "profession." + name)));
        }
        if (CommonConfig.GENDER_DIALOGUE.get() && citizen.gender() != Gender.NONE) {
            choices.add(line(citizen, variant(player, "gender." + citizen.gender().id())));
        }
        if (CommonConfig.RELATION_DIALOGUE.get()) {
            for (Civilization other : CivilizationsApi.civilizations()) {
                if (other != citizen.civilization() && other.enabled().getAsBoolean()) {
                    int level = Reputation.level(player, other);
                    String mood = level >= 3 ? "good" : level == 0 ? "bad" : "neutral";
                    choices.add(line(citizen, "relation." + mood, other.displayName()));
                }
            }
        }
        return List.of(choices.get(player.getRandom().nextInt(choices.size())));
    }

    // ---- options ---------------------------------------------------------------------------------------------------

    private static void send(ServerPlayer player, Mob mob, Citizen citizen, DialogueView.Kind kind, List<Component> lines) {
        CivNetwork.sendDialogue(player, new DialogueView(mob.getId(), citizen.civilization().id(), kind,
                Component.literal(citizen.name()), citizen.title(),
                Mth.floor(Reputation.get(player, citizen.civilization())), lines, options(player, mob, citizen, kind)));
    }

    private static List<DialogueView.Option> options(ServerPlayer player, Mob mob, Citizen citizen, DialogueView.Kind kind) {
        List<DialogueView.Option> options = new ArrayList<>();
        switch (kind) {
            case DUEL_OFFER -> {
                add(options, "duel_accept", true, null);
                add(options, "duel_refuse", true, null);
            }
            case DUEL_DECISION -> {
                add(options, "release", true, null);
                add(options, "execute", true, null);
            }
            case TALK -> talkOptions(options, player, mob, citizen);
        }
        return options;
    }

    private static void talkOptions(List<DialogueView.Option> options, ServerPlayer player, Mob mob, Citizen citizen) {
        double reputation = Reputation.get(player, citizen.civilization());
        if (citizen.isCaptive()) {
            add(options, "free", true, null);
            return;
        }
        if (citizen.is(BuiltinContent.PIGLIN_ELDER) || citizen.is(BuiltinContent.ENDER_ELDER)) {
            add(options, "quests", true, null);
        }
        if (citizen.civilization() == BuiltinContent.ENDERMAN) {
            int needed = CommonConfig.ENDERMAN_TRADE_REPUTATION.get();
            add(options, "eye_trade", reputation >= needed, needed(citizen, needed));
        } else {
            int needed = CommonConfig.PIGLIN_TRADE_REPUTATION.get();
            add(options, "trade", reputation >= needed, needed(citizen, needed));
        }
        if (mob instanceof Piglin piglin && citizen.is(BuiltinContent.WARRIOR)) {
            add(options, "duel", Duels.canChallenge(player, piglin, citizen),
                    Component.translatable("hint.civilizations.duel_done"));
        }
        if (citizen.is(BuiltinContent.BLACKSMITH)) {
            int cost = Crafts.repairCost(player.getMainHandItem());
            options.add(new DialogueView.Option("repair", Component.translatable("option.civilizations.repair", cost), cost > 0,
                    Component.translatable(cost > 0 ? "hint.civilizations.repair" : "hint.civilizations.repair_none")));
        }
        if (citizen.is(BuiltinContent.MINER)) {
            add(options, "ore", reputation >= 40, needed(citizen, 40));
        }
        Item gift = gift(citizen);
        options.add(new DialogueView.Option(GIFT, Component.translatable("option.civilizations.gift", giftCount(citizen),
                gift.getDescription()), player.getInventory().countItem(gift) >= giftCount(citizen) && citizen.uses(GIFT) == 0,
                Component.translatable(citizen.uses(GIFT) == 0 ? "hint.civilizations.gift" : "hint.civilizations.gift_done")));
        add(options, "chat", true, null);
    }

    private static Item gift(Citizen citizen) {
        return citizen.civilization() == BuiltinContent.ENDERMAN ? Items.ENDER_PEARL : Items.GOLD_INGOT;
    }

    private static int giftCount(Citizen citizen) {
        return citizen.civilization() == BuiltinContent.ENDERMAN ? 1 : 3;
    }

    private static Component needed(Citizen citizen, int reputation) {
        Civilization civilization = citizen.civilization();
        return Component.translatable("hint.civilizations.reputation", reputation,
                civilization.levelName(civilization.level(reputation)));
    }

    private static void add(List<DialogueView.Option> options, String action, boolean enabled, Component hint) {
        options.add(new DialogueView.Option(action, Component.translatable("option.civilizations." + action), enabled,
                enabled || hint == null ? CommonComponents.EMPTY : hint));
    }

    // ---- answers ---------------------------------------------------------------------------------------------------

    /** The client only names an action; whether it is possible right now is decided here again. */
    public static void choose(ServerPlayer player, int entityId, String action) {
        if (action.equals("close")) {
            if (!(player.containerMenu instanceof TradeMenu)) {
                Attention.release(player);
            }
            return;
        }
        Entity entity = player.level().getEntity(entityId);
        Citizen citizen = entity == null ? null : Citizen.active(entity);
        if (citizen == null || !(entity instanceof Mob mob) || !mob.isAlive() || player.isSpectator() || !player.isAlive()
                || player.distanceTo(mob) > TALK_RANGE) {
            return;
        }
        Duels.Duel duel = Duels.ofWarrior(mob);
        if (action.equals("release") || action.equals("execute")) {
            if (duel != null && duel == Duels.of(player) && duel.isWon()) {
                if (action.equals("release")) {
                    Duels.release(player, duel);
                } else {
                    Duels.execute(player, duel);
                }
            }
            return;
        }
        if (duel != null || !isWilling(player, mob, citizen)) {
            return;
        }
        if (action.equals("duel_accept")) {
            if (mob instanceof Piglin piglin && Duels.canChallenge(player, piglin, citizen)) {
                Attention.release(player);
                Duels.start(player, piglin);
            }
        } else if (action.equals("duel_refuse")) {
            send(player, mob, citizen, DialogueView.Kind.TALK, List.of(line(citizen, "duel_refused")));
        } else if (options(player, mob, citizen, DialogueView.Kind.TALK).stream()
                .anyMatch(option -> option.enabled() && option.action().equals(action))) {
            perform(player, mob, citizen, action);
        }
    }

    private static void perform(ServerPlayer player, Mob mob, Citizen citizen, String action) {
        Component answer = null;
        switch (action) {
            case "trade" -> {
                if (TradeMenu.open(player, mob, false)) {
                    EnderVoices.say(mob, EnderVoices.Kind.IDLE);
                }
            }
            case "eye_trade" -> answer = line(citizen, "eye_trade");
            case "quests" -> {
                CivNetwork.sendQuestBoard(player, mob, citizen);
                EnderVoices.say(mob, EnderVoices.Kind.IDLE);
            }
            case "duel" -> send(player, mob, citizen, DialogueView.Kind.DUEL_OFFER,
                    List.of(line(citizen, variant(player, "duel_offer"))));
            case "free" -> {
                Duels.free(player, (Piglin) mob, citizen);
                answer = line(citizen, "freed");
            }
            case "repair" -> answer = Crafts.repair(player) ? line(citizen, "repaired") : line(citizen, "repair_poor");
            case "ore" -> answer = Crafts.findOre(player, mob, citizen);
            case GIFT -> {
                player.getInventory().clearOrCountMatchingItems(stack -> stack.is(gift(citizen)), giftCount(citizen),
                        player.inventoryMenu.getCraftSlots());
                citizen.use(GIFT);
                Reputation.add(player, citizen.civilization(), 1.0);
                answer = line(citizen, "gift_thanks");
            }
            case "chat" -> {
                send(player, mob, citizen, DialogueView.Kind.TALK, smallTalk(player, citizen));
                EnderVoices.say(mob, EnderVoices.Kind.IDLE);
            }
            default -> {
            }
        }
        if (answer != null) {
            send(player, mob, citizen, DialogueView.Kind.TALK, List.of(answer));
            EnderVoices.say(mob, EnderVoices.Kind.IDLE);
        }
    }

    /** @param action accept, complete or abandon */
    public static void chooseQuest(ServerPlayer player, int entityId, ResourceLocation quest, String action) {
        if (action.equals("abandon")) {
            QuestService.abandon(player, quest);
        }
        Entity entity = player.level().getEntity(entityId);
        Citizen citizen = entity == null ? null : Citizen.active(entity);
        if (citizen == null || !(entity instanceof Mob mob) || !mob.isAlive() || player.isSpectator() || !player.isAlive()
                || player.distanceTo(mob) > TALK_RANGE || !isWilling(player, mob, citizen)) {
            return;
        }
        if (action.equals("accept")) {
            QuestService.accept(player, mob, quest);
        } else if (action.equals("complete")) {
            QuestService.complete(player, mob, quest);
        }
        CivNetwork.sendQuestBoard(player, mob, citizen);
    }
}
