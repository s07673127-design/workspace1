# Bandits

Mod for Minecraft 1.20.1 (Forge). Zombies, skeletons and other human-like undead become bandits with own skins, voices and names.
Its pictures and sounds are always on: nobody can switch them off in the resource pack menu. The old resource pack is not needed any more.

| Mob | Becomes | Skins |
|---|---|---|
| Zombie | Bandit | 28 |
| Skeleton | Bandit Archer | 20 |
| Husk | Desert Bandit | 10 |
| Drowned | River Pirate | 10 |
| Stray | Snow Bandit | 10 |
| Wither Skeleton | Wither Bandit | 6 |
| Skeleton dwarfs (Dwarf's Tyranny) | Dwarf Bandits | 13 |
| Preserved, Berserker (Galosphere) | Cave Cannibals and their chief | 5 + 1 |
| Jungle Skeleton (BetterNether) | Jungle Bandit | 3 |
| Skeletons of Hundred Years War | Bandit soldiers, mages and riders | as above |
| Heads of Minecraft and Spartan Weaponry | Heads of bandits | |

The skeleton decorations of Realm RPG stay skeletons (since 2.0.1).

- Dwarf bandits also live in dark caves of the Overworld (never more than a few near each other, gone when no player is near), do not burn in the sun,
  and the barrel of a bomber does not break blocks. The king only lives in the ruins of his own mod.
- Iron golems: put the file of the pack [Iron Girl](https://www.curseforge.com/minecraft/texture-packs/iron-girl) by Pitonixrex into `resourcepacks`.
  This mod finds it and switches it on for good. It is not included, because it belongs to its author. For yourself, you can also unpack it into a folder
  `iron_girl` inside the jar of this mod.
  The clay golems that "It Takes a Pillage" puts in the place of many iron golems get the same look (since 2.0.2).
  Together with the pack they get the sounds of a woman in armour: battle cries in Latin and Greek, cries of pain, a blow with a mace, clanking steps,
  and an answer when somebody repairs them. Made by `tools/generate_girl_sounds.py`.
  With [Ragdollified](https://modrinth.com/mod/ragdollified) they also fall with this body, not with that of the stone golem.

- [Entity Texture Features](https://modrinth.com/mod/entitytexturefeatures) shows the random skins. Without it every mob has one skin.
- [Entity Model Features](https://modrinth.com/mod/entity-model-features) shows full arms and legs for archers, coats and scarves with depth, and
  bandits that do not hold their arms forward.
- [Blood N' Particles](https://www.curseforge.com/minecraft/mc-mods/blood-n-particles): dead archers and snow bandits leave blood, not the bones of a skeleton.
- Ragdollified: use it with Modpack Optimizer 1.2.0 or newer, otherwise dead archers are thin and wear another skin.
- Better Mob Combat 1.3.0 needs Better Combat **1.8.6** (or another 1.8 version). With 1.9.0 no mob shows its attack animation, with or without this mod.

`tools/` contains the generators: `generate_skins.py`, `generate_texts.py`, `generate_sounds.py`, `generate_more.py`, `generate_more_sounds.py`.

All sounds except the whistling are recordings of real people: actors who speak Old Persian and Egyptian, coughs, laughs, cries and steps.
Authors and licences are listed in `src/main/resources/bandit_pack/CREDITS.txt`.
