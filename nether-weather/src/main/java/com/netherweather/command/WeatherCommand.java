package com.netherweather.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.netherweather.weather.NetherWeatherManager;
import com.netherweather.weather.WeatherStage;
import com.netherweather.weather.WeatherZone;
import com.netherweather.weather.ZoneWeather;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** {@code /netherweather set <zone|all> <stage> [seconds]} and {@code /netherweather status}, for operators. */
public final class WeatherCommand {
    private static final SimpleCommandExceptionType NO_NETHER =
            new SimpleCommandExceptionType(Component.translatable("commands.netherweather.no_nether"));

    private WeatherCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        LiteralArgumentBuilder<CommandSourceStack> set = Commands.literal("set");
        set.then(stages(Commands.literal("all"), null));
        for (WeatherZone zone : WeatherZone.values()) {
            set.then(stages(Commands.literal(zone.id()), zone));
        }
        dispatcher.register(Commands.literal("netherweather").requires(source -> source.hasPermission(2))
                .then(set).then(Commands.literal("status").executes(ctx -> status(ctx.getSource()))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> stages(
            LiteralArgumentBuilder<CommandSourceStack> node, WeatherZone zone) {
        for (WeatherStage stage : WeatherStage.values()) {
            node.then(Commands.literal(stage.id()).executes(ctx -> set(ctx.getSource(), zone, stage, 0))
                    .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 14400)).executes(ctx ->
                            set(ctx.getSource(), zone, stage, IntegerArgumentType.getInteger(ctx, "seconds")))));
        }
        return node;
    }

    private static int set(CommandSourceStack source, WeatherZone zone, WeatherStage stage, int seconds)
            throws CommandSyntaxException {
        ServerLevel nether = nether(source);
        int changed = 0;
        for (WeatherZone candidate : WeatherZone.values()) {
            if (zone == null || candidate == zone) {
                NetherWeatherManager.get(nether).set(nether, candidate, stage, seconds * 20);
                source.sendSuccess(() -> Component.translatable("commands.netherweather.set", name(candidate),
                        stage(stage)), true);
                changed++;
            }
        }
        return changed;
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerLevel nether = nether(source);
        long now = nether.getGameTime();
        for (WeatherZone zone : WeatherZone.values()) {
            ZoneWeather weather = NetherWeatherManager.get(nether).weather(zone);
            source.sendSuccess(() -> Component.translatable("commands.netherweather.status", name(zone),
                    stage(weather.stage()), Math.round(weather.intensity(now) * 100.0F),
                    (weather.start() + weather.duration() - now) / 20), false);
        }
        return WeatherZone.COUNT;
    }

    private static Component name(WeatherZone zone) {
        return Component.translatable("zone.netherweather." + zone.id());
    }

    private static Component stage(WeatherStage stage) {
        return Component.translatable("stage.netherweather." + stage.id());
    }

    private static ServerLevel nether(CommandSourceStack source) throws CommandSyntaxException {
        ServerLevel nether = source.getServer().getLevel(Level.NETHER);
        if (nether == null) {
            throw NO_NETHER.create();
        }
        return nether;
    }
}
