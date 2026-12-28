package com.civilizations.reputation;

import com.civilizations.api.Civilization;
import com.civilizations.api.ReputationChangeEvent;
import com.civilizations.citizen.Memory;
import com.civilizations.config.CommonConfig;
import com.civilizations.data.CivilizationData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.common.MinecraftForge;

import java.util.Locale;

public final class Reputation {
    private Reputation() {
    }

    public static double get(ServerPlayer player, Civilization civilization) {
        return CivilizationData.of(player).reputation(civilization);
    }

    public static int level(ServerPlayer player, Civilization civilization) {
        return civilization.level(get(player, civilization));
    }

    public static void add(ServerPlayer player, Civilization civilization, double amount) {
        if (amount == 0.0 || !civilization.enabled().getAsBoolean()) {
            return;
        }
        double before = get(player, civilization);
        ReputationChangeEvent event = new ReputationChangeEvent(player, civilization, before,
                amount * (amount > 0.0 ? CommonConfig.GAIN.get() : CommonConfig.LOSS.get()));
        if (MinecraftForge.EVENT_BUS.post(event)) {
            return;
        }
        double after = Mth.clamp(before + event.getAmount(), 0.0, Civilization.MAX_REPUTATION);
        if (after == before) {
            return;
        }
        CivilizationData.get(player.server).setReputation(player.getUUID(), civilization, after);
        double change = after - before;
        player.displayClientMessage(Component.translatable("message.civilizations.reputation",
                String.format(Locale.ROOT, "%+.1f", change), civilization.displayName(), Mth.floor(after))
                .withStyle(change > 0.0 ? ChatFormatting.GREEN : ChatFormatting.RED), true);
        int level = civilization.level(after);
        if (level != civilization.level(before)) {
            player.sendSystemMessage(Component.translatable("message.civilizations.level", civilization.displayName(),
                    civilization.levelName(level)).withStyle(change > 0.0 ? ChatFormatting.GOLD : ChatFormatting.RED));
        }
    }

    public static void remember(ServerPlayer player, Civilization civilization, Memory memory) {
        CivilizationData.get(player.server).remember(player.getUUID(), civilization, memory);
    }
}
