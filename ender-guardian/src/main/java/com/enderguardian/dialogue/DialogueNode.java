package com.enderguardian.dialogue;

import com.enderguardian.data.PlayerRecord;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.util.GsonHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * One step of a conversation, read from {@code data/<namespace>/dialogue/*.json}.
 *
 * @param voice topic of the sentence; {@code {level}} stands for the trust level. Empty: she waits silently.
 */
public record DialogueNode(String voice, List<Option> options) {
    /**
     * @param next       following node, or empty to end the conversation
     * @param conditions all must be true: {@code level>=N}, {@code flag:x}, {@code !flag:x}
     * @param actions    see {@link DialogueService}
     */
    public record Option(String text, String next, List<String> conditions, List<String> actions) {
        boolean isVisible(PlayerRecord record) {
            return conditions.stream().allMatch(condition -> test(condition, record));
        }
    }

    static boolean test(String condition, PlayerRecord record) {
        if (condition.startsWith("!")) {
            return !test(condition.substring(1), record);
        }
        if (condition.startsWith("level>=")) {
            return record.level().ordinal() >= Integer.parseInt(condition.substring(7));
        }
        if (condition.startsWith("flag:")) {
            return record.hasFlag(condition.substring(5));
        }
        throw new JsonParseException("Unknown condition " + condition);
    }

    static DialogueNode read(JsonObject json) {
        List<Option> options = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "options")) {
            JsonObject option = GsonHelper.convertToJsonObject(element, "option");
            Option read = new Option(GsonHelper.getAsString(option, "text"), GsonHelper.getAsString(option, "next", ""), strings(option, "if"),
                    strings(option, "do"));
            read.isVisible(new PlayerRecord());
            options.add(read);
        }
        return new DialogueNode(GsonHelper.getAsString(json, "voice", ""), List.copyOf(options));
    }

    private static List<String> strings(JsonObject json, String key) {
        List<String> values = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, key, new JsonArray())) {
            values.add(GsonHelper.convertToString(element, key));
        }
        return List.copyOf(values);
    }
}
