# Modpack Optimizer (Forge 1.20.1)

Makes one particular large modpack (about 200 mods) faster without removing a mod. It holds fixes for things that were
measured to be slow in that pack and that none of its other performance mods deal with. Each fix applies only when its
mod is installed, and each has a switch in `config/modpackoptimizer.properties` (restart the game after a change).

| Mod | What was slow | What this does |
|---|---|---|
| UltraTerraForged | neighbouring terrain tiles worked out their overlap 2 to 4 times | keeps the overlap until its last tile has it |
| UltraTerraForged | kept up to 256 finished terrain tiles of 4.7 MB and 100 empty ones, over 1 GB | keeps the ones used last, 32 with 4 GB for Java (`ultraTerraForged.keptTiles`), and 6 empty ones |
| UltraTerraForged | gullies of mountains worked out for every column | once per place |
| UltraTerraForged 1.0.4 | rain erosion over scattered objects | the same sums over flat arrays |
| UltraTerraForged + Streams Reflowing, Hundred Years War | planning streams and drawing the campaign map made whole terrain tiles of far land | uses UltraTerraForged's own quick look for these reads, and leaves out the empty air above the ground |
| UltraTerraForged + Alex's Mobs | in a new world, a whole terrain tile twice a second for up to 5 minutes to find a home for the pupfish, while the server waited | the same quick look, on a thread of its own |
| UltraTerraForged | the climate of an area worked out for every column | once per area |
| Elysium API + TerraBlender | looked up the biome of every place twice | once (`worldgen.biomeOnce`) |
| Minecraft, Forge | kept the texts of all blockstate files and the plans of all models after the models were made, about 145 MB | drops them (`memory.modelLeftovers`) |
| Forge | kept each mod that lies inside of another mod in memory, often several times, 114 MB | reads them from files in `modpackoptimizer-cache`, 26 MB on the disk (`memory.nestedJars`) |
| Java | kept over a gigabyte of waste from starting the game and making a world | cleans up in the main menu, at the end of a loading screen and in the pause menu, about a second each (`memory.tidyUp`) |
| ModernFix, ImmediatelyFast, spark | settings that cost memory: leftovers of the start, 16 MB pictures for each kind of letters, measuring in the background | changed once, the old files are in `config/modpackoptimizer-backup` (`memory.otherMods`; ModernFix from the second start on) |
| Minecraft, slow graphics chips | fewer than 60 FPS when the chip has too much to draw | measures how long the chip takes for a picture and draws the world with fewer pixels, at least 55 %, until it fits into 60 FPS; sharper again when there is time, and not when the processor is the slow one (`video.targetFps`, 0 = off; `video.leastScalePercent`) |
| Java | kept up to 70 % of its memory empty after loading | gives back what is above 30 % (`memory.sparePercent`; not below `-Xms`) |
| Minecraft / WWOO / other datapacks | each clay, sand or grass patch asked for the same blocks dozens of times | asks once |
| BetterNether + BetterEnd (BCLib) | now and then the game stopped at the start: "betterend has failed to load" (ConcurrentModificationException), because both fill the same tags at once | the lists can be filled by several at once |
| Tan's Huge Trees | the world could freeze for ever while its tree pack was installed; on Linux and macOS the pack was deleted right after the download | opens the lock; keeps the download |
| Cinematic Interactions | sitting down at a campfire in leggings or boots from a mod (Epic Knights, Hybrid Aquatic, ...) crashed the game | gives the armour texture its right name; leaves out armour that has no such texture |
| Cinematic Interactions + Blur | the whole scene was blurred | keeps scenes sharp |
| Ragdollified | dead zombies, skeletons, illagers and witches lost the model and skin of their resource pack; mobs of GeckoLib and of other mods became somebody else | the body keeps the model and skin it had in life |
| KeepItHealthy | a player who should die lies blind on the ground for 90 seconds | dies at once, with the usual message in the chat |
| Hundred Years War | up to 8 threads drew the campaign map, each with half a processor core for minutes in a new place | 1 thread with a fifth of a core; the map fills more slowly (`hundredYearsWar.mapSharePercent`) |
| Tough As Nails | looked at every block around a player many times each tick | once per block, every 10 ticks while standing still; land that is not finished counts as a wall instead of stopping the server until it is |
| Minecraft | the whole server stood still whenever the player moved towards land that was still being made (77 of 120 seconds in a fast flight over new land) | waits only when the land is asked for; the player stops at the edge of the finished land until it is there (`server.unfinishedLand`; 3 of 114 seconds in the same flight) |
| Minecraft, weak computers | drew the world with every pixel of the screen | draws the world with 75 % of the width and height, hotbar, text and menus stay sharp (`video.worldScalePercent`, 100 = off). Helps when the graphics chip is the limit, above all with shaders |
| JEI | worked out each grindstone recipe five times while a world was entered | once (`jei.grindstone`) |
| Minecraft Comes Alive | the server stood still for each villager of new land until that land was finished | the villager waits (`mca.newcomers`) |
| Thin Air | checked the air of every creature each tick | every 5 ticks while standing still |
| Thin Air | looked at up to 98304 blocks of a new chunk in one tick | leaves out the parts without a block that changes the air |
| Blood N' Particles, Incendium, True Ending | their commands saved each creature completely, many times a tick, to see whether it is hurt | looks up that number first |
| Subtle Effects | asked about 30 questions for each of 1300 blocks a tick | asks once a second per kind of block |
| all background work | took the processor away from the picture and the mobs on computers with few cores | gets a lower priority, C2ME's threads too; picture and server a higher one (Windows; Java ignores it on Linux) |
| Soft Imprints | drew the hidden body for footprints each frame | once per tick |
| Soft Imprints | caused a Java error with its whole list of calls each time it read one of its settings, many times a tick | keeps what it read |
| Subtle Effects | looked up the biome for every pollen, spore and firefly attempt | cheap checks first |
| Dynamic FPS, Windows | after a long freeze the picture could stand still while the game went on | asks the window itself whether it is in front and then never leaves out a picture; after a freeze of 4 seconds or more the window gets one pixel lower for a moment, so that the old picture goes; Windows shows no snapshot in place of the frozen game and refreshes the window afterwards |
| any mod, graphics driver | the picture stood still for good while the game went on with sound and controls | checks once a second that a frame is drawn and reaches the window; sets forgotten switches of the graphics driver right (drawing area, colours, stencil, draw buffer), makes the pictures of the game anew if that is not enough, and writes the cause into the log. The key F8 does it by hand. If Windows has restarted the graphics driver, no game can draw any more: then the world is paused and saved and a window of its own asks whether to close the game |
| Minecraft, weak graphics chips | the whole frame went to the chip in one piece, and up to three frames waited there; Windows restarts the driver when the chip does not finish in time | hands the world over in seven small pieces; while the chip is more than 0.15 seconds behind, draws the world with fewer pixels, down to 45 % of the width and height, and goes back when it has kept up for 20 seconds (`video.graphicsLoad`) |
| graphics driver | after Windows restarted the driver, the next game ran into the same load | starts once with lighter graphics (`window.lighterAfterDriverStop`); before the question appears, a small picture of its own makes sure that the driver really is gone |
| Ambient Sounds | scanned the room around you without a pause | at most once a second |

The land of UltraTerraForged is the same with the first three and with the climate; `streamReads` can move Streams
Reflowing's streams and the borders on the campaign map a little, `pupfishSearch` can choose another place, both only in
new land.

## Weak computers

With 4 processor threads or fewer, or 8 GB of memory, the mod writes lighter settings **once** (render distance 6,
simulation distance 5, fast graphics, 60 FPS cap, shaders off, lighter weather and streams). Numbers are only lowered.
The old files are kept in `config/modpackoptimizer-backup`; you can change everything afterwards in the game.
Version 1.4.0 does the same once for effects (`weakPc.effects`): plants move near the player only, less rain, simpler
echo and hand-held light.
Version 1.5.0 once sets render distance 8 and simulation distance 4 (`weakPc.view`), where the 6 and 5 from above still stand.
Version 1.8.0 once lets one frame wait at the graphics chip instead of three (Embeddium), and sets lighter planets of Colliding
Planets and a smaller blur behind menus (`weakPc.graphics`).
`weakPc.profile=off` before the first start prevents it, `always` writes the settings again.

## Not touched

Streams Reflowing itself: its licence forbids changing it. Its background threads remain among the largest costs.

Not needed on every side: works on a client, a server or both.

## Build

`./gradlew build` (Java 17); in-game tests: `./gradlew runGameTestServer`.
