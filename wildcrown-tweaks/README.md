# Wildcrown Tweaks

Small changes for the Wildcrown pack, Minecraft 1.20.1, Forge 47.4. Needed on the server and on every client.

- Explosions of creepers hurt but break no blocks.
- Creepers do not attack players by day (Overworld clock, also in caves and thunderstorms).
- By day two creepers can hop around each other with hearts and get a harmless baby. It dies after
  two seconds; the settings can let it grow up instead, or leave it out.
- Animals of Animalium attack the mobs that the mod Bandits turns into bandits (entity tag `wildcrowntweaks:bandits`)
  and the bandits of Valarian Conquest.
- They also attack all pillagers: every illager of the game and of other mods, and the soldiers of The Pillager Legion (entity tag
  `wildcrowntweaks:pillagers`, setting `animalium.attackPillagers`). The legion's guard that players can hire is left alone.
- They attack villagers (also those of Minecraft Comes Alive), iron golems and the animals of Deadly Wildlife (setting `animalium.attackVillages`).
- In the End no mobs appear but Endermen and the dragon, End cities and other mods included. Mobs that players bring along, call or
  build are let in; mobs that already live there stay. The list is in the settings.
- With Thin Air the air of the End can be breathed, and with KeepItHealthy nobody freezes there any more.
- Women of Minecraft Comes Alive cough with the female voice of that mod in KeepItHealthy and pant with a female voice in Exhausted.
- KeepItHealthy often wrote "*cough cough*" into the chat without playing the sound (server and client each rolled for themselves). The message now brings the sound.
- Half of the animals that are bred carry their young for two days first (settings `animals.pregnant`, `animals.pregnantDays`). The mother
  gets rounder from day to day, never vanishes, and sleeping makes the time shorter.
- With Hold My Items, items turn their face to the player and a shield that does not block covers less of the screen.
  A pufferfish gets smaller while it is eaten (Munch bites all flat food), and food whose model names no crumbs no longer drops pink ones.
  Turn and size can be changed in `config/wildcrowntweaks-client.toml`.

Minecraft Comes Alive, KeepItHealthy, Exhausted, Thin Air and Animalium are optional. Everything can be switched off in `config/wildcrowntweaks-common.toml`.

Build: `./gradlew build`. Game tests: `./gradlew -PanimaliumDir=<folder with animalium-1.0.0.jar> runGameTestServer`; without the
folder the Animalium tests pass without checking anything.
