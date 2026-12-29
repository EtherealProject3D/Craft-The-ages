# Primitive Survival · 0.1.0-alpha.1

This first build covers the opening days through gathering raw copper. Save your charcoal and clay for the next chapter. The custom metallurgy system is still in development.

![Original item sprites for the primitive survival build](field-kit.png)

## Try the alpha

Use a **new test world** in a separate Minecraft Java 26.3 instance with Java 25, Fabric Loader 0.20.1 and Fabric API for 26.3 (0.165.2 or later). Install the mod JAR in the instance's mods folder. Use the same mod and dependencies on both sides in multiplayer. This alpha changes vanilla drops, clock rates, recipes and block harvesting. Keep your regular worlds separate.

Press **J** in a world to open the journal. Rebind it in Controls if another mod uses J. Carry each discovery in your inventory for at least half a second. New entries add book pages, advancements and selected recipe unlocks.

## First campsite

1. Break leaves empty-handed for sticks. Use a stick on gravel to break it into one to three loose stones. A primitive shovel gives a one-in-four chance of flint from gravel.
2. Make a hatchet. Look for birch, spruce or poplar. You need a suitable axe to harvest logs. Craft one log with the hatchet for two planks. Copper yields four. In this alpha, an iron axe opens hardwoods until bronze arrives.
3. Craft a table, an unlit campfire and a fire starter. Use the starter on the campfire.
4. At a crafting table, put a carcass and flint knife at **opposite ends of the same row**, leaving the middle empty. Take the meat and collect the hide, blanket or feathers left behind. The knife wears by one use. With a stack of carcasses, check your inventory for the secondary drops.
5. Break the double-height tall grass by hand. Six plants and a sheep blanket make a straw bed. Sleep within five blocks of a lit campfire or in a shelter. A normal shelter needs a solid roof and walls on three sides within six blocks. Check from the pillow end.
6. For charcoal, put a lit campfire in a hole with sand underneath and on all four sides. Cover it with sand. After 90 seconds of loaded game time, remove the cap and break the pile for three charcoal. Interrupting a pit extinguishes the fire.
7. A packed tent needs a clear 5 × 7 footprint, four blocks of height and a solid floor. Stand outside the footprint and click the floor at the center of the near edge. The shelter extends away from you. The roof opening marks the central campfire spot. Break a panel in Survival to recover the tent. Furniture stays in place.

## Recipe card

Read each slash as a new row. A dot is an empty cell. S is loose stone, I is a stick, F is flint, H is cow hide, L is a log, B is a blanket, G is tall grass, W is wool, and P is a plank.

| Craft | Pattern |
| --- | --- |
| Stone hatchet | `SS / SI` |
| Stone pickaxe | `SS / I.` |
| Stone shovel | `S / I` |
| Stone hoe | `SS / II` |
| Stone club | `S. / SI` |
| Fire starter | One flint and one loose stone, any order |
| Campfire | `.I. / III / LLL` |
| Hide tent | `HIH / HIH / IHI` |
| Straw bed | `.B. / GGG / GGG` |
| Standard bed | `.B. / WWW / PPP` with matching wool |

Cobblestone tools currently reuse the primitive layouts with stone tool materials. The flint equipment recipes and carcass placement are provisional. The recipe book unlocks the flint patterns after collecting flint.

## Configuration

In the town preview, open [Craft the Ages settings](multiplayer-update.md#open-the-settings) and choose **Clock & settings**. Save the daylight and night lengths separately, from 1 to 240 real minutes each. The host controls the clock. For a dedicated server or the other settings, edit `config/crafttheages.properties` in the instance after the first launch and restart. [Clock migration and multiplayer](multiplayer-update.md#world-clock) covers existing profiles.

| Key | Default | Meaning |
| --- | ---: | --- |
| dayMinutes | 20 | Real minutes for the first half of the Overworld clock |
| nightMinutes | 20 | Real minutes for the second half |
| overworldMonsterPercent | 25 | Percentage of natural monster spawn passes allowed, not a population cap. Spawners, raids and special events are separate |
| pitSeconds | 90 | Loaded seconds per charcoal pit |
| requireShelter | true | Apply warmth or shelter checks to straw beds |

## Known boundaries

- This build ends at raw copper. It gates natural stone and most ores behind iron or higher while the next chapter is under construction. Vanilla loot, trades, furnaces and later recipes can still bypass parts of the intended progression.
- The journal uses the vanilla book viewer with English text. It records early discoveries, not the future town, property or timeline chapters.
- The first tent is a stepped hide shell. Placement needs clear air, including removal of grass. The shelter test is a simple geometric check.
- Other mods that change the same recipes, drops, sleep rules, time or controls may conflict. The full Modrinth mod pack and multiplayer sessions have not been tested.

## Building and testing

Use a Java 25 JDK. On Windows run `gradlew.bat build`. On Linux or macOS run `./gradlew build`. The JAR appears under `build/libs/`.

- `./gradlew -PgameTest runServer` runs Fabric GameTests in `build/gametest`.
- `./gradlew -PgameTest runClient` runs a separate client test in `build/clienttest` and opens a temporary game window.
- Run the normal build **without** the test flag to package the mod. Test entrypoints are excluded.
- Generated JSON and sprites are committed. To regenerate after editing the sources, run `node tools/art.mjs` with Node 24.
