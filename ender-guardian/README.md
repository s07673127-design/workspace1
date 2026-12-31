# Ender Guardian 1.3.2

Minecraft 1.20.1, Forge 47.4 or newer. The Ender Dragon becomes a character with a voice, trust, quests, protection, a rescue
from the void and healing.

- `H` talks to her or calls her, `J` opens the journal.
- `/enderguardian fulltrust [player]` makes her a guardian at once and ends a war.
- `/enderguardian mood <mood>` changes her mood, for testing (operators only).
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
| Guardian | 90 | shields with her wings, catches the player above the void and teleports back to the island, lets the player ride on her back |

From the first peaceful word on she heals at every level: one gentle lick from half health up, three licks below that. Asking her
works at any time. "Wait here" makes her stay, "Get some sleep" lets her lie down; she also falls asleep by herself. Whoever hits her
is warned three times within five minutes, the fourth blow means war. The healing and rescue scenes turn the view to her; this can
be switched off with `firstPersonScenes` in the client configuration.

There are 21 quests in `data/enderguardian/quests`; a data pack can change them. Choosing war starts the vanilla boss fight for
the whole world. After her death four end crystals bring her back, and she meets everybody anew.

## Life with her

- She sits down when she has nothing to do, plants up to six chorus plants on the main island and eats from them.
- From "Trusted" on she lifts the player with her front limbs when she is bored: a lick, a joke, or rock, paper, scissors.
- "Sit down, please" makes her sit at once until she hears "You can get up now".
- **Moods:** happy, bored, curious, annoyed, tired, excited. They last some minutes, show in eyes, ears, head, tail and yawning, have their
  own voice and lines, and change through games, food, blows, long flights and time.
- **Food:** right-click her with food in the main hand (sneak to talk instead). Chorus fruit is her favorite. Golden food, meat, fish, sweets,
  soup, plain food and bad food each have their own animation, sounds, lines and mood. Now and then she asks for something to eat.
- **Hug:** when she is happy, or when a player from "Trusted" on asks, she closes both front limbs around the player.
- **Sleeping hug:** besides the nap under her wing, guardians can ask to be held in her front limbs while both sleep.
- **Doll:** the player dances from side to side, flies up and down, is looked at and gets one lick over the face.
- **Board games:** chess with all rules, four in a row and tic-tac-toe in an own window, besides rock, paper, scissors.
- At the second blow she picks up the culprit, scolds, and puts the player down unharmed.
- Guardians can ride her (`H`, "Let us do something together"): look and move to steer, jump to rise, sneak to land. After an hour in the
  air she is exhausted, carries the rider to the island and sleeps; until she has slept she does not fly anybody.
- Now and then she demands that a guardian takes a nap under her wing. "No" is not accepted, but sneaking always ends the nap, the
  game and the flight.
- She gives the player the music disc "Ender Song" when asked about songs, and dances to it beside a jukebox. The disc can also be
  crafted: any music disc, four chorus fruits, four popped chorus fruits.

Times can be changed in `serverconfig/enderguardian-server.toml` (`playPause`, `restMinutes`, `mealPause`, `feedPause`, `plantChorus`, `rideMinutes`,
`rideSpeed`).

## Tests

`./gradlew test` checks texts, recordings, quests and dialogue. `./gradlew runGameTestServer` checks the rules on a server.

With the mod Ragdollified the dead boss falls to the ground and lies there with her own body.
