package com.civilizations;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every text exists in both languages and every citizen has its looks and lines. */
class ResourcesTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/civilizations");
    private static final List<String> PIGLINS = List.of("warrior", "guard", "merchant", "blacksmith", "miner", "hunter", "elder");
    private static final List<String> ENDERMEN = List.of("ender_elder", "wanderer", "sentinel", "builder", "collector", "scholar");

    private static JsonObject language(String name) throws IOException {
        return JsonParser.parseString(Files.readString(ASSETS.resolve("lang/" + name + ".json"))).getAsJsonObject();
    }

    @Test
    void languagesMatch() throws IOException {
        JsonObject english = language("en_us");
        JsonObject russian = language("ru_ru");
        assertEquals(english.keySet(), russian.keySet());
        Pattern argument = Pattern.compile("%(\\d\\$)?s");
        for (String key : english.keySet()) {
            assertEquals(argument.matcher(english.get(key).getAsString()).results().count(),
                    argument.matcher(russian.get(key).getAsString()).results().count(), key);
        }
    }

    @Test
    void everyCitizenHasLooksAndLines() throws IOException {
        JsonObject english = language("en_us");
        List<String> missing = new ArrayList<>();
        for (String civilization : List.of("piglin", "enderman")) {
            List<String> parts = new ArrayList<>(civilization.equals("piglin") ? PIGLINS : ENDERMEN);
            parts.addAll(List.of("male", "female"));
            for (String part : parts) {
                if (Files.notExists(ASSETS.resolve("textures/entity/" + civilization + "/" + part + ".png"))) {
                    missing.add(civilization + "/" + part + ".png");
                }
                String group = part.endsWith("male") ? "gender." : "profession.";
                for (int i = 0; i < 2; i++) {
                    check(english, missing, "dialogue.civilizations." + civilization + "." + group + part + "." + i);
                }
            }
            for (int level = 0; level < 6; level++) {
                check(english, missing, "level.civilizations." + civilization + "." + level);
                check(english, missing, "dialogue.civilizations." + civilization + ".greeting." + level + ".0");
                check(english, missing, "dialogue.civilizations." + civilization + ".greeting." + level + ".1");
            }
        }
        for (String hair : List.of("hair", "female", "female_hat")) {
            if (Files.notExists(ASSETS.resolve("textures/entity/enderman/" + hair + ".png"))) {
                missing.add(hair);
            }
        }
        assertEquals(List.of(), missing);
    }

    private static void check(JsonObject language, List<String> missing, String key) {
        if (!language.has(key)) {
            missing.add(key);
        }
    }

    /** Complete keys that are written in the source code. */
    @Test
    void keysInTheCodeExist() throws IOException {
        JsonObject english = language("en_us");
        Pattern literal = Pattern.compile("translatable\\((?:[^\"()]*\\? )?\"([a-zA-Z_.]+)\"\\s*[,):]");
        TreeSet<String> missing = new TreeSet<>();
        int[] found = {0};
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            files.filter(file -> file.toString().endsWith(".java")).forEach(file -> {
                try {
                    Matcher matcher = literal.matcher(Files.readString(file));
                    while (matcher.find()) {
                        found[0]++;
                        if (!english.has(matcher.group(1))) {
                            missing.add(matcher.group(1));
                        }
                    }
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            });
        }
        assertTrue(found[0] > 30, "keys found: " + found[0]);
        assertEquals(new TreeSet<String>(), missing);
    }

    @Test
    void everyVoiceHasItsRecordings() throws IOException {
        JsonObject sounds = JsonParser.parseString(Files.readString(ASSETS.resolve("sounds.json"))).getAsJsonObject();
        JsonObject english = language("en_us");
        for (String speaker : List.of("man", "woman", "wise_man", "wise_woman")) {
            for (String kind : List.of("idle", "greet", "angry", "hurt", "death")) {
                JsonObject sound = sounds.getAsJsonObject("enderman." + speaker + "." + kind);
                assertTrue(english.has(sound.get("subtitle").getAsString()), speaker + " " + kind);
                sound.getAsJsonArray("sounds").forEach(name -> assertTrue(
                        Files.isRegularFile(ASSETS.resolve("sounds/" + name.getAsString().substring("civilizations:".length()) + ".ogg")), name.getAsString()));
            }
        }
    }
}
