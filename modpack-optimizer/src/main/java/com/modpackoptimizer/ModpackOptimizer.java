package com.modpackoptimizer;

import com.modpackoptimizer.fix.GraphicsLoad;
import com.modpackoptimizer.fix.InstantDeath;
import com.modpackoptimizer.fix.NestedJars;
import com.modpackoptimizer.fix.PictureAfterFreeze;
import com.modpackoptimizer.fix.PictureGuard;
import com.modpackoptimizer.fix.PictureKey;
import com.modpackoptimizer.fix.SpareMemory;
import com.modpackoptimizer.fix.TidyUp;
import com.modpackoptimizer.fix.StateAnswers;
import com.modpackoptimizer.fix.ThreadOrder;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ModpackOptimizer.ID)
public final class ModpackOptimizer {
    public static final String ID = "modpackoptimizer";
    public static final Logger LOG = LoggerFactory.getLogger("Modpack Optimizer");

    private static boolean movedJars;

    public ModpackOptimizer() {
        // Nothing is sent over the network: a client with the mod may join a server without it, and the reverse.
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> IExtensionPoint.DisplayTest.IGNORESERVERONLY, (version, network) -> true));
        SpareMemory.giveBack(Settings.SPARE_MEMORY);
        if (Settings.INSTANT_DEATH && ModList.get().isLoaded("kih")) {
            MinecraftForge.EVENT_BUS.register(new InstantDeath());
        }
        if (Settings.THREAD_ORDER) {
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
                if (event.phase == TickEvent.Phase.END) {
                    ThreadOrder.tick();
                }
            });
        }
        if (Settings.PICTURE && FMLEnvironment.dist.isClient()) {
            Client.keepPicture();
        }
        if (Settings.GRAPHICS_LOAD && FMLEnvironment.dist.isClient()) {
            Client.spareGraphics();
        }
        if (Settings.TIDY_UP && FMLEnvironment.dist.isClient()) {
            Client.tidyUp();
        }
        MinecraftForge.EVENT_BUS.addListener((TagsUpdatedEvent event) -> StateAnswers.forgetAll());
        MinecraftForge.EVENT_BUS.addListener((TickEvent.ServerTickEvent event) -> {
            // most classes are only loaded, and fixed, once a world runs
            if (event.phase == TickEvent.Phase.END && event.getServer().getTickCount() == 600) {
                LOG.info("Active fixes: {}", OptimizerPlugin.active());
                if (Settings.NESTED_JARS && !movedJars) {
                    movedJars = true;
                    NestedJars.start();
                }
            }
        });
    }

    /** Apart, so that a server never loads it. */
    private static final class Client {
        private static void tidyUp() {
            TidyUp.register();
        }

        private static void spareGraphics() {
            MinecraftForge.EVENT_BUS.addListener(GraphicsLoad::onStage);
            MinecraftForge.EVENT_BUS.addListener((TickEvent.RenderTickEvent event) -> {
                if (event.phase == TickEvent.Phase.END) {
                    GraphicsLoad.afterFrame();
                } else {
                    GraphicsLoad.beforeFrame();
                }
            });
        }

        private static void keepPicture() {
            PictureAfterFreeze window = new PictureAfterFreeze();
            MinecraftForge.EVENT_BUS.addListener(window::onTick);
            MinecraftForge.EVENT_BUS.addListener(new PictureKey(window)::onKey);
            MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (TickEvent.RenderTickEvent event) -> {
                if (event.phase == TickEvent.Phase.START) {
                    PictureGuard.beforeFrame();
                }
            });
            FMLJavaModLoadingContext.get().getModEventBus().addListener((RegisterKeyMappingsEvent event) -> event.register(PictureKey.KEY));
        }
    }
}
