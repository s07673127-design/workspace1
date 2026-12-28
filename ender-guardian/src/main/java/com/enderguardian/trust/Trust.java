package com.enderguardian.trust;

import com.enderguardian.config.ServerConfig;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.network.GuardianNetwork;
import com.enderguardian.voice.Voice;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The only place that changes trust. */
public final class Trust {
    private Trust() {
    }

    public static TrustLevel level(ServerPlayer player) {
        return GuardianData.of(player).level();
    }

    public static void change(ServerPlayer player, int points) {
        int scaled = points > 0 ? (int) Math.max(1, Math.round(points * ServerConfig.TRUST_FACTOR.get())) : points;
        set(player, GuardianData.of(player).trust() + scaled, true);
    }

    public static void set(ServerPlayer player, int points, boolean announce) {
        PlayerRecord record = GuardianData.of(player);
        TrustLevel before = record.level();
        int change = record.setTrust(points);
        TrustLevel after = record.level();
        if (after.atLeast(TrustLevel.TRUSTED)) {
            record.setFlag(PlayerRecord.KNOWS_NAME);
        }
        GuardianData.changed(player);
        if (announce && change != 0) {
            player.displayClientMessage(Component.translatable("message.enderguardian.trust_" + (change > 0 ? "up" : "down"), change,
                    after.title()).withStyle(change > 0 ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED), true);
        }
        if (after != before) {
            if (announce && after.ordinal() > before.ordinal()) {
                Voice.queue(player, "level_" + after.ordinal());
                GuardianNetwork.sendLevelUp(player, after);
            } else if (announce) {
                Voice.queue(player, "level_down");
            }
            if (!after.atLeast(TrustLevel.ALLY)) {
                record.clearFlag(PlayerRecord.ESCORT);
            }
        }
        GuardianNetwork.syncProfile(player);
    }
}
