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

    private static final List<Edit> EDITS = List.of(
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

    private WeakPcProfile() {}

    static boolean weak() {
        long memory = Long.MAX_VALUE;
        if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean system) {
            memory = system.getTotalMemorySize();
        }
        return Runtime.getRuntime().availableProcessors() <= 4 || memory < EIGHT_GB_AND_A_BIT;
    }

    static void apply() {
        apply(FMLPaths.GAMEDIR.get());
    }

    static int apply(Path game) {
        int changed = 0;
        for (String name : EDITS.stream().map(Edit::file).distinct().toList()) {
            Path file = game.resolve(name);
            if (!Files.isRegularFile(file)) {
                continue;
            }
            try {
                String before = Files.readString(file);
                String after = before;
                for (Edit edit : EDITS) {
                    if (edit.file.equals(name)) {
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
