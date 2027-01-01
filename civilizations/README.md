# Civilizations — Piglins & Endermen

Forge mod for **Minecraft 1.20.1** (Forge 47.4.x, Java 17). Vanilla Piglins and Endermen become two civilizations with
independent reputations, professions, genders, names, memory, trading, duels and quests. No vanilla entity is replaced.

## Install

Put `civilizations-1.20.1-1.2.0.jar` into the `mods` folder of a Forge 1.20.1 installation (server and all clients).

## How to play

* **K** shows both reputations, what is remembered about you and your quests.
* **Right click a Piglin** (without a gold ingot in the hand, that is still vanilla bartering) to talk, trade, get repairs
  or ask for ore. Below reputation 40 you still need a piece of gold armour, as in vanilla.
* **Warriors** accept duels. After a victory you decide: release or kill. Nothing happens until you choose. Without a
  choice the duel ends after five minutes or when you leave.
* **Tied up Piglins** can be freed. **Elders** of both peoples give quests, even to enemies.
* **Endermen** trade through eye contact: from reputation 40, stand within 6 blocks, look exactly into the eyes and hold
  the gaze for a second. Every other look is as dangerous as in vanilla.
* **Enderman Elders** are rare and live in the highlands and midlands of the outer End.
* Opening untouched chests or breaking gold blocks in a bastion in front of Piglins, and opening untouched chests in End
  Cities, is theft.

* **Voices:** Endermen speak an own language. Men and women have different voices; elders and sentinels have deeper, older ones. They talk, greet, rage,
  cry out and die with them. `endermanVoices` in the settings brings the sounds of the game back. The recordings are made by `tools/generate_voices.py`
  from the clips in `tools/voices` and with the [Kokoro](https://github.com/thewh1teagle/kokoro-onnx) voice model (Apache 2.0).
* **Women of the Endermen** have a figure and flat, straight purple hair that ends at the waist, the hips or the knees. Half of them have tan skin, a choker with an ender eye,
  a dark dress with a pleated skirt, and striped sleeves and stockings, each with one of four fringes; the others have pale skin, a beanie with glowing enderman eyes, a turtleneck and
  a belt. Everyone keeps her look. Elders have a robe and a diadem.

## Configuration

`config/civilizations-common.toml` (rules) and `config/civilizations-client.toml` (presentation).
Operators: `/civilizations reputation <player> <civilization> [value]`.

## Extending

* Trades: `data/<namespace>/civilization_trades/*.json`, quests: `data/<namespace>/civilization_quests/*.json`.
* Other mods register civilizations, professions and quest objectives with `com.civilizations.api.CivilizationsApi` and
  listen to `ReputationChangeEvent`.

## Building

`./gradlew build` (tests included), `./gradlew runGameTestServer` for the in-game tests. Textures and data come from
`tools/generate_textures.py` and `tools/generate_data.py`.
