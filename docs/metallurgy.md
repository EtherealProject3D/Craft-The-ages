# From Sticks to Steel · 0.2.0-alpha.5

This alpha adds the metal ages to [Primitive Survival](primitive-survival.md). The earlier guide's limits on metalworking applied to version 0.1. Towns and currency are still future work.

Press **F7** to open the in-game checklist. The [Session 2 browser checklist](../Session%202%20Playtest.html) also works offline. Download the HTML file and open it in your browser. The [original first-night checklist](../Primitive%20Survival%20Playtest.html) covers the earlier 0.1 alpha.

![Ore, metal, armor and furnace sprites](metallurgy.png)

## Alpha 5 fixes

- Opening a charcoal pit extinguishes the campfire. Relighting and resealing at the same spot starts the full configured time again.
- An enchanted tool steel knife that breaks while processing a carcass returns its scrap, bound book and normal secondary drop along with the meat.
- Stone tools, including the older saved items and cobblestone variants, use Minecraft’s stone models. The two clubs keep their custom artwork.

## Primitive survival changes through alpha 3

- The six wooden tool and weapon recipes are disabled. Start with loose stones. Existing wooden items remain usable and other wooden recipes are unchanged.

- The original 2×2 loose-stone recipes make Minecraft's stone axe, shovel, hoe and pickaxe. They have 60 durability and mining speed 3. Cobblestone tools keep 100 durability and share the vanilla models. Existing primitive tools still work.
- Digging gravel with either stone shovel yields flint 25% of the time, one to three loose stones 50%, and gravel 25%.
- Recover an unlit campfire by breaking it. Breaking a lit one drops nothing. Let a sealed charcoal pit finish for three charcoal.
- Place straw beds freely and reuse them. Sleep with shelter or a lit campfire within five blocks of the pillow. Ordinary beds are unchanged.
- Hide tents have sloped panels, a tied doorway and a roof vent. The footprint and recipe are unchanged.

## Start a test world

Use Java 25, Minecraft Java 26.3, Fabric Loader 0.20.1 and Fabric API for 26.3 (0.165.2 or later). Use a separate profile with **one** Craft the Ages JAR and a new Survival world. Old chunks will not grow ores retroactively. Keep a backup before opening existing worlds and avoid switching a world back to the old version.

The mod adds blocks and items. Multiplayer requires matching installations. First try Fabric API alone, then add your other mods. Workstation and mining overhauls may overlap with other mods.

## First ingot to first alloy

1. Gather **eight clay balls** and save one charcoal from a pit. Arrange the clay balls around the empty middle of a crafting table. Place the unfired clay furnace and click the curing recipe. After 30 seconds, reopen the cured furnace.
2. Smelt raw copper. **Left-click a recipe** for one operation. **Right-click** for a batch of up to four, limited by the ingredients and fuel. Collect the output from the center of the bottom row when green indicators appear.
3. Make a copper anvil with copper ingots in this pattern, where dots are empty cells. Select copper in the top row of the anvil menu and click the pickaxe head. At a crafting table put the head above two sticks in one column.

   ```text
   C C C
   . C .
   C C C
   ```

4. Find tin with the copper pickaxe. Check cliffs and cave walls between Y 20 and 136 in newly generated Overworld terrain. Copper still cannot collect solid stone.
5. Fire eight more clay balls into eight individual bricks. Craft a ring of eight bricks for a brick furnace. Use three copper ingots and one tin ingot for four bronze. Forge your first bronze equipment at the copper anvil.
6. Use bronze to mine iron and coal and work hardwood. Bronze breaks stone into loose stones. Iron gives cobblestone and unlocks nickel, which generates from Y −48 to 64.
7. Make an iron anvil with the vanilla recipe. Combine a mortar and pestle with **mineral coal** to produce four coal dust. Keep separate coal for the furnace.
8. Alloy mild steel. It unlocks diamonds. Then upgrade to a reinforced furnace and refine tool steel for obsidian. Diamond equipment unlocks ancient debris. Fire it into netherite scrap and use the standard netherite upgrade process.

## Operating a furnace

The custom furnaces show recipes as buttons. Hover to see requirements. Ingredients and fuel come from your inventory. The menu is read-only for inventory management. Close the screen to move items. You can leave while a batch runs. The chunk must be ticking for processing to advance.

| Minimum station | Input for one operation | Result | Seconds | Fuel |
| --- | --- | --- | ---: | --- |
| Unfired clay | Cure the block in place | Clay furnace | 30 | Charcoal or coal |
| Clay | 1 raw copper, tin or nickel | 1 matching ingot | 20 | Wood, charcoal or coal |
| Clay | 4 clay balls | 4 bricks | 20 | Charcoal or coal |
| Clay | 1 sand | 1 glass | 20 | Wood, charcoal or coal |
| Brick | 3 copper + 1 tin | 4 bronze | 15 | Wood, charcoal or coal |
| Brick | 1 raw iron or gold | 1 matching ingot | 15 | Coal |
| Brick | 1 iron ingot + 1 dust | 1 mild steel | 15 | Coal |
| Brick | 1 cobblestone | 1 stone or smooth stone | 15 | Coal |
| Reinforced | 1 mild steel + 1 dust + 1 nickel | 1 tool steel | 15 | Coal |
| Reinforced | 1 tool steel scrap | 1 mild steel | 10 | Coal |
| Reinforced | 1 ancient debris | 1 netherite scrap | 20 | Coal |

Higher custom furnaces include earlier recipes. A batch uses one fuel and multiplies the listed time by the number of operations. The alpha selects wood first, then charcoal, then coal, subject to recipe restrictions. Logs and planks only cover one operation. Put wood away if you want to batch low-temperature jobs. A broken furnace returns reserved ingredients or completed output. Fuel is spent when the job starts. There is no hopper interface for the new furnaces yet.

The vanilla stone furnace accepts food-producing recipes only. The blast furnace makes iron ingots using mineral coal or a coal block. Its standard recipe needs smooth stone from the brick furnace. Other vanilla smelting recipes without a replacement may be inaccessible during this alpha.

## Two new recipes to try

| Workstation | Top row | Middle row | Bottom row |
| --- | --- | --- | --- |
| Mortar and pestle | Empty / Stick / Empty | Cobblestone / Empty / Cobblestone | Empty / Cobblestone / Empty |
| Reinforced furnace | Iron / Brick / Iron | Brick / Brick furnace / Brick | Iron / Brick / Iron |

Use individual bricks and iron ingots. For the mortar recipe the centered stick and the centered bottom cobblestone have empty cells on each side.

## Forging and repairs

The copper anvil handles copper, bronze and iron. The iron anvil adds mild steel, tool steel and diamond. Select a material, then select a component or armor piece. The menu draws the cost from your inventory. No templates or molds are required.

| Product | Material cost | Assembly |
| --- | ---: | --- |
| Pickaxe or axe | 3 | Head above two sticks |
| Hoe | 2 | Head above two sticks |
| Shovel or spear | 1 | Head above two sticks |
| Sword | 2 | Blade above one stick |
| Knife | 1 | Blade above one stick |
| Helmet, chestplate, leggings, boots | 5, 8, 7, 4 | Finished at anvil |

Put damaged equipment in hotbar slot **1** before opening the anvil. Click the anvil icon to spend one matching material. Mild steel repairs 50% of maximum durability per ingot. Other supported metals and diamond repair 25%. Use the name tag icon for renaming. The rename screen uses vanilla visuals, but the server does not deduct XP. Ordinary use does not wear down either anvil.

## Tool steel and enchantments

Tool steel has 1,000 tool durability and mining speed 8. It has no conventional repair or Mending. Worn equipment drops one stack of scrap equal to the original cost. Enchanted equipment also returns a single bound book. Recycling a pickaxe gives three unrestricted mild steel ingots after smelting.

- **Normal enchanting** works by using an enchanting table normally.
- **Bookbinding** opens when you crouch and use the enchanting table. Put the target in hotbar slot 1 and the source book in slot 2 before opening it. Put lapis elsewhere in your inventory. Click the result preview to confirm.
- **Book merging** uses an enchanted book as the target. Equal levels advance by one up to the enchantment cap.
- **Inheritance** requires the matching unenchanted tool steel item. It costs one level and one lapis. The bound book cannot be applied to a different type or combined with another book.
- **Grindstones** release an ordinary book if there are no curses. Curses remain bound.

Bookbinding requires 0, 3, 6, 10 or 15 effective bookshelves for levels I through V respectively. Ordinary transfers cost one XP level and one lapis per level of the highest improved enchantment. Keep the usual air gap between shelves and table.

## In-game playtest checklist

Press **F7** in the world to open the 58 Session 2 checks. Rebind “Session 2 playtest checklist” under Miscellaneous in Controls if needed. **J** still opens the discovery journal. The optional checklist includes spoilers for later ages.

- Choose a section and a test. Mark Pass, Fail or Skip, or choose Untested to clear the result. Enter notes under the result. Next and Previous move between tests.
- Press Esc to return to the game. Reopening after leaving a test resumes it. Use Sections for the overview, world notes, untested checks and failures. Recipes opens the crafting and processing reference.
- Progress saves on this computer in the profile’s `crafttheages-playtests` folder. It is keyed by the single-player save folder name or multiplayer server address. Reusing a folder name or server address reuses the checklist. Multiplayer does not pause while the screen is open.
- Select Save report on the overview to write a new timestamped `session2-*.txt` in that folder. Nothing is sent automatically. Include the seed or biome in World notes if useful.

## Suggested playtest

- Start from sticks. Record the time to find exposed copper and tin, then reach iron without village loot.
- Save a running batch, reload, and collect it once. Try full inventory, insufficient ingredients and two players using the same station.
- Compare copper, bronze and iron drops from stone, ores and hardwood.
- Equip each armor set. Check models in third person and try enchanting, repair and renaming.
- Wear out enchanted tool steel. Check the scrap count, wrong-item rejection and bound-book restoration.
- Press **J** to check discovery pages, recipe unlocks and persistence. Smelting milestones trigger on collection from a furnace.

## Development checks

Use the Gradle wrapper with Java 25. Run `./gradlew -PgameTest runServer` for server tests and `./gradlew -PgameTest runClient` for the isolated client world. Use `./gradlew build` without the test flag for a distributable under `build/libs`. Regenerate committed data and art with Node 24 and `node tools/art.mjs`.
