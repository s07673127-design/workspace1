# Deadly Wildlife

Minecraft 1.20.1, Forge 47.4 or newer. 50 deadly animals of the real world. Each has its own model, texture, five sounds, biomes and behaviour.
No other mod is needed.

| Animal | Lives in | Temper | Special |
|---|---|---|---|
| King Cobra | jungle, swamp, forest (warm) | warns first | neurotoxin; raises its body; hunts snakes |
| Black Mamba | savanna, plains (warm) | warns first | neurotoxin; raises its body |
| Inland Taipan | desert, badlands | keeps away | neurotoxin, hemotoxin; raises its body |
| Gaboon Viper | jungle, forest (warm) | waits, strikes when you come close | hemotoxin, cytotoxin |
| Coral Snake | forest (warm), jungle, swamp | keeps away | neurotoxin |
| Boomslang | savanna, forest (warm) | only defends itself | hemotoxin; raises its body |
| Bushmaster | jungle | warns first | hemotoxin; raises its body; active at night |
| Reticulated Python | jungle, swamp | waits, strikes when you come close | squeezes its victim until you hit it; raises its body |
| Death Adder | desert, badlands, savanna | waits, strikes when you come close | neurotoxin; half buried in the sand |
| Saw-scaled Viper | desert, badlands | warns first | hemotoxin; raises its body; active at night |
| Banded Sea Krait | ocean (warm), beach | only defends itself | neurotoxin |
| Sydney Funnel-web Spider | forest, forest (warm) | attacks on sight | neurotoxin, agony; raises its body |
| Brazilian Wandering Spider | jungle | warns first | neurotoxin, agony; raises its body; leaps; active at night |
| Black Widow | desert, plains, forest, savanna | only defends itself | agony, neurotoxin; slows with silk |
| Goliath Birdeater | jungle, swamp | warns first | agony; raises its body; throws stinging hairs |
| Six-eyed Sand Spider | desert | waits, strikes when you come close | cytotoxin, hemotoxin; half buried in the sand |
| Deathstalker | desert | warns first | neurotoxin, agony; raises its body; active at night |
| Fat-tailed Scorpion | desert, badlands, savanna | warns first | neurotoxin; raises its body; active at night |
| Amazonian Giant Centipede | jungle, swamp | attacks on sight | agony; raises its body; active at night |
| Asian Giant Hornet | forest, mountain | warns first | agony, hemotoxin; fetches its pack |
| Africanized Bee | savanna, jungle, plains (warm) | warns first | agony; fetches its pack; comes as a swarm; dies after one sting |
| Bullet Ant | jungle | warns first | agony; fetches its pack |
| Driver Ant | jungle, savanna | attacks on sight | fetches its pack; comes as a swarm |
| Assassin Bug | forest (warm), savanna, swamp | attacks on sight | cytotoxin; active at night |
| Golden Poison Frog | jungle | keeps away | neurotoxin; poisonous to touch |
| Blue Poison Dart Frog | jungle, swamp | keeps away | neurotoxin; poisonous to touch |
| Cane Toad | swamp, savanna, plains (warm), jungle | only defends itself | cardiotoxin; poisonous to touch |
| Rough-skinned Newt | taiga, forest, river | only defends itself | neurotoxin; poisonous to touch |
| Gila Monster | desert, badlands | only defends itself | agony, hemotoxin; raises its body; bites and does not let go |
| Crocodile Monitor | jungle, swamp | warns first | hemotoxin; raises its body; tail blow |
| Saltwater Crocodile | swamp, river (warm), beach (warm) | waits, strikes when you come close | death roll; leaps |
| Jaguar | jungle, swamp | attacks on sight | sneaks up, freezes while you look at it; leaps; much stronger from behind |
| Leopard | savanna, forest (warm), mountain | attacks on sight | sneaks up, freezes while you look at it; leaps; active at night |
| Cougar | mountain, taiga, badlands | attacks on sight | sneaks up, freezes while you look at it; leaps |
| Spotted Hyena | savanna, plains (warm) | attacks on sight | fetches its pack; wears out armour; active at night |
| African Wild Dog | savanna | attacks on sight | fetches its pack; follows very far |
| Honey Badger | savanna, desert, forest (warm) | warns first | cannot be pushed away; immune to venom; hunts snakes |
| Wolverine | snow, taiga | attacks on sight | cannot be pushed away; disables shields |
| Cape Buffalo | savanna, plains (warm) | warns first | charges in a straight line; fetches its pack; herd defends itself |
| Sloth Bear | forest (warm), jungle | warns first | hemotoxin; stands up to warn; cannot be pushed away |
| Chacma Baboon | savanna, mountain (warm), badlands | warns first | fetches its pack; steals food and runs |
| Slow Loris | jungle | only defends itself | cytotoxin, agony; raises its body; active at night |
| Harpy Eagle | jungle | attacks on sight | dives from the air |
| Blue-ringed Octopus | ocean (warm), beach (warm) | only defends itself | neurotoxin; raises its body; ink cloud |
| Geography Cone Snail | ocean (warm) | waits, strikes when you come close | neurotoxin |
| Portuguese Man o' War | ocean (warm), ocean | only defends itself | agony, cardiotoxin; poisonous to touch; long tentacles below the surface |
| Electric Eel | swamp, river (warm) | warns first | shocks everyone in the water nearby |
| Leopard Seal | ocean (cold) | attacks on sight | pulls down |
| Humboldt Squid | ocean | attacks on sight | fetches its pack; ink cloud; active at night; pulls down |
| Tiger Shark | ocean (warm), ocean | attacks on sight | notices wounded swimmers; circles before it bites |

## Venom

Neurotoxin slows and hurts, hemotoxin bleeds and stops slow healing, cytotoxin lowers the greatest health, cardiotoxin weakens and hurts, agony makes slow and weak.
Milk removes all of them. Venom can kill (setting `danger.venomKills`). It works half as long on Easy.

## Good to know

- They appear only under the open sky or in water, never in Peaceful, and they have places of their own: they do not take the places of other mobs.
- Animals that warn (hood, raised tail, standing up) let you go when you step back. Sneaking gives you twice as much time.
- Every animal has a spawn egg in the tab "Deadly Wildlife".
- `config/deadlywildlife-common.toml`: how often they appear, animals to switch off, damage, length and deadliness of venom, hunting, stealing.
- The meat eaters among them hunt animals and everybody who walks on two legs: villagers, MCA people, raiders, samurai, elves, pillagers, piglins and golems (setting `behaviour.hunting`). Further mobs can be added with the entity tag `deadlywildlife:factions`. The peaceful ones still only defend themselves.

## Building

`tools/build.py` makes models, textures and data, `tools/sounds.py` the sounds, `./gradlew build runGameTestServer` the jar and its tests.
Where the sounds come from: `src/main/resources/SOUND_CREDITS.txt`.
