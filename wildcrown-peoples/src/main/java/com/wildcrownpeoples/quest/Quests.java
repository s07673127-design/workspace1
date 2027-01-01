package com.wildcrownpeoples.quest;

import com.wildcrownpeoples.Talk;
import com.wildcrownpeoples.entity.Member;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** One quest at a time per player; it is kept in the data of the player and survives death. */
public final class Quests {
    private static final String KEY = "WildcrownPeoplesQuest";

    private Quests() {
    }

    private static CompoundTag data(Player player) {
        CompoundTag all = player.getPersistentData();
        if (!all.contains(Player.PERSISTED_NBT_TAG)) {
            all.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        CompoundTag kept = all.getCompound(Player.PERSISTED_NBT_TAG);
        if (!kept.contains(KEY)) {
            kept.put(KEY, new CompoundTag());
        }
        return kept.getCompound(KEY);
    }

    @Nullable
    public static Quest current(Player player) {
        String name = data(player).getString("Quest");
        for (Quest quest : Quest.values()) {
            if (quest.name().equals(name)) {
                return quest;
            }
        }
        return null;
    }

    public static void give(Player player, @Nullable Quest quest) {
        CompoundTag data = data(player);
        data.putString("Quest", quest == null ? "" : quest.name());
        data.putInt("Done", 0);
    }

    public static boolean fits(Quest quest, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (quest.things.startsWith("#")) {
            return stack.is(TagKey.create(Registries.ITEM, new ResourceLocation(quest.things.substring(1))));
        }
        return stack.getItemHolder().is(new ResourceLocation(quest.things));
    }

    public static int done(Player player, Quest quest) {
        if (quest.kind != Quest.Kind.BRING) {
            return Math.min(quest.count, data(player).getInt("Done"));
        }
        int found = 0;
        for (ItemStack stack : player.getInventory().items) {
            if (fits(quest, stack)) {
                found += stack.getCount();
            }
        }
        return Math.min(quest.count, found);
    }

    /** One step of a quest that is not about bringing things. */
    static void progress(ServerPlayer player, Quest.Kind kind, ItemStack thing) {
        Quest quest = current(player);
        if (quest == null || quest.kind != kind || kind == Quest.Kind.PLANT && !fits(quest, thing)) {
            return;
        }
        CompoundTag data = data(player);
        int done = data.getInt("Done") + 1;
        if (done > quest.count) {
            return;
        }
        data.putInt("Done", done);
        player.displayClientMessage(Component.translatable("quest.wildcrownpeoples.progress", Component.translatable(quest.key()), done, quest.count), true);
        if (done == quest.count) {
            player.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
        }
    }

    // The talk with an elf. Answer 0 is always the friendly one.

    public static void talk(ServerPlayer player, Member elf) {
        Quest quest = current(player);
        if (quest == null) {
            quest = offer(player, elf);
            Talk.open(player, elf, Component.translatable("talk.wildcrownpeoples.elf.offer", Component.translatable(quest.key() + ".text", quest.count), quest.emeralds),
                    Component.translatable("talk.wildcrownpeoples.elf.accept"), Component.translatable("talk.wildcrownpeoples.elf.later"));
            return;
        }
        int done = done(player, quest);
        if (done >= quest.count) {
            Talk.open(player, elf, Component.translatable("talk.wildcrownpeoples.elf.finished", Component.translatable(quest.key())),
                    Component.translatable(quest.kind == Quest.Kind.BRING ? "talk.wildcrownpeoples.elf.hand_over" : "talk.wildcrownpeoples.elf.reward"),
                    Component.translatable("talk.wildcrownpeoples.elf.later"));
        } else {
            Talk.open(player, elf, Component.translatable("talk.wildcrownpeoples.elf.open", Component.translatable(quest.key() + ".text", quest.count), done, quest.count),
                    Component.translatable("talk.wildcrownpeoples.elf.go_on"), Component.translatable("talk.wildcrownpeoples.elf.give_up"));
        }
    }

    /** The same elf asks for the same thing for a day of the game, so that the window and the answer agree. */
    public static Quest offer(Player player, Member elf) {
        long seed = elf.getUUID().getLeastSignificantBits() ^ player.level().getDayTime() / 24000L * 31L ^ data(player).getInt("Finished") * 7919L;
        return Quest.values()[RandomSource.create(seed).nextInt(Quest.values().length)];
    }

    public static void answer(ServerPlayer player, Member elf, int number) {
        if (elf.getTarget() != null) {
            return;
        }
        Quest quest = current(player);
        if (quest == null) {
            if (number == 0) {
                give(player, offer(player, elf));
                Talk.say(player, elf, "thanks");
            }
            return;
        }
        if (done(player, quest) >= quest.count) {
            if (number == 0) {
                finish(player, elf, quest);
            }
        } else if (number == 1) {
            give(player, null);
            Talk.say(player, elf, "pity");
        }
    }

    private static void finish(ServerPlayer player, Member elf, Quest quest) {
        if (quest.kind == Quest.Kind.BRING) {
            int left = quest.count;
            for (ItemStack stack : player.getInventory().items) {
                if (left > 0 && fits(quest, stack)) {
                    int taken = Math.min(left, stack.getCount());
                    stack.shrink(taken);
                    left -= taken;
                }
            }
        }
        give(player, null);
        data(player).putInt("Finished", data(player).getInt("Finished") + 1);
        hand(player, new ItemStack(Items.EMERALD, quest.emeralds));
        hand(player, present(player.getRandom()));
        player.giveExperiencePoints(20 + quest.emeralds * 4);
        player.containerMenu.broadcastChanges();
        Talk.say(player, elf, "done");
        elf.level().broadcastEntityEvent(elf, (byte) 18);
        elf.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.2F);
    }

    private static ItemStack present(RandomSource random) {
        ItemLike thing = List.of(Items.GOLDEN_APPLE, Items.GOLDEN_CARROT, Items.GLOW_BERRIES, Items.SPECTRAL_ARROW, Items.BOW, Items.EXPERIENCE_BOTTLE)
                .get(random.nextInt(6));
        ItemStack stack = new ItemStack(thing, thing == Items.SPECTRAL_ARROW ? 12 : thing == Items.GLOW_BERRIES ? 8 : thing == Items.BOW || thing == Items.GOLDEN_APPLE ? 1 : 4);
        return thing == Items.BOW ? EnchantmentHelper.enchantItem(random, stack, 20, false) : stack;
    }

    private static void hand(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
