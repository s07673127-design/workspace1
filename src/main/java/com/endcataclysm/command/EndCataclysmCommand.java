package com.endcataclysm.command;

import com.endcataclysm.config.CommonConfig;
import com.endcataclysm.event.ActiveEndEvent;
import com.endcataclysm.event.EndEventManager;
import com.endcataclysm.event.EndEventType;
import com.endcataclysm.event.QuakeSeverity;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.List;

/** {@code /endcataclysm start|stop|status}, for operators. It always acts on The End, wherever it is run. */
public final class EndCataclysmCommand {
    private static final SimpleCommandExceptionType NO_END =
            new SimpleCommandExceptionType(Component.translatable("commands.endcataclysm.no_end"));
    private static final SimpleCommandExceptionType DISABLED =
            new SimpleCommandExceptionType(Component.translatable("commands.endcataclysm.disabled"));
    private static final int MAX_SECONDS = 7200;

    private EndCataclysmCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> start = Commands.literal("start");
        LiteralArgumentBuilder<CommandSourceStack> stop = Commands.literal("stop")
                .executes(ctx -> stop(ctx.getSource(), null));
        for (EndEventType type : EndEventType.values()) {
            start.then(type == EndEventType.END_QUAKE ? quakeNode() : eventNode(type));
            stop.then(Commands.literal(type.id()).executes(ctx -> stop(ctx.getSource(), type)));
        }
        dispatcher.register(Commands.literal("endcataclysm")
                .requires(source -> source.hasPermission(2))
                .then(start)
                .then(stop)
                .then(Commands.literal("status").executes(ctx -> status(ctx.getSource()))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> eventNode(EndEventType type) {
        return Commands.literal(type.id())
                .executes(ctx -> start(ctx.getSource(), type, 0, null))
                .then(Commands.argument("seconds", IntegerArgumentType.integer(5, MAX_SECONDS))
                        .executes(ctx -> start(ctx.getSource(), type,
                                IntegerArgumentType.getInteger(ctx, "seconds"), null)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> quakeNode() {
        LiteralArgumentBuilder<CommandSourceStack> node = eventNode(EndEventType.END_QUAKE);
        for (QuakeSeverity severity : QuakeSeverity.values()) {
            node.then(Commands.literal(severity.id())
                    .executes(ctx -> start(ctx.getSource(), EndEventType.END_QUAKE, 0, severity))
                    .then(Commands.argument("seconds", IntegerArgumentType.integer(5, MAX_SECONDS))
                            .executes(ctx -> start(ctx.getSource(), EndEventType.END_QUAKE,
                                    IntegerArgumentType.getInteger(ctx, "seconds"), severity))));
        }
        return node;
    }

    private static int start(CommandSourceStack source, EndEventType type, int seconds, QuakeSeverity severity)
            throws CommandSyntaxException {
        if (!CommonConfig.settings(type).enabled().get()) {
            throw DISABLED.create();
        }
        ServerLevel end = end(source);
        int ticks = seconds > 0 ? seconds * 20 : EndEventManager.randomDuration(type, end.getRandom());
        QuakeSeverity chosen = severity != null ? severity : EndEventManager.randomSeverity(type, end.getRandom());
        ActiveEndEvent event = EndEventManager.get(end).start(end, type, ticks, chosen);
        source.sendSuccess(() -> Component.translatable("commands.endcataclysm.started",
                describe(event), event.duration() / 20), true);
        return 1;
    }

    private static int stop(CommandSourceStack source, EndEventType type) throws CommandSyntaxException {
        ServerLevel end = end(source);
        int stopped = EndEventManager.get(end).stop(end, type);
        source.sendSuccess(() -> Component.translatable("commands.endcataclysm.stopped", stopped), true);
        return stopped;
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerLevel end = end(source);
        List<ActiveEndEvent> events = EndEventManager.get(end).activeEvents();
        if (events.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.endcataclysm.status.none"), false);
        }
        for (ActiveEndEvent event : events) {
            long remaining = (event.endTime() - end.getGameTime()) / 20;
            source.sendSuccess(() -> Component.translatable("commands.endcataclysm.status.active",
                    describe(event), remaining), false);
        }
        return events.size();
    }

    private static Component describe(ActiveEndEvent event) {
        Component name = Component.translatable(event.type().translationKey());
        return event.type() != EndEventType.END_QUAKE ? name : Component.translatable(
                "commands.endcataclysm.quake", name,
                Component.translatable("severity.endcataclysm." + event.quakeSeverity().id()));
    }

    private static ServerLevel end(CommandSourceStack source) throws CommandSyntaxException {
        ServerLevel end = source.getServer().getLevel(Level.END);
        if (end == null) {
            throw NO_END.create();
        }
        return end;
    }
}
