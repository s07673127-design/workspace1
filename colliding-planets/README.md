# Colliding Planets: The Final 100 Days 1.0.0

Minecraft 1.20.1, Forge 47.4 or newer. Two planets appear as dots in the sky, come closer for a hundred days and collide.
**Everything happens in the sky.** The server only keeps a clock and a list of events; no code changes blocks, entities, weather or real light.

## The countdown

Day 1 is the day on which the mod is first loaded in a world. Sleeping skips ahead as usual; `/time set` never turns the countdown back.

| Days | Sky |
|---|---|
| 1-10 | two glowing dots in different directions |
| 11-30 | small spheres, then colours and surfaces |
| 31-60 | clouds and atmospheres, light on the sky and landscape |
| 61-99 | they dominate the night, then most of the sky, also by day |
| 100 | at dusk the collision begins and lasts four minutes; a glowing remnant stays for ever |

The planets are visible in the Overworld and the End, at the same place for everybody. The Nether has no sky.

## Events

| Rarity | Events |
|---|---|
| Common | passing comets, shooting stars, meteor shower, solar wind, aurora storm, planetary glare, cosmic dust |
| Uncommon | lunar eclipse, solar eclipse, alignment of 17 planets, massive comet, meteor fireball, radiation waves, atmospheric distortion |
| Rare | double meteor shower, blood sky, gravitational lens, giant solar flare |
| Extremely rare | planetary fragmentation, cosmic superstorm, the moon close to the earth for five days |

## Commands

- `/planets status` for everybody
- For operators: `/planets day <1-100>`, `/planets finale`, `/planets pause`, `/planets resume`,
  `/planets event start <name> [seconds]`, `/planets event stop <name|all>`

## Settings

- `config/collidingplanets-common.toml`: events per day, how many together, pauses, length of the collision; for every event on/off, weight,
  duration, first day and cooldown.
- `config/collidingplanets-client.toml`: quality, dimensions, light on the landscape, distortion, flashes, dust, volume.

With Oculus and an active shader pack the sky is drawn over the finished picture. The bending of the sky (lens, warped horizon) is off then.

`tools/` contains the generators for textures and sounds. `./gradlew runGameTestServer` runs the tests.
