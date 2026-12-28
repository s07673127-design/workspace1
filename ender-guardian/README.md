# Ender Guardian (early version 0.9.0)

Minecraft 1.20.1, Forge 47.4 or newer. The Ender Dragon becomes a character with a voice, trust, quests, protection, a rescue
from the void and healing. **Early version: not every feature has been tested in the game yet.**

- `H` talks to her or calls her, `J` opens the journal.
- For testing: `/enderguardian trust <player> <0-100>`, `/enderguardian forget <player>`, `/enderguardian state` (operators only).
- Her English voice was synthesised with [Kokoro](https://github.com/thewh1teagle/kokoro-onnx). Texts are in English and Russian.
  Every line is a separate file in `assets/enderguardian/sounds/voice` and can be replaced by a resource pack.
- `tools/` contains the generators for voice, model, textures and data.
