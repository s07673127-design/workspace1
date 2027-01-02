package com.modpackoptimizer;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lighter settings for a computer with few cores or little memory, written once into the game's and other mods'
 * settings files before they are read. Numbers are only ever lowered. The files as they were go to
 * config/modpackoptimizer-backup.
 */
public final class WeakPcProfile {
    private static final Logger LOG = LoggerFactory.getLogger("Modpack Optimizer");
    private static final long EIGHT_GB_AND_A_BIT = 9L << 30;

    /** One line of a settings file: its key and the value to put there. */
    record Edit(String file, String key, String value) {}

    /** Hand-held light is only made simpler, never switched on again by this. */
    private static final String FULL_LIGHT = "mode = \"REALTIME\"";

    static final List<Edit> EDITS = List.of(
            new Edit("options.txt", "renderDistance", "6"),
            new Edit("options.txt", "simulationDistance", "5"),
            new Edit("options.txt", "entityDistanceScaling", "0.75"),
            new Edit("options.txt", "maxFps", "60"),
            new Edit("options.txt", "graphicsMode", "0"),
            new Edit("options.txt", "biomeBlendRadius", "0"),
            new Edit("options.txt", "mipmapLevels", "2"),
            new Edit("options.txt", "entityShadows", "false"),
            new Edit("options.txt", "renderClouds", "\"fast\""),
            new Edit("config/embeddium-options.json", "weather_quality", "\"FAST\""),
            new Edit("config/embeddium-options.json", "leaves_quality", "\"FAST\""),
            new Edit("config/oculus.properties", "enableShaders", "false"),
            new Edit("config/streamsreflowing.properties", "terrainAccuracyLevel", "LOW"),
            new Edit("config/streamsreflowing.properties", "adaptiveGridRead", "false"),
            new Edit("config/streamsreflowing-client.properties", "particleDensity", "0.5"),
            new Edit("config/streamsreflowing-client.properties", "maxStreamParticlesPerTick", "300"),
            new Edit("config/netherweather-client.toml", "preset", "\"LOW\""),
            new Edit("config/collidingplanets-client.toml", "quality", "\"LOW\""));

    /** Second round, for effects that cost much each frame. Nothing is switched off. */
    static final List<Edit> EFFECTS = List.of(
            new Edit("config/mc2_interactivefoliage.json", "gpuDistance", "\"performance\""),
            new Edit("config/mc2_interactivefoliage.json", "weatherWindDistance", "\"performance\""),
            new Edit("config/sodiumdynamiclights-client.toml", "mode", "\"FAST\""),
            new Edit("config/particlerain/config.json", "particleAmount", "700"),
            new Edit("config/particlerain/config.json", "particleStormDensity", "1.0"),
            new Edit("config/sound_physics_remastered/soundphysics.properties", "environment_evaluation_ray_count", "16"),
            new Edit("config/sound_physics_remastered/soundphysics.properties", "environment_evaluation_ray_bounces", "3"));

    /** Fourth round: less work at a time for a weak graphics chip. */
    static final List<Edit> GRAPHICS = List.of(
            // Embeddium lets three frames wait at the chip; with one the chip is never far behind.
            new Edit("config/embeddium-options.json", "cpu_render_ahead_limit", "1"),
            new Edit("config/collidingplanets-client.toml", "quality", "\"LOW\""),
            new Edit("config/blur-client.toml", "radius", "4"));

    /** After Windows had to restart the graphics driver: less of everything that fills the screen. */
    static final List<Edit> AFTER_STOP = List.of(
            new Edit("options.txt", "renderDistance", "6"),
            new Edit("options.txt", "simulationDistance", "4"),
            new Edit("options.txt", "maxFps", "40"),
            new Edit("options.txt", "graphicsMode", "0"),
            new Edit("options.txt", "mipmapLevels", "2"),
            new Edit("options.txt", "entityShadows", "false"),
            new Edit("options.txt", "renderClouds", "\"fast\""),
            new Edit("config/embeddium-options.json", "cpu_render_ahead_limit", "1"),
            new Edit("config/oculus.properties", "enableShaders", "false"),
            new Edit("config/collidingplanets-client.toml", "quality", "\"LOW\""),
            new Edit("config/netherweather-client.toml", "preset", "\"LOW\""),
            new Edit("config/particlerain/config.json", "particleAmount", "400"),
            new Edit("config/blur-client.toml", "radius", "2"));

    /**
     * Third round: a third more view, now that land is made faster, for a little less distance at which mobs and plants
     * move. Only where the first round's values still stand; whoever chose others keeps them.
     */
    static int farther(Path game) {
        Path file = game.resolve("options.txt");
        try {
            String before = Files.isRegularFile(file) ? Files.readString(file) : "";
            String after = farther(before);
            if (!after.equals(before)) {
                Files.writeString(file, after);
                LOG.info("Render distance 8 and simulation distance 4 written to options.txt");
                return 1;
            }
        } catch (IOException e) {
            LOG.error("Cannot change {}", file, e);
        }
        return 0;
    }

    public static String farther(String options) {
        if (!Pattern.compile("(?m)^renderDistance:6\\s*$").matcher(options).find()) {
            return options;
        }
        return options.replaceAll("(?m)^renderDistance:6(\\s*)$", "renderDistance:8$1")
                .replaceAll("(?m)^simulationDistance:5(\\s*)$", "simulationDistance:4$1");
    }

    static void farther() {
        farther(FMLPaths.GAMEDIR.get());
    }

    /** Fifth round, for every computer: memory that other mods take for very little. Works from the next start at the latest. */
    static final List<Edit> MEMORY = List.of(
            new Edit("config/immediatelyfast.json", "font_atlas_resizing", "false"),
            new Edit("config/spark/config.json", "backgroundProfiler", "false"));
    private static final String FORGET = "mixin.perf.clear_mixin_classinfo";

    static void saveMemory() {
        saveMemory(FMLPaths.GAMEDIR.get());
    }

    static void saveMemory(Path game) {
        apply(game, MEMORY);
        Path file = game.resolve("config/modernfix-mixins.properties");
        try {
            String before = Files.isRegularFile(file) ? Files.readString(file) : "";
            if (!before.isEmpty() && !Pattern.compile("(?m)^\\s*" + Pattern.quote(FORGET) + "\\s*=").matcher(before).find()) {
                Files.writeString(file, before + (before.endsWith("\n") ? "" : "\n") + FORGET + "=true\n");
            }
        } catch (IOException e) {
            LOG.error("Cannot change {}", file, e);
        }
    }

    private WeakPcProfile() {}

    static boolean weak() {
        long memory = Long.MAX_VALUE;
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean system) {
            memory = system.getTotalMemorySize();
        }
        return Runtime.getRuntime().availableProcessors() <= 4 || memory < EIGHT_GB_AND_A_BIT;
    }

    static void apply(List<Edit> edits) {
        apply(FMLPaths.GAMEDIR.get(), edits);
    }

    static int apply(Path game, List<Edit> edits) {
        int changed = 0;
        for (String name : edits.stream().map(Edit::file).distinct().toList()) {
            Path file = game.resolve(name);
            if (!Files.isRegularFile(file)) {
                continue;
            }
            try {
                String before = Files.readString(file);
                String after = before;
                for (Edit edit : edits) {
                    if (edit.file.equals(name) && (!edit.key.equals("mode") || before.contains(FULL_LIGHT))) {
                        after = set(after, edit.key, edit.value);
                    }
                }
                if (!after.equals(before)) {
                    Path backup = game.resolve("config/modpackoptimizer-backup").resolve(name.replace("config/", ""));
                    Files.createDirectories(backup.getParent());
                    Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
                    Files.writeString(file, after);
                    changed++;
                }
            } catch (IOException e) {
                LOG.error("Cannot change {}", file, e);
            }
        }
        LOG.info("Lighter settings for this computer written to {} files; the old ones are in config/modpackoptimizer-backup", changed);
        return changed;
    }

    /** Works for key:value, key=value, key = value and "key": value, the first of each. */
    public static String set(String text, String key, String value) {
        Matcher line = Pattern.compile("(?m)^(\\s*\"?" + Pattern.quote(key) + "\"?\\s*[:=]\\s*)([^,\\r\\n]*)").matcher(text);
        if (!line.find()) {
            return text;
        }
        String old = line.group(2).trim();
        try {
            if (Double.parseDouble(old) <= Double.parseDouble(value)) {
                return text;
            }
        } catch (NumberFormatException e) {
            // not numbers: the new value replaces the old
        }
        return text.substring(0, line.start(2)) + value + text.substring(line.end(2));
    }
}
