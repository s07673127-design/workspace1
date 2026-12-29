# Bandits

Resource pack for Minecraft 1.20.1 (Java). Zombies and skeletons become bandits: 46 skins, own voices and sounds, new names.

| Mob | Becomes | Skins |
|---|---|---|
| Zombie | Bandit | 16 |
| Skeleton | Bandit Archer | 12 |
| Husk | Desert Bandit | 6 |
| Drowned | River Pirate | 6 |
| Stray | Snow Bandit | 6 |

Zombie villagers and wither skeletons keep their look, because players have to recognise them.

- [Entity Texture Features](https://modrinth.com/mod/entitytexturefeatures) shows the random skins. Without it every mob has one skin.
- [Entity Model Features](https://modrinth.com/mod/entity-model-features) shows full arms and legs for archers, coats and scarves with depth, and
  bandits that do not hold their arms forward.
- Better Mob Combat 1.3.0 needs Better Combat **1.8.6** (or another 1.8 version). With 1.9.0 no mob shows its attack animation, with or without this pack.

`tools/` contains the generators: `generate_skins.py`, `generate_texts.py`, `generate_sounds.py`, `build.py`. The voices were synthesised with
[Kokoro](https://github.com/thewh1teagle/kokoro-onnx).
