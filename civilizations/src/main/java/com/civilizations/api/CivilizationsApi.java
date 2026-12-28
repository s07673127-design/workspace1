package com.civilizations.api;

import com.civilizations.citizen.Citizen;
import com.civilizations.quest.Objectives;
import com.civilizations.quest.QuestObjective;
import com.civilizations.reputation.Reputation;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Entry point for other mods. Register civilizations, professions and quest objectives in the mod constructor; trades
 * and quests are data pack files and need no code.
 */
public final class CivilizationsApi {
    private static final Map<ResourceLocation, Civilization> CIVILIZATIONS =
            Collections.synchronizedMap(new LinkedHashMap<>());
    private static final Map<ResourceLocation, Profession> PROFESSIONS =
            Collections.synchronizedMap(new LinkedHashMap<>());

    private CivilizationsApi() {
    }

    public static Civilization register(Civilization civilization) {
        if (CIVILIZATIONS.putIfAbsent(civilization.id(), civilization) != null) {
            throw new IllegalArgumentException("Duplicate civilization " + civilization.id());
        }
        return civilization;
    }

    public static Profession register(Profession profession) {
        if (PROFESSIONS.putIfAbsent(profession.id(), profession) != null) {
            throw new IllegalArgumentException("Duplicate profession " + profession.id());
        }
        return profession;
    }

    /** @param reader creates the objective from the {@code objective} object of a quest file */
    public static void registerObjective(ResourceLocation type, Function<JsonObject, QuestObjective> reader) {
        Objectives.register(type, reader);
    }

    public static Collection<Civilization> civilizations() {
        return List.copyOf(CIVILIZATIONS.values());
    }

    @Nullable
    public static Civilization civilization(ResourceLocation id) {
        return CIVILIZATIONS.get(id);
    }

    @Nullable
    public static Civilization civilizationOf(Entity entity) {
        for (Civilization civilization : civilizations()) {
            if (civilization.members().test(entity)) {
                return civilization;
            }
        }
        return null;
    }

    @Nullable
    public static Profession profession(ResourceLocation id) {
        return PROFESSIONS.get(id);
    }

    public static List<Profession> professions(Civilization civilization) {
        return List.copyOf(PROFESSIONS.values()).stream()
                .filter(profession -> profession.civilization().equals(civilization.id())).toList();
    }

    /** The identity of a Piglin, Enderman or other citizen, null for anything else. */
    @Nullable
    public static Citizen citizen(Entity entity) {
        return Citizen.get(entity);
    }

    public static double reputation(ServerPlayer player, Civilization civilization) {
        return Reputation.get(player, civilization);
    }

    /** Applies the configured multipliers. Never touches any other civilization. */
    public static void addReputation(ServerPlayer player, Civilization civilization, double amount) {
        Reputation.add(player, civilization, amount);
    }
}
