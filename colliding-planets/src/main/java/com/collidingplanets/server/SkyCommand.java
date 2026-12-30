package com.collidingplanets.server;

import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.event.EventPicker;
import com.collidingplanets.sky.Countdown;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.stream.Stream;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** /planets - shows the countdown to everybody and lets operators direct the sky. */
final class SkyCommand {
    private static final SimpleCommandExceptionType UNKNOWN =
            new SimpleCommandExceptionType(Component.translatable("commands.collidingplanets.unknown_event"));

    private SkyCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(literal("planets")
                .then(literal("status").executes(SkyCommand::status))
                .then(literal("day").requires(s -> s.hasPermission(2))
                        .then(argument("day", IntegerArgumentType.integer(1, Countdown.DAYS)).executes(SkyCommand::day)))
                .then(literal("finale").requires(s -> s.hasPermission(2)).executes(SkyCommand::finale))
                .then(literal("pause").requires(s -> s.hasPermission(2)).executes(c -> pause(c, true)))
                .then(literal("resume").requires(s -> s.hasPermission(2)).executes(c -> pause(c, false)))
                .then(literal("event").requires(s -> s.hasPermission(2))
                        .then(literal("start").then(argument("event", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(names(), b))
                                .executes(c -> start(c, 0))
                                .then(argument("seconds", IntegerArgumentType.integer(5, 24000))
                                        .executes(c -> start(c, IntegerArgumentType.getInteger(c, "seconds"))))))
                        .then(literal("stop").then(argument("event", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(Stream.concat(Stream.of("all"), names()), b))
                                .executes(SkyCommand::stop)))));
    }

    private static Stream<String> names() {
        return Arrays.stream(CosmicEvent.values()).map(CosmicEvent::id);
    }

    private static CosmicEvent event(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return CosmicEvent.byId(StringArgumentType.getString(c, "event")).orElseThrow(UNKNOWN::create);
    }

    private static int status(CommandContext<CommandSourceStack> c) {
        SkyData data = SkyData.get(c.getSource().getServer());
        String key = data.isOver() ? "over" : data.isFinaleRunning() ? "finale" : data.isPaused() ? "paused" : "day";
        int day = Countdown.day(data.elapsed());
        c.getSource().sendSuccess(() -> Component.translatable("commands.collidingplanets.status." + key, day,
                Countdown.DAYS - day), false);
        if (!data.active().isEmpty()) {
            Component events = data.active().stream().map(a -> name(a.event())).reduce((a, b) -> a.copy().append(", ").append(b))
                    .orElseThrow();
            c.getSource().sendSuccess(() -> Component.translatable("commands.collidingplanets.status.events", events), false);
        }
        return day;
    }

    private static int day(CommandContext<CommandSourceStack> c) {
        int day = IntegerArgumentType.getInteger(c, "day");
        var server = c.getSource().getServer();
        SkyData.get(server).setDay(day, server.overworld().getDayTime());
        return done(c, Component.translatable("commands.collidingplanets.day", day));
    }

    private static int finale(CommandContext<CommandSourceStack> c) {
        SkyData.get(c.getSource().getServer()).startFinale();
        return done(c, Component.translatable("commands.collidingplanets.finale"));
    }

    private static int pause(CommandContext<CommandSourceStack> c, boolean paused) {
        SkyData.get(c.getSource().getServer()).setPaused(paused);
        return done(c, Component.translatable("commands.collidingplanets." + (paused ? "paused" : "resumed")));
    }

    private static int start(CommandContext<CommandSourceStack> c, int seconds) throws CommandSyntaxException {
        CosmicEvent event = event(c);
        ActiveEvent created = EventPicker.create(event, c.getSource().getLevel().getRandom());
        SkyData.get(c.getSource().getServer())
                .start(seconds == 0 ? created : new ActiveEvent(event, created.seed(), 0, seconds * 20));
        return done(c, Component.translatable("commands.collidingplanets.event.start", name(event)));
    }

    private static int stop(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        CosmicEvent event = "all".equals(StringArgumentType.getString(c, "event")) ? null : event(c);
        int count = SkyData.get(c.getSource().getServer()).stop(event);
        done(c, Component.translatable("commands.collidingplanets.event.stop", count));
        return count;
    }

    private static Component name(CosmicEvent event) {
        return Component.translatable("event.collidingplanets." + event.id());
    }

    private static int done(CommandContext<CommandSourceStack> c, Component message) {
        SkyDirector.sendToAll(c.getSource().getServer());
        c.getSource().sendSuccess(() -> message, true);
        return 1;
    }
}
