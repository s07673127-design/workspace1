package com.civilizations;

import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.data.CivilizationData;
import com.civilizations.quest.QuestManager;
import com.civilizations.reputation.Reputation;
import com.civilizations.trade.TradeManager;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Data packs and the administration command {@code /civilizations reputation <player> <civilization> [value]}. */
@Mod.EventBusSubscriber(modid = Civilizations.MOD_ID)
public final class ServerEvents {
    private static final SimpleCommandExceptionType UNKNOWN =
            new SimpleCommandExceptionType(Component.translatable("command.civilizations.unknown"));

    private ServerEvents() {
    }

    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent event) {
        event.addListener(new TradeManager());
        event.addListener(new QuestManager());
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Civilizations.MOD_ID).requires(source -> source.hasPermission(2))
                .then(Commands.literal("reputation").then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("civilization", ResourceLocationArgument.id())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                        CivilizationsApi.civilizations().stream().map(Civilization::id), builder))
                                .executes(ServerEvents::show)
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0, Civilization.MAX_REPUTATION))
                                        .executes(context -> {
                                            CivilizationData.get(context.getSource().getServer()).setReputation(
                                                    EntityArgument.getPlayer(context, "player").getUUID(), civilization(context),
                                                    DoubleArgumentType.getDouble(context, "value"));
                                            return show(context);
                                        }))))));
    }

    private static Civilization civilization(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Civilization civilization = CivilizationsApi.civilization(ResourceLocationArgument.getId(context, "civilization"));
        if (civilization == null) {
            throw UNKNOWN.create();
        }
        return civilization;
    }

    private static int show(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(context, "player");
        Civilization civilization = civilization(context);
        double value = Reputation.get(player, civilization);
        context.getSource().sendSuccess(() -> Component.translatable("command.civilizations.reputation",
                player.getDisplayName(), civilization.displayName(), Mth.floor(value),
                civilization.levelName(civilization.level(value))), true);
        return Mth.floor(value);
    }
}
