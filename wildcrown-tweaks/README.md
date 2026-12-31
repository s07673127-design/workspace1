# Wildcrown Tweaks

Small changes for the Wildcrown pack, Minecraft 1.20.1, Forge 47.4. Needed on the server and on every client.

- Explosions of creepers hurt but break no blocks.
- Creepers do not attack players by day (Overworld clock, also in caves and thunderstorms).
- By day two creepers can hop around each other with hearts and get a baby. It is harmless and grows up after 20 minutes.
- Animals of Animalium attack the mobs that the Bandits resource pack turns into bandits (entity tag `wildcrowntweaks:bandits`).
- Women of Minecraft Comes Alive cough with the female voice of that mod in KeepItHealthy.

Minecraft Comes Alive, KeepItHealthy and Animalium are optional. Everything can be switched off in `config/wildcrowntweaks-common.toml`.

Build: `./gradlew build`. Game tests: `./gradlew -PanimaliumDir=<folder with animalium-1.0.0.jar> runGameTestServer`; without the
folder the Animalium tests pass without checking anything.
