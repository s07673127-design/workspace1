# Wildcrown Guide

Forge mod for Minecraft 1.20.1 (Forge 47.4 or later, Java 17): one book about the whole Wildcrown modpack, in Russian and English.
It is needed on the server and on every client.

- On the first join the guide replaces the starter books of Hundred Years War, Starcatcher, Alex's Mobs and Unearthed Journey. This
  happens once per player, also in old worlds. Books found or crafted later, renamed books and signed fishing journals stay.
- RU / EN in the book switches the language; at first it follows the game.
- The chapters about a mod only appear when it is installed. Key names come from the player's settings.
- The original books still open from buttons in the guide. Nothing of them is copied: the animal pages are read from the installed
  Alex's Mobs, all other chapters are written for this guide.
- Using the book on a creature of Alex's Mobs opens its page.
- Recipe: book + gold nugget.
- A second book, **Peoples of Wildcrown** (book + emerald): illagers, It Takes a Pillage, The Pillager Legion, Mischief Illagers, night bandits,
  Hostile Humans, villagers, Human Companions, Ribbits (with Useful Ribbits and Guard Ribbits), Valarian Conquest, Piglins and Endermen. Every player gets it once, also in old worlds.

The text is in `src/main/resources/assets/wildcrownguide/guide/<language>.txt` and `guide/peoples_<language>.txt`; `GuideText` describes the format. A resource pack can
replace it. `./gradlew test` checks that both languages have the same chapters, headings, points and keys.
