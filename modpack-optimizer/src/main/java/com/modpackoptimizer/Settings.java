package com.modpackoptimizer;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.LoggerFactory;

/**
 * Switches in config/modpackoptimizer.properties. Read before mixins are applied, which is earlier than Forge
 * configs exist, hence a plain file.
 */
public final class Settings {
    private static final Properties FILE = new Properties();
    private static final StringBuilder TEXT = new StringBuilder("# Modpack Optimizer. Restart the game after a change.\n");
    private static final Path PATH = FMLPaths.CONFIGDIR.get().resolve("modpackoptimizer.properties");
    /** Left by a game whose graphics driver was restarted, for the next start. */
    private static final Path STOPPED = PATH.resolveSibling("modpackoptimizer-driver-stopped.txt");
    private static final int SCALE_AFTER_STOP = 60;
    private static final boolean AFTER_STOP;

    static {
        if (Files.exists(PATH)) {
            try (Reader in = Files.newBufferedReader(PATH)) {
                FILE.load(in);
            } catch (IOException | IllegalArgumentException e) {
                LoggerFactory.getLogger("Modpack Optimizer").error("Cannot read {}, using defaults", PATH, e);
            }
        }
        AFTER_STOP = Files.exists(STOPPED);
        if (AFTER_STOP) {
            try {
                if (Integer.parseInt(FILE.getProperty("video.worldScalePercent", "100").trim()) > SCALE_AFTER_STOP) {
                    FILE.setProperty("video.worldScalePercent", "" + SCALE_AFTER_STOP);
                }
            } catch (NumberFormatException e) {
                FILE.setProperty("video.worldScalePercent", "" + SCALE_AFTER_STOP);
            }
        }
    }

    private static final String WEAK_PC = word("weakPc.profile", "auto", "Lighter game settings for a weak computer (4 threads or fewer, or 8 GB of memory), written once. auto, always, off, or done once written: change to always to write them again.");
    private static final String WEAK_PC_MORE = word("weakPc.effects", "auto", "The same for effects (moving grass near the player only, less rain, simpler echo and hand-held light), written once by version 1.4.0. auto, always, off, or done.");
    private static final String WEAK_PC_VIEW = word("weakPc.view", "auto", "Once, by version 1.5.0: render distance 8 instead of the 6 of weakPc.profile, simulation distance 4 instead of 5. auto, always, off, or done.");
    private static final String WEAK_PC_GRAPHICS = word("weakPc.graphics", "auto", "The same for the graphics chip (one frame waiting instead of three, lighter planets in the sky, less blur behind menus), written once by version 1.8.0. auto, always, off, or done.");
    private static final String MEMORY_PROFILE = word("memory.otherMods", "auto", "Once, by version 1.10.0: switches of other mods that save memory (ModernFix: forget what was only needed while starting; ImmediatelyFast: no 16 MB pictures for each kind of letters; spark: no measuring in the background). auto, off, or done once written.");
    private static final boolean LIGHTER = flag("window.lighterAfterDriverStop", "After Windows had to restart the graphics driver: start the game once with lighter graphics (render distance 6, 40 FPS, shaders off, world drawn with 60 % of the pixels in width and height).");
    public static final boolean THREAD_ORDER = flag("threads.pictureFirst", "Processor: the picture goes before work in the background (new land, streams, maps).");
    public static final boolean PICTURE = flag("window.pictureAfterFreeze", "Window: the picture no longer stands still after a freeze while the game goes on (Dynamic FPS, Windows).");
    public static final int SPARE_MEMORY = number("memory.sparePercent", 30, 10, 70, "Memory: how much of Java's memory may stay empty before the rest goes back to the system. 70 = as without this mod.");
    public static final boolean MODEL_LEFTOVERS = flag("memory.modelLeftovers", "Memory: drop the texts of all blockstate files and the plans of all models once the models are made.");
    public static final boolean TIDY_UP = flag("memory.tidyUp", "Memory: clean up what starting the game and making a world left behind (about a second in the main menu, at the end of a loading screen or in the pause menu).");
    public static final boolean NESTED_JARS = flag("memory.nestedJars", "Memory: read mods inside of other mods from files (folder modpackoptimizer-cache) instead of keeping them in memory, often several times.");
    public static final boolean DISK_FEATURES = flag("worldgen.diskFeatures", "World generation: test each block of a clay/sand/grass patch once instead of dozens of times.");
    public static final int UTF_SHARED_CHUNKS = number("ultraTerraForged.sharedChunks", 1024, 0, 8192, "UltraTerraForged: chunks of terrain kept so that neighbouring tiles need not work them out again; 1024 take about 40 MB. 0 = off.");
    public static final int UTF_TILES = number("ultraTerraForged.keptTiles", 0, 0, 256, "UltraTerraForged: finished terrain tiles kept in memory, 4.7 MB each; the mod itself keeps up to 256. 0 = one for every 128 MB of Java's memory, 256 = as without this mod. Same land.");
    public static final boolean UTF_EROSION = flag("ultraTerraForged.erosionNoise", "UltraTerraForged: work out the gullies of mountains once per place instead of once per column.");
    public static final boolean UTF_CLIMATE = flag("ultraTerraForged.climate", "UltraTerraForged: work out the climate of an area once instead of once per column. Same land.");
    public static final boolean UTF_PUPFISH = flag("ultraTerraForged.pupfishSearch", "UltraTerraForged with Alex's Mobs: search the home of the pupfish in a new world without making whole tiles of far land.");
    public static final boolean BIOME_TWICE = flag("worldgen.biomeOnce", "World generation with Elysium API and TerraBlender: look up the biome of a place once, not twice. Same land.");
    public static final boolean UTF_DROPLETS = flag("ultraTerraForged.rain", "UltraTerraForged 1.0.4: a faster way to work out how rain wears down the land. Same land.");
    public static final boolean UTF_STREAMS = flag("ultraTerraForged.streamReads", "UltraTerraForged with Streams Reflowing: plan streams (and draw the campaign map of Hundred Years War) from a quick look at the land instead of making whole tiles for it. Streams of new land may run slightly differently.");
    public static final int WORLD_SCALE = number("video.worldScalePercent", !WEAK_PC.equals("off") && WeakPcProfile.weak() ? 75 : 100, 40, 100, "Video: draw the world with this many percent of the pixels in width and height; hotbar, text and menus stay sharp. Lower = more FPS and a softer picture, 100 = as without this mod.");
    public static final boolean GRAPHICS_LOAD = flag("video.graphicsLoad", "Video: hand the world to the graphics chip in small pieces, and draw it with fewer pixels while the chip is far behind, so that Windows does not restart the graphics driver.");
    public static final int TARGET_FPS = number("video.targetFps", 60, 0, 240, "Video: when the graphics chip is too slow for this many pictures a second, draw the world with fewer pixels, down to video.leastScalePercent; with more again when there is time. 0 = off. Needs video.graphicsLoad.");
    public static final int LEAST_SCALE = number("video.leastScalePercent", 55, 40, 100, "Video: for video.targetFps never fewer than this many percent of the pixels in width and height.");
    public static final boolean UNFINISHED_LAND = flag("server.unfinishedLand", "Server: does not stand still for the land a player moves towards until that land is finished.");
    public static final boolean MCA_NEWCOMERS = flag("mca.newcomers", "Minecraft Comes Alive: villagers of new land wait until it is finished, instead of the whole server.");
    public static final boolean HYW_MAP = flag("hundredYearsWar.mapThreads", "Hundred Years War: limit the threads that draw the campaign map in the background.");
    public static final boolean HYW_MAP_REST = flag("hundredYearsWar.mapRest", "Hundred Years War: let the thread that draws the campaign map rest longer.");
    public static final int HYW_MAP_SHARE = number("hundredYearsWar.mapSharePercent", 20, 5, 50, "How much of one processor core it may use (the mod itself takes 50). Less = more FPS in a new place, but the campaign map fills more slowly.");
    public static final int HYW_MAP_THREADS = number("hundredYearsWar.mapThreadCount", 1, 1, 8, "How many threads it may use (the mod itself takes up to 8).");
    public static final boolean TREES_LOCK = flag("tansHugeTrees.lock", "Tan's Huge Trees: the world no longer freezes for ever while its tree pack is being installed.");
    public static final boolean BETTER_TAGS = flag("bclib.tags", "BetterNether with BetterEnd: the game no longer fails to start now and then because both fill the same lists at once.");
    public static final boolean CINEMATIC_ARMOR = flag("cinematicInteractions.armor", "Cinematic Interactions: sitting down at a campfire no longer crashes the game in armour from a mod.");
    public static final boolean CINEMATIC_BLUR = flag("cinematicInteractions.sharp", "Cinematic Interactions with Blur: the scene at a campfire or another station stays sharp.");
    public static final boolean RAGDOLL_MODELS = flag("ragdollified.models", "Ragdollified: dead zombies, skeletons, illagers and witches keep the model and the skin they had in life, also from a resource pack or GeckoLib.");
    public static final boolean INSTANT_DEATH = flag("keepItHealthy.instantDeath", "KeepItHealthy: players die at once instead of lying on the ground with blindness and slowness until somebody revives them.");
    public static final boolean TAN_FILL = flag("toughAsNails.areaFill", "Tough As Nails: look at each block around the player once per check.");
    public static final int TAN_TICKS = number("toughAsNails.checkTicks", 10, 1, 40, "Ticks between two temperature checks of a player who stands still. 1 = every tick, as without this mod.");
    public static final int THIN_AIR_TICKS = number("thinAir.checkTicks", 5, 1, 20, "Thin Air: ticks between two air quality checks of a creature that stands still. 1 = every tick.");
    public static final boolean THIN_AIR_SCAN = flag("thinAir.chunkScan", "Thin Air: leave out the parts of a new chunk without a block that changes the air, instead of looking at up to 98304 blocks in one tick.");
    public static final boolean SELECTORS = flag("commands.nbtSelectors", "Commands of datapacks (Blood N' Particles and others): look up whether a creature is hurt instead of saving the whole creature for it.");
    public static final boolean SUBTLE_BLOCKS = flag("subtleEffects.blocks", "Subtle Effects: ask which effects a kind of block has once a second instead of for every single block.");
    public static final boolean SOFT_IMPRINTS = flag("softImprints.firstPerson", "Soft Imprints: draw the hidden body for footprints once per tick, not once per frame.");
    public static final boolean SOFT_IMPRINTS_WORDS = flag("softImprints.words", "Soft Imprints: keep the meaning of its settings instead of causing a Java error for each look at them.");
    public static final boolean SUBTLE_EFFECTS = flag("subtleEffects.ambient", "Subtle Effects: cheap checks first for pollen, spores and fireflies.");
    public static final boolean JEI_GRINDSTONE = flag("jei.grindstone", "JEI: work out each grindstone recipe once instead of five times when a world is entered. Same recipes.");
    public static final int AMBIENT_MILLIS = number("ambientSounds.scanMillis", 1000, 0, 5000, "Ambient Sounds: least time between two scans of the room around you. 0 = without a pause.");

    static {
        try {
            String text = TEXT.toString();
            if (WEAK_PC.equals("always") || WEAK_PC.equals("auto") && WeakPcProfile.weak()) {
                WeakPcProfile.apply(WeakPcProfile.EDITS);
                text = text.replace("weakPc.profile=" + WEAK_PC, "weakPc.profile=done");
            }
            if (WEAK_PC_MORE.equals("always") || WEAK_PC_MORE.equals("auto") && !WEAK_PC.equals("off") && WeakPcProfile.weak()) {
                WeakPcProfile.apply(WeakPcProfile.EFFECTS);
                text = text.replace("weakPc.effects=" + WEAK_PC_MORE, "weakPc.effects=done");
            }
            if (WEAK_PC_VIEW.equals("always") || WEAK_PC_VIEW.equals("auto") && !WEAK_PC.equals("off") && WeakPcProfile.weak()) {
                WeakPcProfile.farther();
                text = text.replace("weakPc.view=" + WEAK_PC_VIEW, "weakPc.view=done");
            }
            if (WEAK_PC_GRAPHICS.equals("always") || WEAK_PC_GRAPHICS.equals("auto") && !WEAK_PC.equals("off") && WeakPcProfile.weak()) {
                WeakPcProfile.apply(WeakPcProfile.GRAPHICS);
                text = text.replace("weakPc.graphics=" + WEAK_PC_GRAPHICS, "weakPc.graphics=done");
            }
            if (MEMORY_PROFILE.equals("auto")) {
                WeakPcProfile.saveMemory();
                text = text.replace("memory.otherMods=auto", "memory.otherMods=done");
            }
            if (AFTER_STOP) {
                LoggerFactory.getLogger("Modpack Optimizer").warn("The graphics driver was restarted in the last game: this one starts with lighter graphics");
                WeakPcProfile.apply(WeakPcProfile.AFTER_STOP);
                Files.delete(STOPPED);
            }
            Files.createDirectories(PATH.getParent());
            if (!Files.exists(PATH) || !Files.readString(PATH).equals(text)) {
                Files.writeString(PATH, text);
            }
        } catch (IOException e) {
            LoggerFactory.getLogger("Modpack Optimizer").error("Cannot write {}", PATH, e);
        }
    }

    private Settings() {}

    /** @return whether the next start will use lighter graphics */
    public static boolean driverStopped() {
        if (!LIGHTER) {
            return false;
        }
        try {
            Files.writeString(STOPPED, "The graphics driver was restarted. The next start of the game uses lighter graphics and removes this file.\n");
            return true;
        } catch (IOException e) {
            LoggerFactory.getLogger("Modpack Optimizer").error("Cannot write {}", STOPPED, e);
            return false;
        }
    }

    private static String word(String key, String normal, String about) {
        String value = FILE.getProperty(key, normal).trim();
        TEXT.append("\n# ").append(about).append('\n').append(key).append('=').append(value).append('\n');
        return value;
    }

    private static boolean flag(String key, String about) {
        boolean value = !"false".equalsIgnoreCase(FILE.getProperty(key, "true").trim());
        TEXT.append("\n# ").append(about).append('\n').append(key).append('=').append(value).append('\n');
        return value;
    }

    private static int number(String key, int normal, int least, int most, String about) {
        int value = normal;
        try {
            value = Math.max(least, Math.min(most, Integer.parseInt(FILE.getProperty(key, "" + normal).trim())));
        } catch (NumberFormatException e) {
            LoggerFactory.getLogger("Modpack Optimizer").warn("{} is not a number, using {}", key, normal);
        }
        TEXT.append("\n# ").append(about).append(" (").append(least).append(" to ").append(most).append(")\n").append(key).append('=').append(value).append('\n');
        return value;
    }
}
