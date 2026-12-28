package com.realisticlife.config;

import com.realisticlife.clothing.ClothingType;
import com.realisticlife.toilet.ToiletNeed;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Gameplay settings, applied by the logical server ({@code config/realisticlife-common.toml}). */
public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;

    private static final Map<ToiletNeed, NeedSettings> NEEDS = new EnumMap<>(ToiletNeed.class);
    public static final ForgeConfigSpec.DoubleValue DRINK_GAIN;
    public static final ForgeConfigSpec.DoubleValue THIRST_GAIN;
    public static final ForgeConfigSpec.DoubleValue FOOD_GAIN;
    public static final ForgeConfigSpec.DoubleValue MINIMUM_NEED;
    public static final ForgeConfigSpec.DoubleValue WARNING_LEVEL;
    public static final ForgeConfigSpec.BooleanValue NEGATIVE_EFFECTS;
    public static final ForgeConfigSpec.IntValue TEMPORARY_SECONDS;
    public static final ForgeConfigSpec.IntValue MAX_LAYERS;
    public static final ForgeConfigSpec.DoubleValue STREAM_RANGE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        for (ToiletNeed need : ToiletNeed.values()) {
            boolean urination = need == ToiletNeed.URINATION;
            builder.push(need.id());
            NEEDS.put(need, new NeedSettings(
                    builder.comment("Capacity of this need.").defineInRange("capacity", 100, 10, 10000),
                    builder.comment("Length of the interaction and its animation in seconds.")
                            .defineInRange("durationSeconds", urination ? 5 : 7, 1, 60),
                    builder.comment("Uses until a clean piece of clothing is completely dirty.")
                            .defineInRange("contaminationLimit", urination ? 10 : 5, 1, 1000),
                    builder.comment("Clothing that becomes dirty: shirt, trousers, underwear, bra.")
                            .defineList("contaminates", List.of("underwear", "trousers"), CommonConfig::isClothing),
                    builder.comment("Status effects at full capacity, as: id amplifier.")
                            .defineList("effects", urination
                                    ? List.of("minecraft:slowness 0") : List.of("minecraft:slowness 0", "minecraft:weakness 0"),
                                    value -> value instanceof String)));
            builder.pop();
        }
        builder.push("needs");
        FOOD_GAIN = builder.comment("Defecation need per food point of an eaten item.").defineInRange("foodGain", 2.5, 0, 100);
        THIRST_GAIN = builder.comment("Urination need per Tough As Nails thirst point that is restored.")
                .defineInRange("thirstGain", 2.5, 0, 100);
        DRINK_GAIN = builder.comment("Urination need of a drink that restores no thirst.").defineInRange("drinkGain", 5.0, 0, 1000);
        MINIMUM_NEED = builder.comment("Share of the capacity needed before an interaction can start.")
                .defineInRange("minimumNeed", 0.1, 0.0, 1.0);
        WARNING_LEVEL = builder.comment("Share of the capacity at which a warning appears.")
                .defineInRange("warningLevel", 0.8, 0.0, 1.0);
        NEGATIVE_EFFECTS = builder.comment("Whether full capacity has negative effects.").define("negativeEffects", true);
        builder.pop();
        builder.push("environment");
        TEMPORARY_SECONDS = builder.comment("Lifetime of temporary sources and puddles.")
                .defineInRange("temporarySeconds", 180, 1, 86400);
        MAX_LAYERS = builder.comment("Layers that can pile up in one place.").defineInRange("maxLayers", 5, 1, 5);
        STREAM_RANGE = builder.comment("Blocks that the stream of a male character reaches at most.")
                .defineInRange("streamRange", 2.0, 0.5, 4.0);
        builder.pop();
        SPEC = builder.build();
    }

    private CommonConfig() {
    }

    private static boolean isClothing(Object value) {
        return Arrays.stream(ClothingType.values()).anyMatch(type -> type.id().equals(value));
    }

    public static NeedSettings need(ToiletNeed need) {
        return NEEDS.get(need);
    }

    public record NeedSettings(ForgeConfigSpec.IntValue capacity, ForgeConfigSpec.IntValue duration,
                               ForgeConfigSpec.IntValue contaminationLimit,
                               ForgeConfigSpec.ConfigValue<List<? extends String>> contaminates,
                               ForgeConfigSpec.ConfigValue<List<? extends String>> effects) {
    }
}
