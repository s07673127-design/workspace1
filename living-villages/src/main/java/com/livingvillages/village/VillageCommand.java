package com.livingvillages.village;

import com.livingvillages.work.Job;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;

/** "/livingvillages status": shows what the village around you is doing. */
public final class VillageCommand {
    private VillageCommand() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("livingvillages").requires(s -> s.hasPermission(2))
                .then(Commands.literal("status").executes(VillageCommand::status)));
    }

    private static int status(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        Village v = VillageData.get(source.getLevel()).at(BlockPos.containing(source.getPosition()), 32);
        if (v == null) {
            source.sendFailure(Component.translatable("livingvillages.status.none"));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("livingvillages.status.village", v.center().toShortString(), v.places().size()), false);
        source.sendSuccess(() -> Component.translatable("livingvillages.status.supplies", v.supplies().blocks(), v.supplies().torches(), v.supplies().iron()), false);
        source.sendSuccess(() -> Component.translatable("livingvillages.status.damage", v.damageCount(),
                v.wall().length() == 0 ? 0 : v.wall().cursor() * 100 / v.wall().length()), false);
        for (Job job : v.jobs().values()) {
            if (job.isRunning()) {
                source.sendSuccess(() -> Component.translatable("livingvillages.status.job", job.workerName(),
                        Component.translatable("livingvillages.role." + job.role().key())), false);
            }
        }
        return 1;
    }
}
