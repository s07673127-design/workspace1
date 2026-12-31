package com.enderguardian;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every line has a recording, a mouth movement and a text, and every quest and answer has its words. */
class ResourcesTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/enderguardian");
    private static final Path DATA = Path.of("src/main/resources/data/enderguardian");

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }

    @Test
    void languagesMatchAndAreComplete() throws IOException {
        JsonObject english = read(ASSETS.resolve("lang/en_us.json"));
        JsonObject russian = read(ASSETS.resolve("lang/ru_ru.json"));
        assertEquals(english.keySet(), russian.keySet());
        Pattern argument = Pattern.compile("%(\\d\\$)?s");
        for (String key : english.keySet()) {
            assertFalse(english.get(key).getAsString().isBlank() || russian.get(key).getAsString().isBlank(), key);
            assertEquals(argument.matcher(english.get(key).getAsString()).results().count(),
                    argument.matcher(russian.get(key).getAsString()).results().count(), key);
        }
    }

    @Test
    void everyLineCanBeHeardAndRead() throws IOException {
        JsonObject texts = read(ASSETS.resolve("lang/en_us.json"));
        JsonObject sounds = read(ASSETS.resolve("sounds.json"));
        JsonObject mouth = read(ASSETS.resolve("voice_envelopes.json"));
        List<String> missing = new ArrayList<>();
        int lines = 0;
        try (Stream<Path> files = Files.list(ASSETS.resolve("sounds/voice"))) {
            for (Path file : files.toList()) {
                String line = file.getFileName().toString().replace(".ogg", "");
                lines++;
                if (!texts.has("voice.enderguardian." + line) || !sounds.has("voice." + line) || !mouth.has(line)) {
                    missing.add(line);
                }
            }
        }
        assertEquals(List.of(), missing);
        assertEquals(lines, texts.keySet().stream().filter(key -> key.startsWith("voice.enderguardian.")).count());
        assertTrue(lines > 150);
    }

    @Test
    void trustOfTheQuestsReachesTheTop() throws IOException {
        int[] starts = {0, 15, 35, 60, 90};
        int[] sums = new int[5];
        try (Stream<Path> files = Files.list(DATA.resolve("enderguardian_quests"))) {
            for (Path file : files.toList()) {
                JsonObject quest = read(file);
                sums[quest.get("level").getAsInt()] += quest.get("trust").getAsInt();
            }
        }
        int trust = 0;
        for (int level = 0; level < 4; level++) {
            trust += sums[level];
            assertTrue(trust >= starts[level + 1], "level " + (level + 1) + " cannot be reached by quests");
        }
    }

    @Test
    void everyAnswerHasWordsAndLeadsSomewhere() throws IOException {
        JsonObject texts = read(ASSETS.resolve("lang/en_us.json"));
        JsonObject nodes = read(DATA.resolve("dialogue/veyra.json"));
        for (Map.Entry<String, JsonElement> node : nodes.entrySet()) {
            for (JsonElement element : node.getValue().getAsJsonObject().getAsJsonArray("options")) {
                JsonObject option = element.getAsJsonObject();
                assertTrue(texts.has(option.get("text").getAsString()), option.toString());
                if (option.has("next")) {
                    String next = option.get("next").getAsString();
                    assertTrue(next.equals("quests") || nodes.has(next), node.getKey() + " leads to " + next);
                }
            }
        }
    }
}
