package com.collidingplanets.client;

import com.collidingplanets.CollidingPlanets;
import com.collidingplanets.client.sound.SkySounds;
import com.collidingplanets.config.ClientConfig;
import com.collidingplanets.event.ActiveEvent;
import com.collidingplanets.event.CosmicEvent;
import com.collidingplanets.network.SkyState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** What the server said about the sky, carried on between its messages. */
@Mod.EventBusSubscriber(modid = CollidingPlanets.ID, value = Dist.CLIENT)
public final class ClientSky {
    private static final List<ActiveEvent> EVENTS = new ArrayList<>();
    private static boolean known;
    private static boolean clockRuns;
    private static double elapsed;
    private static double shown;
    private static int finaleAge = -1;
    private static int finaleLength = 1;
    private static long ticks;

    private ClientSky() {
    }

    public static void receive(SkyState state) {
        if (!known || Math.abs(state.elapsed() - shown) > 24000.0 * 3) {
            shown = state.elapsed();
        }
        known = true;
        elapsed = state.elapsed();
        clockRuns = state.clockRuns();
        finaleAge = state.finaleAge();
        finaleLength = Math.max(1, state.finaleLength());
        EVENTS.clear();
        EVENTS.addAll(state.events());
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.level == null || minecraft.isPaused() || !known) {
            return;
        }
        ticks++;
        if (clockRuns) {
            elapsed++;
        }
        // After a slept night the planets glide to their new places instead of jumping.
        shown += (elapsed - shown) * 0.08;
        if (Math.abs(elapsed - shown) < 2.0) {
            shown = elapsed;
        }
        EVENTS.replaceAll(e -> e.older(1));
        EVENTS.removeIf(ActiveEvent::isOver);
        if (finaleAge >= 0 && finaleAge < finaleLength) {
            finaleAge++;
        }
        SkySounds.tick();
        DustAround.tick(minecraft);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        known = false;
        EVENTS.clear();
        finaleAge = -1;
        SkySounds.reset();
    }

    /** Whether the planets belong into the sky of this dimension. */
    public static boolean isShownIn(ClientLevel level) {
        return known && level != null && ClientConfig.DIMENSIONS.get().contains(level.dimension().location().toString());
    }

    static double elapsed(float partialTick) {
        return shown + (clockRuns && shown == elapsed ? partialTick : 0.0);
    }

    static double seconds(float partialTick) {
        return (ticks + partialTick) / 20.0;
    }

    /** -1 before the collision, 0 to 1 during it, 1 for ever after it. */
    public static double finale(float partialTick) {
        return finaleAge < 0 ? -1.0 : Math.min(1.0, (finaleAge + (finaleAge < finaleLength ? partialTick : 0.0)) / finaleLength);
    }

    /** Length of the collision. */
    static double finaleSeconds() {
        return finaleLength / 20.0;
    }

    public static ActiveEvent find(CosmicEvent event) {
        for (ActiveEvent e : EVENTS) {
            if (e.event() == event) {
                return e;
            }
        }
        return null;
    }
}
