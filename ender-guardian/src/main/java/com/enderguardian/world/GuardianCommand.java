package com.enderguardian.world;

import com.enderguardian.EnderGuardian;
import com.enderguardian.data.GuardianData;
import com.enderguardian.data.PlayerRecord;
import com.enderguardian.data.WorldMode;
import com.enderguardian.dialogue.DialogueService;
import com.enderguardian.trust.Trust;
import com.enderguardian.trust.TrustLevel;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** {@code /enderguardian}: for administrators and for trying things out. */
@Mod.EventBusSubscriber(modid = EnderGuardian.MOD_ID)
public final class GuardianCommand {
    private GuardianCommand() {
    }

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("enderguardian").requires(source -> source.hasPermission(2))
                .then(Commands.literal("trust").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("points", IntegerArgumentType.integer(0, TrustLevel.MAX)).executes(context -> {
                            ServerPlayer player = EntityArgument.getPlayer(context, "player");
                            DialogueService.makePeace(player);
                            Trust.set(player, IntegerArgumentType.getInteger(context, "points"), true);
                            context.getSource().sendSuccess(() -> Component.translatable("command.enderguardian.trust", player.getDisplayName(),
                                    GuardianData.of(player).trust()), true);
                            return 1;
                        }))))
                .then(Commands.literal("fulltrust").executes(context -> fullTrust(context.getSource(), context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> fullTrust(context.getSource(), EntityArgument.getPlayer(context, "player")))))
                .then(Commands.literal("forget").then(Commands.argument("player", EntityArgument.player()).executes(context -> {
                    ServerPlayer player = EntityArgument.getPlayer(context, "player");
                    PlayerRecord record = GuardianData.of(player);
                    record.meetAgain();
                    record.clearFlag(PlayerRecord.FOUGHT);
                    Trust.set(player, 0, false);
                    DragonManager.reset(context.getSource().getServer(), WorldMode.UNDECIDED);
                    context.getSource().sendSuccess(() -> Component.translatable("command.enderguardian.mode", WorldMode.UNDECIDED.name()), true);
                    return 1;
                })))
                .then(Commands.literal("state").executes(context -> {
                    WorldMode mode = GuardianData.get(context.getSource().getServer()).mode();
                    context.getSource().sendSuccess(() -> Component.translatable("command.enderguardian.mode", mode.name()), false);
                    return mode.ordinal();
                })));
    }

    /** Friends at once: ends a war as well, so that the command always works. */
    private static int fullTrust(CommandSourceStack source, ServerPlayer player) {
        if (!GuardianData.get(source.getServer()).mode().isCalm()) {
            DragonManager.reset(source.getServer(), WorldMode.UNDECIDED);
        }
        DialogueService.makePeace(player);
        Trust.set(player, TrustLevel.MAX, true);
        source.sendSuccess(() -> Component.translatable("command.enderguardian.trust", player.getDisplayName(), GuardianData.of(player).trust()), true);
        return 1;
    }
}
