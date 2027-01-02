# Nether Dynamic Weather

Living weather for the Nether in **Minecraft 1.20.1 / Forge 47.4.0 or newer**. Every Nether biome has its own particles,
volumetric storms, wind, light and sound. No other mods are needed.

## Install

1. Install Forge for Minecraft 1.20.1 (47.4.0 or newer).
2. Put `netherweather-1.20.1-1.1.0.jar` into the `mods` folder (Windows: `%appdata%\.minecraft\mods`).
3. For multiplayer, install the same file on the server **and** on every client.

## The weather

| Biome | Light weather | Storm | Wind |
|---|---|---|---|
| Nether Wastes | ash, embers, a few sparks | emberstorm: streaking sparks, dark orange haze | gusty |
| Crimson Forest | crimson spores | sporestorm: dense red spores and clusters, thick red fog | slow, heavy |
| Warped Forest | cyan spores | warped sporestorm: spores that wander unpredictably, cyan fog | turns often, turbulent |
| Soul Sand Valley | soul snow, small spirits | soulstorm: supernatural snow, grey-blue fog, very low visibility | steady, strong |
| Basalt Deltas | ash and black flakes | ashstorm: dark grey haze with glowing cinders | strongest gusts |

* **Cycle:** clear → light → building up → storm → weakening → light or clear. Every biome has its own odds and
  durations, and the strength changes gradually across every step.
* **Volumetric fog** with real depth: moving clouds in front of and behind terrain. A storm in a neighbouring biome is
  visible from outside.
* **Storm events:** gusts, flashes that light the clouds and the ground, large swirling formations, rumbles.
* **Surfaces:** ash, spores or soul frost slowly cover the ground during a storm and disappear again. This is only drawn;
  the mod never changes blocks and never spawns entities.
* **Shelter:** in closed rooms the fog, particles and sound recede.

## Commands

| Command | Who | Effect |
|---|---|---|
| `/netherweather set <ember\|crimson\|warped\|soul\|ash\|all> <clear\|light\|building\|storm\|weakening> [seconds]` | operators | changes the weather |
| `/netherweather status` | operators | stage, strength and time left of every biome |
| `/netherweathergraphics <low\|medium\|high\|ultra>` | everyone | graphics preset of this client |

## Graphics presets

| Preset | Particles | Volumetric samples / resolution | Surface effects |
|---|---|---|---|
| Low | 1500 | off (plain fog) | off |
| Medium | 3500 | 10 at 40 % | on |
| High (default) | 7000 | 18 at 50 % | on |
| Ultra | 14000 | 30 at 75 % | on |

Since 1.1.0 the same picture costs much less: particles beside and behind the viewer are left out, the fog is smoothed in its small picture and not in
the large one, a wall close by needs fewer samples, and ash on the ground and storm light only run while there is some.

Vanilla's *Particles* option is applied on top (Decreased = half, Minimal = a fifth).

## Configuration

* `config/netherweather-common.toml` (server): on/off, storm chance and all durations per biome.
* `config/netherweather-client.toml`: preset, particle limit, volumetric fog, surface effects, fog density,
  **`reduceFlashes`** for photosensitive players, sound volume.

Biomes of other mods get Nether Wastes weather. Data packs can change that with the biome tags
`netherweather:weather_ember`, `weather_crimson`, `weather_warped`, `weather_soul` and `weather_ash`.

## Compatibility

* The mod uses no mixins and replaces no vanilla shader. If a graphics driver rejects one of its shaders, only that effect
  is turned off.
* With an Oculus shader pack active, the volumetric and surface passes pause; particles, fog and sound stay.
* Vanilla's own ash and spore specks fade out while this weather is active.

## How it works

The server owns the state (`NetherWeatherManager`, saved with the Nether) and sends one packet of under 100 bytes when a
stage changes or a player arrives. Strength is a function of game time; wind, gusts, flashes and vortices are functions of
game time and a shared seed. All clients therefore compute the same weather without further traffic.

## Build and test

Java 17 is required.

```bash
./gradlew build
```

```bash
./gradlew runGameTestServer
```

`python3 tools/generate_assets.py` regenerates all textures and sounds (numpy, Pillow, ffmpeg).

License: MIT
