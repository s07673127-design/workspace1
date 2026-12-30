package com.livingvillages.config;

import com.livingvillages.work.Role;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.ConfigValue;
import net.minecraftforge.common.ForgeConfigSpec.IntValue;

/** Server side settings, stored in config/livingvillages-common.toml. */
public final class VillageConfig {
    public static final ForgeConfigSpec SPEC;

    public static final BooleanValue WORKERS;
    public static final IntValue MAX_WORKERS;
    public static final IntValue RADIUS;
    public static final IntValue JOB_COOLDOWN;
    public static final IntValue REPAIR_DELAY;
    public static final IntValue COLUMNS_PER_SECOND;

    public static final BooleanValue GARDENING;
    public static final BooleanValue ROAD_REPAIR;
    public static final BooleanValue HOLE_REPAIR;
    public static final BooleanValue STRUCTURE_REPAIR;
    public static final BooleanValue WALLS;
    public static final BooleanValue PATROLS;
    public static final BooleanValue FISHING;
    public static final BooleanValue HEAL_PLAYERS;
    public static final BooleanValue HEAL_VILLAGERS;

    public static final IntValue BLOCKS_PER_DAY;
    public static final IntValue TORCHES_PER_DAY;
    public static final IntValue IRON_PER_DAY;
    public static final IntValue HEALS_PER_DAY;
    public static final IntValue FISH_PER_DAY;
    public static final IntValue HEAL_RANGE;

    public static final BooleanValue GOLEM_REPAIR;
    public static final IntValue GOLEM_REPAIR_RANGE;
    public static final IntValue GOLEM_REPAIR_COOLDOWN;
    public static final BooleanValue GOLEM_PILLARS;

    public static final BooleanValue BOAT_ESCAPE;
    public static final IntValue BOAT_REASON_SECONDS;
    public static final IntValue BOAT_MAX_SECONDS;

    private static final Map<Role, ConfigValue<List<? extends String>>> PROFESSIONS = new EnumMap<>(Role.class);

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("workers");
        WORKERS = b.comment("Autonomous village workers. Off stops every job below; golems and boats have their own switches.")
                .define("autonomousWorkers", true);
        MAX_WORKERS = b.comment("Most villagers of one village that may be working for this mod at the same moment.")
                .defineInRange("maxActiveWorkersPerVillage", 5, 1, 32);
        RADIUS = b.comment("How far from the village centre workers may work, in blocks.")
                .defineInRange("activityRadius", 48, 16, 96);
        JOB_COOLDOWN = b.comment("Pause of a villager between two jobs, in seconds. In it they live their normal life.")
                .defineInRange("jobCooldownSeconds", 25, 1, 3600);
        REPAIR_DELAY = b.comment("How long damage stays before somebody repairs it, in seconds.")
                .defineInRange("repairDelaySeconds", 30, 0, 24000);
        COLUMNS_PER_SECOND = b.comment("How many block columns of a village are looked at per second. Lower is lighter, but slower to notice things.")
                .defineInRange("scannedColumnsPerSecond", 200, 16, 2000);
        b.pop();

        b.push("jobs");
        GARDENING = b.comment("Farmers mow tall grass at houses and paths and replant empty farmland.").define("gardening", true);
        ROAD_REPAIR = b.comment("Road workers repair missing pieces of village paths.").define("roadRepair", true);
        HOLE_REPAIR = b.comment("Road workers fill holes left by creepers and other explosions.").define("creeperHoleRepair", true);
        STRUCTURE_REPAIR = b.comment("Builders repair village fences, walls and houses.").define("structureRepair", true);
        WALLS = b.comment("Builders slowly build a wall with open gates around the village.").define("wallConstruction", true);
        PATROLS = b.comment("Guards patrol at dusk and night and place torches in dark places.").define("nightPatrols", true);
        FISHING = b.comment("Fishermen fish at nearby water and bring the catch home.").define("autonomousFishing", true);
        HEAL_PLAYERS = b.comment("Healers treat injured players.").define("playerHealing", true);
        HEAL_VILLAGERS = b.comment("Healers treat injured villagers.").define("villagerHealing", true);
        HEAL_RANGE = b.comment("How far a healer notices an injured person, in blocks.").defineInRange("healingRange", 24, 4, 48);
        b.pop();

        b.comment("Every village receives this much each Minecraft day. When it is used up the work waits for the next day.").push("supplies");
        BLOCKS_PER_DAY = b.comment("Building blocks for repairs and the wall. Plain earth is free.").defineInRange("buildingBlocksPerDay", 128, 0, 10000);
        TORCHES_PER_DAY = b.defineInRange("torchesPerDay", 12, 0, 1000);
        IRON_PER_DAY = b.comment("Iron ingots for golem repairs. Chests and barrels beside the toolsmith's table are used first.").defineInRange("ironPerDay", 4, 0, 1000);
        HEALS_PER_DAY = b.comment("Treatments one healer can give per day.").defineInRange("treatmentsPerHealerPerDay", 6, 0, 1000);
        FISH_PER_DAY = b.comment("Fish one fisherman catches per day.").defineInRange("fishPerFishermanPerDay", 12, 0, 1000);
        b.pop();

        b.push("golems");
        GOLEM_REPAIR = b.comment("Toolsmiths repair damaged iron golems with iron ingots.").define("ironGolemRepair", true);
        GOLEM_REPAIR_RANGE = b.defineInRange("repairRange", 24, 4, 48);
        GOLEM_REPAIR_COOLDOWN = b.comment("Pause before the same golem is repaired again, in seconds.").defineInRange("repairCooldownSeconds", 60, 0, 24000);
        GOLEM_PILLARS = b.comment("Iron golems look for another way up when an enemy stands on a pillar.").define("antiPillar", true);
        b.pop();

        b.push("boats");
        BOAT_ESCAPE = b.comment("Villagers leave boats they are stuck in.").define("villagerBoatEscape", true);
        BOAT_REASON_SECONDS = b.comment("Seconds a boat must have stood still, without a player, before a villager with a reason leaves it.",
                "A reason is a village, home, workplace or destination nearby.").defineInRange("secondsWithReason", 30, 1, 24000);
        BOAT_MAX_SECONDS = b.comment("Seconds after which a villager leaves a standing boat without any reason.").defineInRange("secondsWithoutReason", 180, 1, 24000);
        b.pop();

        b.comment("Which professions do which work. 'minecraft:none' is an unemployed villager. Unknown names are ignored.").push("professions");
        for (Role role : Role.values()) {
            PROFESSIONS.put(role, b.defineListAllowEmpty(List.of(role.key()), role::defaults,
                    o -> o instanceof String s && ResourceLocation.tryParse(s) != null));
        }
        b.pop();
        SPEC = b.build();
    }

    private VillageConfig() {
    }

    public static boolean employs(Role role, ResourceLocation profession) {
        String name = profession.toString();
        for (String s : PROFESSIONS.get(role).get()) {
            if (s.equals(name)) {
                return true;
            }
        }
        return false;
    }
}
