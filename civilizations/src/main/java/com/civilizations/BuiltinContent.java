package com.civilizations;

import com.civilizations.api.Civilization;
import com.civilizations.api.CivilizationsApi;
import com.civilizations.api.Profession;
import com.civilizations.config.CommonConfig;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.EnderMan;

import java.util.List;

/** The two civilizations of this mod, registered through the same API that other mods can use. */
public final class BuiltinContent {
    public static final Civilization PIGLIN = CivilizationsApi.register(new Civilization(Civilizations.id("piglin"),
            0xE8B33C, List.of(0, 20, 40, 60, 80, 95), entity -> entity.getType() == EntityType.PIGLIN,
            () -> CommonConfig.PIGLINS_ENABLED.get(), () -> CommonConfig.PIGLIN_START.get()));
    public static final Civilization ENDERMAN = CivilizationsApi.register(new Civilization(Civilizations.id("enderman"),
            0xC77DFF, List.of(0, 20, 40, 60, 80, 95), entity -> entity instanceof EnderMan,
            () -> CommonConfig.ENDERMEN_ENABLED.get(), () -> CommonConfig.ENDERMAN_START.get()));

    public static final Profession WARRIOR = piglin("warrior", 0, 0, true);
    public static final Profession PIGLIN_ELDER = piglin("elder", 0, 0, true);
    public static final Profession GUARD = piglin("guard", 5, 2, false);
    public static final Profession MERCHANT = piglin("merchant", 2, 5, false);
    public static final Profession BLACKSMITH = piglin("blacksmith", 4, 2, false);
    public static final Profession MINER = piglin("miner", 4, 2, false);
    public static final Profession HUNTER = piglin("hunter", 3, 4, false);

    public static final Profession ENDER_ELDER = enderman("ender_elder", 0, 0, true);
    public static final Profession WANDERER = enderman("wanderer", 4, 4, false);
    public static final Profession SENTINEL = enderman("sentinel", 4, 2, false);
    public static final Profession BUILDER = enderman("builder", 4, 2, false);
    public static final Profession COLLECTOR = enderman("collector", 2, 4, false);
    public static final Profession SCHOLAR = enderman("scholar", 2, 4, false);

    private BuiltinContent() {
    }

    /** Loads the class. */
    public static void register() {
    }

    private static Profession piglin(String name, int male, int female, boolean important) {
        return CivilizationsApi.register(new Profession(Civilizations.id(name), PIGLIN.id(), male, female, important));
    }

    private static Profession enderman(String name, int male, int female, boolean important) {
        return CivilizationsApi.register(new Profession(Civilizations.id(name), ENDERMAN.id(), male, female, important));
    }
}
