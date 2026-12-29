# Ender Guardian 1.1.0

Minecraft 1.20.1, Forge 47.4 or newer. The Ender Dragon becomes a character with a voice, trust, quests, protection, a rescue
from the void and healing.

- `H` talks to her or calls her, `J` opens the journal.
- `/enderguardian fulltrust [player]` makes her a guardian at once and ends a war.
- For testing: `/enderguardian trust <player> <0-100>`, `/enderguardian forget <player>`, `/enderguardian state` (operators only).
- Her English voice was synthesised with [Kokoro](https://github.com/thewh1teagle/kokoro-onnx). Texts are in English and Russian.
  Every line is a separate file in `assets/enderguardian/sounds/voice` and can be replaced by a resource pack.
- `tools/` contains the generators for voice, model, textures and data.

## The relationship

| Level | Trust | What she does |
|---|---|---|
| Stranger | 0 | watches from a distance |
| Acquaintance | 15 | simple quests, talks now and then |
| Trusted | 35 | tells her name, warns of danger |
| Ally | 60 | attacks what hunts the player, flies along |
| Guardian | 90 | shields with her wings, catches the player above the void and teleports back to the island |

From the first peaceful word on she heals at every level: one gentle lick from half health up, three licks below that. Asking her
works at any time. "Wait here" makes her stay, "Get some sleep" lets her lie down; she also falls asleep by herself. Whoever hits her
is warned three times within five minutes, the fourth blow means war. The healing and rescue scenes turn the view to her; this can
be switched off with `firstPersonScenes` in the client configuration.

There are 21 quests in `data/enderguardian/quests`; a data pack can change them. Choosing war starts the vanilla boss fight for
the whole world. After her death four end crystals bring her back, and she meets everybody anew.

## Tests

`./gradlew test` checks texts, recordings, quests and dialogue. `./gradlew runGameTestServer` checks the rules on a server.
