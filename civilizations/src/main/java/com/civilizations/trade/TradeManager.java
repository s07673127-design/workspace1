package com.civilizations.trade;

import com.civilizations.BuiltinContent;
import com.civilizations.Civilizations;
import com.civilizations.citizen.Citizen;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

/** Loads {@code data/<namespace>/civilization_trades/<name>.json} and chooses the offers of every individual. */
public final class TradeManager extends SimpleJsonResourceReloadListener {
    private static final int OFFERS_PER_LEVEL = 2;
    private static final int MERCHANT_OFFERS_PER_LEVEL = 3;

    private static volatile Map<ResourceLocation, List<TradeOffer>> offers = Map.of();

    public TradeManager() {
        super(new Gson(), "civilization_trades");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, List<TradeOffer>> loaded = new HashMap<>();
        // Sorted, so that the choice of an individual does not depend on the order of the files.
        new TreeMap<>(files).forEach((id, element) -> {
            try {
                JsonObject json = GsonHelper.convertToJsonObject(element, "trades");
                List<TradeOffer> list = new ArrayList<>();
                GsonHelper.getAsJsonObject(json, "offers").entrySet().forEach(entry -> list.add(TradeOffer.read(
                        id + "/" + entry.getKey(), GsonHelper.convertToJsonObject(entry.getValue(), entry.getKey()))));
                loaded.computeIfAbsent(ResourceLocation.parse(GsonHelper.getAsString(json, "civilization")),
                        key -> new ArrayList<>()).addAll(list);
            } catch (RuntimeException exception) {
                Civilizations.LOGGER.error("Skipping broken trades {}", id, exception);
            }
        });
        offers = loaded;
        Civilizations.LOGGER.info("Loaded {} civilization trades", loaded.values().stream().mapToInt(List::size).sum());
    }

    /** The personal offers of a citizen: a few of every reputation level, always the same ones for the same individual. */
    public static List<TradeOffer> offersOf(Citizen citizen) {
        Map<Integer, List<TradeOffer>> byLevel = new TreeMap<>();
        for (TradeOffer offer : offers.getOrDefault(citizen.civilization().id(), List.of())) {
            if (offer.isOfferedBy(citizen)) {
                byLevel.computeIfAbsent(citizen.civilization().level(offer.reputation()), key -> new ArrayList<>()).add(offer);
            }
        }
        int limit = citizen.is(BuiltinContent.MERCHANT) || citizen.is(BuiltinContent.COLLECTOR) || citizen.isImportant()
                ? MERCHANT_OFFERS_PER_LEVEL : OFFERS_PER_LEVEL;
        List<TradeOffer> result = new ArrayList<>();
        byLevel.forEach((level, list) -> {
            Collections.shuffle(list, new Random(citizen.tradeSeed() + level));
            // What only this profession or gender sells comes before what everybody has.
            list.sort(Comparator.comparingInt(offer -> offer.professions().isEmpty() ? 1 : 0));
            result.addAll(list.subList(0, Math.min(limit, list.size())));
        });
        return result;
    }
}
