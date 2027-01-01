# Realistic Life

Addon for Minecraft 1.20.1 (Forge 47.4 or later, Java 17). Adds two bodily needs and medieval clothing to
**Minecraft Comes Alive** and **Tough As Nails**. Both mods are required and stay unchanged.

| Required mod | Tested version |
| --- | --- |
| Minecraft Comes Alive | 7.7.3+1.20.1, 7.7.7+1.20.1 |
| Tough As Nails | 1.20.1-9.0.0.96 |

GeckoLib is not needed.

## Installation

Put the three JAR files (Minecraft Comes Alive, Tough As Nails, `realisticlife-1.20.1-1.5.1.jar`) into the `mods` folder
of a Forge 1.20.1 profile, on the server as well as on every client.

## Playing

* **G** opens the menu with both needs and three positions; G, jump or sneak cancels a running interaction. So do damage,
  death, being moved and changing dimension.
* **O**, or the button above the inventory, opens the four clothing slots. Right click puts clothing on as well.
* With Curios installed the same slots are also in its list beside the inventory: shirt, trousers, underwear and, for adult
  female characters, bra. The little button beside a slot hides the piece; the linen base layer stays. Curios is optional.
* While urinating, male characters aim the stream with the mouse: look up for further (at most two blocks, `streamRange` in
  the config), down for closer. The left and right movement keys turn the body. For everybody else the result is directly
  in front of the feet. Everybody sees the same stream, and it wets the place where it ends.
* **V** switches between the front camera and first person during an interaction; the choice is remembered.
* Water source: becomes a yellow source for three minutes, then water again. A bucket takes the yellow fluid and leaves the
  water. Sources placed with such a bucket stay forever.
* Seven lumps come out one after another and fall slowly behind the player, where the heap then stays. Who squats or sits turns only the head.
* Solid ground: a puddle that dries up, or a pile of up to five layers. A full pile, water, lava and unsuitable places
  give an item instead. Existing blocks are never replaced.
* The medieval bra and underpants are black. Adult female characters wear them as a fitted top and shorts; whatever one of
  the two does not cover keeps the linen base layer. Everybody else gets the knee-long cut over the linen.
* The toilet poses bend knees and elbows; armour and clothing bend with them.
* Bikini top and bottom are a second set of underwear for adult female characters, worn over the linen base layer.
* The collected waste item can be placed again; on an existing pile it adds a layer, up to five.
* Adult female characters wear a closed, fitted cut of the shirt that follows the body shape set in MCA.
* Clothing has five stages of dirt. At the last stage (10 urinations or 5 defecations) it falls off and has to be washed:
  right click on a water source, a water cauldron or a filled washing tub.
* By default underwear and trousers get dirty. The lists `contaminates` in the config can also name `shirt` and `bra`.
* MCA lets players create children. They have no toilet poses, no toilet camera and no bra slot.

Settings: `config/realisticlife-common.toml` (needs, limits, times, layers, effects) and
`config/realisticlife-client.toml` (positions of the indicators, animations, camera, MCA outfit).

## Known limitations

* The outfit that MCA paints on players is hidden, because it would cover the clothing slots. `showMcaOutfit` shows it.
* The vest, cuffs and boots of the clothing are raised only while no armour covers them.
* Clothing is not drawn on the arm in first person view.
* A temporary source in an unloaded chunk turns back as soon as the chunk is loaded again.

## Building

`./gradlew build` writes the JAR to `build/libs`. `./gradlew test` and `./gradlew runGameTestServer` run the tests.
`python3 tools/generate_assets.py` regenerates textures, models, recipes and translations.
The Tough As Nails file on the Forge Maven is meant for development; players need the one from the mod's download page.
