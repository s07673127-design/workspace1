package com.civilizations.citizen;

import com.civilizations.api.Civilization;
import net.minecraft.util.RandomSource;

import java.util.List;
import java.util.Map;

/** Names of individuals. Civilizations of other mods fall back to the Piglin list. */
final class Names {
    private static final Map<String, List<String>> NAMES = Map.of(
            "piglin.male", List.of("Grokk", "Tharg", "Brusk", "Morgul", "Hrugar", "Skarn", "Durgo", "Krall", "Vorg", "Ragnok",
                    "Ulgrim", "Bragg", "Zhurk", "Gorrim", "Trask", "Okk"),
            "piglin.female", List.of("Grizelda", "Morga", "Shulka", "Hildra", "Brunna", "Zarka", "Urtha", "Ragna", "Velka",
                    "Orsha", "Thyra", "Krenna", "Goldra", "Mirka", "Hesta", "Ylva"),
            "enderman.male", List.of("Vael", "Orryn", "Xerath", "Ilthor", "Nyxar", "Quorin", "Zeth", "Aurel", "Thalos",
                    "Uzren", "Kael", "Ossyr", "Voidan", "Erevos", "Sorin", "Malthe"),
            "enderman.female", List.of("Ilyra", "Nyssa", "Vesper", "Selune", "Oriel", "Xanthe", "Aethra", "Lunara", "Zephyra",
                    "Thessia", "Umbrielle", "Quilla", "Ysera", "Noctua", "Elowen", "Maris"));

    private Names() {
    }

    static String pick(Civilization civilization, Gender gender, RandomSource random) {
        String side = gender == Gender.NONE ? random.nextBoolean() ? "male" : "female" : gender.id();
        List<String> names = NAMES.getOrDefault(civilization.id().getPath() + "." + side, NAMES.get("piglin." + side));
        return names.get(random.nextInt(names.size()));
    }
}
