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

* **Women of the Endermen** have a figure and light purple hair in 3D, a dark grey skin with purple eyes and a plain wrapped top: high tail, long, ponytail, twin tails, braid, bob, twin buns, side braid,
  waves or wild, each with one of four fringes. Everyone keeps her style. Elders have a robe and a diadem instead of a fringe.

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
