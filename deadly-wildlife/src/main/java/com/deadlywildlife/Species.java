package com.deadlywildlife;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/** One of the 50 animals, as tools/species.py describes it. */
public final class Species {
    public static final List<Species> ALL = load();

    public String id;
    /** The body plan; decides how the model moves. */
    public String shape;
    public float scale;
    public float width;
    public float height;
    public double health;
    public double damage;
    public double armor;
    public double speed;
    /** walk, climb, hop, amphibious, amphibious_land, swim, fly or drift. */
    public String move;
    /** hunter: attacks on sight; territorial: threatens first; ambush: waits; shy: flees; calm: only defends itself. */
    public String attitude;
    public double radius;
    /** Seconds between the threat and the attack. */
    public double warning;
    public Set<String> traits;
    public int attackEvery;
    public List<Venom> venom;
    public String voice;
    public int[] egg;
    /** Drawn with transparency. */
    public boolean clear;

    public static final class Venom {
        public String effect;
        public int seconds;
        public int level;
    }

    public boolean has(String trait) {
        return traits.contains(trait);
    }

    public boolean is(String kind) {
        return attitude.equals(kind);
    }

    public boolean swims() {
        return move.equals("swim") || move.equals("drift");
    }

    public boolean flies() {
        return move.equals("fly");
    }

    private static List<Species> load() {
        try (Reader reader = new InputStreamReader(Species.class.getResourceAsStream("/deadlywildlife/species.json"), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, new TypeToken<List<Species>>() {}.getType());
        } catch (IOException e) {
            throw new IllegalStateException("species.json cannot be read", e);
        }
    }
}
